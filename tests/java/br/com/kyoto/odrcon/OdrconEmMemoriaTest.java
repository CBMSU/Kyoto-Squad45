package br.com.kyoto.odrcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class OdrconEmMemoriaTest {
    private static final Morador ANA = new Morador("ana", "Ana", "(79) 99999-8888",
            List.of(new Residencia("cond-1", "Kyoto", "bloco-a", "101")));
    private static final Morador BIA = new Morador("bia", "Bia", "(79) 98888-7777",
            List.of(new Residencia("cond-1", "Kyoto", "bloco-a", "201")));
    private static final Morador CARLOS = new Morador("carlos", "Carlos", "(79) 97777-6666",
            List.of(new Residencia("cond-2", "Aurora", "bloco-a", "201")));

    private static OdrconEmMemoria odrcon() {
        return new OdrconEmMemoria().adicionarMorador(ANA).adicionarMorador(BIA)
                .adicionarMorador(CARLOS).marcarSindico("cond-1", BIA.userId());
    }

    @Test
    void identificaMesmoMoradorComOuSemNonoDigito() throws Exception {
        OdrconEmMemoria client = odrcon();
        assertEquals(ANA, client.buscarMoradorPorTelefone("5579999998888").morador());
        assertEquals(ANA, client.buscarMoradorPorTelefone("557999998888").morador());
        assertEquals(BuscaMorador.Situacao.NAO_ENCONTRADO,
                client.buscarMoradorPorTelefone("5579912345678").situacao());
        assertFalse(Telefone.mesmoNumero("invalido", "invalido"));
    }

    @Test
    void naoEscolheCadastroQuandoTelefoneEstaDuplicado() throws Exception {
        OdrconEmMemoria client = odrcon().adicionarMorador(new Morador(
                "outra-ana", "Ana 2", "79 9 9999 8888", List.of()));
        assertEquals(BuscaMorador.Situacao.AMBIGUO,
                client.buscarMoradorPorTelefone("557999998888").situacao());
    }

    @Test
    void unidadeFicaRestritaAoCondominioEBloco() throws Exception {
        OdrconEmMemoria client = odrcon();
        assertEquals(List.of(BIA), client.buscarMoradoresDaUnidade("cond-1", "bloco-a", "201"));
        assertEquals(List.of(CARLOS), client.buscarMoradoresDaUnidade("cond-2", "bloco-a", "201"));
        assertTrue(client.buscarMoradoresDaUnidade("cond-1", "bloco-b", "201").isEmpty());
    }

    @Test
    void identificaSindicoSomenteDoCondominioVinculado() throws Exception {
        OdrconEmMemoria client = odrcon();
        assertEquals(BIA, client.buscarSindicoDoCondominio("cond-1").orElseThrow());
        assertTrue(client.buscarSindicoDoCondominio("cond-2").isEmpty());
    }

    @Test
    void rejeitaTelefoneInvalidoSemConfundirComMoradorAusente() {
        OdrconException erro = assertThrows(OdrconException.class,
                () -> odrcon().buscarMoradorPorTelefone("abc"));
        assertEquals(OdrconException.Motivo.DADOS_INVALIDOS, erro.motivo());
    }

    @Test
    void aplicaPermissaoPorCondominioNasRegrasEChamados() throws Exception {
        OdrconEmMemoria client = odrcon().adicionarDocumento("cond-1", "regimento", "Regimento interno");
        assertEquals(List.of("Regimento: Regimento interno"),
                client.perguntarRegras("ana", "cond-1", "Posso fazer obra?", List.of()).fontes());

        OdrconException semPermissao = assertThrows(OdrconException.class,
                () -> client.perguntarRegras("carlos", "cond-1", "Posso fazer obra?", List.of()));
        assertEquals(OdrconException.Motivo.SEM_PERMISSAO, semPermissao.motivo());

        Chamado chamado = client.abrirChamado(new NovoChamado(
                "ana", "cond-1", "Barulho", "Som alto", "201", "bia"));
        client.registrarMensagem(chamado.id(), "ana", "  Continua  ");
        assertEquals("Continua", client.conversas(chamado.id()).getFirst().mensagem());
        client.registrarMensagem(chamado.id(), "bia", "Vou reduzir o som");
        assertEquals(2, client.conversas(chamado.id()).size());
        assertEquals(chamado, client.buscarChamado(chamado.id(), "bia").orElseThrow());
        OdrconException leituraNegada = assertThrows(OdrconException.class,
                () -> client.buscarChamado(chamado.id(), "carlos"));
        assertEquals(OdrconException.Motivo.SEM_PERMISSAO, leituraNegada.motivo());

        OdrconException outraPessoa = assertThrows(OdrconException.class,
                () -> client.registrarMensagem(chamado.id(), "carlos", "Oi"));
        assertEquals(OdrconException.Motivo.SEM_PERMISSAO, outraPessoa.motivo());
    }
}
