package contapao.catalogo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public class KitReposicao implements ItemReposicao {
    private final String nome;
    private final List<ItemReposicao> itens = new ArrayList<>();

    public KitReposicao(String nome) {
        Objects.requireNonNull(nome, "Nome do kit não pode ser nulo.");
        if (nome.isBlank()) {
            throw new IllegalArgumentException("Nome do kit não pode estar em branco.");
        }
        this.nome = nome;
    }

    public String getNome() {
        return nome;
    }

    public void adicionar(ItemReposicao item) {
        Objects.requireNonNull(item, "Item não pode ser nulo.");
        if (item == this || (item instanceof KitReposicao sub && sub.contem(this))) {
            throw new IllegalArgumentException("Um kit não pode conter a si mesmo (direta ou indiretamente).");
        }
        itens.add(item);
    }

    private boolean contem(ItemReposicao alvo) {
        for (ItemReposicao item : itens) {
            if (item == alvo || (item instanceof KitReposicao sub && sub.contem(alvo))) {
                return true;
            }
        }
        return false;
    }

    public void remover(ItemReposicao item) {
        itens.remove(item);
    }

    public List<ItemReposicao> getItens() {
        return Collections.unmodifiableList(itens);
    }

    @Override
    public double calcularCusto() {
        return itens.stream().mapToDouble(ItemReposicao::calcularCusto).sum();
    }
}