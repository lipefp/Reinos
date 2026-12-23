package br.reinos.colonia;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class AreaTest {
    @Test void ordenaCantosEIncluiLimites() {
        Area a = Area.entre(8, 110, 19, 1, 90, 5);
        assertEquals(new Area(1, 90, 5, 8, 110, 19), a);
        assertTrue(a.contem(1, 90, 5));
        assertTrue(a.contem(8, 110, 19));
        assertFalse(a.contem(9, 110, 19));
        assertFalse(a.contem(8, 89, 19));
    }

    @Test void sobreposicaoIncluiContatoESeparaPorCadaEixo() {
        Area a = Area.entre(1, 90, 5, 8, 110, 19);
        Area contato = Area.entre(8, 99, 19, 9, 110, 22);
        assertTrue(a.sobrepoe(contato));
        assertTrue(contato.sobrepoe(a));
        assertFalse(a.sobrepoe(Area.entre(9, 90, 5, 10, 110, 19)));
        assertFalse(a.sobrepoe(Area.entre(1, 111, 5, 8, 113, 19)));
        assertFalse(a.sobrepoe(Area.entre(1, 90, 20, 8, 110, 21)));
    }

    @Test void limitesDeDimensaoSaoInclusivos() {
        Area a = Area.entre(8, 110, 19, 1, 90, 5);
        assertTrue(a.tamanhoValido(15, 21));
        assertFalse(a.tamanhoValido(14, 21));
        assertFalse(a.tamanhoValido(15, 20));
    }

    @Test void diferencaEntreExtremosNaoTransborda() {
        Area extensa = Area.entre(Integer.MIN_VALUE, 0, 0, Integer.MAX_VALUE, 0, 0);
        assertFalse(extensa.tamanhoValido(Integer.MAX_VALUE, 1));
    }
}
