package contapao.acesso;

public class PerfilGerenteFilial implements PerfilAcesso {

    private final String nome;
    private final String codigoPadaria;

    public PerfilGerenteFilial(String nome, String codigoPadaria) {
        if (nome == null || nome.isBlank()) {
            throw new IllegalArgumentException("O nome do gerente é obrigatório.");
        }
        if (codigoPadaria == null || !codigoPadaria.matches("[ABC]")) {
            throw new IllegalArgumentException("A padaria deve ser A, B ou C.");
        }
        this.nome = nome.trim();
        this.codigoPadaria = codigoPadaria;
    }

    public String getCodigoPadaria() {
        return codigoPadaria;
    }

    @Override
    public String getNome() {
        return "Gerente " + nome;
    }

    @Override
    public boolean podeRegistrarSolicitacao(String codigo) {
        return codigoPadaria.equals(codigo);
    }

    @Override
    public boolean podeConsultarPadaria(String codigo) {
        return codigoPadaria.equals(codigo);
    }

    @Override
    public boolean podeGerenciarCiclo() {
        return false;
    }

    @Override
    public boolean podeConfirmarDistribuicao() {
        return false;
    }
}