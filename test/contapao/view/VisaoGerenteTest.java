package contapao.view;

import contapao.acesso.PerfilAcesso;
import contapao.acesso.PerfilContadorCentral;
import contapao.acesso.PerfilGerenteFilial;
import contapao.fachada.ReposicaoPadariaFacade;
import contapao.persistencia.RepositorioReposicaoSQLite;
import contapao.rateio.RateioPorPrioridade;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class VisaoGerenteTest {

    private static final String FARINHA = "Farinha de Trigo 50kg";
    private static final String ACUCAR = "Açúcar Cristal 25kg";

    @TempDir
    Path pasta;

    private ReposicaoPadariaFacade fachada;
    private PerfilAcesso contador;
    private PerfilAcesso gerenteA;
    private PerfilAcesso gerenteB;

    @BeforeEach
    void setUp() {
        RepositorioReposicaoSQLite repo = new RepositorioReposicaoSQLite(pasta.resolve("visao.db").toString());
        repo.inicializarBanco();
        repo.resetarDadosInterface(); // ciclo 1 ABERTO
        fachada = new ReposicaoPadariaFacade(repo, new RateioPorPrioridade());
        contador = new PerfilContadorCentral("Ana");
        gerenteA = new PerfilGerenteFilial("Carlos", "A");
        gerenteB = new PerfilGerenteFilial("Beatriz", "B");
    }

    @Test
    @DisplayName("Ciclo inexistente retorna aviso sem linhas")
    void cicloInexistente() {
        VisaoGerente.Resultado r = VisaoGerente.consultar(fachada, gerenteA, 999, FARINHA);
        assertTrue(r.mensagem().contains("não existe"));
        assertTrue(r.linhas().isEmpty());
    }

    @Test
    @DisplayName("Ciclo ABERTO mostra solicitação e situação PENDENTE apenas da própria padaria")
    void cicloAbertoFiltraPropriaPadaria() {
        VisaoGerente.Resultado vazio = VisaoGerente.consultar(fachada, gerenteA, 1, FARINHA);
        assertTrue(vazio.mensagem().contains("ABERTO"));
        assertTrue(vazio.linhas().isEmpty());

        fachada.registrarSolicitacao(gerenteA, 1, "A", FARINHA, 35);
        fachada.registrarSolicitacao(gerenteB, 1, "B", FARINHA, 50);

        VisaoGerente.Resultado r = VisaoGerente.consultar(fachada, gerenteA, 1, FARINHA);
        assertTrue(r.mensagem().contains("35"));
        assertEquals(1, r.linhas().size());
        assertEquals("Padaria A", r.linhas().get(0)[0]);
        assertEquals(35, r.linhas().get(0)[1]);
        assertEquals("—", r.linhas().get(0)[2]);
        assertEquals("PENDENTE", r.linhas().get(0)[3]);
    }

    @Test
    @DisplayName("Ciclo ENCERRADO exibe atendido do insumo já distribuído e aguardando para pendentes")
    void cicloEncerradoParcialEIntegral() {
        fachada.registrarSolicitacao(gerenteA, 1, "A", FARINHA, 40);
        fachada.registrarSolicitacao(gerenteA, 1, "A", ACUCAR, 15);
        fachada.encerrarCiclo(contador, 1);

        VisaoGerente.Resultado pendente = VisaoGerente.consultar(fachada, gerenteA, 1, FARINHA);
        assertTrue(pendente.mensagem().contains("ENCERRADO"));
        assertEquals("PENDENTE", pendente.linhas().get(0)[3]);

        fachada.confirmarDistribuicao(contador, 1, FARINHA, fachada.consultarSolicitacoes(contador, 1, FARINHA));

        VisaoGerente.Resultado jaDistribuido = VisaoGerente.consultar(fachada, gerenteA, 1, FARINHA);
        assertTrue(jaDistribuido.mensagem().contains("recebeu 40"));
        assertEquals(40, jaDistribuido.linhas().get(0)[2]);
        assertEquals("ATENDIDA", jaDistribuido.linhas().get(0)[3]);

        VisaoGerente.Resultado aindaPendente = VisaoGerente.consultar(fachada, gerenteA, 1, ACUCAR);
        assertTrue(aindaPendente.mensagem().contains("ENCERRADO"));
    }

    @Test
    @DisplayName("Ciclo DISTRIBUIDO exibe solicitado, atendido e situação somente da filial do gerente")
    void cicloDistribuido() {
        fachada.registrarSolicitacao(gerenteA, 1, "A", FARINHA, 70);
        fachada.registrarSolicitacao(gerenteB, 1, "B", FARINHA, 50);
        fachada.encerrarCiclo(contador, 1);
        fachada.confirmarDistribuicao(contador, 1, FARINHA, fachada.consultarSolicitacoes(contador, 1, FARINHA));

        VisaoGerente.Resultado rA = VisaoGerente.consultar(fachada, gerenteA, 1, FARINHA);
        assertTrue(rA.mensagem().contains("recebeu 70"));
        assertEquals(1, rA.linhas().size());
        assertEquals("ATENDIDA", rA.linhas().get(0)[3]);

        VisaoGerente.Resultado rB = VisaoGerente.consultar(fachada, gerenteB, 1, FARINHA);
        assertTrue(rB.mensagem().contains("recebeu 30"));
        assertEquals("PARCIAL", rB.linhas().get(0)[3]);

        VisaoGerente.Resultado outroInsumo = VisaoGerente.consultar(fachada, gerenteA, 1, "Sal Refinado 25kg");
        assertTrue(outroInsumo.linhas().isEmpty());
        assertTrue(outroInsumo.mensagem().contains("Não há atendimento"));
    }
}