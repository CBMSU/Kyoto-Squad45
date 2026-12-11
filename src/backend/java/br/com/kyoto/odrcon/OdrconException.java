package br.com.kyoto.odrcon;

public class OdrconException extends Exception {
    private static final long serialVersionUID = 1L;

    public enum Motivo {
        DADOS_INVALIDOS,
        SEM_PERMISSAO,
        NAO_ENCONTRADO,
        INDISPONIVEL
    }

    private final Motivo motivo;

    public OdrconException(Motivo motivo, String mensagem) {
        super(mensagem);
        this.motivo = motivo;
    }

    public OdrconException(Motivo motivo, String mensagem, Throwable causa) {
        super(mensagem, causa);
        this.motivo = motivo;
    }

    public Motivo motivo() {
        return motivo;
    }
}
