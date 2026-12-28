import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import br.reinos.regras.Moradias;
import java.nio.file.Files;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Villager;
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
    private static final Moradias.Ponto PRIMEIRA_CAMA = new Moradias.Ponto(X + 4, Y, Z + 2);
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
                verificarContagem(1, 3);
                plugin.vida.sincronizar();
                var moradores = plugin.vida.entidades(reino, "cidadao");
                var inicial = moradores.stream().filter(e -> e.getUniqueId().equals(esperado)).findFirst().orElseThrow();
                exigir(PRIMEIRA_CAMA.equals(plugin.vida.cama(reino, inicial)), "leito trocou após reinício");
                exigir(moradores.size() == 3 && moradores.stream().map(e -> plugin.vida.cama(reino, e)).distinct().count() == 3,
                    "cidadãos compartilham cama ou foram duplicados");
                reino.moradores.clear();
                plugin.vida.sincronizar();
                exigir(PRIMEIRA_CAMA.equals(plugin.vida.cama(reino, inicial)), "leito perdido sem a seção de YAML");
                testarSono((Villager) inicial, esperado);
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
        cama(4, 0, 2);
        aguardarExame(() -> {
            verificarContagem(1, 1);
            plugin.vida.sincronizar();
            var cidadania = plugin.vida.entidades(reino, "cidadao");
            exigir(cidadania.size() == 1, "esperado um único cidadão");
            var cidadao = cidadania.getFirst();
            exigir(cidadao.getLocation().getBlockZ() > Z, "cidadão fora da moradia");
            exigir(PRIMEIRA_CAMA.equals(plugin.vida.cama(reino, cidadao)), "morador nasceu sem vínculo");
            cama(2, 0, 2);
            segundoAndar();
            aguardarExame(() -> {
                verificarContagem(1, 3);
                plugin.vida.sincronizar();
                exigir(PRIMEIRA_CAMA.equals(plugin.vida.cama(reino, cidadao)), "ampliação reordenou os moradores");
                Files.createDirectories(fase.getParent());
                Files.writeString(fase, cidadao.getUniqueId().toString());
                mundo.save();
                fim("primeiro cidadão, leito fixo e dois andares uuid=" + cidadao.getUniqueId());
            });
        });
    }

    private void testarSono(Villager inicial, UUID esperado) {
        mundo.setTime(14000);
        inicial.teleport(plugin.evolucao.acessoAoLeito(reino, PRIMEIRA_CAMA));
        plugin.getConfig().set("cidadaos.rotina", "horario");
        Bukkit.getScheduler().runTaskLater(this, () -> executar(() -> {
            exigir(inicial.isSleeping(), "descanso no leito ausente");
            mundo.setTime(2000);
            Bukkit.getScheduler().runTaskLater(this, () -> executar(() -> {
                exigir(!inicial.isSleeping(), "cidadão não acordou no expediente");
                fim("reinicio, camas exclusivas e descanso uuid=" + esperado);
            }), 35);
        }), 45);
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

    private void segundoAndar() {
        for (int x = 0; x <= 6; x++) {
            for (int z = 0; z <= 6; z++) {
                bloco(x, 5, z).setType(Material.STONE, false);
                if (x == 0 || x == 6 || z == 0 || z == 6) {
                    bloco(x, 3, z).setType(Material.STONE, false);
                    bloco(x, 4, z).setType(Material.STONE, false);
                }
            }
        }
        var escada = (org.bukkit.block.data.type.Ladder) Material.LADDER.createBlockData();
        escada.setFacing(BlockFace.WEST);
        for (int y = 0; y <= 2; y++) bloco(5, y, 3).setBlockData(escada, false);
        cama(2, 3, 2);
    }

    private void cama(int x, int y, int z) {
        var cama = (Bed) Material.WHITE_BED.createBlockData();
        cama.setFacing(BlockFace.NORTH);
        cama.setPart(Bed.Part.HEAD);
        bloco(x, y, z).setBlockData(cama, false);
        cama.setPart(Bed.Part.FOOT);
        bloco(x, y, z + 1).setBlockData(cama, false);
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
