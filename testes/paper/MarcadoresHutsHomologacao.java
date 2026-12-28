import br.reinos.colonia.Hut;
import br.reinos.colonia.MarcadoresHuts;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Item;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.plugin.java.JavaPlugin;

public final class MarcadoresHutsHomologacao extends JavaPlugin {
    @Override
    public void onEnable() {
        Bukkit.getScheduler().runTaskLater(this, this::testar, 20);
    }

    private void testar() {
        try {
            var fase = getDataFolder().toPath().resolve("fase");
            boolean reinicio = Files.exists(fase);
            var world = Bukkit.getWorlds().getFirst();
            var eventos = new MarcadoresHuts();
            for (var tipo : Hut.Tipo.values()) {
                var receita = (ShapedRecipe) Bukkit.getRecipe(MarcadoresHuts.receita(tipo));
                verificar(receita != null, "receita ausente " + tipo);
                var ingredientes = receita.getChoiceMap().values().stream().filter(java.util.Objects::nonNull).toList();
                verificar(ingredientes.stream().anyMatch(escolha -> escolha.test(new ItemStack(Material.OAK_PLANKS))
                    && escolha.test(new ItemStack(Material.SPRUCE_PLANKS))), "receita não aceita tipos diferentes de tábuas");
                verificar(ingredientes.stream().noneMatch(escolha -> escolha.test(new ItemStack(Material.LECTERN))
                    || escolha.test(new ItemStack(Material.BOOKSHELF))), "receita exige atril ou estante");
                Material p = Material.SPRUCE_PLANKS, o = Material.OAK_PLANKS, s = Material.STICK;
                Material b = Material.CRAFTING_TABLE;
                Material[] montagem = switch (tipo) {
                    case SEDE -> new Material[]{p, o, p, null, b};
                    case RESIDENCIA -> new Material[]{null, o, null, p, s, o};
                    case LENHADOR -> new Material[]{Material.WOODEN_AXE, null, null, p, null, null, s};
                    case ARMAZEM -> new Material[]{p, o, p, o, Material.CHEST, o, p, o, p};
                    case CONSTRUTOR -> new Material[]{s, p, null, o, b};
                };
                ItemStack[] grade = new ItemStack[9];
                for (int i = 0; i < montagem.length; i++) {
                    if (montagem[i] != null) grade[i] = new ItemStack(montagem[i]);
                }
                var encontrada = Bukkit.getCraftingRecipe(grade, world);
                verificar(encontrada instanceof ShapedRecipe real && real.getKey().equals(receita.getKey()),
                    "a grade não encontra a receita " + tipo);
                ItemStack item = receita.getResult();
                verificar(item.getItemMeta().getCustomModelDataComponent().getStrings().equals(
                    List.of(MarcadoresHuts.receita(tipo).toString())), "contrato do modelo");
                Block bloco = world.getBlockAt(10 + tipo.ordinal(), 90, 10);
                if (!reinicio) {
                    var anterior = bloco.getState();
                    bloco.getRelative(BlockFace.DOWN).setType(Material.STONE, false);
                    bloco.setType(Material.LECTERN, false);
                    var colocacao = new BlockPlaceEvent(bloco, anterior, bloco.getRelative(BlockFace.DOWN), item,
                        null, true, EquipmentSlot.HAND);
                    eventos.colocar(colocacao);
                }
                verificar(MarcadoresHuts.tipo(bloco) == tipo, "tipo do bloco " + tipo);
                if (reinicio) {
                    Location local = bloco.getLocation().add(.5, .5, .5);
                    Item vanilla = world.dropItem(local, new ItemStack(Material.LECTERN));
                    var itens = new ArrayList<>(List.of(vanilla));
                    var quebra = new BlockDropItemEvent(bloco, bloco.getState(), null, itens);
                    eventos.soltar(quebra);
                    verificar(itens.size() == 1 && vanilla.getItemStack().isSimilar(item), "drop de marcador");
                    vanilla.remove();
                    var semItens = new ArrayList<Item>();
                    eventos.soltar(new BlockDropItemEvent(bloco, bloco.getState(), null, semItens));
                    verificar(semItens.isEmpty(), "drop criado sem permissão do vanilla");
                }
            }
            verificar(Bukkit.getRecipe(NamespacedKey.minecraft("lectern")) != null, "craft vanilla removido");
            Block comum = world.getBlockAt(20, 90, 10);
            comum.setType(Material.LECTERN, false);
            verificar(MarcadoresHuts.tipo(comum) == null, "atril comum alterado");
            Files.createDirectories(fase.getParent());
            Files.writeString(fase, "ok");
            world.save();
            getLogger().info("MARCADORES_HUTS PASS reinicio=" + reinicio);
        } catch (Throwable erro) {
            getLogger().log(java.util.logging.Level.SEVERE, "MARCADORES_HUTS FAIL", erro);
        }
        Bukkit.shutdown();
    }

    private static void verificar(boolean condicao, String motivo) {
        if (!condicao) throw new IllegalStateException(motivo);
    }
}
