package br.com.kyoto.core.conversa;

import br.com.kyoto.odrcon.BuscaMorador;
import br.com.kyoto.odrcon.Morador;
import br.com.kyoto.odrcon.OdrconClient;
import br.com.kyoto.odrcon.OdrconException;
import java.util.Objects;
import java.util.Optional;

public class DiretorioDeMoradoresOdrcon implements DiretorioDeMoradores {
    private final OdrconClient odrcon;

    public DiretorioDeMoradoresOdrcon(OdrconClient odrcon) {
        this.odrcon = Objects.requireNonNull(odrcon, "odrcon");
    }

    @Override
    public Optional<MoradorDaConversa> buscarPorTelefone(String telefone) {
        BuscaMorador busca;
        try {
            busca = odrcon.buscarMoradorPorTelefone(telefone);
        } catch (OdrconException e) {
            if (e.motivo() == OdrconException.Motivo.DADOS_INVALIDOS) {
                return Optional.empty();
            }
            throw new IllegalStateException("Falha ao consultar o ODRCon", e);
        }
        if (busca.situacao() != BuscaMorador.Situacao.ENCONTRADO) {
            return Optional.empty();
        }
        Morador morador = busca.morador();
        return Optional.of(new MoradorDaConversa(morador.userId(), morador.nome(), telefone));
    }
}
