package br.com.kyoto.odrcon;

/**
 * Status de um requerimento no ODRCon.
 * PROVISÓRIO: confirmar com o cliente quais status existem de fato (tarefa "confirmar com o cliente").
 */
public enum StatusChamado {
    ABERTO("Aberto"),
    EM_MEDIACAO("Em mediação"),
    ENCERRADO("Encerrado");

    private final String rotulo;

    StatusChamado(String rotulo) {
        this.rotulo = rotulo;
    }

    /** Texto amigável para mostrar ao morador. */
    public String rotulo() {
        return rotulo;
    }
}
