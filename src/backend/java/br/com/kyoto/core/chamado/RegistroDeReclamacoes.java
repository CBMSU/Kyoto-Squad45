package br.com.kyoto.core.chamado;

import br.com.kyoto.core.conversa.MoradorDaConversa;
import java.util.List;

/** Porta do core para registrar e consultar reclamações (implementada, por ex., pelo ODRCon). */
public interface RegistroDeReclamacoes {

    /** Registra a reclamação e devolve o protocolo. Falhas sobem como RuntimeException. */
    String registrar(NovaReclamacao reclamacao);

    /** Reclamações abertas pelo morador, para "acompanhar minhas mediações". */
    List<Reclamacao> listarDoMorador(MoradorDaConversa morador);
}
