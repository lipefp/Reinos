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
    private final boolean diaNormal = Boolean.getBoolean("reinos.teste.diaNormal");
    private ReinosPlugin plugin;
    private Dados.Reino reino;
    private World mundo;

    @Override
    public void onEnable() {
        Bukkit.getScheduler().runTaskLater(this, () -> executar(this::iniciar), 20);
        Bukkit.getScheduler().runTaskLater(this, () -> executar(() -> {
            throw new IllegalStateException("A vistoria expirou");
        }), diaNormal ? 24800 : 600);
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
            var salvo = reino.moradores.values().stream().filter(v -> v.uuid().equals(esperado)).findFirst().orElseThrow();
            exigir(PRIMEIRA_CAMA.equals(salvo.cama()), "leito ausente no YAML");
            reino.moradores.clear();
            plugin.vida.sincronizar();
            var recuperado = reino.moradores.values().stream().filter(v -> v.uuid().equals(esperado)).findFirst().orElseThrow();
            exigir(PRIMEIRA_CAMA.equals(recuperado.cama()), "leito perdido sem YAML antes de examinar");
            aguardarExame(() -> {
                verificarContagem(1, 3);
                plugin.vida.sincronizar();
                var moradores = plugin.vida.entidades(reino, "cidadao");
                var inicial = moradores.stream().filter(e -> e.getUniqueId().equals(esperado)).findFirst().orElseThrow();
                exigir(PRIMEIRA_CAMA.equals(plugin.vida.cama(reino, inicial)), "leito trocou após reinício");
                exigir(moradores.size() == 3 && moradores.stream().map(e -> plugin.vida.cama(reino, e)).distinct().count() == 3,
                    "cidadãos compartilham cama ou foram duplicados");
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
            bloco(6, 0, 3).setType(Material.AIR, false);
            bloco(6, 1, 3).setType(Material.AIR, false);
            aguardarExame(() -> {
            String aviso = plugin.evolucao.diagnosticoMoradias(reino);
            exigir(aviso.contains("Cama em " + (X + 4) + " " + Y + " " + (Z + 2)), "cama sem coordenada: " + aviso);
            exigir(aviso.contains((X + 6) + " " + Y + " " + (Z + 3)), "vão sem coordenada: " + aviso);
            bloco(6, 0, 3).setType(Material.STONE, false);
            bloco(6, 1, 3).setType(Material.STONE, false);
            cama(2, 0, 2);
            segundoAndar();
            aguardarExame(() -> {
                verificarContagem(1, 3);
                plugin.vida.sincronizar();
                exigir(PRIMEIRA_CAMA.equals(plugin.vida.cama(reino, cidadao)), "ampliação reordenou os moradores");
                if (diaNormal) {
                    acompanharDia();
                    return;
                }
                Files.createDirectories(fase.getParent());
                Files.writeString(fase, cidadao.getUniqueId().toString());
                mundo.save();
                fim("primeiro cidadão, leito fixo e dois andares uuid=" + cidadao.getUniqueId());
            });
            });
        });
    }

    private void acompanharDia() {
        var moradores = plugin.vida.entidades(reino, "cidadao").stream().map(Villager.class::cast).toList();
        exigir(moradores.size() == 3, "três moradores no início");
        for (int x = 2; x <= 5; x++) {
            bloco(x, -1, -1).setType(Material.STONE, false);
            bloco(x, -1, -2).setType(Material.STONE, false);
            bloco(x, -1, -3).setType(Material.FARMLAND, false);
            var trigo = (org.bukkit.block.data.Ageable) Material.WHEAT.createBlockData();
            trigo.setAge(trigo.getMaximumAge());
            bloco(x, 0, -3).setBlockData(trigo, false);
        }
        mundo.getChunkAt(X >> 4, (Z - 3) >> 4).addPluginChunkTicket(this);
        mundo.setTime(1600);
        plugin.getConfig().set("cidadaos.rotina", "horario");
        long inicio = mundo.getFullTime(), inicioReal = System.nanoTime();
        int tiqueInicial = Bukkit.getCurrentTick();
        var fases = java.util.EnumSet.noneOf(br.reinos.servico.Rotina.Fase.class);
        var dormiramNoLeito = new java.util.HashSet<UUID>();
        var noAndarSuperior = new java.util.HashSet<UUID>();
        getLogger().info("DIA_NORMAL INICIO moradores=" + moradores.size());
        Bukkit.getScheduler().runTaskTimer(this, tarefa -> executar(() -> {
            for (Villager morador : moradores) {
                exigir(morador.isValid(), "morador saiu da simulação");
                var cama = plugin.vida.cama(reino, morador);
                var pos = morador.getLocation();
                fases.add(plugin.rotina.fase(morador, plugin.vida.racaDo(reino)));
                if (pos.getBlockY() >= Y + 3) noAndarSuperior.add(morador.getUniqueId());
                if (morador.isSleeping() && cama != null && pos.getBlockX() == cama.x()
                    && pos.getBlockY() == cama.y() && pos.getBlockZ() == cama.z()) {
                    dormiramNoLeito.add(morador.getUniqueId());
                }
            }
            long tiquesMundo = mundo.getFullTime() - inicio;
            int tiques = Bukkit.getCurrentTick() - tiqueInicial;
            if (tiques % 6000 == 0 || tiques == 24000) {
                getLogger().info("DIA_NORMAL PROGRESSO tiques=" + tiques + " mundo=" + tiquesMundo
                    + " fases=" + fases + " descansaramNoLeito=" + dormiramNoLeito.size()
                    + " presentesNoAndarSuperior=" + noAndarSuperior.size()
                    + " clientes=" + Bukkit.getOnlinePlayers().size() + " trabalho=" + plugin.trabalho.diagnostico());
            }
            if (tiques >= 24000) {
                exigir(tiquesMundo == tiques, "relógio fora da velocidade normal");
                exigir(fases.size() == 4 && !dormiramNoLeito.isEmpty(), "ciclo ou sono incompleto");
                tarefa.cancel();
                getLogger().info("DIA_NORMAL PASS tiques=" + tiques + ", segundos=" + (System.nanoTime() - inicioReal) / 1_000_000_000L);
                Bukkit.shutdown();
            }
        }), 20L, 20L);
    }

    private void testarSono(Villager inicial, UUID esperado) {
        mundo.setTime(14000);
        inicial.teleport(plugin.evolucao.acessoAoLeito(reino, PRIMEIRA_CAMA));
        plugin.getConfig().set("cidadaos.rotina", "horario");
        confirmarSono(inicial, esperado, 12);
    }

    private void confirmarSono(Villager inicial, UUID esperado, int tentativas) {
        Bukkit.getScheduler().runTaskLater(this, () -> executar(() -> {
            if (!inicial.isSleeping() && tentativas > 0) {
                confirmarSono(inicial, esperado, tentativas - 1);
                return;
            }
            exigir(inicial.isSleeping(), "descanso no leito ausente " + plugin.rotina.diagnostico(inicial));
            exigir(inicial.getLocation().getBlockX() == PRIMEIRA_CAMA.x()
                && inicial.getLocation().getBlockZ() == PRIMEIRA_CAMA.z(), "descanso em cama diferente da atribuída");
            mundo.setTime(2000);
            Bukkit.getScheduler().runTaskLater(this, () -> executar(() -> {
                exigir(!inicial.isSleeping(), "cidadão não acordou no expediente");
                fim("reinicio, camas exclusivas e descanso uuid=" + esperado);
            }), 45);
        }), 10);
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
