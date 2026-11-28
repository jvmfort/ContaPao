package contapao.view;

import contapao.acesso.PerfilAcesso;
import contapao.acesso.PerfilContadorCentral;
import contapao.acesso.PerfilGerenteFilial;
import contapao.catalogo.Insumo;
import contapao.expedicao.CentralExpedicaoMatriz;
import contapao.expedicao.ObservadorExpedicao;
import contapao.expedicao.StatusCiclo;
import contapao.fachada.ReposicaoPadariaFacade;
import contapao.frete.FreteFactory;
import contapao.frete.FreteRefrigeradoFactory;
import contapao.frete.FrotaPropriaFactory;
import contapao.frete.RetiradaMatrizFactory;
import contapao.persistencia.RepositorioReposicao;
import contapao.rateio.PoliticaRateio;
import contapao.rateio.RateioIgualitario;
import contapao.rateio.RateioPorPrioridade;
import contapao.rateio.RateioProporcional;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

public class JanelaPrincipal extends JFrame implements ObservadorExpedicao {
    private static final String[] PADARIAS = {"Padaria A", "Padaria B", "Padaria C"};
    private static final Color VERDE = new Color(0x2E7D32), AMBAR = new Color(0xEF6C00), CINZA = new Color(0x546E7A);

    private final RepositorioReposicao repositorio;
    private final ReposicaoPadariaFacade fachada;

    private final JComboBox<String> cbPerfil = new JComboBox<>(
            new String[]{"Contador (Ana)", "Gerente Padaria A", "Gerente Padaria B", "Gerente Padaria C"});
    private final JSpinner spCiclo = new JSpinner(new SpinnerNumberModel(1, 1, 9999, 1));
    private final JLabel lbStatus = new JLabel("—", SwingConstants.CENTER);
    private final JLabel lbSaldo = new JLabel("Saldo central: —");

    private final JComboBox<String> cbInsumo = new JComboBox<>(new String[]{"Farinha de Trigo 50kg"});
    private final JSpinner[] spDemanda = new JSpinner[3];
    private final JComboBox<String> cbPolitica = new JComboBox<>(new String[]{"Proporcional", "Prioridade", "Igualitário"});
    private final JComboBox<String> cbFrete = new JComboBox<>(new String[]{"Frota própria", "Refrigerado urgente", "Retirada na matriz"});
    private final JSpinner spCusto = new JSpinner(new SpinnerNumberModel(5.70, 0.0, 9999.0, 0.10));
    private final DefaultTableModel modeloTabela = new DefaultTableModel(
            new Object[]{"Padaria", "Solicitado", "Atendido"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTextArea log = new JTextArea();

    public JanelaPrincipal(RepositorioReposicao repositorio, ReposicaoPadariaFacade fachada) {
        super("Conta Pão — Reposição de Três Padarias");
        this.repositorio = repositorio;
        this.fachada = fachada;
        fachada.setAlertaSonoro(msg -> registrar("🔔 ALERTA: " + msg));
        CentralExpedicaoMatriz.getInstance().registrar(this);

        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLayout(new BorderLayout(8, 8));
        ((JComponent) getContentPane()).setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        add(montarTopo(), BorderLayout.NORTH);
        add(montarCentro(), BorderLayout.CENTER);
        add(montarLog(), BorderLayout.SOUTH);
        setSize(920, 680);
        setLocationRelativeTo(null);
        atualizar();
    }

    // ---------- montagem ----------

    private JComponent montarTopo() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBorder(BorderFactory.createTitledBorder("Ciclo"));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 6, 4, 6);
        c.fill = GridBagConstraints.HORIZONTAL;

        c.gridx = 0; c.gridy = 0; p.add(new JLabel("Perfil:"), c);
        c.gridx = 1; p.add(cbPerfil, c);
        c.gridx = 2; p.add(new JLabel("Ciclo nº:"), c);
        c.gridx = 3; p.add(spCiclo, c);
        c.gridx = 4; lbStatus.setOpaque(true); lbStatus.setForeground(Color.WHITE);
        lbStatus.setFont(lbStatus.getFont().deriveFont(Font.BOLD, 14f));
        lbStatus.setPreferredSize(new Dimension(130, 28)); p.add(lbStatus, c);
        c.gridx = 5; lbSaldo.setFont(lbSaldo.getFont().deriveFont(Font.BOLD)); p.add(lbSaldo, c);

        JButton abrir = new JButton("Abrir ciclo");
        JButton encerrar = new JButton("Encerrar ciclo");
        JButton atualizar = new JButton("Atualizar");
        JButton resetar = new JButton("Resetar demo");
        abrir.addActionListener(e -> executar(() -> { fachada.abrirCiclo(perfil(), ciclo()); return "Ciclo " + ciclo() + " aberto."; }));
        encerrar.addActionListener(e -> executar(() -> { fachada.encerrarCiclo(perfil(), ciclo()); return "Ciclo " + ciclo() + " encerrado."; }));
        atualizar.addActionListener(e -> atualizar());
        resetar.addActionListener(e -> executar(() -> { repositorio.resetarDadosDemonstracao(); return "Dados de demonstração restaurados (ciclo 1 ENCERRADO)."; }));
        c.gridx = 0; c.gridy = 1; c.gridwidth = 6;
        JPanel botoes = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        botoes.add(abrir); botoes.add(encerrar); botoes.add(atualizar); botoes.add(resetar);
        p.add(botoes, c);
        return p;
    }

    private JComponent montarCentro() {
        JPanel esquerda = new JPanel(new GridBagLayout());
        esquerda.setBorder(BorderFactory.createTitledBorder("Distribuição"));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 6, 4, 6);
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        int y = 0;

        cbInsumo.setEditable(true);
        y = linha(esquerda, c, y, "Insumo:", cbInsumo);
        for (int i = 0; i < 3; i++) {
            spDemanda[i] = new JSpinner(new SpinnerNumberModel(new int[]{70, 40, 40}[i], 0, 100000, 1));
            y = linha(esquerda, c, y, "Pedido " + PADARIAS[i] + ":", spDemanda[i]);
        }
        y = linha(esquerda, c, y, "Critério (RN06):", cbPolitica);
        y = linha(esquerda, c, y, "Frete:", cbFrete);
        y = linha(esquerda, c, y, "Custo unitário (R$):", spCusto);

        JButton confirmar = new JButton("Confirmar distribuição e expedir");
        confirmar.setFont(confirmar.getFont().deriveFont(Font.BOLD));
        confirmar.addActionListener(e -> confirmar());
        JButton estoque = new JButton("Entrada de estoque central…");
        estoque.addActionListener(e -> entradaEstoque());
        c.gridx = 0; c.gridy = y++; c.gridwidth = 2; esquerda.add(confirmar, c);
        c.gridy = y; esquerda.add(estoque, c);
        c.gridy = y + 1; c.weighty = 1; esquerda.add(Box.createVerticalGlue(), c);

        JTable tabela = new JTable(modeloTabela);
        tabela.setRowHeight(24);
        JPanel direita = new JPanel(new BorderLayout());
        direita.setBorder(BorderFactory.createTitledBorder("Resultado da última distribuição"));
        direita.add(new JScrollPane(tabela), BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, esquerda, direita);
        split.setResizeWeight(0.42);
        return split;
    }

    private JComponent montarLog() {
        log.setEditable(false);
        log.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JScrollPane sp = new JScrollPane(log);
        sp.setPreferredSize(new Dimension(0, 190));
        sp.setBorder(BorderFactory.createTitledBorder("Notificações, alertas e guias de remessa"));
        return sp;
    }

    private int linha(JPanel p, GridBagConstraints c, int y, String rotulo, JComponent campo) {
        c.gridwidth = 1; c.gridy = y;
        c.gridx = 0; c.weightx = 0; p.add(new JLabel(rotulo), c);
        c.gridx = 1; c.weightx = 1; p.add(campo, c);
        return y + 1;
    }

    // ---------- ações ----------

    private void confirmar() {
        executar(() -> {
            String insumo = String.valueOf(cbInsumo.getSelectedItem()).trim();
            Map<String, Integer> demandas = new LinkedHashMap<>();
            for (int i = 0; i < 3; i++) demandas.put(PADARIAS[i], (Integer) spDemanda[i].getValue());

            fachada.trocarPolitica(politica());
            int guiasAntes = fachada.getGuiaService().getGuiasEmitidas().size();
            Map<String, Integer> r = fachada.confirmarDistribuicaoEExpedir(
                    perfil(), ciclo(), insumo, new Insumo(insumo, ((Number) spCusto.getValue()).doubleValue()), frete(), demandas);

            modeloTabela.setRowCount(0);
            r.forEach((u, q) -> modeloTabela.addRow(new Object[]{u, demandas.get(u), q}));
            fachada.getGuiaService().getGuiasEmitidas().stream().skip(guiasAntes)
                    .forEach(g -> registrar(g.formatar()));
            return "Distribuição confirmada (" + cbPolitica.getSelectedItem() + "): " + r;
        });
    }

    private void entradaEstoque() {
        JTextField insumo = new JTextField(String.valueOf(cbInsumo.getSelectedItem()));
        JSpinner qtd = new JSpinner(new SpinnerNumberModel(100, 1, 1000000, 10));
        Object[] campos = {"Insumo:", insumo, "Quantidade:", qtd};
        if (JOptionPane.showConfirmDialog(this, campos, "Entrada de estoque central",
                JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        executar(() -> {
            String nome = insumo.getText().trim();
            fachada.getEstoqueService().cadastrarEstoque(nome, (Integer) qtd.getValue());
            lembrarInsumo(nome);
            return "Entrada de " + qtd.getValue() + " em '" + nome + "'.";
        });
    }

    /** Roda uma operação, mostra o resultado no log e traduz exceções de regra em mensagens. */
    private void executar(Supplier<String> operacao) {
        try {
            registrar("✔ " + operacao.get());
        } catch (SecurityException e) {
            registrar("✖ Acesso negado: " + e.getMessage());
            JOptionPane.showMessageDialog(this, e.getMessage(), "Acesso negado", JOptionPane.WARNING_MESSAGE);
        } catch (IllegalStateException | IllegalArgumentException e) {
            registrar("✖ Regra violada: " + e.getMessage());
            JOptionPane.showMessageDialog(this, e.getMessage(), "Operação não permitida", JOptionPane.WARNING_MESSAGE);
        } catch (RuntimeException e) {
            registrar("✖ Erro: " + e.getMessage());
            JOptionPane.showMessageDialog(this, e.getMessage(), "Erro", JOptionPane.ERROR_MESSAGE);
        }
        atualizar();
    }

    private void atualizar() {
        try {
            StatusCiclo s = repositorio.consultarEstadoCiclo(ciclo());
            lbStatus.setText(s.name());
            lbStatus.setBackground(s == StatusCiclo.ABERTO ? VERDE : s == StatusCiclo.ENCERRADO ? AMBAR : CINZA);
        } catch (RuntimeException e) {
            lbStatus.setText("INEXISTENTE");
            lbStatus.setBackground(Color.GRAY);
        }
        try {
            String insumo = String.valueOf(cbInsumo.getSelectedItem()).trim();
            lbSaldo.setText("Saldo central: " + repositorio.consultarSaldoCentral(insumo));
        } catch (RuntimeException e) {
            lbSaldo.setText("Saldo central: insumo não cadastrado");
        }
    }

    // ---------- Observer: a tela é mais um observador do ciclo ----------

    @Override
    public void aoEncerrarCiclo(int cicloId) {
        registrar("📣 Gerentes notificados: ciclo " + cicloId + " encerrado.");
    }

    @Override
    public void aoDistribuirCiclo(int cicloId, String insumo, Map<String, Integer> atendimentos) {
        registrar("📣 Gerentes notificados: ciclo " + cicloId + " distribuído (" + insumo + ").");
    }

    // ---------- auxiliares ----------

    private void registrar(String texto) {
        Runnable r = () -> { log.append(texto + "\n"); log.setCaretPosition(log.getDocument().getLength()); };
        if (SwingUtilities.isEventDispatchThread()) r.run(); else SwingUtilities.invokeLater(r);
    }

    private void lembrarInsumo(String nome) {
        for (int i = 0; i < cbInsumo.getItemCount(); i++) if (cbInsumo.getItemAt(i).equals(nome)) return;
        cbInsumo.addItem(nome);
    }

    private int ciclo() { return (Integer) spCiclo.getValue(); }

    private PerfilAcesso perfil() {
        int i = cbPerfil.getSelectedIndex();
        return i == 0 ? new PerfilContadorCentral("Ana") : new PerfilGerenteFilial("Gerente", String.valueOf((char) ('A' + i - 1)));
    }

    private PoliticaRateio politica() {
        switch (cbPolitica.getSelectedIndex()) {
            case 1: return new RateioPorPrioridade();
            case 2: return new RateioIgualitario();
            default: return new RateioProporcional();
        }
    }

    private FreteFactory frete() {
        switch (cbFrete.getSelectedIndex()) {
            case 1: return new FreteRefrigeradoFactory();
            case 2: return new RetiradaMatrizFactory();
            default: return new FrotaPropriaFactory();
        }
    }


}
