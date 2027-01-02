package br.reinos.regras;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.reinos.regras.ArvoreInteira.Bloco;
import br.reinos.regras.Moradias.Ponto;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ArvoreInteiraTest {
    private final Map<Ponto, Bloco> mundo = new HashMap<>();

    private void coluna(int x, int z, int altura) {
        for (int y = 0; y < altura; y++) mundo.put(new Ponto(x, 64 + y, z), Bloco.TRONCO);
    }

    private ArvoreInteira.Corte cortar(int x, int z, boolean solo) {
        return ArvoreInteira.planejar(new Ponto(x, 64, z), p -> mundo.getOrDefault(p, Bloco.OUTRO), p -> solo);
    }

    @Test
    void arvoreComumReplantaUmaMuda() {
        coluna(0, 0, 6);
        var corte = cortar(0, 0, true);
        assertEquals(6, corte.troncos().size());
        assertEquals(1, corte.cortes());
        assertEquals(Set.of(new Ponto(0, 64, 0)), Set.copyOf(corte.mudas()));
    }

    @Test
    void giganteSaiInteiraDeQualquerColuna() {
        for (int x = 0; x <= 1; x++) for (int z = 0; z <= 1; z++) coluna(x, z, 30);
        for (int x = 0; x <= 1; x++) {
            for (int z = 0; z <= 1; z++) {
                var corte = cortar(x, z, true);
                assertEquals(120, corte.troncos().size());
                assertEquals(3, corte.cortes());
                assertEquals(4, Set.copyOf(corte.mudas()).size());
            }
        }
        assertEquals(1, cortar(0, 0, false).mudas().size());
    }

    @Test
    void galhoLongoSoSaiQuandoTemFolha() {
        for (int x = 0; x <= 1; x++) for (int z = 0; z <= 1; z++) coluna(x, z, 20);
        for (int x = 2; x <= 5; x++) mundo.put(new Ponto(x, 80, 0), Bloco.TRONCO);
        var semFolha = cortar(0, 0, true);
        assertTrue(semFolha.troncos().contains(new Ponto(2, 80, 0)));
        assertFalse(semFolha.troncos().contains(new Ponto(3, 80, 0)));
        for (int x = 3; x <= 5; x++) mundo.put(new Ponto(x, 81, 0), Bloco.FOLHA);
        assertTrue(cortar(0, 0, true).troncos().contains(new Ponto(5, 80, 0)));
    }

    @Test
    void comumContinuaLimitada() {
        coluna(0, 0, 60);
        assertEquals(ArvoreInteira.LOTE, cortar(0, 0, true).troncos().size());
    }
}
