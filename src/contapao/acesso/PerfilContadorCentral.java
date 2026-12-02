package contapao.acesso;

public class PerfilContadorCentral implements PerfilAcesso {

    private final String nome;

    public PerfilContadorCentral(String nome) {
        if (nome == null || nome.isBlank()) {
            throw new IllegalArgumentException("O nome do contador é obrigatório.");
        }
        this.nome = nome.trim();
    }

    @Override
    public String getNome() {
        return "Contador " + nome;
    }

    @Override
    public boolean podeRegistrarSolicitacao(String codigo) {
        return false;
    }

    @Override
    public boolean podeConsultarPadaria(String codigo) {
        return true;
    }

    @Override
    public boolean podeGerenciarCiclo() {
        return true;
    }

    @Override
    public boolean podeConfirmarDistribuicao() {
        return true;
    }
}