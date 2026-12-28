import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import java.nio.file.Files;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Bisected.Half;
import org.bukkit.block.data.type.Bed;
import org.bukkit.block.data.type.Door;
import org.bukkit.plugin.java.JavaPlugin;

public final class MoradiasHomologacao extends JavaPlugin {
    private static final int X = 520, Y = 128, Z = 520;
    private static final String ID = "vila_de_sonda";
    private static final UUID DONO = UUID.fromString("47455755-ae89-4fd1-bff1-cd54ecbf5c9f");
    private ReinosPlugin plugin;
    private Dados.Reino reino;
    private World mundo;

    @Override
    public void onEnable() {
        Bukkit.getScheduler().runTaskLater(this, () -> executar(this::iniciar), 20);
        Bukkit.getScheduler().runTaskLater(this, () -> executar(() -> {
            throw new IllegalStateException("A vistoria expirou");
        }), 600);
    }

    private void iniciar() throws Exception {
        plugin = JavaPlugin.getPlugin(ReinosPlugin.class);
        mundo = Bukkit.getWorlds().getFirst();
        mundo.getChunkAt(X >> 4, Z >> 4).addPluginChunkTicket(this);
        plugin.getConfig().set("cidadaos.exigir-casa", true);
        plugin.getConfig().set("cidadaos.rotina", "desligada");
        plugin.getConfig().set("cidadaos.guardas-minimo", 0);
        reino = plugin.armazem.reinos.get(ID);
        var fase = getDataFolder().toPath().resolve("cidadao");
        if (reino != null) {
            UUID esperado = UUID.fromString(Files.readString(fase));
            aguardarExame(() -> {
                verificarContagem(1, 2);
                plugin.vida.sincronizar();
                exigir(plugin.vida.entidades(reino, "cidadao").stream().anyMatch(e -> e.getUniqueId().equals(esperado)),
                    "morador inicial ausente no reinício");
                fim("reinicio uuid=" + esperado);
            });
            return;
        }

        var fundacao = plugin.reinos.fundar(DONO, "Sonda", "Vila de Sonda", mundo.getName(), X + 3, Y, Z + 3);
        exigir(fundacao.ok(), fundacao.msg());
        reino = plugin.armazem.reinos.get(ID);
        exigir(reino != null, "reino recém-criado");
        plugin.vida.sincronizar();
        exigir(plugin.vida.entidades(reino, "cidadao").isEmpty(), "cidadão sem moradia");

        for (int x = 0; x < 7; x++) {
            for (int z = 0; z < 7; z++) {
                bloco(x, -1, z).setType(Material.STONE, false);
                bloco(x, 2, z).setType(Material.STONE, false);
                if (x == 0 || x == 6 || z == 0 || z == 6) {
                    bloco(x, 0, z).setType(Material.STONE, false);
                    bloco(x, 1, z).setType(Material.STONE, false);
                }
            }
        }
        bloco(3, -1, -1).setType(Material.STONE, false);
        var porta = (Door) Material.OAK_DOOR.createBlockData();
        porta.setFacing(BlockFace.NORTH);
        porta.setHalf(Half.BOTTOM);
        bloco(3, 0, 0).setBlockData(porta, false);
        porta.setHalf(Half.TOP);
        bloco(3, 1, 0).setBlockData(porta, false);
        cama(2, 2);
        aguardarExame(() -> {
            verificarContagem(1, 1);
            plugin.vida.sincronizar();
            var cidadania = plugin.vida.entidades(reino, "cidadao");
            exigir(cidadania.size() == 1, "esperado um único cidadão");
            var cidadao = cidadania.getFirst();
            exigir(cidadao.getLocation().getBlockZ() > Z, "cidadão fora da moradia");
            cama(4, 2);
            aguardarExame(() -> {
                verificarContagem(1, 2);
                Files.createDirectories(fase.getParent());
                Files.writeString(fase, cidadao.getUniqueId().toString());
                mundo.save();
                fim("primeiro cidadão e ampliação uuid=" + cidadao.getUniqueId());
            });
        });
    }

    private void aguardarExame(Acao acao) {
        if (plugin.evolucao.examinando(reino)) {
            Bukkit.getScheduler().runTaskLater(this, () -> aguardarExame(acao), 5);
            return;
        }
        plugin.evolucao.examinar(reino, exame -> executar(acao), true);
    }

    private void verificarContagem(int moradias, int camas) {
        var resumo = plugin.evolucao.resumoMoradias(reino);
        exigir(resumo.residencias() == moradias && resumo.camas() == camas, "vistoria inesperada " + resumo);
    }

    private void cama(int x, int z) {
        var cama = (Bed) Material.WHITE_BED.createBlockData();
        cama.setFacing(BlockFace.NORTH);
        cama.setPart(Bed.Part.HEAD);
        bloco(x, 0, z).setBlockData(cama, false);
        cama.setPart(Bed.Part.FOOT);
        bloco(x, 0, z + 1).setBlockData(cama, false);
    }

    private Block bloco(int x, int y, int z) { return mundo.getBlockAt(X + x, Y + y, Z + z); }

    private void fim(String mensagem) {
        getLogger().info("MORADIAS PASS " + mensagem);
        Bukkit.shutdown();
    }

    private void executar(Acao acao) {
        try {
            acao.rodar();
        } catch (Throwable erro) {
            getLogger().log(java.util.logging.Level.SEVERE, "MORADIAS FAIL", erro);
            Bukkit.shutdown();
        }
    }

    private static void exigir(boolean sim, String motivo) {
        if (!sim) throw new IllegalStateException(motivo);
    }

    private interface Acao { void rodar() throws Exception; }
}
