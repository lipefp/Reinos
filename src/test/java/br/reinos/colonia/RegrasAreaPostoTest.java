package br.reinos.colonia;

import static org.junit.jupiter.api.Assertions.*;
import static br.reinos.colonia.RegrasAreaPosto.Resultado.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class RegrasAreaPostoTest {
    private final Area area = Area.entre(0, 60, 0, 15, 68, 15);

    @Test void areaValidaContemBlocoEPermiteAreaAdjacente() {
        Area adjacente = Area.entre(16, 60, 0, 31, 68, 15);
        assertEquals(VALIDA, RegrasAreaPosto.validar(area, 0, 60, 0, 16, 9, List.of(adjacente)));
    }

    @Test void recusaExcessoDeDimensoesELimitesInvalidos() {
        assertEquals(DIMENSOES_INVALIDAS, RegrasAreaPosto.validar(area, 0, 60, 0, 15, 9, List.of()));
        assertEquals(DIMENSOES_INVALIDAS, RegrasAreaPosto.validar(area, 0, 60, 0, 16, 8, List.of()));
        assertEquals(DIMENSOES_INVALIDAS, RegrasAreaPosto.validar(area, 0, 60, 0, 0, 9, List.of()));
    }

    @Test void recusaAreaQueNaoContemPosto() {
        assertEquals(POSTO_FORA_DA_AREA, RegrasAreaPosto.validar(area, 16, 60, 0, 16, 9, List.of()));
    }

    @Test void recusaMesmoUmBlocoSobreposto() {
        Area sobreposta = Area.entre(15, 68, 15, 20, 72, 20);
        assertEquals(SOBREPOE_POSTO, RegrasAreaPosto.validar(area, 5, 65, 5, 16, 9, List.of(sobreposta)));
    }

    @Test void trabalhoSomenteDentroDaAreaEForaDeZonasProibidas() {
        Area jardim = Area.entre(3, 60, 3, 5, 68, 5);
        assertTrue(RegrasAreaPosto.permiteTrabalho(area, List.of(jardim), 2, 60, 2));
        assertFalse(RegrasAreaPosto.permiteTrabalho(area, List.of(jardim), 3, 60, 3));
        assertFalse(RegrasAreaPosto.permiteTrabalho(area, List.of(jardim), 16, 60, 2));
        assertFalse(RegrasAreaPosto.permiteTrabalho(area, List.of(jardim), 5, 68, 5));
    }

    @Test void exigeDadosEspaciaisNaoNulos() {
        assertThrows(NullPointerException.class, () -> RegrasAreaPosto.validar(null, 0, 0, 0, 1, 1, List.of()));
        assertThrows(NullPointerException.class, () -> RegrasAreaPosto.permiteTrabalho(area, null, 0, 60, 0));
    }
}
