package contapao.catalogo;

import java.util.Objects;

public class Insumo implements ItemReposicao {
    private final String nome;
    private final double custo;

    public Insumo(String nome, double custo) {
        Objects.requireNonNull(nome, "Nome do insumo não pode ser nulo.");
        if (nome.isBlank()) {
            throw new IllegalArgumentException("Nome do insumo não pode estar em branco.");
        }
        if (custo < 0 || !Double.isFinite(custo)) {
            throw new IllegalArgumentException("Custo inválido.");
        }
        this.nome = nome;
        this.custo = custo;
    }

    public String getNome() {
        return nome;
    }

    @Override
    public double calcularCusto() {
        return custo;
    }
}