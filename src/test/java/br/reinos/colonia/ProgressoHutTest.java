package br.reinos.colonia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class ProgressoHutTest {
    @Test
    void construtorReduzIntervaloRealDeVistoriaPorNivel() {
        for (int nivel = 1; nivel <= 5; nivel++) {
            var construtor = ProgressoHut.Beneficios.de(Hut.Tipo.CONSTRUTOR, nivel);
            assertEquals(100 - (nivel - 1) * 5, construtor.intervaloVistoriaTicks(Hut.Tipo.CONSTRUTOR, 100));
            var outro = ProgressoHut.Beneficios.de(Hut.Tipo.LENHADOR, nivel);
            assertEquals(100, outro.intervaloVistoriaTicks(Hut.Tipo.LENHADOR, 100));
        }
    }

    @Test
    void cadaNivelReduzOTempoRealEAmpliaOsAnexos() {
        long[] tempos = {5000, 4750, 4500, 4250, 4000};
        for (int nivel = 1; nivel <= 5; nivel++) {
            var lenhador = ProgressoHut.Beneficios.de(Hut.Tipo.LENHADOR, nivel);
            assertEquals(tempos[nivel - 1], lenhador.tempoCorteMs(5000));
            assertEquals(nivel - 1, ProgressoHut.Beneficios.de(Hut.Tipo.ARMAZEM, nivel).limiteAnexos());
        }
    }

    @Test
    void custoNivelEPagamentoUsamOMesmoContrato() {
        var beneficio = ProgressoHut.Beneficios.de(Hut.Tipo.LENHADOR, 2);
        assertTrue(new ProgressoHut.Melhoria(beneficio, "madeira", 16, 16, 2, 2, false).disponivel());
        assertFalse(new ProgressoHut.Melhoria(beneficio, "madeira", 16, 15, 2, 2, false).disponivel());
        assertFalse(new ProgressoHut.Melhoria(beneficio, "madeira", 16, 16, 2, 1, false).disponivel());
        assertFalse(new ProgressoHut.Melhoria(beneficio, "madeira", 16, 16, 2, 2, true).disponivel());
    }

    @Test
    void anexoDuploOcupaUmaVagaEProtegeSuaArea() {
        var area = Area.entre(0, 5, 0, 1, 6, 1);
        var partes = List.of("0:5:2", "1:5:2");
        var deposito = new Hut("deposito", "reino", "mundo", Hut.Tipo.ARMAZEM, 0, 5, 0, 2,
            area, List.of(), partes, List.of(partes));
        assertEquals(1, deposito.anexos().size());
        assertEquals(deposito.anexos(), deposito.evoluir().anexos());
        assertTrue(area.adjacenteHorizontal(0, 5, 2));
        assertFalse(area.adjacenteHorizontal(2, 5, 2));
        var registro = new RegistroHuts();
        registro.registrar(deposito);
        var outra = new Hut("casa", "reino", "mundo", Hut.Tipo.RESIDENCIA, 0, 5, 2, 1,
            Area.entre(0, 5, 2, 1, 7, 3), List.of(), List.of());
        assertThrows(IllegalArgumentException.class, () -> registro.registrar(outra));
    }
}
