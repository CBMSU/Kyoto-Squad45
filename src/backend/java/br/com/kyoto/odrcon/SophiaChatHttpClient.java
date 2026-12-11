package br.com.kyoto.odrcon;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class SophiaChatHttpClient {
    private final HttpClient http;
    private final ObjectMapper json = new ObjectMapper();
    private final URI endpoint;
    private final String chavePublica;

    public SophiaChatHttpClient(String urlProjeto, String chavePublica) {
        this(HttpClient.newHttpClient(), urlProjeto, chavePublica);
    }

    SophiaChatHttpClient(HttpClient http, String urlProjeto, String chavePublica) {
        if (urlProjeto == null || urlProjeto.isBlank() || chavePublica == null || chavePublica.isBlank()) {
            throw new IllegalArgumentException("URL do projeto e chave pública são obrigatórias");
        }
        this.http = Objects.requireNonNull(http);
        String base = urlProjeto.endsWith("/") ? urlProjeto.substring(0, urlProjeto.length() - 1) : urlProjeto;
        this.endpoint = URI.create(base + "/functions/v1/sophia-chat");
        this.chavePublica = chavePublica;
    }

    public RespostaRegras perguntarRegras(String jwt, String condominioId, String pergunta,
                                          List<MensagemHistorico> historico) throws OdrconException {
        if (jwt == null || jwt.isBlank()) {
            throw new OdrconException(OdrconException.Motivo.SEM_PERMISSAO, "Token do morador é obrigatório");
        }
        if (condominioId == null || condominioId.isBlank()) {
            throw new OdrconException(OdrconException.Motivo.DADOS_INVALIDOS, "Condomínio é obrigatório");
        }
        if (pergunta == null || pergunta.isBlank() || pergunta.length() > 500) {
            throw new OdrconException(OdrconException.Motivo.DADOS_INVALIDOS, "Pergunta inválida");
        }

        ObjectNode corpo = json.createObjectNode();
        corpo.put("condominioId", condominioId);
        corpo.put("message", pergunta);
        ArrayNode mensagens = corpo.putArray("conversationHistory");
        if (historico != null) {
            for (MensagemHistorico mensagem : historico) {
                mensagens.addObject()
                        .put("role", mensagem.papel().role())
                        .put("content", mensagem.texto());
            }
        }

        try {
            HttpRequest pedido = HttpRequest.newBuilder(endpoint)
                    .header("apikey", chavePublica)
                    .header("Authorization", "Bearer " + jwt)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(corpo), StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> resposta = http.send(pedido, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            JsonNode dados = json.readTree(resposta.body());
            if (dados == null) {
                throw new OdrconException(OdrconException.Motivo.INDISPONIVEL, "Resposta vazia do ODRCon");
            }

            if (resposta.statusCode() == 200 && dados.path("success").asBoolean()) {
                if (!dados.path("response").isTextual() || !dados.path("sources").isArray()) {
                    throw new OdrconException(OdrconException.Motivo.INDISPONIVEL, "Resposta inválida do ODRCon");
                }
                List<String> fontes = new ArrayList<>();
                for (JsonNode fonte : dados.path("sources")) {
                    fontes.add(fonte.asText());
                }
                return new RespostaRegras(dados.path("response").asText(), fontes);
            }

            OdrconException.Motivo motivo = switch (resposta.statusCode()) {
                case 400 -> OdrconException.Motivo.DADOS_INVALIDOS;
                case 401, 403 -> OdrconException.Motivo.SEM_PERMISSAO;
                default -> OdrconException.Motivo.INDISPONIVEL;
            };
            throw new OdrconException(motivo, dados.path("error").asText("Erro no ODRCon"));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new OdrconException(OdrconException.Motivo.INDISPONIVEL, "Consulta interrompida", e);
        } catch (IOException e) {
            throw new OdrconException(OdrconException.Motivo.INDISPONIVEL, "Falha na comunicação com o ODRCon", e);
        }
    }
}
