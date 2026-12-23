package br.reinos.regras;

import static br.reinos.regras.Mundo.*;
import static br.reinos.regras.Mundo.Personalidade.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class MundoPersonalidadeTest {
    private static final long DIA = 86_400_000L;

    @Test void decisoesDeGuerraPorPersonalidade() {
        assertTrue(declaraGuerra(BARBARO, 100, 1, 6, Relacao.NEUTRO, 0, 1));
        assertTrue(declaraGuerra(EXPANSIONISTA, -20, 3, 3, Relacao.NEUTRO, 0, 1));
        assertFalse(declaraGuerra(EXPANSIONISTA, -19, 3, 3, Relacao.NEUTRO, 0, 1));
        assertFalse(declaraGuerra(EXPANSIONISTA, -20, 2, 3, Relacao.NEUTRO, 0, 1));
        for (Personalidade p : new Personalidade[]{MERCADOR, MISTICO}) {
            assertTrue(declaraGuerra(p, -70, 1, 6, Relacao.NEUTRO, 0, 1));
            assertFalse(declaraGuerra(p, -69, 1, 6, Relacao.NEUTRO, 0, 1));
        }
        for (Personalidade p : Personalidade.values()) {
            assertFalse(declaraGuerra(p, -100, 9, 1, Relacao.ALIANCA, 0, 1));
            assertFalse(declaraGuerra(p, -100, 9, 1, Relacao.GUERRA, 0, 1));
            assertFalse(declaraGuerra(p, -100, 9, 1, Relacao.NEUTRO, 2, 1));
        }
    }

    @Test void evolucaoERaidsPorPersonalidade() {
        assertEquals(2, nivelNpc(0, 3 * DIA, EXPANSIONISTA));
        assertEquals(1, nivelNpc(0, 3 * DIA, BARBARO));
        assertEquals(2, nivelNpc(0, 6 * DIA, BARBARO));
        assertEquals(1, nivelNpc(0, 4 * DIA, MERCADOR));
        assertEquals(2, nivelNpc(0, 5 * DIA, MERCADOR));
        assertEquals(2, nivelNpc(0, 5 * DIA, MISTICO));
        assertEquals(1.0, raidsPorDia(BARBARO));
        assertEquals(0.5, raidsPorDia(EXPANSIONISTA));
        assertEquals(0.15, raidsPorDia(MERCADOR));
        assertEquals(0.15, raidsPorDia(MISTICO));
    }
}
