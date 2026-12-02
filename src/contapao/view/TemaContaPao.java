package contapao.view;

import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.util.Locale;

public final class TemaContaPao {

    private static final Color VERDE_ESCURO = new Color(35, 75, 61);
    private static final Color VERDE_CLARO = new Color(225, 237, 229);
    private static final Color FUNDO = new Color(246, 245, 239);
    private static final Color BRANCO = Color.WHITE;
    private static final Color DOURADO = new Color(190, 157, 91);
    private static final Color TEXTO = new Color(48, 55, 51);
    private static final Color CINZA = new Color(112, 120, 115);
    private static final Color VERMELHO = new Color(176, 72, 65);

    private TemaContaPao() {
    }

    public static void configurar() {
        Font fonte = new Font("Segoe UI", Font.PLAIN, 13);

        UIManager.put("Label.font", fonte);
        UIManager.put("Button.font", fonte);
        UIManager.put("TextField.font", fonte);
        UIManager.put("PasswordField.font", fonte);
        UIManager.put("ComboBox.font", fonte);
        UIManager.put("Spinner.font", fonte);
        UIManager.put("Table.font", fonte);
        UIManager.put("TableHeader.font", new Font("Segoe UI", Font.BOLD, 13));

        UIManager.put("Panel.background", FUNDO);
        UIManager.put("OptionPane.background", BRANCO);
        UIManager.put("OptionPane.messageFont", fonte);

        UIManager.put("TextField.background", BRANCO);
        UIManager.put("TextField.foreground", TEXTO);
        UIManager.put("TextField.caretForeground", VERDE_ESCURO);

        UIManager.put("ComboBox.background", BRANCO);
        UIManager.put("ComboBox.foreground", TEXTO);

        UIManager.put("Table.background", BRANCO);
        UIManager.put("Table.foreground", TEXTO);
        UIManager.put("Table.selectionBackground", VERDE_CLARO);
        UIManager.put("Table.selectionForeground", VERDE_ESCURO);
        UIManager.put("Table.gridColor", new Color(232, 233, 228));

        UIManager.put("TableHeader.background", VERDE_ESCURO);
        UIManager.put("TableHeader.foreground", BRANCO);

        UIManager.put("ScrollPane.border", BorderFactory.createEmptyBorder());
    }

    public static void aplicar(JFrame janela) {
        janela.getContentPane().setBackground(FUNDO);
        estilizarComponentes(janela.getContentPane());
        janela.revalidate();
        janela.repaint();
    }

    private static void estilizarComponentes(Container container) {
        for (Component componente : container.getComponents()) {

            if (componente instanceof JPanel painel) {
                painel.setBackground(FUNDO);
            }

            if (componente instanceof JLabel label && !label.isOpaque()) {
                label.setForeground(TEXTO);

                String texto = label.getText();
                if (texto != null && (
                        texto.toLowerCase(Locale.ROOT).contains("contapão")
                                || texto.toLowerCase(Locale.ROOT).contains("contapao"))) {
                    label.setFont(new Font("Segoe UI", Font.BOLD, 20));
                    label.setForeground(VERDE_ESCURO);
                }
            }

            if (componente instanceof JButton botao) {
                estilizarBotao(botao);
            }

            if (componente instanceof JTextField campo && !(container instanceof JSpinner.DefaultEditor)) {
                campo.setBackground(BRANCO);
                campo.setForeground(TEXTO);
                campo.setBorder(BorderFactory.createCompoundBorder(
                        new LineBorder(new Color(218, 222, 215), 1, true),
                        new EmptyBorder(6, 10, 6, 10)
                ));
            }

            if (componente instanceof JTable tabela) {
                estilizarTabela(tabela);
            }

            if (componente instanceof JScrollPane scroll) {
                scroll.setBorder(new LineBorder(new Color(230, 231, 225), 1, true));
                scroll.getViewport().setBackground(BRANCO);
            }

            if (componente instanceof Container filho) {
                estilizarComponentes(filho);
            }
        }
    }

    private static void estilizarBotao(JButton botao) {
        String texto = botao.getText() == null ? "" : botao.getText().toLowerCase(Locale.ROOT);

        boolean acaoPerigosa = texto.contains("limpar")
                || texto.contains("resetar")
                || texto.contains("redefinir");

        boolean acaoPrincipal = texto.contains("confirmar")
                || texto.contains("distribuir")
                || texto.contains("processar")
                || texto.contains("salvar")
                || texto.contains("enviar")
                || texto.contains("entrar");

        Color fundo = acaoPerigosa ? VERMELHO : acaoPrincipal ? VERDE_ESCURO : BRANCO;
        Color textoBotao = (acaoPerigosa || acaoPrincipal) ? BRANCO : VERDE_ESCURO;

        botao.setFont(new Font("Segoe UI", Font.BOLD, 12));
        botao.setBackground(fundo);
        botao.setForeground(textoBotao);
        botao.setFocusPainted(false);
        botao.setOpaque(true);
        botao.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        botao.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(acaoPrincipal || acaoPerigosa ? fundo : new Color(210, 218, 210), 1, true),
                new EmptyBorder(8, 14, 8, 14)
        ));
    }

    private static void estilizarTabela(JTable tabela) {
        tabela.setRowHeight(28);
        tabela.setShowVerticalLines(false);
        tabela.setShowHorizontalLines(true);
        tabela.setGridColor(new Color(235, 237, 231));
        tabela.setSelectionBackground(VERDE_CLARO);
        tabela.setSelectionForeground(VERDE_ESCURO);
        tabela.setFillsViewportHeight(true);

        tabela.getTableHeader().setReorderingAllowed(false);
        tabela.getTableHeader().setPreferredSize(new Dimension(0, 34));
        tabela.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 12));
        tabela.getTableHeader().setBackground(VERDE_ESCURO);
        tabela.getTableHeader().setForeground(BRANCO);
    }

    public static Color getVerdeEscuro() { return VERDE_ESCURO; }
    public static Color getFundo() { return FUNDO; }
    public static Color getDourado() { return DOURADO; }
    public static Color getTexto() { return TEXTO; }
    public static Color getCinza() { return CINZA; }
}