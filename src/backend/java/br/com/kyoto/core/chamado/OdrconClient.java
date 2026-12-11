package br.com.kyoto.odrcon;

import java.util.List;

public interface OdrconClient {

    /** Cria o requerimento com status inicial e devolve o chamado criado (com o protocolo). */
    Chamado criarRequerimento(NovoChamado novo);

    /** Requerimentos abertos pelo morador, para "acompanhar minhas mediações". */
    List<Chamado> listarRequerimentosDoMorador(String userId);
}
