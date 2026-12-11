package br.com.kyoto.odrcon;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public final class OdrconHttpClient implements OdrconClient {
    @FunctionalInterface
    public interface JwtDoMorador {
        String obter(String userId) throws OdrconException;
    }

    private final HttpClient http;
    private final ObjectMapper json = new ObjectMapper();
    private final String urlRest;
    private final String chaveServico;
    private final SophiaChatHttpClient sophia;
    private final JwtDoMorador jwtDoMorador;

    public OdrconHttpClient(String urlProjeto, String chaveServico,
                            SophiaChatHttpClient sophia, JwtDoMorador jwtDoMorador) {
        this(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build(),
                urlProjeto, chaveServico, sophia, jwtDoMorador);
    }

    OdrconHttpClient(HttpClient http, String urlProjeto, String chaveServico,
                     SophiaChatHttpClient sophia, JwtDoMorador jwtDoMorador) {
        if (urlProjeto == null || urlProjeto.isBlank()
                || chaveServico == null || chaveServico.isBlank()) {
            throw new IllegalArgumentException("URL do projeto e chave de serviço são obrigatórias");
        }
        URI url = URI.create(urlProjeto);
        if (!"https".equals(url.getScheme())
                && !("http".equals(url.getScheme())
                && ("localhost".equals(url.getHost()) || "127.0.0.1".equals(url.getHost())))) {
            throw new IllegalArgumentException("A URL do projeto deve usar HTTPS");
        }
        this.http = Objects.requireNonNull(http);
        this.urlRest = urlProjeto.replaceAll("/+$", "") + "/rest/v1/";
        this.chaveServico = chaveServico;
        this.sophia = Objects.requireNonNull(sophia);
        this.jwtDoMorador = Objects.requireNonNull(jwtDoMorador);
    }

    @Override
    public BuscaMorador buscarMoradorPorTelefone(String telefone) throws OdrconException {
        if (Telefone.normalizar(telefone).isEmpty()) {
            throw new OdrconException(OdrconException.Motivo.DADOS_INVALIDOS, "Telefone inválido");
        }
        JsonNode encontrado = null;
        int pagina = 0;
        while (true) {
            JsonNode perfis = consultar("profiles", "user_id,full_name,phone",
                    "phone=not.is.null&limit=500&offset=" + pagina * 500);
            for (JsonNode perfil : perfis) {
                if (Telefone.mesmoNumero(perfil.path("phone").asText(), telefone)) {
                    if (encontrado != null) {
                        return BuscaMorador.ambiguo();
                    }
                    encontrado = perfil;
                }
            }
            if (perfis.size() < 500) {
                break;
            }
            pagina++;
        }
        if (encontrado == null) {
            return BuscaMorador.naoEncontrado();
        }
        return BuscaMorador.encontrado(morador(encontrado));
    }

    @Override
    public List<Morador> buscarMoradoresDaUnidade(String condominioId, String estruturaId,
                                                   String unidade) throws OdrconException {
        if (vazio(condominioId) || vazio(unidade)) {
            throw new OdrconException(OdrconException.Motivo.DADOS_INVALIDOS,
                    "Condomínio e unidade são obrigatórios");
        }
        String filtros = filtro("condominio_id", condominioId) + "&";
        filtros += estruturaId == null ? "estrutura_id=is.null" : filtro("estrutura_id", estruturaId);
        Set<String> ids = new LinkedHashSet<>();
        int pagina = 0;
        while (true) {
            JsonNode residencias = consultar("condomino_residencias", "user_id,unidade",
                    filtros + "&limit=500&offset=" + pagina * 500);
            for (JsonNode residencia : residencias) {
                if (unidade.strip().equalsIgnoreCase(residencia.path("unidade").asText())) {
                    ids.add(obrigatorio(residencia, "user_id"));
                }
            }
            if (residencias.size() < 500) {
                break;
            }
            pagina++;
        }
        List<Morador> moradores = new ArrayList<>();
        for (String userId : ids) {
            perfil(userId).ifPresent(moradores::add);
        }
        return List.copyOf(moradores);
    }

    @Override
    public Optional<Morador> buscarSindicoDoCondominio(String condominioId) throws OdrconException {
        if (vazio(condominioId)) {
            throw new OdrconException(OdrconException.Motivo.DADOS_INVALIDOS, "Condomínio é obrigatório");
        }
        JsonNode condominios = consultar("condominios", "sindico_id", filtro("id", condominioId));
        if (condominios.isEmpty() || condominios.get(0).path("sindico_id").isNull()) {
            return Optional.empty();
        }
        return perfil(obrigatorio(condominios.get(0), "sindico_id"));
    }

    @Override
    public RespostaRegras perguntarRegras(String userId, String condominioId, String pergunta,
                                          List<MensagemHistorico> historico) throws OdrconException {
        if (!resideEm(userId, condominioId)) {
            throw new OdrconException(OdrconException.Motivo.SEM_PERMISSAO,
                    "Usuário sem acesso ao condomínio");
        }
        return sophia.perguntarRegras(jwtDoMorador.obter(userId), condominioId, pergunta, historico);
    }

    @Override
    public Chamado abrirChamado(NovoChamado novo) throws OdrconException {
        Objects.requireNonNull(novo, "novo");
        if (!resideEm(novo.requerenteId(), novo.condominioId())) {
            throw new OdrconException(OdrconException.Motivo.SEM_PERMISSAO,
                    "Usuário sem acesso ao condomínio");
        }
        if (novo.requeridoId() != null && !resideEm(novo.requeridoId(), novo.condominioId())) {
            throw new OdrconException(OdrconException.Motivo.SEM_PERMISSAO,
                    "Destinatário sem acesso ao condomínio");
        }
        ObjectNode dados = json.createObjectNode();
        dados.put("condominio_id", novo.condominioId());
        dados.put("requerente_id", novo.requerenteId());
        dados.put("requerido_id", novo.requeridoId());
        dados.put("tipo", "mediacao");
        dados.put("titulo", novo.titulo());
        dados.put("descricao", novo.descricao());
        dados.put("unidade_requerida", novo.unidadeRequerida());
        dados.put("status", "aberto");
        JsonNode criados = enviar("requerimentos", dados, true);
        if (!criados.isArray() || criados.isEmpty()) {
            throw new OdrconException(OdrconException.Motivo.INDISPONIVEL,
                    "O ODRCon não retornou o requerimento criado");
        }
        return chamado(criados.get(0));
    }

    @Override
    public void registrarMensagem(String chamadoId, String userId, String texto) throws OdrconException {
        if (vazio(texto)) {
            throw new OdrconException(OdrconException.Motivo.DADOS_INVALIDOS,
                    "Mensagem não pode estar vazia");
        }
        Chamado chamado = buscarChamado(chamadoId, userId).orElseThrow(() -> new OdrconException(
                OdrconException.Motivo.NAO_ENCONTRADO, "Requerimento não encontrado"));
        if (chamado.status() == StatusChamado.ENCERRADO) {
            throw new OdrconException(OdrconException.Motivo.DADOS_INVALIDOS,
                    "Requerimento encerrado");
        }
        ObjectNode dados = json.createObjectNode();
        dados.put("requerimento_id", chamadoId);
        dados.put("user_id", userId);
        dados.put("mensagem", texto.strip());
        dados.put("tipo", "usuario");
        enviar("conversas", dados, false);
    }

    @Override
    public Optional<Chamado> buscarChamado(String chamadoId, String userId) throws OdrconException {
        if (vazio(chamadoId)) {
            throw new OdrconException(OdrconException.Motivo.DADOS_INVALIDOS,
                    "Identificador do requerimento é obrigatório");
        }
        JsonNode chamados = consultar("requerimentos",
                "id,condominio_id,requerente_id,requerido_id,unidade_requerida,titulo,descricao,status",
                filtro("id", chamadoId));
        if (chamados.isEmpty()) {
            return Optional.empty();
        }
        Chamado chamado = chamado(chamados.get(0));
        if (!chamado.participante(userId)) {
            throw new OdrconException(OdrconException.Motivo.SEM_PERMISSAO,
                    "Usuário não participa do requerimento");
        }
        return Optional.of(chamado);
    }

    @Override
    public List<Chamado> listarChamadosDoMorador(String userId) throws OdrconException {
        if (vazio(userId)) {
            throw new OdrconException(OdrconException.Motivo.DADOS_INVALIDOS, "Usuário é obrigatório");
        }
        String participante = "or=" + codificar("(requerente_id.eq." + userId + ",requerido_id.eq." + userId + ")");
        JsonNode dados = consultar("requerimentos",
                "id,condominio_id,requerente_id,requerido_id,unidade_requerida,titulo,descricao,status",
                participante);
        List<Chamado> chamados = new ArrayList<>();
        for (JsonNode dado : dados) {
            chamados.add(chamado(dado));
        }
        return List.copyOf(chamados);
    }

    private Optional<Morador> perfil(String userId) throws OdrconException {
        JsonNode perfis = consultar("profiles", "user_id,full_name,phone", filtro("user_id", userId));
        return perfis.isEmpty() ? Optional.empty() : Optional.of(morador(perfis.get(0)));
    }

    private Morador morador(JsonNode perfil) throws OdrconException {
        String userId = obrigatorio(perfil, "user_id");
        JsonNode dados = consultar("condomino_residencias", "condominio_id,estrutura_id,unidade",
                filtro("user_id", userId));
        List<Residencia> residencias = new ArrayList<>();
        for (JsonNode dado : dados) {
            String condominioId = obrigatorio(dado, "condominio_id");
            JsonNode condominios = consultar("condominios", "nome", filtro("id", condominioId));
            String nome = condominios.isEmpty() ? null : condominios.get(0).path("nome").asText(null);
            residencias.add(new Residencia(condominioId, nome,
                    dado.path("estrutura_id").asText(null), obrigatorio(dado, "unidade")));
        }
        return new Morador(userId, obrigatorio(perfil, "full_name"),
                perfil.path("phone").asText(null), residencias);
    }

    private boolean resideEm(String userId, String condominioId) throws OdrconException {
        if (vazio(userId) || vazio(condominioId)) {
            throw new OdrconException(OdrconException.Motivo.DADOS_INVALIDOS,
                    "Usuário e condomínio são obrigatórios");
        }
        JsonNode residencias = consultar("condomino_residencias", "id",
                filtro("user_id", userId) + "&" + filtro("condominio_id", condominioId) + "&limit=1");
        return !residencias.isEmpty();
    }

    private Chamado chamado(JsonNode dados) throws OdrconException {
        try {
            return new Chamado(obrigatorio(dados, "id"), obrigatorio(dados, "condominio_id"),
                    obrigatorio(dados, "requerente_id"), dados.path("requerido_id").asText(null),
                    dados.path("unidade_requerida").asText(null), obrigatorio(dados, "titulo"),
                    dados.path("descricao").asText(null),
                    StatusChamado.deValor(obrigatorio(dados, "status")));
        } catch (IllegalArgumentException e) {
            throw new OdrconException(OdrconException.Motivo.INDISPONIVEL,
                    "Status desconhecido no ODRCon", e);
        }
    }

    private JsonNode consultar(String tabela, String colunas, String filtros) throws OdrconException {
        String caminho = tabela + "?select=" + codificar(colunas) + "&" + filtros;
        JsonNode resposta = requisitar("GET", caminho, null, false);
        if (resposta == null || !resposta.isArray()) {
            throw new OdrconException(OdrconException.Motivo.INDISPONIVEL, "Consulta inválida no ODRCon");
        }
        return resposta;
    }

    private JsonNode enviar(String tabela, JsonNode dados, boolean retornar) throws OdrconException {
        return requisitar("POST", tabela, dados, retornar);
    }

    private JsonNode requisitar(String metodo, String caminho, JsonNode dados, boolean retornar)
            throws OdrconException {
        try {
            HttpRequest.Builder pedido = HttpRequest.newBuilder(URI.create(urlRest + caminho))
                    .timeout(Duration.ofSeconds(10))
                    .header("apikey", chaveServico);
            if ("POST".equals(metodo)) {
                pedido.header("Content-Type", "application/json");
                if (retornar) {
                    pedido.header("Prefer", "return=representation");
                }
                pedido.POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(dados)));
            } else {
                pedido.GET();
            }
            HttpResponse<String> resposta = http.send(pedido.build(), HttpResponse.BodyHandlers.ofString());
            if (resposta.statusCode() / 100 != 2) {
                OdrconException.Motivo motivo = switch (resposta.statusCode()) {
                    case 401, 403 -> OdrconException.Motivo.SEM_PERMISSAO;
                    case 409, 422 -> OdrconException.Motivo.DADOS_INVALIDOS;
                    default -> OdrconException.Motivo.INDISPONIVEL;
                };
                throw new OdrconException(motivo,
                        "Falha no ODRCon: HTTP " + resposta.statusCode());
            }
            return resposta.body().isBlank() ? null : json.readTree(resposta.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new OdrconException(OdrconException.Motivo.INDISPONIVEL, "Consulta interrompida", e);
        } catch (IOException e) {
            throw new OdrconException(OdrconException.Motivo.INDISPONIVEL,
                    "Falha na comunicação com o ODRCon", e);
        }
    }

    private static String filtro(String coluna, String valor) {
        return coluna + "=" + codificar("eq." + valor);
    }

    private static String codificar(String valor) {
        return URLEncoder.encode(valor, StandardCharsets.UTF_8);
    }

    private static String obrigatorio(JsonNode dados, String campo) throws OdrconException {
        String valor = dados.path(campo).asText();
        if (valor.isBlank()) {
            throw new OdrconException(OdrconException.Motivo.INDISPONIVEL,
                    "Campo ausente na resposta do ODRCon: " + campo);
        }
        return valor;
    }

    private static boolean vazio(String valor) {
        return valor == null || valor.isBlank();
    }
}
