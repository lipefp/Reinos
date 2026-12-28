import br.reinos.ReinosPlugin;
import br.reinos.colonia.Area;
import br.reinos.colonia.Hut;
import br.reinos.colonia.RegistroHuts;
import br.reinos.modelo.Dados;
import br.reinos.regras.Ampliacao;
import br.reinos.regras.Regras;
import br.reinos.servico.Evolucao;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Villager;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class ConstrutorNivelHomologacao extends JavaPlugin {
    private final List<Medicao> medicoes = new ArrayList<>();
    private ReinosPlugin plugin;

    @Override public void onEnable() {
        Bukkit.getScheduler().runTaskLater(this, () -> executar(this::preparar), 20L);
        Bukkit.getScheduler().runTaskTimer(this, () -> executar(this::conferir), 21L, 1L);
        Bukkit.getScheduler().runTaskLater(this, () -> executar(() -> {
            throw new IllegalStateException("vistorias não concluídas no tempo do teste");
        }), 330L);
    }

    private void preparar() throws ReflectiveOperationException {
        plugin = JavaPlugin.getPlugin(ReinosPlugin.class);
        var config = plugin.getConfig();
        config.set("cidadaos.fisicos-maximo", 1);
        config.set("cidadaos.guardas-minimo", 0);
        config.set("cidadaos.exigir-casa", false);
        config.set("cidadaos.rotina", "desligada");
        config.set("evolucao.exigir-construcoes", false);
        var campo = plugin.huts.getClass().getDeclaredField("registro");
        campo.setAccessible(true);
        var huts = (RegistroHuts) campo.get(plugin.huts);
        World world = Bukkit.getWorlds().getFirst();
        for (int nivel : new int[]{1, 5}) {
            int x = 520 + 128 * (nivel - 1), y = 140, z = 520;
            var local = new Location(world, x + .5, y, z + .5);
            local.getChunk().addPluginChunkTicket(this);
            var reino = new Dados.Reino("construtor_" + nivel, "Vistoria " + nivel);
            reino.mundo = world.getName();
            reino.x = x; reino.y = y; reino.z = z;
            reino.nivel = 5;
            reino.lealdade = 100;
            reino.aldeiaReal = true;
            Map<String, Integer> custo = Regras.recursosParaNivel(reino.nivel + 1);
            reino.estoque.putAll(custo);
            verificar(Ampliacao.iniciar(reino), "pagamento inicial");
            plugin.armazem.reinos.put(reino.id, reino);
            local.getBlock().getRelative(0, -1, 0).setType(Material.STONE, false);
            world.spawn(local, Villager.class, aldeao -> {
                aldeao.setAI(false);
                var dados = aldeao.getPersistentDataContainer();
                dados.set(plugin.vida.kIndice, PersistentDataType.INTEGER, 0);
                dados.set(plugin.vida.kPapel, PersistentDataType.STRING, "cidadao");
                dados.set(plugin.vida.kReino, PersistentDataType.STRING, reino.id);
            });
            huts.registrar(new Hut("posto_" + nivel, reino.id, mundo(), Hut.Tipo.CONSTRUTOR, x, y, z,
                nivel, Area.entre(x, y, z, x + 1, y + 2, z + 1), List.of(0), List.of()));
            vistoria(reino);
            medicoes.add(new Medicao(reino, nivel, Map.copyOf(reino.estoque)));
        }
    }

    private String mundo() { return Bukkit.getWorlds().getFirst().getName(); }

    @SuppressWarnings("unchecked")
    private void vistoria(Dados.Reino reino) throws ReflectiveOperationException {
        var ex = new Evolucao.Exame();
        var portas = ex.getClass().getDeclaredField("portasDeCasa");
        portas.setAccessible(true);
        ((List<int[]>) portas.get(ex)).add(new int[]{reino.x, reino.y, reino.z});
        var exames = plugin.evolucao.getClass().getDeclaredField("exames");
        exames.setAccessible(true);
        ((Map<String, Evolucao.Exame>) exames.get(plugin.evolucao)).put(reino.id, ex);
    }

    private void conferir() throws ReflectiveOperationException {
        for (var m : medicoes) {
            // Evita que os exames periódicos de moradia sobrescrevam o único alvo da fixture.
            vistoria(m.reino);
            if (m.reino.ampliacaoProgresso > 0 && m.primeiro < 0) m.primeiro = Bukkit.getCurrentTick();
            if (m.reino.ampliacaoProgresso == 2 && m.segundo < 0) {
                m.segundo = Bukkit.getCurrentTick();
                verificar(m.reino.estoque.equals(m.saldo), "vistoria alterou o estoque depois do pagamento");
                verificar(m.segundo - m.primeiro == (m.nivel == 5 ? 80 : 100), "intervalo do nível " + m.nivel);
            }
        }
        if (medicoes.size() == 2 && medicoes.stream().allMatch(m -> m.segundo >= 0)) {
            getLogger().info("CONSTRUTOR_NIVEL PASS intervalo 100/80 tiques, duas ações físicas e estoque intacto");
            Bukkit.shutdown();
        }
    }

    private void executar(Acao acao) {
        try {
            acao.rodar();
        } catch (Throwable erro) {
            getLogger().log(java.util.logging.Level.SEVERE, "CONSTRUTOR_NIVEL FAIL", erro);
            Bukkit.shutdown();
        }
    }

    private static void verificar(boolean ok, String motivo) {
        if (!ok) throw new IllegalStateException(motivo);
    }

    private interface Acao { void rodar() throws Exception; }

    private static final class Medicao {
        final Dados.Reino reino;
        final int nivel;
        final Map<String, Integer> saldo;
        int primeiro = -1;
        int segundo = -1;
        Medicao(Dados.Reino reino, int nivel, Map<String, Integer> saldo) {
            this.reino = reino;
            this.nivel = nivel;
            this.saldo = saldo;
        }
    }
}
