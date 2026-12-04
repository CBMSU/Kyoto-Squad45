package br.com.kyoto.odrcon;

import java.util.List;
import java.util.Objects;

public record Morador(String userId, String nome, String telefone, List<Residencia> residencias) {
    public Morador {
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(nome, "nome");
        Objects.requireNonNull(residencias, "residencias");
        residencias = List.copyOf(residencias);
    }

    public boolean resideEm(String condominioId) {
        for (Residencia residencia : residencias) {
            if (residencia.condominioId().equals(condominioId)) {
                return true;
            }
        }
        return false;
    }
}
