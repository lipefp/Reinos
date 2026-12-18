package br.reinos;

import br.reinos.regras.Regras;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static br.reinos.regras.Regras.*;

class RegrasTest {

    @Test
    void materiaisNaoDependemMaisDeDiasReais() {
        Map<String,Integer> estoque=Map.of("comida",64,"madeira",128);
        assertEquals(Bloqueio.OK,avaliarEvolucao(1,0,0,1,estoque).bloqueio());
        assertEquals(Bloqueio.OK,avaliarEvolucao(1,0,100*DIA,5,estoque).bloqueio());
        assertEquals(0,avaliarEvolucao(1,0,0,1,estoque).faltaMs());
    }

    @Test
    void semRecursosNaoSobe() {
        var a = avaliarEvolucao(1, 0, 10 * DIA, 1, Map.of("comida", 10));
        assertEquals(Bloqueio.RECURSOS, a.bloqueio());
        assertEquals(54, a.faltaRecursos().get("comida"));
        assertEquals(128, a.faltaRecursos().get("madeira"));
    }

    @Test
    void nenhumReinoTemEsperaPorCalendario() {
        for(int alvo=2;alvo<=8;alvo++) {
            assertEquals(0,esperaNecessaria(alvo,alvo));
            assertEquals(0,diasParaNivel(alvo));
        }
    }

    @Test
    void producaoIgualOnlineOuOffline_eComTeto() {
        var dia = producao(1, 3, 0, DIA);
        var doisDias = producao(1, 3, 0, 2 * DIA);
        var dezDias = producao(1, 3, 0, 10 * DIA);
        assertEquals(dia.get("madeira") * 2, doisDias.get("madeira"), 1e-6);
        // teto de 48h: 10 dias offline rende o mesmo que 2 dias
        assertEquals(doisDias.get("madeira"), dezDias.get("madeira"), 1e-6);
    }

    @Test
    void recursosOfflineContinuamPreservados() {
        assertTrue(producao(1,3,0,3*DIA).get("madeira")>=128);
    }

    @Test
    void cidadaosEProfissoes() {
        assertEquals(3, cidadaosPorNivel(1));
        assertEquals(30, cidadaosPorNivel(5));
        assertEquals(Profissao.LENHADOR, profissaoDoCidadao(0, 1));
        assertTrue(Profissao.MINERADOR.nivelMinimo <= 3);
    }

    @Test
    void habilidadesPorNivelDoReino() {
        // Na nova progressão, as 3 habilidades da classe já vêm liberadas desde o início
        assertTrue(habilidadeLiberada(1, 1));
        assertTrue(habilidadeLiberada(2, 1));
        assertTrue(habilidadeLiberada(3, 1));
        assertFalse(habilidadeLiberada(0, 1));
        assertFalse(habilidadeLiberada(4, 5));
        // sobrecarga com nível pessoal também respeita a liberação desde o início
        assertTrue(habilidadeLiberada(1, 1, 1));
        assertTrue(habilidadeLiberada(2, 1, 1));
        assertTrue(habilidadeLiberada(3, 1, 1));
        assertFalse(habilidadeLiberada(0, 5, 20));
        assertFalse(habilidadeLiberada(4, 5, 20));
    }

    @Test
    void dinastia() {
        assertFalse(podeTerHerdeiro(0, 0, DIA));
        assertTrue(podeTerHerdeiro(0, 0, 2 * DIA));
        assertFalse(podeTerHerdeiro(0, 2 * DIA, 5 * DIA));
        assertEquals(FaseVida.CRIANCA, faseVida(0, DIA));
        assertEquals(FaseVida.JOVEM, faseVida(0, 8 * DIA));
        assertEquals(FaseVida.ADULTO, faseVida(0, 14 * DIA));
        assertFalse(podeCasarDeNovo(DIA, 2 * DIA));
        assertTrue(podeCasarDeNovo(DIA, 4 * DIA));
    }

    @Test
    void categorias() {
        assertEquals("madeira", Regras.categoria("SPRUCE_LOG"));
        assertEquals("comida", Regras.categoria("COOKED_BEEF"));
        assertNull(Regras.categoria("DIRT"));
    }
}
