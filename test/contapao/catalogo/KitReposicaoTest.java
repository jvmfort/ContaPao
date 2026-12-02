package contapao.catalogo;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class KitReposicaoTest {

    @Test
    @DisplayName("Insumo rejeita custo negativo, não finito e nome nulo ou vazio")
    void insumoValidaConstrutor() {
        assertThrows(IllegalArgumentException.class, () -> new Insumo("Farinha", -0.01));
        assertThrows(IllegalArgumentException.class, () -> new Insumo("Farinha", Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> new Insumo("Farinha", Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> new Insumo("   ", 10.0));
        assertThrows(NullPointerException.class, () -> new Insumo(null, 10.0));
    }

    @Test
    @DisplayName("KitReposicao calcula custo recursivamente com sub-kits")
    void kitCalculaCustoRecursivo() {
        Insumo farinha = new Insumo("Farinha", 100.0);
        Insumo fermento = new Insumo("Fermento", 25.0);
        Insumo acucar = new Insumo("Acucar", 15.0);

        KitReposicao subKit = new KitReposicao("SubKit Doce");
        subKit.adicionar(fermento);
        subKit.adicionar(acucar);

        KitReposicao kitPrincipal = new KitReposicao("Kit Completo");
        kitPrincipal.adicionar(farinha);
        kitPrincipal.adicionar(subKit);

        assertEquals(140.0, kitPrincipal.calcularCusto(), 0.0001);
        assertEquals("Kit Completo", kitPrincipal.getNome());
        assertEquals(2, kitPrincipal.getItens().size());

        kitPrincipal.remover(subKit);
        assertEquals(100.0, kitPrincipal.calcularCusto(), 0.0001);
    }

    @Test
    @DisplayName("KitReposicao impede auto-referência direta, indireta e nulos")
    void kitImpedeCiclosENulo() {
        KitReposicao kitA = new KitReposicao("Kit A");
        KitReposicao kitB = new KitReposicao("Kit B");
        kitA.adicionar(kitB);

        assertThrows(IllegalArgumentException.class, () -> kitA.adicionar(kitA));
        assertThrows(IllegalArgumentException.class, () -> kitB.adicionar(kitA));
        assertThrows(NullPointerException.class, () -> kitA.adicionar(null));
        assertThrows(NullPointerException.class, () -> new KitReposicao(null));
        assertThrows(IllegalArgumentException.class, () -> new KitReposicao("  "));
    }
}