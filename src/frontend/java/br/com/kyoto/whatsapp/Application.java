package br.com.kyoto.whatsapp;

import br.com.kyoto.core.conversa.Destino;
import br.com.kyoto.core.conversa.DiretorioDeMoradoresOdrcon;
import br.com.kyoto.core.conversa.FluxoDeReclamacao;
import br.com.kyoto.core.conversa.MotorDaConversa;
import br.com.kyoto.core.conversa.RepositorioDeSessoesEmMemoria;
import br.com.kyoto.core.conversa.RespostaConversa;
import br.com.kyoto.core.conversa.SessaoConversa;
import br.com.kyoto.odrcon.OdrconClient;
import br.com.kyoto.odrcon.OdrconException;
import br.com.kyoto.odrcon.OdrconHttpClient;
import br.com.kyoto.odrcon.SophiaChatHttpClient;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;

public class Application {
    public static void main(String[] args) throws Exception {
        var client = new WhatsAppClient(required("WHATSAPP_ACCESS_TOKEN"),
                required("WHATSAPP_PHONE_NUMBER_ID"), required("WHATSAPP_API_VERSION"));
        var motor = new MotorDaConversa(new DiretorioDeMoradoresOdrcon(odrcon()),
                new RepositorioDeSessoesEmMemoria(), mensagem -> { }, reclamacaoIndisponivel());
        var webhook = new WebhookHandler(required("WHATSAPP_VERIFY_TOKEN"),
                required("META_APP_SECRET"), motor, client::sendText);
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        var server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/webhook", webhook);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> server.stop(1)));
        server.start();
        System.out.println("Webhook disponível na porta " + port + ", caminho /webhook");
    }

    private static OdrconClient odrcon() {
        String url = required("ODRCON_URL");
        var sophia = new SophiaChatHttpClient(url, required("ODRCON_CHAVE_PUBLICA"));
        return new OdrconHttpClient(url, required("ODRCON_CHAVE_SERVICO"), sophia, userId -> {
            throw new OdrconException(OdrconException.Motivo.SEM_PERMISSAO,
                    "Token do morador ainda não disponível");
        });
    }

    private static FluxoDeReclamacao reclamacaoIndisponivel() {
        return new FluxoDeReclamacao() {
            @Override
            public RespostaConversa iniciar(SessaoConversa sessao) {
                sessao.voltarAoMenu();
                return new RespostaConversa(Destino.MENU,
                        "A abertura de reclamação ainda não está disponível. Envie menu para ver as opções.");
            }

            @Override
            public RespostaConversa receber(SessaoConversa sessao, String texto) {
                return iniciar(sessao);
            }
        };
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Configure a variável " + name);
        }
        return value;
    }
}
