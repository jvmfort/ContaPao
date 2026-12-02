package contapao.persistencia;

import contapao.expedicao.SituacaoSolicitacao;
import contapao.expedicao.StatusCiclo;

import java.util.List;
import java.util.Map;

public interface RepositorioReposicao {

    void inicializarBanco();

    void resetarDadosDemonstracao();

    void resetarDadosInterface();

    int consultarSaldoCentral(String insumo);

    List<String> listarInsumos();

    void cadastrarEstoque(String insumo, int quantidade);

    boolean baixarSaldoCentral(String insumo, int quantidade);

    void criarCiclo(int cicloId);

    void encerrarCiclo(int cicloId);

    StatusCiclo consultarEstadoCiclo(int cicloId);

    void registrarSolicitacao(int cicloId, String insumo, String unidade, int quantidade);

    Map<String, Integer> consultarSolicitacoes(int cicloId, String insumo);

    Map<String, SituacaoSolicitacao> consultarSituacoesSolicitacoes(int cicloId, String insumo);

    void registrarDistribuicaoAtomica(int cicloId, String insumo, int totalDistribuido,
                                      Map<String, Integer> atendimentosPorUnidade);

    Map<String, Integer> consultarAtendimentos(int cicloId, String insumo);
}