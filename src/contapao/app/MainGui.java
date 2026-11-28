package contapao.app;

import contapao.fachada.ReposicaoPadariaFacade;
import contapao.persistencia.RepositorioReposicaoSQLite;
import contapao.rateio.RateioProporcional;
import contapao.view.JanelaPrincipal;

import javax.swing.SwingUtilities;

public class MainGui {

    public static void main(String[] args) {
        RepositorioReposicaoSQLite repositorio = new RepositorioReposicaoSQLite("padaria_demo.db");
        repositorio.inicializarBanco();
        repositorio.resetarDadosDemonstracao();
        ReposicaoPadariaFacade fachada = new ReposicaoPadariaFacade(repositorio, new RateioProporcional());
        SwingUtilities.invokeLater(() -> new JanelaPrincipal(repositorio, fachada).setVisible(true));
    }
}
