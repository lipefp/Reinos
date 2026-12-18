package br.reinos.regras;

import br.reinos.servico.Pets;
import br.reinos.servico.Senado;
import br.reinos.servico.TorneioPesca;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SistemasExtrasTest {

    @Test
    void petsNiveisETiposFuncionam() {
        assertEquals(br.reinos.modelo.Raca.values().length, Pets.TipoPet.values().length);
        assertEquals(20, Pets.TipoPet.values().length);
        assertEquals(1, Pets.nivelDeXp(0));
        assertTrue(Pets.nivelDeXp(2000) >= 5);
        assertEquals(10, Pets.nivelDeXp(99999));
        for (br.reinos.modelo.Raca r : br.reinos.modelo.Raca.values()) {
            Pets.TipoPet t = Pets.TipoPet.daRaca(r);
            assertNotNull(t, "Falta mascote racial para " + r);
            assertEquals(t, Pets.TipoPet.porChave(t.chave));
            assertTrue(t.preco > 0);
        }
    }

    @Test
    void torneioPescaRolaPesosERaridadesCorretamente() {
        TorneioPesca.Peixe comum = TorneioPesca.rolarPeixe(0.10, 0);
        assertEquals("Comum", comum.raridade());
        assertTrue(comum.pesoKg() >= 1.0 && comum.pesoKg() < 5.0);

        TorneioPesca.Peixe lend = TorneioPesca.rolarPeixe(0.99, 1);
        assertEquals("Lendário", lend.raridade());
        assertTrue(lend.pesoKg() >= 20.0);
    }

    @Test
    void senadoTemTodasAs4LeisGlobais() {
        assertEquals(4, Senado.LeiGlobal.values().length);
    }
}
