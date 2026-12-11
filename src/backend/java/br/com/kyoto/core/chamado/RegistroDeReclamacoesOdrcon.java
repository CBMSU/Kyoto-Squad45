package br.com.kyoto.odrcon;

import br.com.kyoto.core.chamado.NovaReclamacao;
import br.com.kyoto.core.chamado.Reclamacao;
import br.com.kyoto.core.chamado.RegistroDeReclamacoes;
import br.com.kyoto.core.chamado.TipoDeProblema;
import br.com.kyoto.core.conversa.MoradorDaConversa;
import java.util.List;
import java.util.Objects;

/**
 * Liga o core ao ODRCon: traduz {@link NovaReclamacao} em {@link NovoChamado} e
 * {@link Chamado} em {@link Reclamacao}. Falhas do cliente sobem como RuntimeException
 * e o fluxo as converte em mensagem amigável.
 *
 * Premissa: {@code MoradorDaConversa.id()} é o {@code userId} do ODRCon.
 */
public final class RegistroDeReclamacoesOdrcon implements RegistroDeReclamacoes {

    private final OdrconClient odrcon;

    public RegistroDeReclamacoesOdrcon(OdrconClient odrcon) {
        this.odrcon = Objects.requireNonNull(odrcon, "odrcon");
    }

    @Override
    public String registrar(NovaReclamacao reclamacao) {
        Chamado chamado = odrcon.criarRequerimento(new NovoChamado(
                reclamacao.condominioId(),
                reclamacao.reclamante().id(),
                reclamacao.reclamado().id(),
                reclamacao.tipo().name(),
                reclamacao.descricao(),
                reclamacao.quando()));
        return chamado.protocolo();
    }

    @Override
    public List<Reclamacao> listarDoMorador(MoradorDaConversa morador) {
        return odrcon.listarRequerimentosDoMorador(morador.id()).stream()
                .map(c -> new Reclamacao(c.protocolo(), tipoDe(c.tipo()), c.status().rotulo()))
                .toList();
    }

    /** Requerimento criado fora do Kyoto pode ter um tipo que não conhecemos. */
    private static TipoDeProblema tipoDe(String tipo) {
        try {
            return TipoDeProblema.valueOf(tipo);
        } catch (IllegalArgumentException e) {
            return TipoDeProblema.OUTRO;
        }
    }
}
