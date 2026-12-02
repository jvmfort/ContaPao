package contapao.view;

import contapao.acesso.PerfilAcesso;
import contapao.acesso.PerfilContadorCentral;
import contapao.acesso.PerfilGerenteFilial;
import contapao.catalogo.Insumo;
import contapao.expedicao.CentralExpedicaoMatriz;
import contapao.expedicao.ObservadorExpedicao;
import contapao.expedicao.SituacaoSolicitacao;
import contapao.expedicao.StatusCiclo;
import contapao.fachada.ReposicaoPadariaFacade;
import contapao.frete.FreteFactory;
import contapao.frete.FreteRefrigeradoFactory;
import contapao.frete.FrotaPropriaFactory;
import contapao.frete.RetiradaMatrizFactory;
import contapao.rateio.PoliticaRateio;
import contapao.rateio.RateioIgualitario;
import contapao.rateio.RateioPorPrioridade;
import contapao.rateio.RateioProporcional;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.Map;
import java.util.function.Supplier;

public class JanelaPrincipal extends JFrame implements ObservadorExpedicao {

    private static final String[] PADARIAS = {"Padaria A", "Padaria B", "Padaria C"};
    private static final Color VERDE = new Color(0x2E7D32);
    private static final Color AMBAR = new Color(0xEF6C00);
    private static final Color CINZA = new Color(0x546E7A);

    private final ReposicaoPadariaFacade fachada;
    private final PerfilAcesso perfilLogado;
    private final boolean isContador;
    private boolean recarregandoInsumos;

    private final JSpinner spCiclo = new JSpinner(new SpinnerNumberModel(1, 1, 9999, 1));
    private final JLabel lbStatus = new JLabel("—", SwingConstants.CENTER);
    private final JLabel lbSaldo = new JLabel("Saldo central: —");
    private final JLabel lbResumoGerente = new JLabel(" ");

    private final JComboBox<String> cbInsumo = new JComboBox<>(new String[]{"Farinha de Trigo 50kg"});
    private final JSpinner[] spDemanda = new JSpinner[3];
    private final JSpinner spSolicitacao = new JSpinner(new SpinnerNumberModel(0, 0, 100000, 1));
    private final JButton btnSolicitar = new JButton("Enviar solicitação");
    private final JComboBox<String> cbPolitica = new JComboBox<>(new String[]{"Proporcional", "Prioridade", "Igualitário"});
    private final JComboBox<String> cbFrete = new JComboBox<>(new String[]{"Frota própria", "Refrigerado urgente", "Retirada na matriz"});
    private final JSpinner spCusto = new JSpinner(new SpinnerNumberModel(0.0, 0.0, 9999.0, 0.10));

    private final DefaultTableModel modeloTabela = new DefaultTableModel(
            new Object[]{"Padaria", "Solicitado", "Atendido", "Situação"}, 0) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }
    };
    private final JTextArea log = new JTextArea();

    public JanelaPrincipal(ReposicaoPadariaFacade fachada, PerfilAcesso perfilLogado) {
        super("Conta Pão — " + (perfilLogado instanceof PerfilContadorCentral
                ? "Painel do Contador (Matriz)"
                : "Painel do Gerente (Filial)"));
        this.fachada = fachada;
        this.perfilLogado = perfilLogado;
        this.isContador = perfilLogado instanceof PerfilContadorCentral;

        fachada.setAlertaSonoro(msg -> registrar("🔔 ALERTA: " + msg));
        CentralExpedicaoMatriz.getInstance().registrar(this);

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                CentralExpedicaoMatriz.getInstance().remover(JanelaPrincipal.this);
                fachada.setAlertaSonoro(null);
            }
        });

        setLayout(new BorderLayout(8, 8));
        ((JComponent) getContentPane()).setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        add(montarTopo(), BorderLayout.NORTH);
        add(montarCentro(), BorderLayout.CENTER);
        add(montarLog(), BorderLayout.SOUTH);

        spCiclo.addChangeListener(e -> atualizar());
        cbInsumo.addActionListener(e -> {
            if (!recarregandoInsumos) {
                atualizar();
            }
        });

        TemaContaPao.aplicar(this);
        setSize(960, 700);
        setLocationRelativeTo(null);
        recarregarInsumos();
        atualizar();
    }

    private JComponent montarTopo() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBorder(BorderFactory.createTitledBorder("Sessão e Ciclo"));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 6, 4, 6);
        c.fill = GridBagConstraints.HORIZONTAL;

        JLabel lbPerfil = new JLabel(rotuloPerfil());
        lbPerfil.setFont(lbPerfil.getFont().deriveFont(Font.BOLD));

        c.gridx = 0; c.gridy = 0; p.add(new JLabel("Usuário:"), c);
        c.gridx = 1; p.add(lbPerfil, c);
        c.gridx = 2; p.add(new JLabel("Ciclo nº:"), c);
        c.gridx = 3; p.add(spCiclo, c);

        lbStatus.setOpaque(true);
        lbStatus.setForeground(Color.WHITE);
        lbStatus.setFont(lbStatus.getFont().deriveFont(Font.BOLD, 14f));
        lbStatus.setPreferredSize(new Dimension(130, 28));
        c.gridx = 4; p.add(lbStatus, c);

        lbSaldo.setFont(lbSaldo.getFont().deriveFont(Font.BOLD));
        c.gridx = 5; p.add(lbSaldo, c);

        JPanel botoes = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        if (isContador) {
            JButton abrir = new JButton("Abrir ciclo");
            JButton encerrar = new JButton("Encerrar ciclo");
            JButton resetar = new JButton("Resetar demo");
            abrir.addActionListener(e -> executar(() -> {
                fachada.abrirCiclo(perfilLogado, ciclo());
                return "Ciclo " + ciclo() + " aberto.";
            }));
            encerrar.addActionListener(e -> executar(() -> {
                fachada.encerrarCiclo(perfilLogado, ciclo());
                return "Ciclo " + ciclo() + " encerrado.";
            }));
            resetar.addActionListener(e -> {
                int resposta = JOptionPane.showConfirmDialog(this,
                        "Isso apaga TODO o estoque, os ciclos, solicitações e distribuições.\n"
                                + "Os dados voltam ao estado inicial (ciclo 1 ABERTO). Continuar?",
                        "Resetar demonstração", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
                if (resposta != JOptionPane.YES_OPTION) {
                    return;
                }
                executar(() -> {
                    fachada.resetarDadosInterface(perfilLogado);
                    spCiclo.setValue(1);
                    recarregarInsumos();
                    modeloTabela.setRowCount(0);
                    return "Dados de demonstração restaurados (ciclo 1 ABERTO).";
                });
            });
            botoes.add(abrir);
            botoes.add(encerrar);
            botoes.add(resetar);
        }

        JButton atualizar = new JButton("Atualizar");
        atualizar.addActionListener(e -> atualizar());
        JButton sair = new JButton("Sair");
        sair.addActionListener(e -> sair());

        botoes.add(atualizar);
        botoes.add(sair);

        c.gridx = 0; c.gridy = 1; c.gridwidth = 6;
        p.add(botoes, c);
        return p;
    }

    private JComponent montarCentro() {
        JTable tabela = new JTable(modeloTabela);
        JPanel direita = new JPanel(new BorderLayout());
        direita.setBorder(BorderFactory.createTitledBorder("Solicitações e distribuição do ciclo"));
        direita.add(new JScrollPane(tabela), BorderLayout.CENTER);

        cbInsumo.setEditable(false);

        if (!isContador) {
            JPanel topo = new JPanel(new BorderLayout());
            JPanel barra = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
            barra.add(new JLabel("Insumo:"));
            barra.add(cbInsumo);
            barra.add(new JLabel("Qtd. desejada:"));
            barra.add(spSolicitacao);
            btnSolicitar.addActionListener(e -> enviarSolicitacao());
            barra.add(btnSolicitar);
            topo.add(barra, BorderLayout.NORTH);

            lbResumoGerente.setBorder(BorderFactory.createEmptyBorder(2, 8, 8, 8));
            topo.add(lbResumoGerente, BorderLayout.CENTER);
            direita.add(topo, BorderLayout.NORTH);
            return direita;
        }

        JPanel esquerda = new JPanel(new GridBagLayout());
        esquerda.setBorder(BorderFactory.createTitledBorder("Distribuição (Matriz)"));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 6, 4, 6);
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        int y = 0;

        y = linha(esquerda, c, y, "Insumo:", cbInsumo);
        for (int i = 0; i < PADARIAS.length; i++) {
            spDemanda[i] = new JSpinner(new SpinnerNumberModel(0, 0, 100000, 1));
            spDemanda[i].setEnabled(false);
            y = linha(esquerda, c, y, "Pedido " + PADARIAS[i] + ":", spDemanda[i]);
        }
        y = linha(esquerda, c, y, "Critério:", cbPolitica);
        y = linha(esquerda, c, y, "Frete:", cbFrete);
        y = linha(esquerda, c, y, "Custo unitário (R$):", spCusto);

        JButton confirmar = new JButton("Confirmar distribuição e expedir");
        confirmar.addActionListener(e -> confirmar());
        JButton estoque = new JButton("Entrada de estoque central…");
        estoque.addActionListener(e -> entradaEstoque());

        c.gridx = 0; c.gridy = y++; c.gridwidth = 2; esquerda.add(confirmar, c);
        c.gridy = y; esquerda.add(estoque, c);
        c.gridy = y + 1; c.weighty = 1; esquerda.add(Box.createVerticalGlue(), c);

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

    private void enviarSolicitacao() {
        if (!(perfilLogado instanceof PerfilGerenteFilial gerente)) {
            return;
        }
        executar(() -> {
            String insumo = insumoSelecionado();
            int qtd = (Integer) spSolicitacao.getValue();
            fachada.registrarSolicitacao(perfilLogado, ciclo(), gerente.getCodigoPadaria(), insumo, qtd);
            return "Solicitação de " + qtd + "x " + insumo + " registrada para Padaria "
                    + gerente.getCodigoPadaria() + " (ciclo " + ciclo() + ").";
        });
    }

    private void confirmar() {
        executar(() -> {
            String insumo = insumoSelecionado();
            Map<String, Integer> demandas = fachada.consultarSolicitacoes(perfilLogado, ciclo(), insumo);
            if (demandas.isEmpty()) {
                throw new IllegalStateException("Nenhuma solicitação registrada pelos gerentes para '"
                        + insumo + "' no ciclo " + ciclo() + ".");
            }

            fachada.trocarPolitica(politica());
            int guiasAntes = fachada.getGuiaService().getGuiasEmitidas().size();
            Map<String, Integer> r = fachada.confirmarDistribuicaoEExpedir(
                    perfilLogado, ciclo(), insumo,
                    new Insumo(insumo, ((Number) spCusto.getValue()).doubleValue()),
                    frete(), demandas);

            fachada.getGuiaService().getGuiasEmitidas().stream().skip(guiasAntes)
                    .forEach(g -> registrar(g.formatar()));
            return "Distribuição confirmada (" + cbPolitica.getSelectedItem() + "): " + r;
        });
    }

    private void entradaEstoque() {
        Object sel = cbInsumo.getSelectedItem();
        JTextField insumo = new JTextField(sel != null ? String.valueOf(sel) : "");
        JSpinner qtd = new JSpinner(new SpinnerNumberModel(100, 1, 1000000, 10));
        Object[] campos = {"Insumo:", insumo, "Quantidade:", qtd};
        if (JOptionPane.showConfirmDialog(this, campos, "Entrada de estoque central",
                JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
            return;
        }
        executar(() -> {
            String nome = insumo.getText().trim();
            fachada.cadastrarEstoque(perfilLogado, nome, (Integer) qtd.getValue());
            recarregarInsumos();
            cbInsumo.setSelectedItem(nome);
            return "Entrada de " + qtd.getValue() + " em '" + nome + "'.";
        });
    }

    private void sair() {
        dispose();
        new TelaLogin(fachada).setVisible(true);
    }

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
        Object sel = cbInsumo.getSelectedItem();
        if (sel == null) {
            return;
        }
        String insumo = String.valueOf(sel).trim();

        StatusCiclo estadoAtual = null;
        try {
            estadoAtual = fachada.consultarEstadoCiclo(ciclo());
            lbStatus.setText(estadoAtual.name());
            lbStatus.setBackground(estadoAtual == StatusCiclo.ABERTO ? VERDE : estadoAtual == StatusCiclo.ENCERRADO ? AMBAR : CINZA);
        } catch (RuntimeException e) {
            lbStatus.setText("INEXISTENTE");
            lbStatus.setBackground(Color.GRAY);
        }

        try {
            lbSaldo.setText("Saldo central: " + fachada.consultarSaldoCentral(insumo));
        } catch (RuntimeException e) {
            lbSaldo.setText("Saldo central: insumo não cadastrado");
        }

        if (isContador) {
            Map<String, Integer> solicitacoes = fachada.consultarSolicitacoes(perfilLogado, ciclo(), insumo);
            Map<String, SituacaoSolicitacao> situacoes = fachada.consultarSituacoesSolicitacoes(perfilLogado, ciclo(), insumo);
            Map<String, Integer> atendidos = fachada.consultarAtendimentos(perfilLogado, ciclo(), insumo);
            for (int i = 0; i < PADARIAS.length; i++) {
                spDemanda[i].setValue(solicitacoes.getOrDefault(PADARIAS[i], 0));
            }
            modeloTabela.setRowCount(0);
            for (String padaria : PADARIAS) {
                Integer sol = solicitacoes.get(padaria);
                Integer atd = atendidos.get(padaria);
                SituacaoSolicitacao sit = situacoes.get(padaria);
                if (sol != null || atd != null) {
                    modeloTabela.addRow(new Object[]{
                            padaria,
                            sol != null ? sol : "—",
                            atd != null ? atd : "—",
                            sit != null ? sit.name() : "—"
                    });
                }
            }
        } else {
            boolean aberto = estadoAtual == StatusCiclo.ABERTO;
            spSolicitacao.setEnabled(aberto);
            btnSolicitar.setEnabled(aberto);
            if (perfilLogado instanceof PerfilGerenteFilial gerente) {
                Map<String, Integer> sol = fachada.consultarSolicitacoes(perfilLogado, ciclo(), insumo);
                spSolicitacao.setValue(sol.getOrDefault("Padaria " + gerente.getCodigoPadaria(), 0));
            }
            VisaoGerente.Resultado visao = VisaoGerente.consultar(fachada, perfilLogado, ciclo(), insumo);
            modeloTabela.setRowCount(0);
            visao.linhas().forEach(modeloTabela::addRow);
            lbResumoGerente.setText("<html><body style='width: 480px'>" + visao.mensagem() + "</body></html>");
        }
    }

    @Override
    public void aoEncerrarCiclo(int cicloId) {
        registrar("📣 Ciclo " + cicloId + " encerrado.");
        SwingUtilities.invokeLater(this::atualizar);
    }

    @Override
    public void aoDistribuirCiclo(int cicloId, String insumo, Map<String, Integer> atendimentos) {
        registrar("📣 Ciclo " + cicloId + " distribuído (" + insumo + "): " + atendimentos);
        SwingUtilities.invokeLater(this::atualizar);
    }

    private void registrar(String texto) {
        Runnable r = () -> {
            log.append(texto + "\n");
            log.setCaretPosition(log.getDocument().getLength());
        };
        if (SwingUtilities.isEventDispatchThread()) {
            r.run();
        } else {
            SwingUtilities.invokeLater(r);
        }
    }

    private void recarregarInsumos() {
        recarregandoInsumos = true;
        try {
            Object selecionado = cbInsumo.getSelectedItem();
            cbInsumo.removeAllItems();
            for (String nome : fachada.listarInsumos()) {
                cbInsumo.addItem(nome);
            }
            if (selecionado != null) {
                cbInsumo.setSelectedItem(selecionado);
            }
        } finally {
            recarregandoInsumos = false;
        }
    }

    private String insumoSelecionado() {
        Object sel = cbInsumo.getSelectedItem();
        if (sel == null) {
            throw new IllegalArgumentException("Nenhum insumo selecionado.");
        }
        return String.valueOf(sel).trim();
    }

    private int ciclo() {
        return (Integer) spCiclo.getValue();
    }

    private String rotuloPerfil() {
        if (perfilLogado instanceof PerfilContadorCentral) {
            return "Contador Central";
        }
        if (perfilLogado instanceof PerfilGerenteFilial gerente) {
            return "Gerente de Filial — Padaria " + gerente.getCodigoPadaria();
        }
        return perfilLogado.getClass().getSimpleName();
    }

    private PoliticaRateio politica() {
        return switch (cbPolitica.getSelectedIndex()) {
            case 1 -> new RateioPorPrioridade();
            case 2 -> new RateioIgualitario();
            default -> new RateioProporcional();
        };
    }

    private FreteFactory frete() {
        return switch (cbFrete.getSelectedIndex()) {
            case 1 -> new FreteRefrigeradoFactory();
            case 2 -> new RetiradaMatrizFactory();
            default -> new FrotaPropriaFactory();
        };
    }
}