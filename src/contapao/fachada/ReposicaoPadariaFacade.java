package contapao.fachada;

import contapao.acesso.PerfilAcesso;
import contapao.catalogo.ItemReposicao;
import contapao.expedicao.CentralExpedicaoMatriz;
import contapao.expedicao.SituacaoSolicitacao;
import contapao.expedicao.StatusCiclo;
import contapao.frete.FreteFactory;
import contapao.frete.PedidoReposicao;
import contapao.integracao.AlertaSonoro;
import contapao.integracao.AlertaSonoroNulo;
import contapao.integracao.ApiMoinhoLegado;
import contapao.integracao.FornecedorInsumo;
import contapao.integracao.MoinhoLegadoAdapter;
import contapao.persistencia.RepositorioReposicao;
import contapao.rateio.PoliticaRateio;
import contapao.servico.ConfirmacaoDistribuicaoService;
import contapao.servico.EstoqueMatrizService;
import contapao.servico.FinanceiroInternoService;
import contapao.servico.GuiaRemessaService;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class ReposicaoPadariaFacade {

    private final RepositorioReposicao repositorio;
    private final ConfirmacaoDistribuicaoService distribuicaoService;
    private final EstoqueMatrizService estoqueService;
    private final FinanceiroInternoService financeiroService;
    private final GuiaRemessaService guiaService;
    private final CentralExpedicaoMatriz central = CentralExpedicaoMatriz.getInstance();
    private FornecedorInsumo fornecedorInsumo;
    private AlertaSonoro alertaSonoro;

    public ReposicaoPadariaFacade(RepositorioReposicao repositorio,
                                  PoliticaRateio politicaRateio,
                                  FinanceiroInternoService financeiroService,
                                  GuiaRemessaService guiaService,
                                  AlertaSonoro alertaSonoro) {
        this.repositorio = Objects.requireNonNull(repositorio, "Repositório não pode ser nulo.");
        this.distribuicaoService = new ConfirmacaoDistribuicaoService(repositorio, politicaRateio);
        this.estoqueService = new EstoqueMatrizService(repositorio);
        this.financeiroService = Objects.requireNonNull(financeiroService, "Financeiro não pode ser nulo.");
        this.guiaService = Objects.requireNonNull(guiaService, "Serviço de guia não pode ser nulo.");
        this.fornecedorInsumo = new MoinhoLegadoAdapter(new ApiMoinhoLegado());
        this.alertaSonoro = (alertaSonoro != null) ? alertaSonoro : new AlertaSonoroNulo();
    }

    public ReposicaoPadariaFacade(RepositorioReposicao repositorio, PoliticaRateio politicaRateio) {
        this(repositorio, politicaRateio, new FinanceiroInternoService(), new GuiaRemessaService(), null);
    }

    public void trocarPolitica(PoliticaRateio novaPolitica) {
        distribuicaoService.trocarPolitica(novaPolitica);
    }

    public void setAlertaSonoro(AlertaSonoro alertaSonoro) {
        this.alertaSonoro = (alertaSonoro != null) ? alertaSonoro : new AlertaSonoroNulo();
    }

    public void setFornecedorInsumo(FornecedorInsumo fornecedorInsumo) {
        this.fornecedorInsumo = Objects.requireNonNull(fornecedorInsumo, "Fornecedor de insumo não pode ser nulo.");
    }

    public AlertaSonoro getAlertaSonoro() {
        return alertaSonoro;
    }

    public EstoqueMatrizService getEstoqueService() {
        return estoqueService;
    }

    public FinanceiroInternoService getFinanceiroService() {
        return financeiroService;
    }

    public GuiaRemessaService getGuiaService() {
        return guiaService;
    }

    public StatusCiclo consultarEstadoCiclo(int cicloId) {
        return repositorio.consultarEstadoCiclo(cicloId);
    }

    public int consultarSaldoCentral(String insumo) {
        return estoqueService.consultarSaldo(insumo);
    }

    public List<String> listarInsumos() {
        return repositorio.listarInsumos();
    }

    public Map<String, Integer> consultarSolicitacoes(PerfilAcesso perfil, int cicloId, String insumo) {
        PerfilAcesso p = exigirPerfil(perfil);
        return filtrarPorPerfil(p, repositorio.consultarSolicitacoes(cicloId, insumo));
    }

    public Map<String, SituacaoSolicitacao> consultarSituacoesSolicitacoes(PerfilAcesso perfil, int cicloId, String insumo) {
        PerfilAcesso p = exigirPerfil(perfil);
        return filtrarPorPerfil(p, repositorio.consultarSituacoesSolicitacoes(cicloId, insumo));
    }

    public Map<String, Integer> consultarAtendimentos(PerfilAcesso perfil, int cicloId, String insumo) {
        PerfilAcesso p = exigirPerfil(perfil);
        return filtrarPorPerfil(p, repositorio.consultarAtendimentos(cicloId, insumo));
    }

    public void cadastrarEstoque(PerfilAcesso perfil, String insumo, int quantidade) {
        exigirPerfil(perfil).exigirGerenciarCiclo();
        estoqueService.cadastrarEstoque(insumo, quantidade);
    }

    public boolean reabastecerViaFornecedor(PerfilAcesso perfil, String insumo, int quantidade) {
        exigirPerfil(perfil).exigirGerenciarCiclo();
        if (!fornecedorInsumo.solicitarInsumo(insumo, quantidade)) {
            return false;
        }
        estoqueService.cadastrarEstoque(insumo, quantidade);
        return true;
    }

    public void resetarDadosInterface(PerfilAcesso perfil) {
        exigirPerfil(perfil).exigirGerenciarCiclo();
        repositorio.resetarDadosInterface();
    }

    public void abrirCiclo(PerfilAcesso perfil, int cicloId) {
        exigirPerfil(perfil).exigirGerenciarCiclo();
        repositorio.criarCiclo(cicloId);
    }

    public void encerrarCiclo(PerfilAcesso perfil, int cicloId) {
        exigirPerfil(perfil).exigirGerenciarCiclo();
        repositorio.encerrarCiclo(cicloId);
        central.notificarEncerramento(cicloId);
    }

    public void registrarSolicitacao(PerfilAcesso perfil, int cicloId, String codigoPadaria,
                                     String insumo, int quantidade) {
        if (codigoPadaria == null || codigoPadaria.isBlank()) {
            throw new IllegalArgumentException("Código da padaria não informado.");
        }
        String codigo = codigoDe(codigoPadaria);
        exigirPerfil(perfil).exigirRegistroSolicitacao(codigo);
        repositorio.registrarSolicitacao(cicloId, insumo, "Padaria " + codigo, quantidade);
    }

    public Map<String, Integer> confirmarDistribuicao(PerfilAcesso perfil, int cicloId, String insumo,
                                                      Map<String, Integer> demandasPorUnidade) {
        exigirPerfil(perfil).exigirConfirmarDistribuicao();
        Map<String, Integer> distribuicao = distribuicaoService.confirmar(cicloId, insumo, demandasPorUnidade);
        central.notificarDistribuicao(cicloId, insumo, distribuicao);
        return distribuicao;
    }

    public Map<String, Integer> confirmarDistribuicaoEExpedir(PerfilAcesso perfil, int cicloId, String insumo,
                                                              ItemReposicao item, FreteFactory freteFactory,
                                                              Map<String, Integer> demandasPorUnidade) {
        Objects.requireNonNull(item, "Item de reposição não pode ser nulo.");
        Objects.requireNonNull(freteFactory, "Fábrica de frete não pode ser nula.");
        exigirPerfil(perfil).exigirConfirmarDistribuicao();

        Map<String, Integer> previa = distribuicaoService.simular(cicloId, insumo, demandasPorUnidade);
        Map<String, Double> custosPorFilial = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> e : previa.entrySet()) {
            int qtd = e.getValue();
            if (qtd <= 0) {
                continue;
            }
            double custoTotal = calcularCustoTotal(item, qtd, freteFactory);
            if (custoTotal < 0 || !Double.isFinite(custoTotal)) {
                throw new IllegalStateException("Débito inválido para a filial " + e.getKey() + ": custo " + custoTotal);
            }
            custosPorFilial.put(e.getKey(), custoTotal);
        }

        Map<String, Integer> distribuicao = confirmarDistribuicao(perfil, cicloId, insumo, demandasPorUnidade);

        for (Map.Entry<String, Integer> e : distribuicao.entrySet()) {
            int qtd = e.getValue();
            if (qtd <= 0) {
                continue;
            }
            double custoTotal = custosPorFilial.get(e.getKey());
            if (!financeiroService.debitarContaFilial(e.getKey(), custoTotal)) {
                throw new IllegalStateException("Distribuição confirmada, mas o débito da filial " + e.getKey() + " falhou.");
            }
            emitirExpedicao(e.getKey(), insumo, qtd, custoTotal);
        }
        return distribuicao;
    }

    public boolean processarReposicao(PerfilAcesso perfil, String codigoFilial, String nomeInsumo,
                                      int qtdSolicitada, int qtdAtendida,
                                      ItemReposicao item, FreteFactory freteFactory) {
        exigirPerfil(perfil).exigirConfirmarDistribuicao();
        Objects.requireNonNull(item, "Item de reposição não pode ser nulo.");
        Objects.requireNonNull(freteFactory, "Fábrica de frete não pode ser nula.");

        if (codigoFilial == null || codigoFilial.isBlank() || qtdSolicitada <= 0 || qtdAtendida <= 0) {
            return false;
        }
        if (!estoqueService.validarDisponibilidade(nomeInsumo, qtdSolicitada, qtdAtendida)) {
            return false;
        }

        double custoTotal = calcularCustoTotal(item, qtdAtendida, freteFactory);

        if (!estoqueService.baixarEstoque(nomeInsumo, qtdAtendida)) {
            return false;
        }
        if (!financeiroService.debitarContaFilial(codigoFilial, custoTotal)) {
            estoqueService.cadastrarEstoque(nomeInsumo, qtdAtendida);
            return false;
        }

        emitirExpedicao(codigoFilial, nomeInsumo, qtdAtendida, custoTotal);
        return true;
    }

    private <T> Map<String, T> filtrarPorPerfil(PerfilAcesso perfil, Map<String, T> origem) {
        Map<String, T> filtrado = new LinkedHashMap<>();
        for (Map.Entry<String, T> e : origem.entrySet()) {
            if (perfil.podeConsultarPadaria(codigoDe(e.getKey()))) {
                filtrado.put(e.getKey(), e.getValue());
            }
        }
        return filtrado;
    }

    private String codigoDe(String unidade) {
        return unidade.startsWith("Padaria ") ? unidade.substring("Padaria ".length()) : unidade;
    }

    private PerfilAcesso exigirPerfil(PerfilAcesso perfil) {
        if (perfil == null) {
            throw new SecurityException("Perfil de acesso não informado.");
        }
        return perfil;
    }

    private double calcularCustoTotal(ItemReposicao item, int quantidade, FreteFactory freteFactory) {
        PedidoReposicao pedido = new PedidoReposicao(item.calcularCusto() * quantidade, freteFactory.criarFrete());
        return pedido.calcularTotal();
    }

    private void emitirExpedicao(String codigoFilial, String insumo, int quantidade, double custoTotal) {
        alertaSonoro.emitirAlerta("Expedicao liberada para filial " + codigoFilial + " | " + quantidade + "x " + insumo);
        guiaService.gerarGuia(codigoFilial, quantidade + "x " + insumo, custoTotal);
    }
}