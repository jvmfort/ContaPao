package contapao.persistencia;

import contapao.expedicao.SituacaoSolicitacao;
import contapao.expedicao.StatusCiclo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RepositorioReposicaoSQLiteTest {

    private static final String FARINHA = "Farinha de Trigo 50kg";
    private static final String ACUCAR = "Açúcar Cristal 25kg";

    @TempDir
    Path pasta;

    private RepositorioReposicaoSQLite repo;

    @BeforeEach
    void setUp() {
        repo = new RepositorioReposicaoSQLite(pasta.resolve("t.db").toString());
        repo.inicializarBanco();
        repo.resetarDadosDemonstracao(); // Farinha 100, ciclo 1 ENCERRADO
    }

    @Test
    @DisplayName("RN06 Rollback: saldo insuficiente desfaz ciclo, estoque e situação das solicitações")
    void rollbackQuandoSaldoNaoCobre() {
        repo.criarCiclo(2);
        repo.registrarSolicitacao(2, FARINHA, "Padaria A", 150);
        repo.encerrarCiclo(2);

        assertThrows(IllegalStateException.class, () ->
                repo.registrarDistribuicaoAtomica(2, FARINHA, 150, Map.of("Padaria A", 150)));
        assertEquals(100, repo.consultarSaldoCentral(FARINHA));
        assertEquals(StatusCiclo.ENCERRADO, repo.consultarEstadoCiclo(2));
        assertEquals(SituacaoSolicitacao.PENDENTE, repo.consultarSituacoesSolicitacoes(2, FARINHA).get("Padaria A"));
        assertTrue(repo.consultarAtendimentos(2, FARINHA).isEmpty());
    }

    @Test
    @DisplayName("RN06 Rollback: falha ao gravar atendimentos desfaz saldo e estado")
    void rollbackQuandoInsertFalha() {
        Map<String, Integer> comNulo = new LinkedHashMap<>();
        comNulo.put("Padaria A", null);
        assertThrows(NullPointerException.class, () ->
                repo.registrarDistribuicaoAtomica(1, FARINHA, 10, comNulo));
        assertEquals(100, repo.consultarSaldoCentral(FARINHA));
        assertEquals(StatusCiclo.ENCERRADO, repo.consultarEstadoCiclo(1));
    }

    @Test
    @DisplayName("RN05 no banco: a segunda gravação do mesmo ciclo é recusada pelo próprio SQL")
    void bancoRecusaSegundaDistribuicao() {
        repo.registrarDistribuicaoAtomica(1, FARINHA, 30, Map.of("Padaria A", 30));
        assertThrows(IllegalStateException.class, () ->
                repo.registrarDistribuicaoAtomica(1, FARINHA, 30, Map.of("Padaria A", 30)));
        assertEquals(70, repo.consultarSaldoCentral(FARINHA));
    }

    @Test
    @DisplayName("Distribuição atualiza situação das solicitações (ATENDIDA, PARCIAL, NAO_ATENDIDA)")
    void atualizaSituacaoDasSolicitacoesNaTransacao() {
        repo.criarCiclo(2);
        repo.registrarSolicitacao(2, FARINHA, "Padaria A", 60);
        repo.registrarSolicitacao(2, FARINHA, "Padaria B", 50);
        repo.registrarSolicitacao(2, FARINHA, "Padaria C", 30);
        assertEquals(SituacaoSolicitacao.PENDENTE, repo.consultarSituacoesSolicitacoes(2, FARINHA).get("Padaria A"));

        repo.encerrarCiclo(2);
        repo.registrarDistribuicaoAtomica(2, FARINHA, 100, Map.of("Padaria A", 60, "Padaria B", 40, "Padaria C", 0));

        Map<String, SituacaoSolicitacao> situacoes = repo.consultarSituacoesSolicitacoes(2, FARINHA);
        assertEquals(SituacaoSolicitacao.ATENDIDA, situacoes.get("Padaria A"));
        assertEquals(SituacaoSolicitacao.PARCIAL, situacoes.get("Padaria B"));
        assertEquals(SituacaoSolicitacao.NAO_ATENDIDA, situacoes.get("Padaria C"));
        assertEquals(StatusCiclo.DISTRIBUIDO, repo.consultarEstadoCiclo(2));
    }

    @Test
    @DisplayName("Ciclo com múltiplos insumos solicitados só vira DISTRIBUIDO quando todos são distribuídos")
    void multiInsumosNoMesmoCiclo() {
        repo.criarCiclo(2);
        repo.registrarSolicitacao(2, FARINHA, "Padaria A", 20);
        repo.registrarSolicitacao(2, ACUCAR, "Padaria A", 10);
        repo.encerrarCiclo(2);

        repo.registrarDistribuicaoAtomica(2, FARINHA, 20, Map.of("Padaria A", 20));
        assertEquals(StatusCiclo.ENCERRADO, repo.consultarEstadoCiclo(2));
        assertEquals(SituacaoSolicitacao.ATENDIDA, repo.consultarSituacoesSolicitacoes(2, FARINHA).get("Padaria A"));
        assertEquals(SituacaoSolicitacao.PENDENTE, repo.consultarSituacoesSolicitacoes(2, ACUCAR).get("Padaria A"));

        assertThrows(IllegalStateException.class, () ->
                repo.registrarDistribuicaoAtomica(2, FARINHA, 20, Map.of("Padaria A", 20)));

        repo.registrarDistribuicaoAtomica(2, ACUCAR, 10, Map.of("Padaria A", 10));
        assertEquals(StatusCiclo.DISTRIBUIDO, repo.consultarEstadoCiclo(2));
        assertEquals(SituacaoSolicitacao.ATENDIDA, repo.consultarSituacoesSolicitacoes(2, ACUCAR).get("Padaria A"));
    }

    @Test
    void insumoInexistenteNaDistribuicaoFazRollback() {
        assertThrows(IllegalStateException.class, () ->
                repo.registrarDistribuicaoAtomica(1, "Fantasma", 0, Map.of()));
        assertEquals(StatusCiclo.ENCERRADO, repo.consultarEstadoCiclo(1));
    }

    @Test
    void totalNegativoERejeitado() {
        assertThrows(IllegalArgumentException.class, () ->
                repo.registrarDistribuicaoAtomica(1, FARINHA, -1, Map.of()));
    }

    @Test
    @DisplayName("Atendimentos voltam na ordem em que foram gravados")
    void atendimentosPreservamOrdem() {
        Map<String, Integer> atendimentos = new LinkedHashMap<>();
        atendimentos.put("Padaria C", 5);
        atendimentos.put("Padaria A", 10);
        atendimentos.put("Padaria B", 7);
        repo.registrarDistribuicaoAtomica(1, FARINHA, 22, atendimentos);

        List<String> ordem = new ArrayList<>(repo.consultarAtendimentos(1, FARINHA).keySet());
        assertEquals(List.of("Padaria C", "Padaria A", "Padaria B"), ordem);
        assertEquals(78, repo.consultarSaldoCentral(FARINHA));
    }

    @Test
    @DisplayName("Solicitações: registra, atualiza e consulta em ciclo ABERTO")
    void registrarAtualizarEConsultarSolicitacoes() {
        repo.criarCiclo(2);
        repo.registrarSolicitacao(2, FARINHA, "Padaria B", 30);
        repo.registrarSolicitacao(2, FARINHA, "Padaria A", 50);
        repo.registrarSolicitacao(2, FARINHA, "Padaria A", 65);

        Map<String, Integer> sol = repo.consultarSolicitacoes(2, FARINHA);
        assertEquals(Map.of("Padaria A", 65, "Padaria B", 30), sol);
    }

    @Test
    @DisplayName("Solicitações: bloqueia ciclo não aberto, insumo inexistente e quantidade <= 0")
    void solicitacaoValidacoes() {
        assertThrows(IllegalStateException.class, () ->
                repo.registrarSolicitacao(1, FARINHA, "Padaria A", 20));

        repo.criarCiclo(2);
        assertThrows(IllegalArgumentException.class, () ->
                repo.registrarSolicitacao(2, "Insumo Fantasma", "Padaria A", 20));
        assertThrows(IllegalArgumentException.class, () ->
                repo.registrarSolicitacao(999, FARINHA, "Padaria A", 20));
        assertThrows(IllegalArgumentException.class, () ->
                repo.registrarSolicitacao(2, FARINHA, "Padaria A", 0));
        assertThrows(IllegalArgumentException.class, () ->
                repo.registrarSolicitacao(2, FARINHA, "Padaria A", -1));
        assertThrows(IllegalArgumentException.class, () ->
                repo.registrarSolicitacao(2, " ", "Padaria A", 10));
        assertThrows(IllegalArgumentException.class, () ->
                repo.registrarSolicitacao(2, FARINHA, " ", 10));
    }

    @Test
    void listarInsumosRetornaEmOrdemAlfabetica() {
        repo.cadastrarEstoque("Abacaxi em Calda", 10);
        List<String> insumos = repo.listarInsumos();
        assertTrue(insumos.contains(FARINHA));
        assertEquals("Abacaxi em Calda", insumos.get(0));
    }

    @Test
    void resetarDadosInterfaceAbreCiclo1() {
        repo.resetarDadosInterface();
        assertEquals(StatusCiclo.ABERTO, repo.consultarEstadoCiclo(1));
        assertEquals(100, repo.consultarSaldoCentral(FARINHA));
        assertTrue(repo.consultarSolicitacoes(1, FARINHA).isEmpty());
    }

    @Test
    void cicloCriarEncerrarEConsultar() {
        repo.criarCiclo(2);
        assertEquals(StatusCiclo.ABERTO, repo.consultarEstadoCiclo(2));
        repo.encerrarCiclo(2);
        assertEquals(StatusCiclo.ENCERRADO, repo.consultarEstadoCiclo(2));

        assertThrows(IllegalArgumentException.class, () -> repo.criarCiclo(2));
        assertThrows(IllegalStateException.class, () -> repo.encerrarCiclo(2));
        assertThrows(IllegalArgumentException.class, () -> repo.encerrarCiclo(404));
        assertThrows(IllegalArgumentException.class, () -> repo.consultarEstadoCiclo(404));
    }

    @Test
    void baixarSaldoCentral() {
        assertTrue(repo.baixarSaldoCentral(FARINHA, 100));
        assertFalse(repo.baixarSaldoCentral(FARINHA, 1));
        assertFalse(repo.baixarSaldoCentral("Fantasma", 1));
        assertThrows(IllegalArgumentException.class, () -> repo.baixarSaldoCentral(FARINHA, -1));
        assertEquals(0, repo.consultarSaldoCentral(FARINHA));
    }

    @Test
    void cadastrarEstoqueCriaESoma() {
        repo.cadastrarEstoque("Sal", 5);
        repo.cadastrarEstoque("Sal", 5);
        assertEquals(10, repo.consultarSaldoCentral("Sal"));
    }

    @Test
    void consultarSaldoInexistente() {
        assertThrows(IllegalArgumentException.class, () -> repo.consultarSaldoCentral("Fantasma"));
    }

    @Test
    @DisplayName("Banco inacessível vira RuntimeException com mensagem clara")
    void bancoInacessivel() {
        RepositorioReposicaoSQLite ruim = new RepositorioReposicaoSQLite(pasta.resolve("nao/existe/x.db").toString());
        assertThrows(RuntimeException.class, ruim::inicializarBanco);
        assertThrows(RuntimeException.class, ruim::resetarDadosDemonstracao);
        assertThrows(RuntimeException.class, ruim::resetarDadosInterface);
        assertThrows(RuntimeException.class, ruim::listarInsumos);
        assertThrows(RuntimeException.class, () -> ruim.consultarSaldoCentral(FARINHA));
        assertThrows(RuntimeException.class, () -> ruim.consultarEstadoCiclo(1));
        assertThrows(RuntimeException.class, () -> ruim.consultarSolicitacoes(1, FARINHA));
        assertThrows(RuntimeException.class, () -> ruim.consultarSituacoesSolicitacoes(1, FARINHA));
        assertThrows(RuntimeException.class, () -> ruim.consultarAtendimentos(1, FARINHA));
        assertThrows(RuntimeException.class, () -> ruim.cadastrarEstoque(FARINHA, 1));
        assertThrows(RuntimeException.class, () -> ruim.baixarSaldoCentral(FARINHA, 1));
        assertThrows(RuntimeException.class, () -> ruim.criarCiclo(9));
        assertThrows(RuntimeException.class, () -> ruim.encerrarCiclo(1));
        assertThrows(RuntimeException.class, () -> ruim.registrarDistribuicaoAtomica(1, FARINHA, 1, Map.of()));
    }
}