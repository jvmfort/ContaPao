package contapao.frete;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FreteTest {

    @Test
    @DisplayName("Fábricas criam os cálculos de frete com custos esperados")
    void fabricasCriamFretesCorretos() {
        assertEquals(15.0, new FrotaPropriaFactory().criarFrete().calcular(), 0.0001);
        assertEquals(45.0, new FreteRefrigeradoFactory().criarFrete().calcular(), 0.0001);
        assertEquals(0.0, new RetiradaMatrizFactory().criarFrete().calcular(), 0.0001);
    }

    @Test
    @DisplayName("PedidoReposicao permite trocar frete e rejeita nulo")
    void pedidoCalculaETrocaFrete() {
        PedidoReposicao pedido = new PedidoReposicao(100.0, new RetiradaMatriz());
        assertEquals(100.0, pedido.calcularTotal(), 0.0001);

        pedido.setCalculoFrete(new FreteRefrigerado());
        assertEquals(145.0, pedido.calcularTotal(), 0.0001);

        assertThrows(NullPointerException.class, () -> new PedidoReposicao(100.0, null));
        assertThrows(NullPointerException.class, () -> pedido.setCalculoFrete(null));
    }
}