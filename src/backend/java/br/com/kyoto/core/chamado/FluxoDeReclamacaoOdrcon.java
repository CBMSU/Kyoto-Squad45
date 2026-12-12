package br.com.kyoto.core.chamado;

import br.com.kyoto.core.conversa.Destino;
import br.com.kyoto.core.conversa.FluxoDeReclamacao;
import br.com.kyoto.core.conversa.MoradorDaConversa;
import br.com.kyoto.core.conversa.RespostaConversa;
import br.com.kyoto.core.conversa.SessaoConversa;
import br.com.kyoto.odrcon.BuscaMorador;
import br.com.kyoto.odrcon.Morador;
import br.com.kyoto.odrcon.OdrconClient;
import br.com.kyoto.odrcon.OdrconException;
import br.com.kyoto.odrcon.Residencia;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Conversa da opção 1: pergunta o tipo, o apartamento do vizinho, a descrição e quando acontece,
 * confirma e registra no ODRCon. O vizinho é procurado no mesmo condomínio e no mesmo bloco de quem reclama.
 */
public class FluxoDeReclamacaoOdrcon implements FluxoDeReclamacao {

    private static final String ETAPA = "etapa";
    private static final String CONDOMINIO = "condominio";
    private static final String BLOCO = "bloco";
    private static final String MINHA_UNIDADE = "minhaUnidade";
    private static final String TIPO = "tipo";
    private static final String UNIDADE = "unidade";
    private static final String VIZINHO_ID = "vizinhoId";
    private static final String VIZINHO_NOME = "vizinhoNome";
    private static final String DESCRICAO = "descricao";
    private static final String QUANDO = "quando";
    private static final String CONFIRMACAO = "confirmacao";

    private static final String PERGUNTA_TIPO = """
            Qual é o problema?
            1 - Barulho
            2 - Outro""";
    private static final String PERGUNTA_UNIDADE = "Qual o número do apartamento do vizinho?";
    private static final String PERGUNTA_DESCRICAO = "Descreva o que está acontecendo.";
    private static final String PERGUNTA_QUANDO = "Quando isso acontece? Ex.: todo dia depois das 22h";
    private static final String VOLTAR = "\n\nEnvie menu para ver as opções.";

    private final OdrconClient odrcon;
    private final RegistroDeReclamacoes registro;

    public FluxoDeReclamacaoOdrcon(OdrconClient odrcon, RegistroDeReclamacoes registro) {
        this.odrcon = Objects.requireNonNull(odrcon, "odrcon");
        this.registro = Objects.requireNonNull(registro, "registro");
    }

    @Override
    public RespostaConversa iniciar(SessaoConversa sessao) {
        Residencia residencia;
        try {
            residencia = residenciaDe(sessao.morador());
        } catch (OdrconException e) {
            return encerrar(sessao, "Não consegui consultar o cadastro agora. Tente de novo mais tarde.");
        }
        if (residencia == null) {
            return encerrar(sessao, "Não encontrei a sua unidade no cadastro. Procure a administração.");
        }

        sessao.registrarDado(CONDOMINIO, residencia.condominioId());
        sessao.registrarDado(BLOCO, residencia.estruturaId() == null ? "" : residencia.estruturaId());
        sessao.registrarDado(MINHA_UNIDADE, residencia.unidade());
        sessao.registrarDado(ETAPA, TIPO);
        return perguntar(PERGUNTA_TIPO);
    }

    @Override
    public RespostaConversa receber(SessaoConversa sessao, String texto) {
        String resposta = texto == null ? "" : texto.strip();
        String etapa = sessao.dadosColetados().getOrDefault(ETAPA, "");

        return switch (etapa) {
            case TIPO -> receberTipo(sessao, resposta);
            case UNIDADE -> receberUnidade(sessao, resposta);
            case DESCRICAO -> receberDescricao(sessao, resposta);
            case QUANDO -> receberQuando(sessao, resposta);
            case CONFIRMACAO -> receberConfirmacao(sessao, resposta);
            default -> iniciar(sessao);
        };
    }

    private RespostaConversa receberTipo(SessaoConversa sessao, String resposta) {
        TipoDeProblema tipo;
        if (resposta.equals("1")) {
            tipo = TipoDeProblema.BARULHO;
        } else if (resposta.equals("2")) {
            tipo = TipoDeProblema.OUTRO;
        } else {
            return perguntar("Não entendi a opção.\n\n" + PERGUNTA_TIPO);
        }
        sessao.registrarDado(TIPO, tipo.name());
        sessao.registrarDado(ETAPA, UNIDADE);
        return perguntar(PERGUNTA_UNIDADE);
    }

    private RespostaConversa receberUnidade(SessaoConversa sessao, String unidade) {
        if (unidade.isEmpty()) {
            return perguntar(PERGUNTA_UNIDADE);
        }
        var dados = sessao.dadosColetados();
        if (unidade.equalsIgnoreCase(dados.get(MINHA_UNIDADE))) {
            return perguntar("Esse é o seu apartamento. " + PERGUNTA_UNIDADE);
        }

        String bloco = dados.get(BLOCO).isEmpty() ? null : dados.get(BLOCO);
        List<Morador> moradores;
        try {
            moradores = odrcon.buscarMoradoresDaUnidade(dados.get(CONDOMINIO), bloco, unidade);
        } catch (OdrconException e) {
            return encerrar(sessao, "Não consegui consultar o cadastro agora. Tente de novo mais tarde.");
        }

        Morador vizinho = null;
        for (Morador morador : moradores) {
            if (!morador.userId().equals(sessao.morador().id())) {
                vizinho = morador;
                break;
            }
        }
        if (vizinho == null) {
            return perguntar("Não encontrei morador no apartamento " + unidade
                    + ". Confira o número e envie de novo.");
        }

        sessao.registrarDado(UNIDADE, unidade);
        sessao.registrarDado(VIZINHO_ID, vizinho.userId());
        sessao.registrarDado(VIZINHO_NOME, vizinho.nome());
        sessao.registrarDado(ETAPA, DESCRICAO);
        return perguntar(PERGUNTA_DESCRICAO);
    }

    private RespostaConversa receberDescricao(SessaoConversa sessao, String resposta) {
        if (resposta.isEmpty()) {
            return perguntar(PERGUNTA_DESCRICAO);
        }
        sessao.registrarDado(DESCRICAO, resposta);
        sessao.registrarDado(ETAPA, QUANDO);
        return perguntar(PERGUNTA_QUANDO);
    }

    private RespostaConversa receberQuando(SessaoConversa sessao, String resposta) {
        if (resposta.isEmpty()) {
            return perguntar(PERGUNTA_QUANDO);
        }
        sessao.registrarDado(QUANDO, resposta);
        sessao.registrarDado(ETAPA, CONFIRMACAO);

        var dados = sessao.dadosColetados();
        String tipo = dados.get(TIPO).equals(TipoDeProblema.BARULHO.name()) ? "Barulho" : "Outro";
        return perguntar("Confira a reclamação:\n"
                + "Tipo: " + tipo + "\n"
                + "Apartamento: " + dados.get(UNIDADE) + "\n"
                + "O que acontece: " + dados.get(DESCRICAO) + "\n"
                + "Quando: " + resposta + "\n\n"
                + "Posso registrar? Responda sim ou não.");
    }

    private RespostaConversa receberConfirmacao(SessaoConversa sessao, String resposta) {
        String comando = resposta.toLowerCase(Locale.ROOT);
        if (comando.equals("nao") || comando.equals("não") || comando.equals("n")) {
            return encerrar(sessao, "Reclamação cancelada.");
        }
        if (!comando.equals("sim") && !comando.equals("s")) {
            return perguntar("Responda sim para registrar ou não para cancelar.");
        }

        var dados = sessao.dadosColetados();
        var vizinho = new MoradorDaConversa(dados.get(VIZINHO_ID), dados.get(VIZINHO_NOME), "");
        var reclamacao = new NovaReclamacao(sessao.morador(), vizinho, dados.get(CONDOMINIO),
                TipoDeProblema.valueOf(dados.get(TIPO)), dados.get(DESCRICAO), dados.get(QUANDO),
                dados.get(BLOCO), dados.get(UNIDADE));

        String protocolo;
        try {
            protocolo = registro.registrar(reclamacao);
        } catch (RuntimeException e) {
            return encerrar(sessao, "Não consegui registrar a reclamação agora. Tente de novo mais tarde.");
        }
        return encerrar(sessao, "Reclamação registrada! Protocolo: " + protocolo);
    }

    private Residencia residenciaDe(MoradorDaConversa morador) throws OdrconException {
        BuscaMorador busca = odrcon.buscarMoradorPorTelefone(morador.telefone());
        if (busca.situacao() != BuscaMorador.Situacao.ENCONTRADO) {
            return null;
        }
        List<Residencia> residencias = busca.morador().residencias();
        return residencias.isEmpty() ? null : residencias.get(0);
    }

    private static RespostaConversa perguntar(String texto) {
        return new RespostaConversa(Destino.ABERTURA_DE_RECLAMACAO, texto);
    }

    private static RespostaConversa encerrar(SessaoConversa sessao, String texto) {
        sessao.voltarAoMenu();
        return new RespostaConversa(Destino.MENU, texto + VOLTAR);
    }
}
