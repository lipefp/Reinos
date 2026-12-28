package br.reinos.colonia;

import br.reinos.ReinosPlugin;
import io.papermc.paper.datacomponent.DataComponentTypes;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.key.Key;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Lectern;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

/**
 * Piloto da Renaissance A07: mostra a função e o nível de cada construção em cima do atril dela.
 * Só desenha. O registro continua em HutsJogo, e o clique continua no atril, porque ItemDisplay não recebe clique.
 */
public final class SimbolosHuts {
    public static final String CHAVE = "interface.marcadores-huts";
    private static final long INTERVALO = 40L;

    private final ReinosPlugin plugin;
    private final HutsJogo jogo;
    private final NamespacedKey chave;
    private final Map<String, UUID> visiveis = new HashMap<>();

    public SimbolosHuts(ReinosPlugin plugin, HutsJogo jogo) {
        this.plugin = plugin;
        this.jogo = jogo;
        this.chave = new NamespacedKey(plugin, "simbolo_hut");
        Bukkit.getScheduler().runTaskTimer(plugin, this::atualizar, INTERVALO, INTERVALO);
    }

    public static String modelo(Hut hut) {
        return "huts/hut_" + hut.tipo().name().toLowerCase(Locale.ROOT) + "_" + hut.nivel();
    }

    /** Sem o pack deste JAR no cliente o modelo não existe: nesse caso fica só o atril, como hoje. */
    private boolean ligado() {
        return plugin.getConfig().getBoolean(CHAVE, false) && plugin.servidorPack != null && plugin.servidorPack.renaissance();
    }

    public void atualizar() {
        if (!ligado()) {
            limpar();
            return;
        }
        Set<String> mantidos = new HashSet<>();
        for (var reino : List.copyOf(plugin.armazem.reinos.values())) {
            for (Hut hut : jogo.listar(reino)) {
                if (mostrar(hut)) mantidos.add(hut.id());
            }
        }
        for (String id : List.copyOf(visiveis.keySet())) if (!mantidos.contains(id)) remover(id);
    }

    private boolean mostrar(Hut hut) {
        World mundo = Bukkit.getWorld(hut.mundo());
        if (mundo == null || !mundo.isChunkLoaded(hut.x() >> 4, hut.z() >> 4)) return false;
        Block bloco = mundo.getBlockAt(hut.x(), hut.y(), hut.z());
        if (!(bloco.getBlockData() instanceof Lectern atril)) return false;
        float giro = giro(atril.getFacing());
        Key modelo = Key.key("reinos", modelo(hut));
        UUID atual = visiveis.get(hut.id());
        if (atual != null && Bukkit.getEntity(atual) instanceof ItemDisplay d && d.isValid()) {
            if (!modelo.equals(d.getItemStack().getData(DataComponentTypes.ITEM_MODEL))) d.setItemStack(item(modelo));
            if (d.getYaw() != giro) d.setRotation(giro, 0);
            return true;
        }
        var centro = bloco.getLocation().add(0.5, 0.5, 0.5);
        ItemDisplay novo = mundo.spawn(centro, ItemDisplay.class, d -> {
            d.setItemStack(item(modelo));
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            // O cliente mostra o item de costas; meia-volta, como nos móveis do Mundo.
            d.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f((float) Math.PI, 0, 1, 0), new Vector3f(1, 1, 1), new AxisAngle4f()));
            d.setRotation(giro, 0);
            d.setPersistent(false);
            d.getPersistentDataContainer().set(chave, PersistentDataType.STRING, hut.id());
        });
        visiveis.put(hut.id(), novo.getUniqueId());
        return true;
    }

    private static ItemStack item(Key modelo) {
        ItemStack item = new ItemStack(Material.PAPER);
        item.setData(DataComponentTypes.ITEM_MODEL, modelo);
        return item;
    }

    /** O atril tem a frente em getFacing(); o modelo tem a frente no sul. */
    static float giro(BlockFace frente) {
        return switch (frente) {
            case WEST -> 90;
            case NORTH -> -180;
            case EAST -> -90;
            default -> 0;
        };
    }

    private void remover(String id) {
        UUID visual = visiveis.remove(id);
        if (visual != null && Bukkit.getEntity(visual) instanceof ItemDisplay d) d.remove();
    }

    public void limpar() {
        for (String id : List.copyOf(visiveis.keySet())) remover(id);
    }
}
