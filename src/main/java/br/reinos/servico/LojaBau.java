package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import java.io.File;
import java.io.IOException;
import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.command.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

/**
 * Sistema 3 — Lojas Físicas com Vitrine 3D na Vila (/lojabau):
 *  - Mire num Baú ou Barril com o item que quer vender na mão e use /lojabau <preco> [quantidade].
 *  - O item gira em 3D acima do baú com holograma de preço e dono!
 *  - Visitantes clicam direito no baú para comprar 1 lote instantaneamente (mesmo com o dono offline!).
 *  - O dono abre normalmente para reabastecer ou usa /lojabau remover.
 */
public final class LojaBau implements Listener, CommandExecutor, TabCompleter {

    public static final class Loja {
        public final String chave;
        public final UUID dono;
        public final String nomeDono;
        public final String mundo;
        public final int x, y, z;
        public final ItemStack amostra;
        public final int qtdLote;
        public final double preco;
        public UUID itemDisplayId;
        public UUID textDisplayId;

        public Loja(String chave, UUID dono, String nomeDono, String mundo, int x, int y, int z,
                    ItemStack amostra, int qtdLote, double preco) {
            this.chave = chave;
            this.dono = dono;
            this.nomeDono = nomeDono;
            this.mundo = mundo;
            this.x = x;
            this.y = y;
            this.z = z;
            this.amostra = amostra;
            this.qtdLote = qtdLote;
            this.preco = preco;
        }
    }

    private final ReinosPlugin p;
    private final File arquivo;
    public final Map<String, Loja> lojas = new LinkedHashMap<>();
    private float angulo = 0f;

    public LojaBau(ReinosPlugin p) {
        this.p = p;
        this.arquivo = new File(p.getDataFolder(), "lojasbau.yml");
    }

    public void iniciar() {
        carregar();
        Bukkit.getPluginManager().registerEvents(this, p);
        Bukkit.getScheduler().runTaskTimer(p, this::animar, 10L, 4L);
    }

    private static String key(String m, int x, int y, int z) { return m + "_" + x + "_" + y + "_" + z; }

    private void spawnarVitrine(Loja l) {
        World w = Bukkit.getWorld(l.mundo);
        if (w == null || !w.isChunkLoaded(l.x >> 4, l.z >> 4)) return;
        Location base = new Location(w, l.x + 0.5, l.y + 1.35, l.z + 0.5);
        ItemDisplay id = w.spawn(base, ItemDisplay.class, d -> {
            d.setItemStack(l.amostra.clone());
            d.setTransformation(new Transformation(new Vector3f(0, 0, 0), new AxisAngle4f(), new Vector3f(0.55f, 0.55f, 0.55f), new AxisAngle4f()));
            d.addScoreboardTag("reinos_loja_" + l.chave);
        });
        TextDisplay td = w.spawn(base.clone().add(0, 0.55, 0), TextDisplay.class, d -> {
            d.text(Component.text("🏪 " + l.qtdLote + "× " + l.amostra.getType().name().replace('_', ' ').toLowerCase(Locale.ROOT) + "\n", NamedTextColor.GOLD)
                    .append(Component.text("💰 " + Diplomacia.fmt(l.preco) + " coroas · " + l.nomeDono, NamedTextColor.GREEN)));
            d.setBillboard(Display.Billboard.CENTER);
            d.setShadowed(true);
            d.addScoreboardTag("reinos_loja_" + l.chave);
        });
        l.itemDisplayId = id.getUniqueId();
        l.textDisplayId = td.getUniqueId();
    }

    private void removerVitrine(Loja l) {
        if (l.itemDisplayId != null && Bukkit.getEntity(l.itemDisplayId) != null) Bukkit.getEntity(l.itemDisplayId).remove();
        if (l.textDisplayId != null && Bukkit.getEntity(l.textDisplayId) != null) Bukkit.getEntity(l.textDisplayId).remove();
        World w = Bukkit.getWorld(l.mundo);
        if (w != null && w.isChunkLoaded(l.x >> 4, l.z >> 4)) {
            for (Entity en : w.getNearbyEntities(new Location(w, l.x + 0.5, l.y + 1.4, l.z + 0.5), 2, 3, 2)) {
                if (en.getScoreboardTags().contains("reinos_loja_" + l.chave)) en.remove();
            }
        }
    }

    private void animar() {
        angulo = (angulo + 0.12f) % (float) (Math.PI * 2);
        for (Loja l : lojas.values()) {
            World w = Bukkit.getWorld(l.mundo);
            if (w == null || !w.isChunkLoaded(l.x >> 4, l.z >> 4)) continue;
            Entity en = l.itemDisplayId == null ? null : Bukkit.getEntity(l.itemDisplayId);
            if (!(en instanceof ItemDisplay id) || !id.isValid()) {
                removerVitrine(l);
                spawnarVitrine(l);
                continue;
            }
            id.setTransformation(new Transformation(
                    new Vector3f(0, (float) Math.sin(angulo * 2) * 0.06f, 0),
                    new AxisAngle4f(angulo, 0, 1, 0),
                    new Vector3f(0.55f, 0.55f, 0.55f),
                    new AxisAngle4f()));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void comprarNaVitrine(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Block b = e.getClickedBlock();
        if (b == null) return;
        String k = key(b.getWorld().getName(), b.getX(), b.getY(), b.getZ());
        Loja l = lojas.get(k);
        if (l == null) return;
        Player pl = e.getPlayer();
        if (pl.getUniqueId().equals(l.dono)) return; // dono abre o baú normalmente para reabastecer

        e.setCancelled(true);
        if (!(b.getState() instanceof Container c)) {
            lojas.remove(k);
            removerVitrine(l);
            salvar();
            return;
        }
        Inventory inv = c.getInventory();
        int tem = 0;
        for (ItemStack it : inv.getContents()) if (it != null && it.isSimilar(l.amostra)) tem += it.getAmount();
        if (tem < l.qtdLote) {
            pl.sendMessage(Component.text("🏪 Esta loja de " + l.nomeDono + " está sem estoque no momento!", NamedTextColor.RED));
            return;
        }
        Dados.Jogador comprador = p.armazem.jogador(pl.getUniqueId(), pl.getName());
        if (comprador.coroas + 1e-6 < l.preco) {
            pl.sendMessage(Component.text("Faltam coroas! Preço: " + Diplomacia.fmt(l.preco) + " coroas.", NamedTextColor.RED));
            return;
        }
        // Retira do baú
        int falta = l.qtdLote;
        for (int i = 0; i < inv.getSize() && falta > 0; i++) {
            ItemStack it = inv.getItem(i);
            if (it == null || !it.isSimilar(l.amostra)) continue;
            int tirar = Math.min(falta, it.getAmount());
            if (tirar >= it.getAmount()) inv.setItem(i, null);
            else it.setAmount(it.getAmount() - tirar);
            falta -= tirar;
        }
        comprador.coroas -= l.preco;
        Dados.Jogador donoJ = p.armazem.jogador(l.dono, l.nomeDono);
        donoJ.coroas += l.preco;
        p.armazem.salvar();

        ItemStack entrega = l.amostra.clone();
        entrega.setAmount(l.qtdLote);
        pl.getInventory().addItem(entrega).values().forEach(s -> pl.getWorld().dropItem(pl.getLocation(), s));
        pl.sendMessage(Component.text("🏪 Comprou " + l.qtdLote + "× na barraca de " + l.nomeDono + " por " + Diplomacia.fmt(l.preco) + " coroas!", NamedTextColor.GREEN));
        pl.playSound(pl.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.2f);
        Player donoOn = Bukkit.getPlayer(l.dono);
        if (donoOn != null) {
            donoOn.sendMessage(Component.text("🏪 " + pl.getName() + " comprou na sua Loja de Baú! +" + Diplomacia.fmt(l.preco) + " coroas.", NamedTextColor.GOLD));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void quebrarLoja(BlockBreakEvent e) {
        Block b = e.getBlock();
        String k = key(b.getWorld().getName(), b.getX(), b.getY(), b.getZ());
        Loja l = lojas.get(k);
        if (l == null) return;
        if (!e.getPlayer().getUniqueId().equals(l.dono) && !e.getPlayer().hasPermission("reinos.admin")) {
            e.setCancelled(true);
            e.getPlayer().sendMessage(Component.text("Você não pode quebrar a Loja de Baú de " + l.nomeDono + "!", NamedTextColor.RED));
            return;
        }
        lojas.remove(k);
        removerVitrine(l);
        salvar();
        e.getPlayer().sendMessage(Component.text("🏪 Loja de Baú removida.", NamedTextColor.YELLOW));
    }

    // ------------------------------------------------------------------ persistência

    private void carregar() {
        lojas.clear();
        if (!arquivo.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(arquivo);
        ConfigurationSection sec = y.getConfigurationSection("lojas");
        if (sec == null) return;
        for (String k : sec.getKeys(false)) {
            ConfigurationSection s = sec.getConfigurationSection(k);
            if (s == null) continue;
            try {
                UUID dono = UUID.fromString(s.getString("dono"));
                ItemStack am = s.getItemStack("item");
                if (am == null) continue;
                lojas.put(k, new Loja(k, dono, s.getString("nome", "?"), s.getString("mundo", "world"),
                        s.getInt("x"), s.getInt("y"), s.getInt("z"), am, s.getInt("qtd", 1), s.getDouble("preco", 10.0)));
            } catch (Exception ignored) {}
        }
    }

    private void salvar() {
        YamlConfiguration y = new YamlConfiguration();
        for (Loja l : lojas.values()) {
            String k = "lojas." + l.chave + ".";
            y.set(k + "dono", l.dono.toString());
            y.set(k + "nome", l.nomeDono);
            y.set(k + "mundo", l.mundo);
            y.set(k + "x", l.x);
            y.set(k + "y", l.y);
            y.set(k + "z", l.z);
            y.set(k + "item", l.amostra);
            y.set(k + "qtd", l.qtdLote);
            y.set(k + "preco", l.preco);
        }
        try { y.save(arquivo); } catch (IOException ignored) {}
    }

    // ------------------------------------------------------------------ comando /lojabau

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        if (!(s instanceof Player pl)) { s.sendMessage("Use dentro do jogo."); return true; }
        Block alvo = pl.getTargetBlockExact(6);
        if (alvo == null || !(alvo.getState() instanceof Container)) {
            pl.sendMessage(Component.text("Mire em um Baú ou Barril (até 6 blocos) para configurar sua /lojabau <preco> [qtd]!", NamedTextColor.RED));
            return true;
        }
        String k = key(alvo.getWorld().getName(), alvo.getX(), alvo.getY(), alvo.getZ());
        if (args.length >= 1 && args[0].equalsIgnoreCase("remover")) {
            Loja ex = lojas.get(k);
            if (ex == null || (!pl.getUniqueId().equals(ex.dono) && !pl.hasPermission("reinos.admin"))) {
                pl.sendMessage(Component.text("Nenhuma loja sua neste baú.", NamedTextColor.RED));
                return true;
            }
            lojas.remove(k);
            removerVitrine(ex);
            salvar();
            pl.sendMessage(Component.text("🏪 Loja de Baú removida.", NamedTextColor.YELLOW));
            return true;
        }
        if (args.length == 0) {
            pl.sendMessage(Component.text("Segure o item que deseja vender, mire num baú e use /lojabau <preco> [quantidade] (ou /lojabau remover).", NamedTextColor.GOLD));
            return true;
        }
        double preco;
        try { preco = Double.parseDouble(args[0].replace(',', '.')); } catch (NumberFormatException e) {
            pl.sendMessage(Component.text("Preço inválido. Ex.: /lojabau 25 16", NamedTextColor.RED));
            return true;
        }
        if (preco <= 0 || preco > 1_000_000) { pl.sendMessage(Component.text("Use um preço positivo.", NamedTextColor.RED)); return true; }
        int qtd = 1;
        if (args.length >= 2) {
            try { qtd = Math.max(1, Math.min(64, Integer.parseInt(args[1]))); } catch (NumberFormatException ignored) {}
        }
        ItemStack mao = pl.getInventory().getItemInMainHand();
        if (mao == null || mao.getType().isAir()) {
            pl.sendMessage(Component.text("Segure na mão o item que será vendido neste baú!", NamedTextColor.RED));
            return true;
        }
        if (lojas.containsKey(k)) {
            Loja antiga = lojas.remove(k);
            removerVitrine(antiga);
        }
        ItemStack amostra = mao.clone();
        amostra.setAmount(1);
        Loja nova = new Loja(k, pl.getUniqueId(), pl.getName(), alvo.getWorld().getName(),
                alvo.getX(), alvo.getY(), alvo.getZ(), amostra, qtd, preco);
        lojas.put(k, nova);
        spawnarVitrine(nova);
        salvar();
        pl.sendMessage(Component.text("🏪 Loja 3D criada! Vendendo " + qtd + "× por " + Diplomacia.fmt(preco) + " coroas. Coloque o estoque dentro do baú!", NamedTextColor.GREEN));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String alias, String[] args) {
        return args.length == 1 ? List.of("10", "25", "50", "remover") : (args.length == 2 ? List.of("1", "8", "16", "64") : List.of());
    }
}
