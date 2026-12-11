package br.com.kyoto.core.chamado;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.kyoto.core.conversa.MoradorDaConversa;
import br.com.kyoto.odrcon.Chamado;
import br.com.kyoto.odrcon.Morador;
import br.com.kyoto.odrcon.NovoChamado;
import br.com.kyoto.odrcon.OdrconEmMemoria;
import br.com.kyoto.odrcon.Residencia;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RegistroDeReclamacoesOdrconTest {

    private static final MoradorDaConversa ANA = new MoradorDaConversa("u1", "Ana", "5579999990001");
    private static final MoradorDaConversa BRUNO = new MoradorDaConversa("u2", "Bruno", "5579999990002");

    private OdrconEmMemoria odrcon;
    private RegistroDeReclamacoesOdrcon registro;

    @BeforeEach
    void preparar() {
        odrcon = new OdrconEmMemoria()
                .adicionarMorador(new Morador("u1", "Ana", "5579999990001",
                        List.of(new Residencia("c1", "Kyoto", "B", "101"))))
                .adicionarMorador(new Morador("u2", "Bruno", "5579999990002",
                        List.of(new Residencia("c1", "Kyoto", "B", "302"))));
        registro = new RegistroDeReclamacoesOdrcon(odrcon);
    }

    private static NovaReclamacao reclamacao(String condominioId) {
        return new NovaReclamacao(ANA, BRUNO, condominioId, TipoDeProblema.BARULHO,
                "Música alta de madrugada", "Todos os dias após as 22h", "B", "302");
    }

    @Test
    void registrarAbreChamadoComAsDuasPartesEDevolveOProtocolo() throws Exception {
        String protocolo = registro.registrar(reclamacao("c1"));

        Chamado chamado = odrcon.buscarChamado(protocolo, "u1").orElseThrow();
        assertEquals("c1", chamado.condominioId());
        assertEquals("u1", chamado.requerenteId());
        assertEquals("u2", chamado.requeridoId());
        assertEquals("BARULHO", chamado.titulo());
        assertEquals("302", chamado.unidadeRequerida());
        assertTrue(chamado.descricao().contains("Música alta de madrugada"));
        assertTrue(chamado.descricao().contains("Todos os dias após as 22h"));
    }

    @Test
    void falhaDoOdrconSobeParaOFluxoTratar() {
        assertThrows(IllegalStateException.class, () -> registro.registrar(reclamacao("outro-condominio")));
    }

    @Test
    void listarMostraProtocoloTipoEStatus() throws Exception {
        String barulho = registro.registrar(reclamacao("c1"));
        String garagem = odrcon.abrirChamado(
                new NovoChamado("u1", "c1", "Vaga de garagem", "Carro na minha vaga", "302")).id();

        assertEquals(List.of(
                new Reclamacao(barulho, TipoDeProblema.BARULHO, "Aberto"),
                new Reclamacao(garagem, TipoDeProblema.OUTRO, "Aberto")), registro.listarDoMorador(ANA));
    }
}
