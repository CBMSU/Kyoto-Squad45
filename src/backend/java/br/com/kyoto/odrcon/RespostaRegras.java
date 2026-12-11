package br.com.kyoto.odrcon;

import java.util.List;

public record RespostaRegras(String resposta, List<String> fontes) {
    public RespostaRegras {
        fontes = List.copyOf(fontes);
    }
}
