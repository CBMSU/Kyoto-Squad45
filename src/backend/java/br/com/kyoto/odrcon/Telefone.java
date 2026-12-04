package br.com.kyoto.odrcon;

import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

public final class Telefone {
    private Telefone() {
    }

    public static Optional<String> normalizar(String telefone) {
        if (telefone == null) {
            return Optional.empty();
        }

        String digitos = telefone.replaceAll("\\D", "");
        if (digitos.length() == 10 || digitos.length() == 11) {
            digitos = "55" + digitos;
        }
        if (!digitos.startsWith("55") || digitos.length() < 12 || digitos.length() > 13) {
            return Optional.empty();
        }
        if (digitos.charAt(2) == '0') {
            return Optional.empty();
        }
        return Optional.of(digitos);
    }

    public static Set<String> variantes(String telefone) {
        Optional<String> normalizado = normalizar(telefone);
        if (normalizado.isEmpty()) {
            return Set.of();
        }

        String numero = normalizado.get();
        String ddd = numero.substring(2, 4);
        String local = numero.substring(4);
        Set<String> variantes = new LinkedHashSet<>();
        variantes.add(numero);
        if (local.length() == 9 && local.charAt(0) == '9') {
            variantes.add("55" + ddd + local.substring(1));
        } else if (local.length() == 8 && local.charAt(0) >= '6') {
            variantes.add("55" + ddd + "9" + local);
        }
        return variantes;
    }

    public static boolean mesmoNumero(String a, String b) {
        Set<String> variantesA = variantes(a);
        for (String variante : variantes(b)) {
            if (variantesA.contains(variante)) {
                return true;
            }
        }
        return false;
    }
}
