package contapao.app;

import contapao.fachada.ReposicaoPadariaFacade;
import contapao.persistencia.RepositorioReposicaoSQLite;
import contapao.rateio.RateioProporcional;
import contapao.view.TelaLogin;
import contapao.view.TemaContaPao;

import javax.swing.SwingUtilities;

public class MainGui {

    public static void main(String[] args) {
        String caminhoBanco = InicializadorDemonstracao.caminhoBanco();
        System.out.println("Banco de dados: " + caminhoBanco);

        RepositorioReposicaoSQLite repositorio = new RepositorioReposicaoSQLite(caminhoBanco);
        repositorio.inicializarBanco();
        InicializadorDemonstracao.prepararSeNecessario(repositorio);
        ReposicaoPadariaFacade fachada = new ReposicaoPadariaFacade(repositorio, new RateioProporcional());

        SwingUtilities.invokeLater(() -> {
            TemaContaPao.configurar();
            TelaLogin login = new TelaLogin(fachada);
            login.setVisible(true);
        });
    }
}