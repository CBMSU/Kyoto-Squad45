package br.com.kyoto.odrcon;

import java.util.Objects;

/**
 * Dados para criar um requerimento no ODRCon: condomínio, as duas partes e a descrição.
 * PROVISÓRIO: ajustar aos campos reais da tabela {@code requerimentos}.
 * O status inicial é definido pelo ODRCon (ABERTO).
 */
public record NovoChamado(
        String condominioId,
        String reclamanteUserId,
        String reclamadoUserId,
        String tipo,
        String descricao,
        String quando) {

    public NovoChamado {
        Objects.requireNonNull(condominioId, "condominioId");
        Objects.requireNonNull(reclamanteUserId, "reclamanteUserId");
        Objects.requireNonNull(reclamadoUserId, "reclamadoUserId");
        Objects.requireNonNull(tipo, "tipo");
        Objects.requireNonNull(descricao, "descricao");
        Objects.requireNonNull(quando, "quando");
    }
}
