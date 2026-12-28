import java.lang.reflect.Method;
import java.util.*;
import java.util.stream.Collectors;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import io.papermc.paper.datacomponent.DataComponentTypes;

/** Coloca cada peça da decoração A07 num Paper de verdade e confere depois do reinício. A aparência só se vê num cliente. */
public final class DecoracaoHomologacao extends JavaPlugin {
    @Override public void onEnable() { Bukkit.getScheduler().runTaskLater(this, this::rodar, 60); }

    private static void exigir(boolean ok, String erro) { if (!ok) throw new IllegalStateException(erro); }

    @SuppressWarnings("unchecked")
    private void rodar() {
        try {
            Object mundoPlugin = Bukkit.getPluginManager().getPlugin("ReinosMundo");
            Class<?> c = mundoPlugin.getClass();
            Object catalogo = c.getField("catalogo").get(mundoPlugin), itens = c.getField("itens").get(mundoPlugin), moveis = c.getField("moveis").get(mundoPlugin);
            var todos = (Map<String, Object>)catalogo.getClass().getField("itens").get(catalogo);
            List<String> ids = todos.entrySet().stream().filter(e -> e.getValue().toString().contains("\"colecao\":\"A07\"")).map(Map.Entry::getKey).sorted().toList();
            exigir(ids.size() == 30, "peças no catálogo: " + ids.size());
            World w = Bukkit.getWorlds().getFirst();
            for (int x = 0; x <= 8; x++) w.getChunkAt(x, 0).addPluginChunkTicket(this);
            boolean segunda = "reinicio".equals(System.getProperty("sonda.fase"));
            Method criar = itens.getClass().getMethod("criar", String.class, int.class);
            Method colocar = Arrays.stream(moveis.getClass().getDeclaredMethods()).filter(m -> m.getName().equals("colocar")).findFirst().orElseThrow();
            colocar.setAccessible(true);
            float[] giros = {0, 90, 180, 270};
            for (int i = 0; i < ids.size(); i++) {
                ItemStack it = (ItemStack)criar.invoke(itens, ids.get(i), 1);
                exigir(it.getData(DataComponentTypes.ITEM_MODEL).asString().equals("reinos_mundo:" + ids.get(i)), "item " + ids.get(i));
                if (!segunda) colocar.invoke(moveis, w.getBlockAt(2 + i * 4, 120, 8), ids.get(i), todos.get(ids.get(i)), giros[i % 4]);
            }
            Bukkit.getScheduler().runTaskLater(this, () -> conferir(w, ids, giros, segunda), 40);
        } catch (Throwable e) { falhar(e); }
    }

    private void conferir(World w, List<String> ids, float[] giros, boolean segunda) {
        try {
            for (int i = 0; i < ids.size(); i++) {
                Block b = w.getBlockAt(2 + i * 4, 120, 8);
                var perto = w.getNearbyEntities(b.getLocation().add(.5, .5, .5), .9, .9, .9);
                var d = perto.stream().filter(ItemDisplay.class::isInstance).map(ItemDisplay.class::cast).toList();
                exigir(d.size() == 1 && perto.stream().filter(Interaction.class::isInstance).count() == 1, ids.get(i) + " com " + perto.size() + " entidades");
                exigir(d.getFirst().getItemStack().getData(DataComponentTypes.ITEM_MODEL).asString().equals("reinos_mundo:movel/" + ids.get(i)), "modelo de " + ids.get(i));
                float dif = Math.abs(d.getFirst().getYaw() - giros[i % 4]) % 360;
                exigir(Math.min(dif, 360 - dif) < 1, "giro de " + ids.get(i) + ": " + d.getFirst().getYaw());
            }
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "mundo verificar");
            getLogger().info("DECORACAO PASS " + (segunda ? "reinicio" : "novo") + " " + ids.stream().map(s -> s.split("_")[0]).collect(Collectors.groupingBy(s -> s, TreeMap::new, Collectors.counting())));
            w.save();
            Bukkit.shutdown();
        } catch (Throwable e) { falhar(e); }
    }

    private void falhar(Throwable e) {
        getLogger().log(java.util.logging.Level.SEVERE, "DECORACAO FAIL", e);
        Bukkit.shutdown();
    }
}
