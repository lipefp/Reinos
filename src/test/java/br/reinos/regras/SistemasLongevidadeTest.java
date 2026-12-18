package br.reinos.regras;

import br.reinos.servico.ChefesMundiais;
import br.reinos.servico.ContratosTorneio;
import br.reinos.servico.Estacoes;
import br.reinos.servico.Monumentos;
import br.reinos.servico.PostosAvancados;
import br.reinos.servico.Runas;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SistemasLongevidadeTest {

    @Test
    void cicloDeEstacoesRotacionaCorretamente() {
        assertEquals(Estacoes.Estacao.PRIMAVERA, Estacoes.calcular(0, 4));
        assertEquals(Estacoes.Estacao.PRIMAVERA, Estacoes.calcular(3, 4));
        assertEquals(Estacoes.Estacao.VERAO, Estacoes.calcular(4, 4));
        assertEquals(Estacoes.Estacao.OUTONO, Estacoes.calcular(8, 4));
        assertEquals(Estacoes.Estacao.INVERNO, Estacoes.calcular(12, 4));
        assertEquals(Estacoes.Estacao.PRIMAVERA, Estacoes.calcular(16, 4));
    }

    @Test
    void compatibilidadeDeRunasRespeitaCadaTipoDeEquipamento() {
        assertTrue(Runas.compativel(Material.DIAMOND_SWORD, Runas.TipoRuna.VAMPIRISMO));
        assertFalse(Runas.compativel(Material.DIAMOND_BOOTS, Runas.TipoRuna.VAMPIRISMO));

        assertTrue(Runas.compativel(Material.NETHERITE_HOE, Runas.TipoRuna.COLHEITA_AREA));
        assertFalse(Runas.compativel(Material.DIAMOND_PICKAXE, Runas.TipoRuna.COLHEITA_AREA));

        assertTrue(Runas.compativel(Material.IRON_BOOTS, Runas.TipoRuna.PASSOS_SILENCIOSOS));
        assertTrue(Runas.compativel(Material.NETHERITE_HELMET, Runas.TipoRuna.ESCUDO_SOLAR));
        assertTrue(Runas.compativel(Material.DIAMOND_CHESTPLATE, Runas.TipoRuna.IMA_ITENS));
        assertTrue(Runas.compativel(Material.DIAMOND_PICKAXE, Runas.TipoRuna.IMA_ITENS));
        assertTrue(Runas.compativel(Material.BOW, Runas.TipoRuna.TROVAO));
        assertEquals(6, Runas.TipoRuna.values().length);
    }

    @Test
    void chefesPostosMonumentosEContratosEstaoDefinidosSemNulos() {
        assertEquals(3, ChefesMundiais.TipoChefe.values().length);
        for (ChefesMundiais.TipoChefe c : ChefesMundiais.TipoChefe.values()) {
            assertEquals(c, ChefesMundiais.TipoChefe.porChave(c.chave));
            assertNotNull(c.iconeTrofeu);
            assertNotNull(c.arma);
            assertTrue(c.vida >= 300.0);
        }

        assertEquals(4, PostosAvancados.TipoPosto.values().length);
        for (PostosAvancados.TipoPosto po : PostosAvancados.TipoPosto.values()) {
            assertTrue(po.coroasPorCiclo > 0);
            assertNotNull(po.blocoBase);
            assertNotNull(po.bandeira);
        }

        assertEquals(4, Monumentos.TipoMonumento.values().length);
        assertEquals(4, ContratosTorneio.TipoContrato.values().length);
    }
}
