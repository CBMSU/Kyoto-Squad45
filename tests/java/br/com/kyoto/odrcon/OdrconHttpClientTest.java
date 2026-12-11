package br.com.kyoto.odrcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class OdrconHttpClientTest {
    private static final String CONDOMINIO = "11111111-1111-4111-8111-111111111111";
    private static final String MORADOR = "22222222-2222-4222-8222-222222222222";
    private static final String DESTINATARIO = "33333333-3333-4333-8333-333333333333";

    @Test
    void consultaMoradorUnidadeESindico() throws Exception {
        try (Servidor servidor = new Servidor()) {
            OdrconHttpClient cliente = servidor.cliente();

            BuscaMorador busca = cliente.buscarMoradorPorTelefone("5579999998888");
            assertEquals(BuscaMorador.Situacao.ENCONTRADO, busca.situacao());
            assertEquals(MORADOR, busca.morador().userId());
            assertEquals("Condomínio de teste", busca.morador().residencias().getFirst().condominioNome());
            assertEquals("chave-de-teste", servidor.chaveRest.get());
            assertNull(servidor.autorizacaoRest.get());
            assertEquals(1, cliente.buscarMoradoresDaUnidade(CONDOMINIO, null, "101").size());
            assertTrue(cliente.buscarMoradoresDaUnidade(CONDOMINIO, null, "102").isEmpty());
            assertEquals(MORADOR, cliente.buscarSindicoDoCondominio(CONDOMINIO).orElseThrow().userId());
            assertEquals(BuscaMorador.Situacao.NAO_ENCONTRADO,
                    cliente.buscarMoradorPorTelefone("557988887777").situacao());
        }
    }

    @Test
    void abreChamadoERegistraMensagemSomenteDoParticipante() throws Exception {
        try (Servidor servidor = new Servidor()) {
            OdrconHttpClient cliente = servidor.cliente();
            OdrconException semAcesso = assertThrows(OdrconException.class,
                    () -> cliente.abrirChamado(new NovoChamado(
                            "outra-pessoa", CONDOMINIO, "Barulho", "Som alto", "102")));
            assertEquals(OdrconException.Motivo.SEM_PERMISSAO, semAcesso.motivo());
            assertNull(servidor.requerimentoEnviado.get());

            Chamado chamado = cliente.abrirChamado(new NovoChamado(
                    MORADOR, CONDOMINIO, "Barulho", "Som alto", "102", DESTINATARIO));

            assertEquals(StatusChamado.ABERTO, chamado.status());
            assertEquals(chamado, cliente.buscarChamado(chamado.id(), MORADOR).orElseThrow());
            assertEquals(List.of(chamado), cliente.listarChamadosDoMorador(MORADOR));
            assertTrue(servidor.requerimentoEnviado.get().contains("\"tipo\":\"mediacao\""));
            assertTrue(servidor.requerimentoEnviado.get().contains("\"requerente_id\":\"" + MORADOR));
            assertTrue(servidor.requerimentoEnviado.get().contains("\"requerido_id\":\"" + DESTINATARIO));

            OdrconException negado = assertThrows(OdrconException.class,
                    () -> cliente.registrarMensagem(chamado.id(), "outra-pessoa", "Oi"));
            assertEquals(OdrconException.Motivo.SEM_PERMISSAO, negado.motivo());
            OdrconException leituraNegada = assertThrows(OdrconException.class,
                    () -> cliente.buscarChamado(chamado.id(), "outra-pessoa"));
            assertEquals(OdrconException.Motivo.SEM_PERMISSAO, leituraNegada.motivo());
            assertEquals(0, servidor.mensagensEnviadas.get());

            cliente.registrarMensagem(chamado.id(), MORADOR, "  Continua  ");
            assertEquals(1, servidor.mensagensEnviadas.get());
            assertTrue(servidor.mensagemEnviada.get().contains("\"mensagem\":\"Continua\""));
            cliente.registrarMensagem(chamado.id(), DESTINATARIO, "Vou reduzir o som");
            assertEquals(2, servidor.mensagensEnviadas.get());
        }
    }

    @Test
    void encaminhaJwtParaSophiaETrataFalhaComoIndisponibilidade() throws Exception {
        try (Servidor servidor = new Servidor()) {
            OdrconHttpClient cliente = servidor.cliente();
            RespostaRegras resposta = cliente.perguntarRegras(MORADOR, CONDOMINIO, "Regra?", List.of());

            assertEquals("Resposta de teste", resposta.resposta());
            assertEquals("Bearer jwt-de-teste", servidor.jwtRecebido.get());

            servidor.falharPerfis = true;
            OdrconException erro = assertThrows(OdrconException.class,
                    () -> cliente.buscarMoradorPorTelefone("5579999998888"));
            assertEquals(OdrconException.Motivo.INDISPONIVEL, erro.motivo());
            assertFalse(erro.getMessage().contains("não cadastrado"));
        }
    }

    private static final class Servidor implements AutoCloseable {
        private final HttpServer http;
        private final AtomicReference<String> requerimentoEnviado = new AtomicReference<>();
        private final AtomicReference<String> mensagemEnviada = new AtomicReference<>();
        private final AtomicReference<String> jwtRecebido = new AtomicReference<>();
        private final AtomicReference<String> autorizacaoRest = new AtomicReference<>();
        private final AtomicReference<String> chaveRest = new AtomicReference<>();
        private final AtomicInteger mensagensEnviadas = new AtomicInteger();
        private volatile boolean falharPerfis;

        private Servidor() throws IOException {
            http = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            http.createContext("/", this::responder);
            http.start();
        }

        private OdrconHttpClient cliente() {
            String url = "http://localhost:" + http.getAddress().getPort();
            return new OdrconHttpClient(url, "chave-de-teste",
                    new SophiaChatHttpClient(url, "chave-publica-de-teste"), id -> "jwt-de-teste");
        }

        private void responder(HttpExchange troca) throws IOException {
            String caminho = troca.getRequestURI().getPath();
            if (caminho.startsWith("/rest/v1/")) {
                autorizacaoRest.set(troca.getRequestHeaders().getFirst("Authorization"));
                chaveRest.set(troca.getRequestHeaders().getFirst("apikey"));
            }
            String consulta = URLDecoder.decode(troca.getRequestURI().getRawQuery() == null
                    ? "" : troca.getRequestURI().getRawQuery(), StandardCharsets.UTF_8);
            if (caminho.equals("/rest/v1/profiles")) {
                if (falharPerfis) {
                    enviar(troca, 503, "{\"message\":\"erro\"}");
                } else if (consulta.contains("user_id=eq." + MORADOR) || consulta.contains("phone=not.is.null")) {
                    enviar(troca, 200, "[{\"user_id\":\"" + MORADOR
                            + "\",\"full_name\":\"Ana\",\"phone\":\"(79) 99999-8888\"}]");
                } else {
                    enviar(troca, 200, "[]");
                }
            } else if (caminho.equals("/rest/v1/condomino_residencias")) {
                if (consulta.contains("limit=1")) {
                    boolean permitido = consulta.contains("user_id=eq." + MORADOR)
                            || consulta.contains("user_id=eq." + DESTINATARIO);
                    enviar(troca, 200, permitido ? "[{\"id\":\"r1\"}]" : "[]");
                } else if (consulta.contains("user_id=eq." + MORADOR)) {
                    enviar(troca, 200, "[{\"condominio_id\":\"" + CONDOMINIO
                            + "\",\"estrutura_id\":null,\"unidade\":\"101\"}]");
                } else {
                    enviar(troca, 200, "[{\"user_id\":\"" + MORADOR + "\",\"unidade\":\"101\"}]");
                }
            } else if (caminho.equals("/rest/v1/condominios")) {
                enviar(troca, 200, consulta.contains("select=sindico_id")
                        ? "[{\"sindico_id\":\"" + MORADOR + "\"}]"
                        : "[{\"nome\":\"Condomínio de teste\"}]");
            } else if (caminho.equals("/rest/v1/requerimentos")) {
                if (troca.getRequestMethod().equals("POST")) {
                    requerimentoEnviado.set(ler(troca));
                }
                enviar(troca, 200, "[{\"id\":\"chamado-1\",\"condominio_id\":\"" + CONDOMINIO
                        + "\",\"requerente_id\":\"" + MORADOR
                        + "\",\"requerido_id\":\"" + DESTINATARIO + "\",\"unidade_requerida\":\"102\","
                        + "\"titulo\":\"Barulho\",\"descricao\":\"Som alto\",\"status\":\"aberto\"}]");
            } else if (caminho.equals("/rest/v1/conversas")) {
                mensagemEnviada.set(ler(troca));
                mensagensEnviadas.incrementAndGet();
                enviar(troca, 201, "");
            } else if (caminho.equals("/functions/v1/sophia-chat")) {
                jwtRecebido.set(troca.getRequestHeaders().getFirst("Authorization"));
                enviar(troca, 200, "{\"success\":true,\"response\":\"Resposta de teste\",\"sources\":[]}");
            } else {
                enviar(troca, 404, "{}");
            }
        }

        private static String ler(HttpExchange troca) throws IOException {
            return new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        }

        private static void enviar(HttpExchange troca, int status, String texto) throws IOException {
            byte[] bytes = texto.getBytes(StandardCharsets.UTF_8);
            troca.getResponseHeaders().set("Content-Type", "application/json");
            troca.sendResponseHeaders(status, bytes.length);
            try (var corpo = troca.getResponseBody()) {
                corpo.write(bytes);
            }
        }

        @Override
        public void close() {
            http.stop(0);
        }
    }
}
