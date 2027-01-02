import br.reinos.ReinosPlugin;
import br.reinos.colonia.Area;
import br.reinos.colonia.Hut;
import br.reinos.colonia.RegistroHuts;
import br.reinos.modelo.Dados;
import br.reinos.modelo.Raca;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.GameRule;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Container;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.type.Door;
import org.bukkit.entity.Villager;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/** O lenhador sai por uma porta comum, anda até um posto distante, corta a árvore inteira e entrega a madeira dela. */
public final class PostoLongeHomologacao extends JavaPlugin {
    private static final int X = 800, Y = 140, ALTURA = 30;
    private record Caso(String nome, Dados.Reino reino, Villager morador, Block arvore, Block bau) {}
    private final List<Caso> casos = new ArrayList<>();
    private final List<String> prontos = new ArrayList<>();
    private ReinosPlugin reinos;
    private World mundo;
    private int tiques;

    @Override public void onEnable() { Bukkit.getScheduler().runTask(this, this::iniciar); }

    private void iniciar() {
        try {
            reinos = JavaPlugin.getPlugin(ReinosPlugin.class);
            mundo = Bukkit.getWorlds().getFirst();
            mundo.setGameRule(GameRule.RANDOM_TICK_SPEED, 0);
            mundo.setTime(2200L);
            reinos.getConfig().set("cidadaos.rotina", "desligada");
            reinos.getConfig().set("cidadaos.exigir-casa", false);
            reinos.getConfig().set("cidadaos.guardas-minimo", 0);
            reinos.getConfig().set("cidadaos.fisicos-maximo", 1);
            montar("porta", Raca.DRACONIANO, true, 14, 800);
            montar("distancia", Raca.HUMANO, false, 75, 1100);
            montar("completo", Raca.DRACONIANO, true, 75, 1400);
            montar("gigante", Raca.HUMANO, false, 14, 1700);
            gigante();
            Bukkit.getScheduler().runTaskTimer(this, this::medir, 20L, 20L);
        } catch (Exception erro) {
            falhar(erro);
        }
    }

    private void montar(String nome, Raca raca, boolean casa, int distancia, int z) throws Exception {
        for (int x = X - 16; x <= X + 112; x += 16) {
            for (int dz = -16; dz <= 16; dz += 16) mundo.getChunkAt(x >> 4, z + dz >> 4).addPluginChunkTicket(this);
        }
        for (int x = -6; x <= distancia + 6; x++) {
            for (int dz = -6; dz <= 6; dz++) mundo.getBlockAt(X + x, Y - 1, z + dz).setType(Material.STONE, false);
        }
        UUID dono = UUID.nameUUIDFromBytes(nome.getBytes());
        var reino = new Dados.Reino("longe-" + nome, "Sonda " + nome);
        reino.dono = dono;
        reino.membros.add(dono);
        reino.nivel = 5;
        reino.aldeiaReal = true;
        reino.mundo = mundo.getName();
        reino.x = X + distancia / 2;
        reino.y = Y;
        reino.z = z;
        reino.fundadoEm = 12345L;
        reino.ultimaProducao = reino.ultimoImposto = reinos.armazem.agora();
        reino.cotaVila = 100;
        reinos.armazem.reinos.put(reino.id, reino);
        var jogador = reinos.armazem.jogador(dono, "Sonda" + nome);
        jogador.reino = reino.id;
        jogador.raca = raca;
        if (casa) casa(z);
        Block bau = mundo.getBlockAt(X + 6, Y, z + 4);
        bau.setType(Material.BARREL, false);
        reino.bauEstoque = bau.getX() + "," + bau.getY() + "," + bau.getZ();
        int ax = X + distancia;
        mundo.getBlockAt(ax, Y - 1, z).setType(Material.GRASS_BLOCK, false);
        for (int y = 0; y < 3; y++) mundo.getBlockAt(ax, Y + y, z).setType(Material.OAK_LOG);
        var folhas = (org.bukkit.block.data.type.Leaves) Material.OAK_LEAVES.createBlockData();
        folhas.setDistance(1);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) mundo.getBlockAt(ax + dx, Y + 3, z + dz).setBlockData(folhas, false);
        }
        var campo = reinos.huts.getClass().getDeclaredField("registro");
        campo.setAccessible(true);
        ((RegistroHuts) campo.get(reinos.huts)).registrar(new Hut("posto-" + nome, reino.id, mundo.getName(),
            Hut.Tipo.LENHADOR, ax, Y, z + 2, 1, Area.entre(ax - 2, Y, z - 2, ax + 2, Y + 4, z + 2), List.of(0), List.of()));
        Villager morador = mundo.spawn(new Location(mundo, X + 0.5, Y, z + 0.5), Villager.class, v -> {
            v.setPersistent(true);
            // Mesmos dados de Vida.criarCidadaoEm. Sem profissão, o aldeão procura emprego no barril.
            v.setProfession(Villager.Profession.FLETCHER);
            v.setVillagerLevel(2);
            var d = v.getPersistentDataContainer();
            d.set(reinos.vida.kReino, PersistentDataType.STRING, reino.id);
            d.set(reinos.vida.kPapel, PersistentDataType.STRING, "cidadao");
            d.set(reinos.vida.kIndice, PersistentDataType.INTEGER, 0);
            d.set(reinos.vida.kProfissao, PersistentDataType.STRING, "LENHADOR");
            // Como nos moradores que já existem nos mundos antigos.
            reinos.vida.escalar(v, raca.escala);
        });
        reino.moradores.put(0, new Dados.VinculoMorador(morador.getUniqueId(), null));
        casos.add(new Caso(nome, reino, morador, mundo.getBlockAt(ax, Y, z), bau));
    }

    /** Troca o carvalho por um pinheiro 2 × 2, bem mais alto que a área do posto, encostado em uma tora de jogador. */
    private void gigante() {
        Block base = casos.getLast().arvore;
        for (int x = 0; x <= 1; x++) {
            for (int z = 0; z <= 1; z++) {
                base.getRelative(x, -1, z).setType(Material.PODZOL, false);
                for (int y = 0; y < ALTURA; y++) base.getRelative(x, y, z).setType(Material.SPRUCE_LOG, false);
            }
        }
        var folhas = (org.bukkit.block.data.type.Leaves) Material.SPRUCE_LEAVES.createBlockData();
        folhas.setDistance(1);
        for (int x = -1; x <= 2; x++) {
            for (int z = -1; z <= 2; z++) base.getRelative(x, ALTURA, z).setBlockData(folhas, false);
        }
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                Block velha = base.getRelative(x, 3, z);
                if (velha.getType() == Material.OAK_LEAVES) velha.setType(Material.AIR, false);
            }
        }
        Block tora = base.getRelative(2, 10, 0);
        tora.setType(Material.SPRUCE_LOG, false);
        reinos.trabalho.marcarColocado(tora);
    }

    private boolean giganteCompleto(Caso c) {
        var bau = ((Container) c.bau.getState()).getInventory();
        int pinheiro = bau.all(Material.SPRUCE_LOG).values().stream().mapToInt(ItemStack::getAmount).sum();
        if (pinheiro < 4 * ALTURA) return false;
        if (pinheiro != 4 * ALTURA || bau.contains(Material.OAK_LOG)) throw new IllegalStateException("madeira trocada: " + pinheiro);
        if (c.arvore.getRelative(2, 10, 0).getType() != Material.SPRUCE_LOG) throw new IllegalStateException("cortou tora de jogador");
        for (int x = 0; x <= 1; x++) {
            for (int z = 0; z <= 1; z++) {
                if (c.arvore.getRelative(x, 0, z).getType() != Material.SPRUCE_SAPLING) throw new IllegalStateException("faltou muda");
                for (int y = 1; y < ALTURA; y++) {
                    if (!c.arvore.getRelative(x, y, z).isEmpty()) throw new IllegalStateException("sobrou tronco em y+" + y);
                }
            }
        }
        prontos.add(c.nome);
        getLogger().info("POSTO_LONGE PASS gigante: " + pinheiro + " toras de pinheiro e 4 mudas em " + tiques / 20 + " s");
        return true;
    }

    private void casa(int z) {
        for (int x = -2; x <= 2; x++) {
            for (int dz = -2; dz <= 2; dz++) {
                mundo.getBlockAt(X + x, Y + 3, z + dz).setType(Material.OAK_PLANKS, false);
                if (Math.abs(x) < 2 && Math.abs(dz) < 2) continue;
                for (int y = 0; y < 3; y++) mundo.getBlockAt(X + x, Y + y, z + dz).setType(Material.OAK_PLANKS, false);
            }
        }
        Door porta = (Door) Material.SPRUCE_DOOR.createBlockData();
        porta.setFacing(BlockFace.EAST);
        porta.setHinge(Door.Hinge.RIGHT);
        mundo.getBlockAt(X + 2, Y, z).setBlockData(porta, false);
        porta.setHalf(Bisected.Half.TOP);
        mundo.getBlockAt(X + 2, Y + 1, z).setBlockData(porta, false);
    }

    private void medir() {
        tiques += 20;
        for (Caso c : casos) {
            c.reino.ultimaProducao = reinos.armazem.agora();
            if (prontos.contains(c.nome)) continue;
            if (c.nome.equals("gigante")) {
                try {
                    if (giganteCompleto(c)) continue;
                } catch (IllegalStateException erro) {
                    falhar(erro);
                    return;
                }
            }
            if (tiques % 200 == 0) getLogger().info("POSTO_LONGE " + descrever(c));
            int toras = ((Container) c.bau.getState()).getInventory().all(Material.OAK_LOG).values().stream()
                .mapToInt(ItemStack::getAmount).sum();
            if (c.arvore.getType() != Material.OAK_LOG && toras > 0) {
                prontos.add(c.nome);
                getLogger().info("POSTO_LONGE PASS " + c.nome + ": cortou e entregou " + toras + " em " + tiques / 20 + " s");
            }
        }
        if (prontos.size() == casos.size()) {
            Bukkit.shutdown();
        } else if (tiques >= 2600) {
            falhar(new IllegalStateException(casos.stream().filter(c -> !prontos.contains(c.nome)).map(this::descrever).toList()
                + " " + reinos.trabalho.diagnostico()));
        }
    }

    private String descrever(Caso c) {
        Location l = c.morador.getLocation();
        return String.format(java.util.Locale.ROOT, "%s: andou x=%.3f z=%.3f y=%.1f largura=%.3f válido=%s árvore=%s %s", c.nome,
            l.getX() - X, l.getZ() - c.reino.z, l.getY() - Y, c.morador.getWidth(), c.morador.isValid(), c.arvore.getType(),
            reinos.trabalho.estado(c.morador.getUniqueId()));
    }

    private void falhar(Exception erro) {
        getLogger().log(java.util.logging.Level.SEVERE, "POSTO_LONGE FAIL", erro);
        Bukkit.shutdown();
    }
}
