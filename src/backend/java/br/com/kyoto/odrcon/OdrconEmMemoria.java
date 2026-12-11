package br.com.kyoto.odrcon;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public final class OdrconEmMemoria implements OdrconClient {
    static final int LIMITE_PERGUNTA = 500;

    public record Conversa(String userId, String mensagem, String tipo) {
    }

    private final List<Morador> moradores = new ArrayList<>();
    private final Map<String, Set<String>> sindicosPorCondominio = new HashMap<>();
    private final Map<String, List<String>> fontesPorCondominio = new HashMap<>();
    private final Map<String, Chamado> chamados = new LinkedHashMap<>();
    private final Map<String, List<Conversa>> conversas = new HashMap<>();

    public synchronized OdrconEmMemoria adicionarMorador(Morador morador) {
        moradores.add(Objects.requireNonNull(morador, "morador"));
        return this;
    }

    public synchronized OdrconEmMemoria marcarSindico(String condominioId, String userId) {
        Set<String> sindicos = sindicosPorCondominio.computeIfAbsent(
                condominioId, id -> new HashSet<>());
        sindicos.add(userId);
        return this;
    }

    public synchronized OdrconEmMemoria adicionarDocumento(String condominioId, String tipo, String titulo) {
        String fonte = ("estatuto".equals(tipo) ? "Estatuto: " : "Regimento: ") + titulo;
        List<String> fontes = fontesPorCondominio.computeIfAbsent(
                condominioId, id -> new ArrayList<>());
        fontes.add(fonte);
        return this;
    }

    public synchronized List<Conversa> conversas(String chamadoId) {
        return List.copyOf(conversas.getOrDefault(chamadoId, List.of()));
    }

    @Override
    public synchronized BuscaMorador buscarMoradorPorTelefone(String telefone) throws OdrconException {
        if (Telefone.normalizar(telefone).isEmpty()) {
            throw new OdrconException(OdrconException.Motivo.DADOS_INVALIDOS, "Telefone inválido");
        }

        Morador encontrado = null;
        for (Morador morador : moradores) {
            if (Telefone.mesmoNumero(morador.telefone(), telefone)) {
                if (encontrado != null) {
                    return BuscaMorador.ambiguo();
                }
                encontrado = morador;
            }
        }

        if (encontrado == null) {
            return BuscaMorador.naoEncontrado();
        }
        return BuscaMorador.encontrado(encontrado);
    }

    @Override
    public synchronized List<Morador> buscarMoradoresDaUnidade(String condominioId, String estruturaId,
                                                               String unidade) throws OdrconException {
        if (condominioId == null || condominioId.isBlank() || unidade == null || unidade.isBlank()) {
            throw new OdrconException(OdrconException.Motivo.DADOS_INVALIDOS,
                    "Condomínio e unidade são obrigatórios");
        }
        List<Morador> encontrados = new ArrayList<>();
        for (Morador morador : moradores) {
            for (Residencia residencia : morador.residencias()) {
                boolean mesmoCondominio = residencia.condominioId().equals(condominioId);
                boolean mesmaEstrutura = Objects.equals(residencia.estruturaId(), estruturaId);
                boolean mesmaUnidade = residencia.unidade().equalsIgnoreCase(unidade.strip());
                if (mesmoCondominio && mesmaEstrutura && mesmaUnidade) {
                    encontrados.add(morador);
                    break;
                }
            }
        }
        return List.copyOf(encontrados);
    }

    @Override
    public synchronized Optional<Morador> buscarSindicoDoCondominio(String condominioId)
            throws OdrconException {
        Set<String> sindicos = sindicosPorCondominio.getOrDefault(condominioId, Set.of());
        Morador encontrado = null;
        for (Morador morador : moradores) {
            if (sindicos.contains(morador.userId())) {
                if (encontrado != null) {
                    throw new OdrconException(OdrconException.Motivo.DADOS_INVALIDOS,
                            "Mais de um síndico cadastrado para o condomínio");
                }
                encontrado = morador;
            }
        }
        return Optional.ofNullable(encontrado);
    }

    @Override
    public synchronized RespostaRegras perguntarRegras(String userId, String condominioId, String pergunta,
                                                      List<MensagemHistorico> historico) throws OdrconException {
        if (pergunta == null || pergunta.isBlank()) {
            throw new OdrconException(OdrconException.Motivo.DADOS_INVALIDOS, "Mensagem não pode estar vazia");
        }
        if (pergunta.length() > LIMITE_PERGUNTA) {
            throw new OdrconException(OdrconException.Motivo.DADOS_INVALIDOS, "Mensagem muito longa");
        }
        exigirResidencia(userId, condominioId);
        List<String> fontes = fontesPorCondominio.getOrDefault(condominioId, List.of());
        if (fontes.isEmpty()) {
            return new RespostaRegras(
                    "Ainda não há documentos (regimento ou estatuto) cadastrados para o seu condomínio.",
                    List.of());
        }
        return new RespostaRegras("Resposta de teste baseada nos documentos do condomínio.", fontes);
    }

    @Override
    public synchronized Chamado abrirChamado(NovoChamado novo) throws OdrconException {
        exigirResidencia(novo.requerenteId(), novo.condominioId());
        if (novo.requeridoId() != null) {
            exigirResidencia(novo.requeridoId(), novo.condominioId());
        }
        Chamado chamado = new Chamado(
                UUID.randomUUID().toString(), novo.condominioId(), novo.requerenteId(),
                novo.requeridoId(), novo.unidadeRequerida(), novo.titulo(), novo.descricao(), StatusChamado.ABERTO);
        chamados.put(chamado.id(), chamado);
        return chamado;
    }

    @Override
    public synchronized void registrarMensagem(String chamadoId, String userId, String texto) throws OdrconException {
        if (texto == null || texto.isBlank()) {
            throw new OdrconException(OdrconException.Motivo.DADOS_INVALIDOS, "Mensagem não pode estar vazia");
        }
        Chamado chamado = chamados.get(chamadoId);
        if (chamado == null) {
            throw new OdrconException(OdrconException.Motivo.NAO_ENCONTRADO,
                    "Requerimento não encontrado");
        }
        if (!chamado.participante(userId)) {
            throw new OdrconException(OdrconException.Motivo.SEM_PERMISSAO, "Usuário não participa do requerimento");
        }
        if (chamado.status() == StatusChamado.ENCERRADO) {
            throw new OdrconException(OdrconException.Motivo.DADOS_INVALIDOS, "Requerimento encerrado");
        }
        List<Conversa> mensagens = conversas.computeIfAbsent(chamadoId, id -> new ArrayList<>());
        mensagens.add(new Conversa(userId, texto.strip(), "usuario"));
    }

    @Override
    public synchronized Optional<Chamado> buscarChamado(String chamadoId, String userId) throws OdrconException {
        Chamado chamado = chamados.get(chamadoId);
        if (chamado != null && !chamado.participante(userId)) {
            throw new OdrconException(OdrconException.Motivo.SEM_PERMISSAO,
                    "Usuário não participa do requerimento");
        }
        return Optional.ofNullable(chamado);
    }

    @Override
    public synchronized List<Chamado> listarChamadosDoMorador(String userId) {
        List<Chamado> encontrados = new ArrayList<>();
        for (Chamado chamado : chamados.values()) {
            if (chamado.participante(userId)) {
                encontrados.add(chamado);
            }
        }
        return List.copyOf(encontrados);
    }

    private void exigirResidencia(String userId, String condominioId) throws OdrconException {
        for (Morador morador : moradores) {
            if (morador.userId().equals(userId) && morador.resideEm(condominioId)) {
                return;
            }
        }
        throw new OdrconException(OdrconException.Motivo.SEM_PERMISSAO,
                "Usuário sem acesso ao condomínio");
    }
}
