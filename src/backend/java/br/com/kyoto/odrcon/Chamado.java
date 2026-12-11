package br.com.kyoto.odrcon;

public record Chamado(String id, String condominioId, String requerenteId, String requeridoId,
                      String unidadeRequerida, String titulo, String descricao, StatusChamado status) {
    public boolean participante(String userId) {
        return userId != null && (userId.equals(requerenteId) || userId.equals(requeridoId));
    }
}
