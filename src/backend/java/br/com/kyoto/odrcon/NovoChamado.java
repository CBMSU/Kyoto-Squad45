package br.com.kyoto.odrcon;

public record NovoChamado(String requerenteId, String condominioId, String titulo,
                          String descricao, String unidadeRequerida, String requeridoId) {
    public NovoChamado(String requerenteId, String condominioId, String titulo,
                       String descricao, String unidadeRequerida) {
        this(requerenteId, condominioId, titulo, descricao, unidadeRequerida, null);
    }

    public NovoChamado {
        if (vazio(requerenteId) || vazio(condominioId) || vazio(titulo)) {
            throw new IllegalArgumentException("Requerente, condomínio e título são obrigatórios");
        }
        titulo = titulo.strip();
    }

    private static boolean vazio(String valor) {
        return valor == null || valor.isBlank();
    }
}
