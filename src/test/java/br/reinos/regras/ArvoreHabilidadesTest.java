package br.reinos.regras;

import br.reinos.dados.ProgressoYaml;
import br.reinos.modelo.Classe;
import br.reinos.modelo.Progresso;
import br.reinos.modelo.Raca;
import br.reinos.regras.ArvoreHabilidades.*;
import java.util.*;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ArvoreHabilidadesTest {

    @Test
    void todasRacasEClassesTemNosCompletosEIconesValidos() {
        // 20 raças * 5 + 16 classes * 6 + 9 combate + 7 império = 212
        assertEquals(212, ArvoreHabilidades.totalNosDefinidos(), "Catálogo completo deve ter 212 nós");

        List<No> todos = new ArrayList<>();
        for (Raca r : Raca.values()) {
            List<No> nos = ArvoreHabilidades.nosDoRamo(Ramo.RACA, r, null);
            assertEquals(5, nos.size(), "Raça " + r + " deve ter 5 nós");
            long keystones = nos.stream().filter(No::ehKeystone).count();
            assertEquals(2, keystones, "Raça " + r + " deve ter 2 Keystones exclusivas");
            todos.addAll(nos);
        }

        for (Classe c : Classe.values()) {
            List<No> nos = ArvoreHabilidades.nosDoRamo(Ramo.CLASSE, null, c);
            assertEquals(6, nos.size(), "Classe " + c + " deve ter 6 nós");
            long keystones = nos.stream().filter(No::ehKeystone).count();
            assertEquals(2, keystones, "Classe " + c + " deve ter 2 Keystones exclusivas");
            todos.addAll(nos);
        }

        List<No> combate = ArvoreHabilidades.nosDoRamo(Ramo.COMBATE, null, null);
        List<No> imperio = ArvoreHabilidades.nosDoRamo(Ramo.IMPERIO, null, null);
        assertEquals(9, combate.size());
        assertEquals(7, imperio.size());
        todos.addAll(combate);
        todos.addAll(imperio);
        assertEquals(212, todos.size());

        // Todos os ícones devem existir no Material do Paper 26.3, slots dentro de 9..44 e pré-requisitos válidos
        for (No n : todos) {
            assertNotNull(Material.matchMaterial(n.icone()), "Ícone inválido no nó " + n.id() + ": " + n.icone());
            assertTrue(n.slot() >= 9 && n.slot() <= 44, "Slot fora da área 9..44 no nó " + n.id() + ": " + n.slot());
            if (n.reqId() != null) {
                assertNotNull(ArvoreHabilidades.porId(n.reqId()), "Pré-requisito inexistente " + n.reqId() + " em " + n.id());
            }
            if (n.exclusivoCom() != null) {
                No par = ArvoreHabilidades.porId(n.exclusivoCom());
                assertNotNull(par, "Nó exclusivo inexistente " + n.exclusivoCom() + " em " + n.id());
                assertEquals(n.id(), par.exclusivoCom(), "Exclusividade deve ser simétrica em " + n.id());
            }
        }
    }

    @Test
    void prerequisitosExclusividadeEOrçamentoDeBuildFuncionam() {
        Progresso pr = new Progresso();
        pr.xp = Progresso.limiar(10); // nível 10 => 11 pontos
        assertEquals(11, pr.pontosArvoreTotais());
        assertEquals(11, pr.pontosArvoreLivres());

        No raiz = ArvoreHabilidades.porId("r_vampiro_raiz");
        No ramoA = ArvoreHabilidades.porId("r_vampiro_a");
        No ramoB = ArvoreHabilidades.porId("r_vampiro_b");
        No keyA = ArvoreHabilidades.porId("r_vampiro_ka");
        No keyB = ArvoreHabilidades.porId("r_vampiro_kb");
        assertNotNull(raiz);
        assertNotNull(ramoA);
        assertNotNull(ramoB);
        assertNotNull(keyA);
        assertNotNull(keyB);

        // Não pode investir sem pré-requisito
        assertFalse(ArvoreHabilidades.investir(pr, ramoA));
        assertNotNull(ArvoreHabilidades.motivoBloqueio(pr, ramoA));

        // Investir nos pré-requisitos do Vampiro e escolher 1 Keystone
        assertTrue(ArvoreHabilidades.investir(pr, raiz));
        assertTrue(ArvoreHabilidades.investir(pr, ramoA));
        assertTrue(ArvoreHabilidades.investir(pr, ramoA)); // nível 2 libera Keystone A
        assertTrue(ArvoreHabilidades.investir(pr, keyA));

        // Segunda Keystone do mesmo par deve ser bloqueada mesmo cumprindo seu pré-requisito
        assertTrue(ArvoreHabilidades.investir(pr, ramoB));
        assertTrue(ArvoreHabilidades.investir(pr, ramoB));
        assertFalse(ArvoreHabilidades.investir(pr, keyB));

        Bonus b = ArvoreHabilidades.calcular(pr, Raca.VAMPIRO, Classe.ASSASSINO);
        assertTrue(b.redSangueVoo > 0.0, "Ramo de voo do Vampiro deve reduzir consumo de sangue");
        assertTrue(b.keystones.contains(keyA.id()));

        // Se trocar de raça para ANAO, nós de VAMPIRO ficam guardados mas não se aplicam
        Bonus bAnao = ArvoreHabilidades.calcular(pr, Raca.ANAO, Classe.ASSASSINO);
        assertEquals(0.0, bAnao.redSangueVoo, 1e-6);
        assertFalse(bAnao.keystones.contains(keyA.id()));

        // Limpar devolve todos os pontos
        pr.limparArvore();
        assertEquals(11, pr.pontosArvoreLivres());
        assertEquals(0, pr.pontosArvoreGastos());
    }

    @Test
    void persistenciaYamlSalvaECarregaNosDaArvore() {
        Progresso original = new Progresso();
        original.xp = Progresso.limiar(15); // 16 pontos
        assertTrue(ArvoreHabilidades.investir(original, ArvoreHabilidades.porId("r_draconiano_raiz")));
        assertTrue(ArvoreHabilidades.investir(original, ArvoreHabilidades.porId("c_mago_a1")));
        assertTrue(ArvoreHabilidades.investir(original, ArvoreHabilidades.porId("cb_dps1")));
        assertTrue(ArvoreHabilidades.investir(original, ArvoreHabilidades.porId("im_min1")));

        YamlConfiguration yml = new YamlConfiguration();
        ProgressoYaml.salvar(yml.createSection("aventura"), original);
        Progresso carregado = new Progresso();
        ProgressoYaml.carregar(yml.getConfigurationSection("aventura"), carregado);

        assertEquals(original.nosArvore, carregado.nosArvore);
        assertEquals(4, carregado.pontosArvoreGastos());
        assertEquals(12, carregado.pontosArvoreLivres());
    }
}
