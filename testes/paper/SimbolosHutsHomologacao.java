import br.reinos.ReinosPlugin;
import br.reinos.colonia.*;
import br.reinos.modelo.Dados;
import io.papermc.paper.datacomponent.DataComponentTypes;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Directional;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.plugin.java.JavaPlugin;

/** Mundo descartável. Confere os marcadores A07 como entidades de verdade no Paper. A aparência só se vê num cliente. */
public final class SimbolosHutsHomologacao extends JavaPlugin {
    private static final String ID = "teste-simbolos";
    private static final BlockFace[] LADOS = {BlockFace.SOUTH, BlockFace.WEST, BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH};
    private static final float[] GIROS = {0, 90, 180, -90, 0};
    private final Queue<Caso> passos = new ArrayDeque<>();
    private ReinosPlugin plugin;
    private World mundo;
    private RegistroHuts registro;

    private interface Caso { void rodar() throws Exception; }

    @Override public void onEnable() { Bukkit.getScheduler().runTaskLater(this, () -> executar(this::iniciar), 20); }

    private void executar(Caso caso) {
        try { caso.rodar(); }
        catch (Throwable e) {
            getLogger().log(java.util.logging.Level.SEVERE, "SIMBOLOS FAIL", e);
            passos.clear();
            Bukkit.shutdown();
        }
    }

    private static void exigir(boolean ok, String erro) { if (!ok) throw new IllegalStateException(erro); }
    private void ok(String nome) { getLogger().info("SIMBOLOS PASS " + nome); }
    private Block atril(int i) { return mundo.getBlockAt(512 + i * 3, 140, 520); }

    private List<ItemDisplay> todos() {
        NamespacedKey chave = new NamespacedKey(plugin, "simbolo_hut");
        return mundo.getEntitiesByClass(ItemDisplay.class).stream().filter(d -> d.isValid() && d.getPersistentDataContainer().has(chave)).toList();
    }

    private ItemDisplay em(int i) {
        var l = todos().stream().filter(d -> d.getLocation().getBlock().equals(atril(i))).toList();
        exigir(l.size() == 1, "atril " + i + " com " + l.size() + " marcadores");
        return l.getFirst();
    }

    private String modelo(int i) { return em(i).getItemStack().getData(DataComponentTypes.ITEM_MODEL).asString(); }

    private Hut hut(int i, int nivel) {
        Block b = atril(i);
        return new Hut("hut-" + i, ID, mundo.getName(), Hut.Tipo.values()[i], b.getX(), b.getY(), b.getZ(), nivel,
            Area.entre(b.getX(), 140, 520, b.getX() + 1, 144, 522), List.of(), List.of());
    }

    private void iniciar() throws Exception {
        plugin = JavaPlugin.getPlugin(ReinosPlugin.class);
        mundo = Bukkit.getWorlds().getFirst();
        for (int x = 31; x <= 34; x++) mundo.getChunkAt(x, 32).addPluginChunkTicket(this);
        var campo = plugin.huts.getClass().getDeclaredField("registro");
        campo.setAccessible(true);
        registro = (RegistroHuts)campo.get(plugin.huts);
        boolean segunda = plugin.armazem.reinos.containsKey(ID);
        if (!segunda) {
            var r = new Dados.Reino(ID, "Vila dos Marcadores");
            r.nivel = 5; r.mundo = mundo.getName(); r.x = 520; r.y = 140; r.z = 520; r.ultimaProducao = plugin.armazem.agora();
            plugin.armazem.reinos.put(ID, r);
            for (int i = 0; i < 5; i++) {
                atril(i).setType(Material.LECTERN);
                var dados = (Directional)atril(i).getBlockData();
                dados.setFacing(LADOS[i]);
                atril(i).setBlockData(dados, false);
                registro.registrar(hut(i, 1));
            }
            ArquivoHuts.salvar(plugin.getDataFolder().toPath().resolve("huts.yml"), registro);
            primeira();
        } else segunda();
        Bukkit.getScheduler().runTaskTimer(this, () -> { if (!passos.isEmpty()) executar(passos.remove()); }, 5, 5);
    }

    private void primeira() {
        passos.add(() -> {
            plugin.simbolosHuts.atualizar();
            exigir(todos().isEmpty(), "deveria nascer desligado");
            plugin.getConfig().set(SimbolosHuts.CHAVE, true);
            plugin.simbolosHuts.atualizar();
            exigir(todos().isEmpty(), "apareceu para cliente sem o pack deste JAR");
            ok("desligado por padrao e so com o pack certo");
            plugin.getConfig().set("renaissance.ativo", "sim");
            for (int i = 0; i < 20; i++) plugin.simbolosHuts.atualizar();
        });
        passos.add(() -> {
            exigir(todos().size() == 5, "marcadores: " + todos().size());
            for (int i = 0; i < 5; i++) {
                exigir(modelo(i).equals("reinos:huts/hut_" + Hut.Tipo.values()[i].name().toLowerCase() + "_1"), modelo(i));
                float dif = Math.abs(em(i).getYaw() - GIROS[i]) % 360;
                exigir(Math.min(dif, 360 - dif) < 1, "giro " + LADOS[i] + ": " + em(i).getYaw());
                exigir(!em(i).isPersistent(), "gravaria no mundo");
            }
            ok("um por construcao, modelo da funcao e lado do atril");
        });
        passos.add(() -> {
            UUID antes = em(2).getUniqueId();
            for (int nivel = 2; nivel <= 5; nivel++) {
                registro.registrar(hut(2, nivel));
                plugin.simbolosHuts.atualizar();
                exigir(modelo(2).endsWith("lenhador_" + nivel), modelo(2));
            }
            exigir(em(2).getUniqueId().equals(antes), "trocou a entidade ao subir de nivel");
            ok("nivel troca o modelo na mesma entidade");
        });
        passos.add(() -> {
            atril(0).setType(Material.AIR);
            registro.apagar("hut-1");
            plugin.simbolosHuts.atualizar();
        });
        passos.add(() -> {
            exigir(todos().size() == 3, "sobraram " + todos().size());
            atril(0).setType(Material.LECTERN);
            plugin.simbolosHuts.atualizar();
            exigir(todos().size() == 4, "nao voltou com o atril");
            em(3).remove();
            plugin.simbolosHuts.atualizar();
            em(3);
            ok("atril quebrado, construcao apagada e entidade removida por fora");
        });
        passos.add(() -> {
            plugin.getConfig().set(SimbolosHuts.CHAVE, false);
            plugin.simbolosHuts.atualizar();
        });
        passos.add(() -> {
            exigir(todos().isEmpty(), "ficou marcador depois de desligar");
            ok("desligar limpa tudo");
            // Fecha o servidor com os marcadores visíveis: a segunda partida confere que nenhum foi gravado.
            plugin.getConfig().set(SimbolosHuts.CHAVE, true);
            plugin.simbolosHuts.atualizar();
            exigir(todos().size() == 4, "nao religou");
            plugin.armazem.salvar();
            Bukkit.shutdown();
        });
    }

    private void segunda() {
        passos.add(() -> {
            exigir(todos().isEmpty(), "marcador antigo gravado no mundo: " + todos().size());
            ok("nada gravado no mundo");
            plugin.getConfig().set(SimbolosHuts.CHAVE, true);
            plugin.getConfig().set("renaissance.ativo", "sim");
            plugin.simbolosHuts.atualizar();
        });
        passos.add(() -> {
            exigir(todos().size() == 5, "apos reinicio: " + todos().size());
            for (int i = 0; i < 5; i++) em(i);
            ok("volta igual depois do reinicio");
            Bukkit.shutdown();
        });
    }
}
