package contapao.persistencia;

import contapao.expedicao.SituacaoSolicitacao;
import contapao.expedicao.StatusCiclo;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class RepositorioReposicaoSQLite implements RepositorioReposicao {

    private final String urlConexao;

    public RepositorioReposicaoSQLite(String caminhoArquivoDb) {
        this.urlConexao = "jdbc:sqlite:" + caminhoArquivoDb;
    }

    private Connection conectar() throws SQLException {
        return DriverManager.getConnection(urlConexao);
    }

    @Override
    public void inicializarBanco() {
        String sqlEstoque = "CREATE TABLE IF NOT EXISTS estoque_central (insumo TEXT PRIMARY KEY, saldo INTEGER NOT NULL CHECK(saldo >= 0));";
        String sqlCiclo = "CREATE TABLE IF NOT EXISTS ciclo (id INTEGER PRIMARY KEY, estado TEXT NOT NULL);";
        String sqlSolic = "CREATE TABLE IF NOT EXISTS solicitacao ("
                + "ciclo_id INTEGER, insumo TEXT, unidade TEXT, "
                + "qtd_solicitada INTEGER NOT NULL CHECK(qtd_solicitada > 0), "
                + "situacao TEXT NOT NULL DEFAULT 'PENDENTE', "
                + "PRIMARY KEY(ciclo_id, insumo, unidade));";
        String sqlDist = "CREATE TABLE IF NOT EXISTS distribuicao (ciclo_id INTEGER, insumo TEXT, unidade TEXT, qtd_atendida INTEGER, PRIMARY KEY(ciclo_id, insumo, unidade));";

        try (Connection conn = conectar(); Statement stmt = conn.createStatement()) {
            stmt.execute(sqlEstoque);
            stmt.execute(sqlCiclo);
            stmt.execute(sqlSolic);
            stmt.execute(sqlDist);
            garantirColunaSituacao(conn);
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao inicializar banco SQLite: " + e.getMessage(), e);
        }
    }

    private void garantirColunaSituacao(Connection conn) throws SQLException {
        boolean temSituacao = false;
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("PRAGMA table_info(solicitacao);")) {
            while (rs.next()) {
                if ("situacao".equalsIgnoreCase(rs.getString("name"))) {
                    temSituacao = true;
                    break;
                }
            }
        }
        if (!temSituacao) {
            try (Statement st = conn.createStatement()) {
                st.execute("ALTER TABLE solicitacao ADD COLUMN situacao TEXT NOT NULL DEFAULT 'PENDENTE';");
            }
        }
    }
    @Override
    public void resetarDadosDemonstracao() {
        resetarComEstadoInicial("ENCERRADO");
    }

    @Override
    public void resetarDadosInterface() {
        resetarComEstadoInicial("ABERTO");
    }

    private void resetarComEstadoInicial(String estadoCiclo1) {
        try (Connection conn = conectar(); Statement stmt = conn.createStatement()) {
            conn.setAutoCommit(false);
            try {
                stmt.executeUpdate("DELETE FROM distribuicao;");
                stmt.executeUpdate("DELETE FROM solicitacao;");
                stmt.executeUpdate("DELETE FROM ciclo;");
                stmt.executeUpdate("DELETE FROM estoque_central;");
                stmt.executeUpdate("INSERT INTO estoque_central (insumo, saldo) VALUES "
                        + "('Farinha de Trigo 50kg', 100),"
                        + "('Fermento Biológico 500g', 80),"
                        + "('Açúcar Cristal 25kg', 60),"
                        + "('Sal Refinado 25kg', 50),"
                        + "('Margarina Folhada 15kg', 40),"
                        + "('Leite em Pó Integral 10kg', 35),"
                        + "('Melhorador de Farinha 10kg', 30),"
                        + "('Ovos Bandeja 30un', 90);");
                stmt.executeUpdate("INSERT INTO ciclo (id, estado) VALUES (1, '" + estadoCiclo1 + "');");
                conn.commit();
            } catch (SQLException | RuntimeException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao resetar dados iniciais: " + e.getMessage(), e);
        }
    }

    @Override
    public int consultarSaldoCentral(String insumo) {
        String sql = "SELECT saldo FROM estoque_central WHERE insumo = ?;";
        try (Connection conn = conectar(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, insumo);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt("saldo");
            }
            throw new IllegalArgumentException("Insumo não encontrado: " + insumo);
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao consultar saldo central: " + e.getMessage(), e);
        }
    }

    @Override
    public List<String> listarInsumos() {
        List<String> nomes = new ArrayList<>();
        try (Connection conn = conectar();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT insumo FROM estoque_central ORDER BY insumo;")) {
            while (rs.next()) {
                nomes.add(rs.getString("insumo"));
            }
            return nomes;
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao listar insumos: " + e.getMessage(), e);
        }
    }

    @Override
    public void cadastrarEstoque(String insumo, int quantidade) {
        if (insumo == null || insumo.isBlank()) {
            throw new IllegalArgumentException("Insumo não informado.");
        }
        if (quantidade <= 0) {
            throw new IllegalArgumentException("Quantidade a cadastrar deve ser maior que zero.");
        }
        String sql = "INSERT INTO estoque_central (insumo, saldo) VALUES (?, ?) "
                + "ON CONFLICT(insumo) DO UPDATE SET saldo = saldo + excluded.saldo;";
        try (Connection conn = conectar(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, insumo);
            ps.setInt(2, quantidade);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao cadastrar estoque: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean baixarSaldoCentral(String insumo, int quantidade) {
        if (quantidade <= 0) {
            throw new IllegalArgumentException("Quantidade a baixar deve ser maior que zero.");
        }
        String sql = "UPDATE estoque_central SET saldo = saldo - ? WHERE insumo = ? AND saldo >= ?;";
        try (Connection conn = conectar(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, quantidade);
            ps.setString(2, insumo);
            ps.setInt(3, quantidade);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao baixar saldo central: " + e.getMessage(), e);
        }
    }

    @Override
    public void criarCiclo(int cicloId) {
        try (Connection conn = conectar(); PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO ciclo (id, estado) VALUES (?, 'ABERTO');")) {
            ps.setInt(1, cicloId);
            ps.executeUpdate();
        } catch (SQLException e) {
            String msg = String.valueOf(e.getMessage()).toLowerCase();
            if (msg.contains("constraint") || msg.contains("unique")) {
                throw new IllegalArgumentException("Ciclo já existe: " + cicloId, e);
            }
            throw new RuntimeException("Erro ao criar ciclo: " + e.getMessage(), e);
        }
    }

    @Override
    public void encerrarCiclo(int cicloId) {
        try (Connection conn = conectar(); PreparedStatement ps = conn.prepareStatement(
                "UPDATE ciclo SET estado = 'ENCERRADO' WHERE id = ? AND estado = 'ABERTO';")) {
            ps.setInt(1, cicloId);
            if (ps.executeUpdate() == 0) {
                StatusCiclo atual = consultarEstadoCiclo(cicloId);
                throw new IllegalStateException("Só é possível encerrar um ciclo ABERTO (estado atual: " + atual + ").");
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao encerrar ciclo: " + e.getMessage(), e);
        }
    }

    @Override
    public StatusCiclo consultarEstadoCiclo(int cicloId) {
        String sql = "SELECT estado FROM ciclo WHERE id = ?;";
        try (Connection conn = conectar(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, cicloId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return StatusCiclo.valueOf(rs.getString("estado"));
            }
            throw new IllegalArgumentException("Ciclo não encontrado: " + cicloId);
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao consultar estado do ciclo: " + e.getMessage(), e);
        }
    }

    @Override
    public void registrarSolicitacao(int cicloId, String insumo, String unidade, int quantidade) {
        if (insumo == null || insumo.isBlank()) {
            throw new IllegalArgumentException("Insumo não informado.");
        }
        if (unidade == null || unidade.isBlank()) {
            throw new IllegalArgumentException("Unidade não informada.");
        }
        if (quantidade <= 0) {
            throw new IllegalArgumentException("Quantidade solicitada deve ser maior que zero.");
        }
        StatusCiclo estado = consultarEstadoCiclo(cicloId);
        if (estado != StatusCiclo.ABERTO) {
            throw new IllegalStateException("Solicitações só são aceitas com o ciclo ABERTO (estado atual: " + estado + ").");
        }
        consultarSaldoCentral(insumo);

        String sql = "INSERT INTO solicitacao (ciclo_id, insumo, unidade, qtd_solicitada, situacao) VALUES (?, ?, ?, ?, 'PENDENTE') "
                + "ON CONFLICT(ciclo_id, insumo, unidade) DO UPDATE SET qtd_solicitada = excluded.qtd_solicitada, situacao = 'PENDENTE';";
        try (Connection conn = conectar(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, cicloId);
            ps.setString(2, insumo);
            ps.setString(3, unidade);
            ps.setInt(4, quantidade);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao registrar solicitação: " + e.getMessage(), e);
        }
    }

    @Override
    public Map<String, Integer> consultarSolicitacoes(int cicloId, String insumo) {
        Map<String, Integer> mapa = new LinkedHashMap<>();
        String sql = "SELECT unidade, qtd_solicitada FROM solicitacao WHERE ciclo_id = ? AND insumo = ? ORDER BY unidade;";
        try (Connection conn = conectar(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, cicloId);
            ps.setString(2, insumo);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    mapa.put(rs.getString("unidade"), rs.getInt("qtd_solicitada"));
                }
            }
            return mapa;
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao consultar solicitações: " + e.getMessage(), e);
        }
    }

    @Override
    public Map<String, SituacaoSolicitacao> consultarSituacoesSolicitacoes(int cicloId, String insumo) {
        Map<String, SituacaoSolicitacao> mapa = new LinkedHashMap<>();
        String sql = "SELECT unidade, situacao FROM solicitacao WHERE ciclo_id = ? AND insumo = ? ORDER BY unidade;";
        try (Connection conn = conectar(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, cicloId);
            ps.setString(2, insumo);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    mapa.put(rs.getString("unidade"), SituacaoSolicitacao.valueOf(rs.getString("situacao")));
                }
            }
            return mapa;
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao consultar situação das solicitações: " + e.getMessage(), e);
        }
    }

    @Override
    public void registrarDistribuicaoAtomica(int cicloId, String insumo, int totalDistribuido,
                                             Map<String, Integer> atendimentosPorUnidade) {
        if (totalDistribuido < 0) {
            throw new IllegalArgumentException("Total distribuído não pode ser negativo.");
        }

        try (Connection conn = conectar()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = conn.prepareStatement("SELECT estado FROM ciclo WHERE id = ?;")) {
                    ps.setInt(1, cicloId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next() || !"ENCERRADO".equals(rs.getString("estado"))) {
                            throw new IllegalStateException("Ciclo não está ENCERRADO ou já foi distribuído.");
                        }
                    }
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT 1 FROM distribuicao WHERE ciclo_id = ? AND insumo = ? LIMIT 1;")) {
                    ps.setInt(1, cicloId);
                    ps.setString(2, insumo);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            throw new IllegalStateException("Este insumo já foi distribuído neste ciclo.");
                        }
                    }
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE estoque_central SET saldo = saldo - ? WHERE insumo = ? AND saldo >= ?;")) {
                    ps.setInt(1, totalDistribuido);
                    ps.setString(2, insumo);
                    ps.setInt(3, totalDistribuido);
                    if (ps.executeUpdate() == 0) {
                        throw new IllegalStateException("Insumo inexistente ou saldo central insuficiente.");
                    }
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO distribuicao (ciclo_id, insumo, unidade, qtd_atendida) VALUES (?, ?, ?, ?);")) {
                    for (Map.Entry<String, Integer> e : atendimentosPorUnidade.entrySet()) {
                        ps.setInt(1, cicloId);
                        ps.setString(2, insumo);
                        ps.setString(3, e.getKey());
                        ps.setInt(4, e.getValue());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE solicitacao SET situacao = CASE "
                                + "WHEN ? >= qtd_solicitada THEN 'ATENDIDA' "
                                + "WHEN ? > 0 THEN 'PARCIAL' "
                                + "ELSE 'NAO_ATENDIDA' END "
                                + "WHERE ciclo_id = ? AND insumo = ? AND unidade = ?;")) {
                    for (Map.Entry<String, Integer> e : atendimentosPorUnidade.entrySet()) {
                        int atendido = e.getValue();
                        ps.setInt(1, atendido);
                        ps.setInt(2, atendido);
                        ps.setInt(3, cicloId);
                        ps.setString(4, insumo);
                        ps.setString(5, e.getKey());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }

                boolean restamPendentes;
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT 1 FROM solicitacao s WHERE s.ciclo_id = ? "
                                + "AND NOT EXISTS (SELECT 1 FROM distribuicao d WHERE d.ciclo_id = s.ciclo_id AND d.insumo = s.insumo) LIMIT 1;")) {
                    ps.setInt(1, cicloId);
                    try (ResultSet rs = ps.executeQuery()) {
                        restamPendentes = rs.next();
                    }
                }

                if (!restamPendentes) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "UPDATE ciclo SET estado = 'DISTRIBUIDO' WHERE id = ? AND estado = 'ENCERRADO';")) {
                        ps.setInt(1, cicloId);
                        ps.executeUpdate();
                    }
                }

                conn.commit();
            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erro na distribuição: " + e.getMessage(), e);
        }
    }

    @Override
    public Map<String, Integer> consultarAtendimentos(int cicloId, String insumo) {
        Map<String, Integer> mapa = new LinkedHashMap<>();
        String sql = "SELECT unidade, qtd_atendida FROM distribuicao WHERE ciclo_id = ? AND insumo = ? ORDER BY rowid;";
        try (Connection conn = conectar(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, cicloId);
            ps.setString(2, insumo);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    mapa.put(rs.getString("unidade"), rs.getInt("qtd_atendida"));
                }
            }
            return mapa;
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao consultar atendimentos: " + e.getMessage(), e);
        }
    }
}