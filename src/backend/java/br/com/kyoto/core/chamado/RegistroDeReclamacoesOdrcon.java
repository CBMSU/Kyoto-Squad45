package br.com.kyoto.core.chamado;

import br.com.kyoto.core.conversa.MoradorDaConversa;
import br.com.kyoto.odrcon.Chamado;
import br.com.kyoto.odrcon.NovoChamado;
import br.com.kyoto.odrcon.OdrconClient;
import br.com.kyoto.odrcon.OdrconException;
import br.com.kyoto.odrcon.StatusChamado;
import java.util.ArrayList;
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
        NovoChamado novo = new NovoChamado(
                reclamacao.reclamante().id(),
                reclamacao.condominioId(),
                reclamacao.tipo().name(),
                reclamacao.descricao() + "\nQuando: " + reclamacao.quando(),
                reclamacao.apartamento(),
                reclamacao.reclamado().id());
        try {
            return odrcon.abrirChamado(novo).id();
        } catch (OdrconException e) {
            throw new IllegalStateException("Não foi possível registrar a reclamação", e);
        }
    }

    @Override
    public List<Reclamacao> listarDoMorador(MoradorDaConversa morador) {
        List<Chamado> chamados;
        try {
            chamados = odrcon.listarChamadosDoMorador(morador.id());
        } catch (OdrconException e) {
            throw new IllegalStateException("Não foi possível consultar as reclamações", e);
        }
        List<Reclamacao> reclamacoes = new ArrayList<>();
        for (Chamado chamado : chamados) {
            reclamacoes.add(new Reclamacao(chamado.id(), tipoDe(chamado.titulo()), statusDe(chamado.status())));
        }
        return reclamacoes;
    }

    /** Requerimento criado fora do Kyoto pode ter um tipo que não conhecemos. */
    private static TipoDeProblema tipoDe(String tipo) {
        try {
            return TipoDeProblema.valueOf(tipo);
        } catch (IllegalArgumentException e) {
            return TipoDeProblema.OUTRO;
        }
    }

    private static String statusDe(StatusChamado status) {
        return switch (status) {
            case ABERTO -> "Aberto";
            case AGUARDANDO_CONFIRMACAO_REQUERENTE -> "Aguardando confirmação";
            case ENCERRADO -> "Encerrado";
        };
    }
}
