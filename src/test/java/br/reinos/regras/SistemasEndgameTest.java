package br.reinos.regras;

import br.reinos.dados.ProgressoYaml;
import br.reinos.modelo.Progresso;
import br.reinos.servico.Bestiario;
import br.reinos.servico.MaestriaForja;
import br.reinos.servico.Masmorras;
import br.reinos.servico.Reliquias;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SistemasEndgameTest {

    @Test
    void qualidadeDeForjaENiveisDeProfissaoFuncionam() {
        assertEquals(1, MaestriaForja.nivelDeXp(0));
        assertTrue(MaestriaForja.nivelDeXp(500) >= 5);
        assertEquals(20, MaestriaForja.nivelDeXp(100000));

        assertEquals(MaestriaForja.Qualidade.LENDARIO, MaestriaForja.rolarQualidade(20, 0.005));
        assertEquals(MaestriaForja.Qualidade.COMUM, MaestriaForja.rolarQualidade(1, 0.99));
        assertTrue(MaestriaForja.ehEquipamentoForjavel(Material.DIAMOND_SWORD));
        assertTrue(MaestriaForja.ehEquipamentoForjavel(Material.NETHERITE_CHESTPLATE));
        assertFalse(MaestriaForja.ehEquipamentoForjavel(Material.OAK_PLANKS));
    }

    @Test
    void bestiarioConcedePontosBonusNaArvoreESalvaNoYaml() {
        assertEquals(0, Bestiario.pontosBonusPorMaestrias(4));
        assertEquals(1, Bestiario.pontosBonusPorMaestrias(5));
        assertEquals(3, Bestiario.pontosBonusPorMaestrias(15));
        assertEquals(18, Bestiario.ENTRADAS.size());

        Progresso p = new Progresso();
        p.pontosBonusArvore = 2;
        assertEquals(4, p.pontosArvoreTotais()); // nível 1: 1+1+2 = 4

        YamlConfiguration yml = new YamlConfiguration();
        ProgressoYaml.salvar(yml.createSection("av"), p);
        Progresso lido = new Progresso();
        ProgressoYaml.carregar(yml.getConfigurationSection("av"), lido);
        assertEquals(2, lido.pontosBonusArvore);
        assertEquals(4, lido.pontosArvoreTotais());
    }

    @Test
    void masmorrasEReliquiasEstaoDefinidas() {
        assertEquals(3, Masmorras.TipoMasmorra.values().length);
        assertEquals(4, Reliquias.TipoReliquia.values().length);
        for (Reliquias.TipoReliquia t : Reliquias.TipoReliquia.values()) {
            assertEquals(t, Reliquias.TipoReliquia.porChave(t.chave));
            assertNotNull(t.material);
        }
    }
}
