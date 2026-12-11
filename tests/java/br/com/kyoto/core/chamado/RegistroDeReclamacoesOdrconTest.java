package br.com.kyoto.odrcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.com.kyoto.core.chamado.NovaReclamacao;
import br.com.kyoto.core.chamado.Reclamacao;
import br.com.kyoto.core.chamado.TipoDeProblema;
import br.com.kyoto.core.conversa.MoradorDaConversa;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RegistroDeReclamacoesOdrconTest {

    private static final MoradorDaConversa ANA = new MoradorDaConversa("u1", "Ana", "5579999990001");
    private static final MoradorDaConversa BRUNO = new MoradorDaConversa("u2", "Bruno", "5579999990002");

    private static class OdrconFake implements OdrconClient {
        final List<NovoChamado> criados = new ArrayList<>();
        List<Chamado> existentes = List.of();
        boolean falhar;

        @Override
        public Chamado criarRequerimento(NovoChamado novo) {
            if (falhar) {
                throw new IllegalStateException("ODRCon fora do ar");
            }
            criados.add(novo);
            return new Chamado("KYOTO-0001", novo.tipo(), StatusChamado.ABERTO);
        }

        @Override
        public List<Chamado> listarRequerimentosDoMorador(String userId) {
            return existentes;
        }
    }

    private OdrconFake odrcon;
    private RegistroDeReclamacoesOdrcon registro;

    @BeforeEach
    void preparar() {
        odrcon = new OdrconFake();
        registro = new RegistroDeReclamacoesOdrcon(odrcon);
    }

    private static NovaReclamacao reclamacao() {
        return new NovaReclamacao(ANA, BRUNO, "c1", TipoDeProblema.BARULHO,
                "Música alta de madrugada", "Todos os dias após as 22h", "B", "302");
    }

    @Test
    void registrarEnviaAsDuasPartesOCondominioEADescricaoEDevolveOProtocolo() {
        String protocolo = registro.registrar(reclamacao());

        assertEquals("KYOTO-0001", protocolo);
        assertEquals(1, odrcon.criados.size());
        NovoChamado enviado = odrcon.criados.get(0);
        assertEquals("c1", enviado.condominioId());
        assertEquals("u1", enviado.reclamanteUserId());
        assertEquals("u2", enviado.reclamadoUserId());
        assertEquals("BARULHO", enviado.tipo());
        assertEquals("Música alta de madrugada", enviado.descricao());
        assertEquals("Todos os dias após as 22h", enviado.quando());
    }

    @Test
    void falhaDoOdrconSobeParaOFluxoTratar() {
        odrcon.falhar = true;

        assertThrows(IllegalStateException.class, () -> registro.registrar(reclamacao()));
    }

    @Test
    void listarTraduzProtocoloTipoEStatusAmigavel() {
        odrcon.existentes = List.of(
                new Chamado("KYOTO-0001", "BARULHO", StatusChamado.EM_MEDIACAO),
                new Chamado("KYOTO-0002", "TIPO_DESCONHECIDO", StatusChamado.ABERTO));

        List<Reclamacao> lista = registro.listarDoMorador(ANA);

        assertEquals(List.of(
                new Reclamacao("KYOTO-0001", TipoDeProblema.BARULHO, "Em mediação"),
                new Reclamacao("KYOTO-0002", TipoDeProblema.OUTRO, "Aberto")), lista);
    }
}
