package br.com.kyoto.core.conversa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.kyoto.odrcon.Morador;
import br.com.kyoto.odrcon.OdrconEmMemoria;
import br.com.kyoto.odrcon.Residencia;
import java.util.List;
import org.junit.jupiter.api.Test;

class DiretorioDeMoradoresOdrconTest {
    private static final Morador ANA = new Morador("ana", "Ana", "(79) 99999-8888",
            List.of(new Residencia("cond-1", "Kyoto", "bloco-a", "101")));

    private final OdrconEmMemoria odrcon = new OdrconEmMemoria().adicionarMorador(ANA);
    private final DiretorioDeMoradores diretorio = new DiretorioDeMoradoresOdrcon(odrcon);

    @Test
    void encontraMoradorPeloNumeroDoWhatsApp() {
        MoradorDaConversa morador = diretorio.buscarPorTelefone("5579999998888").orElseThrow();

        assertEquals("ana", morador.id());
        assertEquals("Ana", morador.nome());
        assertEquals("5579999998888", morador.telefone());
    }

    @Test
    void numeroSemCadastroNaoEncontraMorador() {
        assertTrue(diretorio.buscarPorTelefone("5579912345678").isEmpty());
    }

    @Test
    void numeroDeDoisCadastrosNaoEscolheMorador() {
        odrcon.adicionarMorador(new Morador("outra-ana", "Ana 2", "79 9 9999 8888", List.of()));

        assertTrue(diretorio.buscarPorTelefone("5579999998888").isEmpty());
    }

    @Test
    void numeroInvalidoNaoEncontraMorador() {
        assertTrue(diretorio.buscarPorTelefone("123").isEmpty());
    }
}
