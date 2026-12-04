package br.com.kyoto.odrcon;

import java.util.Objects;

public record BuscaMorador(Situacao situacao, Morador morador) {
    public enum Situacao {
        ENCONTRADO, NAO_ENCONTRADO, AMBIGUO
    }

    public BuscaMorador {
        Objects.requireNonNull(situacao, "situacao");
        if ((situacao == Situacao.ENCONTRADO) != (morador != null)) {
            throw new IllegalArgumentException("Morador deve existir somente quando encontrado");
        }
    }

    public static BuscaMorador encontrado(Morador morador) {
        return new BuscaMorador(Situacao.ENCONTRADO, morador);
    }

    public static BuscaMorador naoEncontrado() {
        return new BuscaMorador(Situacao.NAO_ENCONTRADO, null);
    }

    public static BuscaMorador ambiguo() {
        return new BuscaMorador(Situacao.AMBIGUO, null);
    }
}
