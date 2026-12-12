package br.com.kyoto.core.chamado;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.kyoto.core.conversa.DiretorioDeMoradoresOdrcon;
import br.com.kyoto.core.conversa.MotorDaConversa;
import br.com.kyoto.core.conversa.RepositorioDeSessoesEmMemoria;
import br.com.kyoto.core.conversa.RespostaConversa;
import br.com.kyoto.odrcon.Chamado;
import br.com.kyoto.odrcon.Morador;
import br.com.kyoto.odrcon.OdrconEmMemoria;
import br.com.kyoto.odrcon.Residencia;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class FluxoDeReclamacaoOdrconTest {

    private static final String ANA = "5579999990001";
    private static final String CARLOS = "5579999990003";

    private OdrconEmMemoria odrcon;
    private MotorDaConversa motor;

    @BeforeEach
    void preparar() {
        odrcon = new OdrconEmMemoria()
                .adicionarMorador(new Morador("u1", "Ana", ANA,
                        List.of(new Residencia("c1", "Kyoto", "B", "101"))))
                .adicionarMorador(new Morador("u2", "Bruno", "5579999990002",
                        List.of(new Residencia("c1", "Kyoto", "B", "302"))))
                .adicionarMorador(new Morador("u3", "Carlos", CARLOS, List.of()));
        var fluxo = new FluxoDeReclamacaoOdrcon(odrcon, new RegistroDeReclamacoesOdrcon(odrcon));
        motor = new MotorDaConversa(new DiretorioDeMoradoresOdrcon(odrcon),
                new RepositorioDeSessoesEmMemoria(), mensagem -> { }, fluxo);
        motor.receber(ANA, "oi");
    }

    @Test
    void registraAReclamacaoNoOdrcon() throws Exception {
        assertTrue(motor.receber(ANA, "1").texto().contains("Qual é o problema?"));
        assertTrue(motor.receber(ANA, "1").texto().contains("apartamento do vizinho"));
        assertTrue(motor.receber(ANA, "302").texto().contains("Descreva"));
        assertTrue(motor.receber(ANA, "Música alta").texto().contains("Quando"));
        String resumo = motor.receber(ANA, "Todo dia depois das 22h").texto();
        assertTrue(resumo.contains("Apartamento: 302"));

        String resposta = motor.receber(ANA, "sim").texto();

        assertTrue(resposta.contains("Reclamação registrada! Protocolo: "));
        String protocolo = resposta.split("Protocolo: ")[1].split("\n")[0];
        Chamado chamado = odrcon.buscarChamado(protocolo, "u1").orElseThrow();
        assertEquals("u2", chamado.requeridoId());
        assertEquals("BARULHO", chamado.titulo());
        assertEquals("302", chamado.unidadeRequerida());
        assertTrue(chamado.descricao().contains("Música alta"));
        assertTrue(motor.receber(ANA, "qualquer").texto().contains("Não entendi a opção"));
    }

    @Test
    void apartamentoSemMoradorPedeOutroNumero() {
        motor.receber(ANA, "1");
        motor.receber(ANA, "2");

        assertTrue(motor.receber(ANA, "999").texto().contains("Não encontrei morador no apartamento 999"));
        assertTrue(motor.receber(ANA, "101").texto().contains("Esse é o seu apartamento"));
        assertTrue(motor.receber(ANA, "302").texto().contains("Descreva"));
    }

    @Test
    void opcaoInvalidaRepeteAPergunta() {
        motor.receber(ANA, "1");

        assertTrue(motor.receber(ANA, "7").texto().contains("Não entendi a opção"));
    }

    @Test
    void naoCancelaSemRegistrar() throws Exception {
        motor.receber(ANA, "1");
        motor.receber(ANA, "1");
        motor.receber(ANA, "302");
        motor.receber(ANA, "Música alta");
        motor.receber(ANA, "Toda noite");

        assertTrue(motor.receber(ANA, "não").texto().contains("Reclamação cancelada"));
        assertTrue(odrcon.listarChamadosDoMorador("u1").isEmpty());
    }

    @Test
    void moradorSemUnidadeVoltaAoMenu() {
        motor.receber(CARLOS, "oi");

        RespostaConversa resposta = motor.receber(CARLOS, "1");

        assertTrue(resposta.texto().contains("Não encontrei a sua unidade"));
        assertTrue(motor.receber(CARLOS, "1").texto().contains("Não encontrei a sua unidade"));
    }
}
