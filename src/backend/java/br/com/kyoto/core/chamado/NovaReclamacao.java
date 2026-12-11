package br.com.kyoto.core.chamado;

import br.com.kyoto.core.conversa.MoradorDaConversa;
import java.util.Objects;

/**
 * Dados coletados na conversa para registrar uma reclamação.
 * ESQUELETO: ajustar campos conforme o fluxo da conversa.
 */
public record NovaReclamacao(
        MoradorDaConversa reclamante,
        MoradorDaConversa reclamado,
        String condominioId,
        TipoDeProblema tipo,
        String descricao,
        String quando,
        String bloco,
        String apartamento) {

    public NovaReclamacao {
        Objects.requireNonNull(reclamante, "reclamante");
        Objects.requireNonNull(reclamado, "reclamado");
        Objects.requireNonNull(condominioId, "condominioId");
        Objects.requireNonNull(tipo, "tipo");
        Objects.requireNonNull(descricao, "descricao");
        Objects.requireNonNull(quando, "quando");
    }
}
