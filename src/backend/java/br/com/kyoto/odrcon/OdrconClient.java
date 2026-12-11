package br.com.kyoto.odrcon;

import java.util.List;
import java.util.Optional;

public interface OdrconClient {
    BuscaMorador buscarMoradorPorTelefone(String telefone) throws OdrconException;

    List<Morador> buscarMoradoresDaUnidade(String condominioId, String estruturaId, String unidade)
            throws OdrconException;

    Optional<Morador> buscarSindicoDoCondominio(String condominioId) throws OdrconException;

    RespostaRegras perguntarRegras(String userId, String condominioId, String pergunta,
                                   List<MensagemHistorico> historico) throws OdrconException;

    Chamado abrirChamado(NovoChamado chamado) throws OdrconException;

    void registrarMensagem(String chamadoId, String userId, String texto) throws OdrconException;

    Optional<Chamado> buscarChamado(String chamadoId, String userId) throws OdrconException;

    List<Chamado> listarChamadosDoMorador(String userId) throws OdrconException;
}
