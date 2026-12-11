package br.com.kyoto.odrcon;

public record MensagemHistorico(Papel papel, String texto) {
    public enum Papel {
        USUARIO("user"),
        ASSISTENTE("assistant");

        private final String role;

        Papel(String role) {
            this.role = role;
        }

        public String role() {
            return role;
        }
    }
}
