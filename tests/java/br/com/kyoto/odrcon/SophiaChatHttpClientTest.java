package br.com.kyoto.odrcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class SophiaChatHttpClientTest {
    @Test
    void enviaTokenPerguntaEHistorico() throws Exception {
        AtomicReference<String> corpoEnviado = new AtomicReference<>();
        AtomicReference<String> tokenEnviado = new AtomicReference<>();
        AtomicReference<String> chaveEnviada = new AtomicReference<>();
        HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/functions/v1/sophia-chat", troca -> {
            tokenEnviado.set(troca.getRequestHeaders().getFirst("Authorization"));
            chaveEnviada.set(troca.getRequestHeaders().getFirst("apikey"));
            corpoEnviado.set(new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] resposta = "{\"success\":true,\"response\":\"Sem documentos\",\"sources\":[]}".getBytes(StandardCharsets.UTF_8);
            troca.getResponseHeaders().set("Content-Type", "application/json");
            troca.sendResponseHeaders(200, resposta.length);
            try (var saida = troca.getResponseBody()) {
                saida.write(resposta);
            }
        });
        servidor.start();

        try {
            String url = "http://127.0.0.1:" + servidor.getAddress().getPort();
            SophiaChatHttpClient cliente = new SophiaChatHttpClient(url, "chave-publica");
            RespostaRegras resposta = cliente.perguntarRegras("token-teste", "cond-1", "Posso fazer obra?",
                    List.of(new MensagemHistorico(MensagemHistorico.Papel.USUARIO, "Olá")));

            JsonNode corpo = new ObjectMapper().readTree(corpoEnviado.get());
            assertEquals("Bearer token-teste", tokenEnviado.get());
            assertEquals("chave-publica", chaveEnviada.get());
            assertEquals("cond-1", corpo.path("condominioId").asText());
            assertEquals("Posso fazer obra?", corpo.path("message").asText());
            assertEquals("user", corpo.path("conversationHistory").get(0).path("role").asText());
            assertEquals("Olá", corpo.path("conversationHistory").get(0).path("content").asText());
            assertEquals("Sem documentos", resposta.resposta());
            assertEquals(List.of(), resposta.fontes());
        } finally {
            servidor.stop(0);
        }
    }

    @Test
    void rejeitaPerguntaVaziaAntesDaRequisicao() {
        SophiaChatHttpClient cliente = new SophiaChatHttpClient("https://example.com", "chave-publica");
        OdrconException erro = assertThrows(OdrconException.class,
                () -> cliente.perguntarRegras("token-teste", "cond-1", " ", List.of()));
        assertEquals(OdrconException.Motivo.DADOS_INVALIDOS, erro.motivo());
    }

    @Test
    void traduzErrosHttp() throws Exception {
        AtomicInteger status = new AtomicInteger(400);
        HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/functions/v1/sophia-chat", troca -> {
            byte[] resposta = "{\"success\":false,\"error\":\"Falha de teste\"}".getBytes(StandardCharsets.UTF_8);
            troca.sendResponseHeaders(status.get(), resposta.length);
            try (var saida = troca.getResponseBody()) {
                saida.write(resposta);
            }
        });
        servidor.start();

        try {
            String url = "http://127.0.0.1:" + servidor.getAddress().getPort();
            SophiaChatHttpClient cliente = new SophiaChatHttpClient(url, "chave-publica");
            status.set(400);
            assertEquals(OdrconException.Motivo.DADOS_INVALIDOS, erro(cliente).motivo());
            status.set(403);
            assertEquals(OdrconException.Motivo.SEM_PERMISSAO, erro(cliente).motivo());
            status.set(500);
            assertEquals(OdrconException.Motivo.INDISPONIVEL, erro(cliente).motivo());
        } finally {
            servidor.stop(0);
        }
    }

    private OdrconException erro(SophiaChatHttpClient cliente) {
        return assertThrows(OdrconException.class,
                () -> cliente.perguntarRegras("token-teste", "cond-1", "Posso fazer obra?", List.of()));
    }
}
