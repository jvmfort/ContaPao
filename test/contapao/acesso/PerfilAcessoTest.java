package contapao.acesso;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PerfilAcessoTest {

    @Test
    @DisplayName("Contador gerencia ciclos e distribui, mas não registra solicitações")
    void permissoesContadorCentral() {
        PerfilAcesso contador = new PerfilContadorCentral("Ana");

        assertEquals("Contador Ana", contador.getNome());
        assertTrue(contador.podeGerenciarCiclo());
        assertTrue(contador.podeConfirmarDistribuicao());
        assertTrue(contador.podeConsultarPadaria("A"));
        assertTrue(contador.podeConsultarPadaria("C"));
        assertFalse(contador.podeRegistrarSolicitacao("A"));

        assertDoesNotThrow(contador::exigirGerenciarCiclo);
        assertDoesNotThrow(contador::exigirConfirmarDistribuicao);
        assertThrows(SecurityException.class, () -> contador.exigirRegistroSolicitacao("A"));
    }

    @Test
    @DisplayName("Gerente solicita e consulta apenas a própria padaria")
    void permissoesGerenteFilial() {
        PerfilGerenteFilial gerenteA = new PerfilGerenteFilial("Carlos", "A");

        assertEquals("Gerente Carlos", gerenteA.getNome());
        assertEquals("A", gerenteA.getCodigoPadaria());
        assertTrue(gerenteA.podeRegistrarSolicitacao("A"));
        assertTrue(gerenteA.podeConsultarPadaria("A"));
        assertFalse(gerenteA.podeRegistrarSolicitacao("B"));
        assertFalse(gerenteA.podeConsultarPadaria("B"));
        assertFalse(gerenteA.podeGerenciarCiclo());
        assertFalse(gerenteA.podeConfirmarDistribuicao());

        assertDoesNotThrow(() -> gerenteA.exigirRegistroSolicitacao("A"));
        assertThrows(SecurityException.class, () -> gerenteA.exigirRegistroSolicitacao("B"));
        assertThrows(SecurityException.class, gerenteA::exigirGerenciarCiclo);
        assertThrows(SecurityException.class, gerenteA::exigirConfirmarDistribuicao);
    }

    @Test
    @DisplayName("Construtores rejeitam nomes vazios e códigos de padaria inválidos")
    void construtoresValidamEntradas() {
        assertThrows(IllegalArgumentException.class, () -> new PerfilContadorCentral(null));
        assertThrows(IllegalArgumentException.class, () -> new PerfilContadorCentral("  "));
        assertThrows(IllegalArgumentException.class, () -> new PerfilGerenteFilial(null, "A"));
        assertThrows(IllegalArgumentException.class, () -> new PerfilGerenteFilial(" ", "A"));
        assertThrows(IllegalArgumentException.class, () -> new PerfilGerenteFilial("Carlos", null));
        assertThrows(IllegalArgumentException.class, () -> new PerfilGerenteFilial("Carlos", "D"));
    }
}