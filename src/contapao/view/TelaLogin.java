package contapao.view;

import contapao.acesso.PerfilAcesso;
import contapao.acesso.PerfilContadorCentral;
import contapao.acesso.PerfilGerenteFilial;
import contapao.fachada.ReposicaoPadariaFacade;

import javax.swing.*;
import java.awt.*;
import java.util.Map;

public class TelaLogin extends JFrame {

    private static final Map<String, PerfilAcesso> USUARIOS = Map.of(
            "ana", new PerfilContadorCentral("Ana"),
            "carlos", new PerfilGerenteFilial("Carlos", "A"),
            "beatriz", new PerfilGerenteFilial("Beatriz", "B"),
            "diego", new PerfilGerenteFilial("Diego", "C")
    );

    private final ReposicaoPadariaFacade fachada;
    private final JTextField txtUsuario = new JTextField(16);
    private final JPasswordField txtSenha = new JPasswordField(16);

    public TelaLogin(ReposicaoPadariaFacade fachada) {
        super("ContaPão — Login");
        this.fachada = fachada;

        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setResizable(false);

        JPanel painel = new JPanel(new GridBagLayout());
        painel.setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(6, 6, 6, 6);
        c.fill = GridBagConstraints.HORIZONTAL;

        JLabel titulo = new JLabel("Acesso ao ContaPão", SwingConstants.CENTER);
        c.gridx = 0; c.gridy = 0; c.gridwidth = 2;
        painel.add(titulo, c);

        c.gridwidth = 1; c.gridy = 1; c.gridx = 0;
        painel.add(new JLabel("Usuário:"), c);
        c.gridx = 1;
        painel.add(txtUsuario, c);

        c.gridy = 2; c.gridx = 0;
        painel.add(new JLabel("Senha:"), c);
        c.gridx = 1;
        painel.add(txtSenha, c);

        JButton btnEntrar = new JButton("Entrar");
        btnEntrar.addActionListener(e -> autenticar());
        getRootPane().setDefaultButton(btnEntrar);

        c.gridy = 3; c.gridx = 0; c.gridwidth = 2;
        painel.add(btnEntrar, c);

        JLabel dica = new JLabel("<html><small>Demo: ana (Contador) | carlos, beatriz, diego (Gerentes) — senha: 123</small></html>");
        c.gridy = 4;
        painel.add(dica, c);

        setContentPane(painel);
        TemaContaPao.aplicar(this);
        dica.setForeground(TemaContaPao.getCinza());
        pack();
        setLocationRelativeTo(null);
    }

    private void autenticar() {
        String usuario = txtUsuario.getText().trim().toLowerCase();
        String senha = new String(txtSenha.getPassword());

        PerfilAcesso perfil = USUARIOS.get(usuario);
        if (perfil == null || !"123".equals(senha)) {
            JOptionPane.showMessageDialog(this, "Usuário ou senha inválidos.", "Acesso negado", JOptionPane.WARNING_MESSAGE);
            return;
        }

        dispose();
        new JanelaPrincipal(fachada, perfil).setVisible(true);
    }
}