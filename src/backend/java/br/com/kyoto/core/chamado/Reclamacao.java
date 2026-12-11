package br.com.kyoto.core.chamado;

import java.util.Objects;

/** Reclamação já registrada, como o morador a vê: protocolo, tipo e status em texto amigável. */
public record Reclamacao(String protocolo, TipoDeProblema tipo, String status) {

    public Reclamacao {
        Objects.requireNonNull(protocolo, "protocolo");
        Objects.requireNonNull(tipo, "tipo");
        Objects.requireNonNull(status, "status");
    }
}
