package br.com.kyoto.odrcon;

import java.util.Objects;

public record Residencia(String condominioId, String condominioNome, String estruturaId, String unidade) {
    public Residencia {
        Objects.requireNonNull(condominioId, "condominioId");
        Objects.requireNonNull(unidade, "unidade");
    }

    public Residencia(String condominioId, String condominioNome, String unidade) {
        this(condominioId, condominioNome, null, unidade);
    }
}
