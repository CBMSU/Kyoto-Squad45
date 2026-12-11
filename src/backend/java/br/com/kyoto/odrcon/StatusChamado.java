package br.com.kyoto.odrcon;

public enum StatusChamado {
    ABERTO("aberto"),
    AGUARDANDO_CONFIRMACAO_REQUERENTE("aguardando_confirmacao_requerente"),
    ENCERRADO("encerrado");

    private final String valor;

    StatusChamado(String valor) {
        this.valor = valor;
    }

    public String valor() {
        return valor;
    }

    public static StatusChamado deValor(String valor) {
        for (StatusChamado status : values()) {
            if (status.valor.equals(valor)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Status de requerimento desconhecido: " + valor);
    }
}
