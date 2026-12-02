package contapao.app;

import contapao.acesso.PerfilAcesso;
import contapao.acesso.PerfilContadorCentral;
import contapao.acesso.PerfilGerenteFilial;
import contapao.catalogo.Insumo;
import contapao.catalogo.KitReposicao;
import contapao.expedicao.CentralExpedicaoMatriz;
import contapao.expedicao.NotificadorGerenteFilial;
import contapao.expedicao.NotificadorPainelCentral;
import contapao.fachada.ReposicaoPadariaFacade;
import contapao.frete.FrotaPropriaFactory;
import contapao.integracao.AlertaSireneReal;
import contapao.persistencia.RepositorioReposicaoSQLite;
import contapao.rateio.RateioPorPrioridade;
import contapao.rateio.RateioProporcional;

import java.util.Map;

public class Main {

    private static final String FARINHA = "Farinha de Trigo 50kg";

    public static void main(String[] args) {
        String caminhoBanco = InicializadorDemonstracao.caminhoBanco("console_demo.db");
        System.out.println("Banco de dados (demo de console): " + caminhoBanco);

        RepositorioReposicaoSQLite repositorio = new RepositorioReposicaoSQLite(caminhoBanco);
        repositorio.inicializarBanco();
        repositorio.resetarDadosInterface(); // ciclo 1 ABERTO, Farinha = 100

        NotificadorPainelCentral painel = new NotificadorPainelCentral();
        NotificadorGerenteFilial gerenteA = new NotificadorGerenteFilial("Carlos", "A");
        CentralExpedicaoMatriz.getInstance().registrar(painel);
        CentralExpedicaoMatriz.getInstance().registrar(gerenteA);

        PerfilAcesso contador = new PerfilContadorCentral("Ana");
        PerfilAcesso perfilGerenteA = new PerfilGerenteFilial("Carlos", "A");
        PerfilAcesso perfilGerenteB = new PerfilGerenteFilial("Beatriz", "B");
        PerfilAcesso perfilGerenteC = new PerfilGerenteFilial("Diego", "C");

        ReposicaoPadariaFacade fachada = new ReposicaoPadariaFacade(repositorio, new RateioProporcional());
        fachada.setAlertaSonoro(new AlertaSireneReal());

        fachada.registrarSolicitacao(perfilGerenteA, 1, "A", FARINHA, 70);
        fachada.registrarSolicitacao(perfilGerenteB, 1, "B", FARINHA, 40);
        fachada.registrarSolicitacao(perfilGerenteC, 1, "C", FARINHA, 40);
        fachada.encerrarCiclo(contador, 1);

        Map<String, Integer> demandas = fachada.consultarSolicitacoes(contador, 1, FARINHA);

        KitReposicao kit = new KitReposicao("Kit Fornada");
        kit.adicionar(new Insumo("Farinha", 4.50));
        kit.adicionar(new Insumo("Fermento", 1.20));

        System.out.println("Estoque inicial: " + fachada.consultarSaldoCentral(FARINHA));
        try {
            fachada.confirmarDistribuicao(perfilGerenteA, 1, FARINHA, demandas);
        } catch (SecurityException e) {
            System.out.println("RN01 -> " + e.getMessage());
        }

        Map<String, Integer> resultado = fachada.confirmarDistribuicaoEExpedir(
                contador, 1, FARINHA, kit, new FrotaPropriaFactory(), demandas);
        System.out.println("Distribuição (proporcional): " + resultado);
        System.out.println("Situação das solicitações: " + fachada.consultarSituacoesSolicitacoes(contador, 1, FARINHA));
        System.out.println("Estoque pós-distribuição: " + fachada.consultarSaldoCentral(FARINHA));

        if (fachada.reabastecerViaFornecedor(contador, FARINHA, 50)) {
            System.out.println("Estoque após reabastecimento via Moinho (Adapter): " + fachada.consultarSaldoCentral(FARINHA));
        }

        fachada.getGuiaService().getGuiasEmitidas().forEach(g -> System.out.println("\n" + g.formatar()));

        fachada.trocarPolitica(new RateioPorPrioridade());
        try {
            fachada.confirmarDistribuicao(contador, 1, FARINHA, demandas);
        } catch (IllegalStateException e) {
            System.out.println("\nRN05 -> " + e.getMessage());
        }

        System.out.println("\nPainel central: " + painel.getHistorico());
        System.out.println("Gerente da Padaria A: " + gerenteA.getMensagens());
    }
}