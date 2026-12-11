package br.com.kyoto.odrcon;

import java.util.Objects;

/** Requerimento do ODRCon. O protocolo é o número informado ao reclamante. */
public record Chamado(String protocolo, String tipo, StatusChamado status) {

    public Chamado {
        Objects.requireNonNull(protocolo, "protocolo");
        Objects.requireNonNull(tipo, "tipo");
        Objects.requireNonNull(status, "status");
    }
}
