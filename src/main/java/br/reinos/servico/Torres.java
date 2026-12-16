package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import br.reinos.regras.Mundo;
import java.io.File;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

/**
 * Torres de defesa. O soberano compra com o tesouro (/reino torre) e coloca dentro do próprio território.
 * A cada segundo cada torre atira uma flecha no alvo mais perto dentro do alcance: monstros (inclusive os
 * saqueadores das invasões) e jogadores de reinos em guerra com o dono. Limite de torres por nível do reino.
 * As torres ficam em torres.yml. Quebrar a torre (só quem pode mexer no território) a desfaz, sem reembolso.
 */
public final class Torres implements Listener {
    private record Torre(String mundo, int x, int y, int z, String reino) {
        Location topo(World w) { return new Location(w, x + 0.5, y + 1.3, z + 0.5); }
        boolean em(Block b) { return b.getWorld().getName().equals(mundo) && b.getX() == x && b.getY() == y && b.getZ() == z; }
    }

    private final ReinosPlugin p;
    private final NamespacedKey kItem;
    private final File arquivo;
    private final List<Torre> torres = new ArrayList<>();

    public Torres(ReinosPlugin p) {
        this.p = p;
        this.kItem = new NamespacedKey(p, "torre_defesa");
        this.arquivo = new File(p.getDataFolder(), "torres.yml");
        carregar();
        Bukkit.getScheduler().runTaskTimer(p, this::atirar, 40L, 20L);
    }

    private boolean ligado() { return p.getConfig().getBoolean("torres.ativo", true); }
    private Material bloco() {
        Material m = Material.matchMaterial(p.getConfig().getString("torres.bloco", "LODESTONE"));
        return m != null && m.isBlock() ? m : Material.LODESTONE;
    }
    private int limite(Dados.Reino r) { return r.nivel * p.getConfig().getInt("torres.por-nivel", 1); }
    private int quantas(Dados.Reino r) { return (int) torres.stream().filter(t -> t.reino().equals(r.id)).count(); }

    // ================================================================ compra

    /** /reino torre: soberano compra uma torre com o tesouro e recebe o bloco para colocar. */
    public void comprar(Player pl) {
        if (!ligado()) { pl.sendMessage(Component.text("Torres de defesa estão desligadas neste servidor.", NamedTextColor.GRAY)); return; }
        Dados.Reino r = p.armazem.reinoDe(pl.getUniqueId());
        if (r == null || !pl.getUniqueId().equals(r.dono)) { pl.sendMessage(Component.text("Só o soberano compra torres.", NamedTextColor.RED)); return; }
        double custo = p.getConfig().getDouble("torres.custo", 400);
        if (quantas(r) >= limite(r)) {
            pl.sendMessage(Component.text("Limite de " + limite(r) + " torre(s) no nível " + r.nivel + ". Evolua o reino para ter mais.", NamedTextColor.RED));
            return;
        }
        if (r.tesouro < custo) {
            pl.sendMessage(Component.text("A torre custa " + Painel.formatar(custo) + " coroas do tesouro; há " + Painel.formatar(r.tesouro) + ".", NamedTextColor.RED));
            return;
        }
        r.tesouro -= custo;
        pl.getInventory().addItem(item()).values().forEach(sobra -> pl.getWorld().dropItemNaturally(pl.getLocation(), sobra));
        pl.sendMessage(Component.text("Torre comprada por " + Painel.formatar(custo) + " coroas. Coloque o bloco dentro do território.", NamedTextColor.GOLD));
    }

    private ItemStack item() {
        ItemStack it = new ItemStack(bloco());
        ItemMeta m = it.getItemMeta();
        m.displayName(Component.text("Torre de defesa", NamedTextColor.GOLD));
        m.lore(List.of(Component.text("Atira em monstros e em inimigos de guerra.", NamedTextColor.GRAY),
            Component.text("Coloque dentro do território do seu reino.", NamedTextColor.GRAY)));
        m.getPersistentDataContainer().set(kItem, PersistentDataType.BYTE, (byte) 1);
        it.setItemMeta(m);
        return it;
    }

    public void listar(Player pl) {
        Dados.Reino r = p.armazem.reinoDe(pl.getUniqueId());
        if (r == null) { pl.sendMessage(Component.text("Você não tem reino.", NamedTextColor.RED)); return; }
        pl.sendMessage(Component.text("Torres de " + r.nome + ": " + quantas(r) + " de " + limite(r)
            + " · custo " + Painel.formatar(p.getConfig().getDouble("torres.custo", 400)) + " coroas (/reino torre)", NamedTextColor.GOLD));
        for (Torre t : torres) if (t.reino().equals(r.id)) pl.sendMessage(Component.text(" • " + t.x() + ", " + t.y() + ", " + t.z(), NamedTextColor.GRAY));
    }

    // ================================================================ colocar e quebrar

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void colocar(BlockPlaceEvent e) {
        ItemMeta m = e.getItemInHand().getItemMeta();
        if (m == null || !m.getPersistentDataContainer().has(kItem, PersistentDataType.BYTE)) return;
        Player pl = e.getPlayer();
        Dados.Reino meu = p.armazem.reinoDe(pl.getUniqueId());
        Block b = e.getBlockPlaced();
        Dados.Reino aqui = p.reinos.reinoEm(b.getWorld().getName(), b.getX(), b.getZ());
        if (meu == null || aqui != meu) {
            e.setCancelled(true);
            pl.sendActionBar(Component.text("A torre só pode ficar dentro do território do seu reino.", NamedTextColor.RED));
            return;
        }
        torres.add(new Torre(b.getWorld().getName(), b.getX(), b.getY(), b.getZ(), meu.id));
        salvar();
        pl.sendMessage(Component.text("Torre erguida. Ela atira em monstros e em inimigos de guerra a até "
            + p.getConfig().getInt("torres.alcance", 16) + " blocos.", NamedTextColor.GOLD));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void quebrar(BlockBreakEvent e) {
        if (torres.removeIf(t -> t.em(e.getBlock()))) {
            e.setDropItems(false);
            salvar();
            e.getPlayer().sendMessage(Component.text("Torre desfeita.", NamedTextColor.GRAY));
        }
    }

    // ================================================================ tiro

    private void atirar() {
        if (!ligado() || torres.isEmpty()) return;
        double alcance = p.getConfig().getDouble("torres.alcance", 16);
        double dano = p.getConfig().getDouble("torres.dano", 4);
        for (Iterator<Torre> it = torres.iterator(); it.hasNext(); ) {
            Torre t = it.next();
            World w = Bukkit.getWorld(t.mundo());
            if (w == null || !w.isChunkLoaded(t.x() >> 4, t.z() >> 4)) continue;
            Dados.Reino dono = p.armazem.reinos.get(t.reino());
            if (dono == null || w.getBlockAt(t.x(), t.y(), t.z()).getType() != bloco()) {   // reino caiu ou bloco sumiu
                it.remove();
                salvar();
                continue;
            }
            Location topo = t.topo(w);
            LivingEntity alvo = alvo(topo, alcance, dono);
            if (alvo == null) continue;
            Vector dir = alvo.getEyeLocation().subtract(0, 0.4, 0).toVector().subtract(topo.toVector());
            double dist = dir.length();
            dir.normalize();
            Arrow a = w.spawnArrow(topo.clone().add(dir.clone().multiply(0.8)), dir.add(new Vector(0, dist * 0.004, 0)), 2.4f, 1.5f);
            a.setDamage(dano);
            a.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
            a.getPersistentDataContainer().set(kItem, PersistentDataType.STRING, dono.id);
            w.playSound(topo, Sound.ENTITY_ARROW_SHOOT, 0.6f, 0.8f);
            w.spawnParticle(Particle.CRIT, topo, 4, 0.2, 0.2, 0.2, 0.05);
        }
    }

    private LivingEntity alvo(Location topo, double alcance, Dados.Reino dono) {
        LivingEntity melhor = null;
        double md = alcance * alcance;
        for (Entity e : topo.getWorld().getNearbyEntities(topo, alcance, alcance, alcance)) {
            if (!(e instanceof LivingEntity v) || v.isDead()) continue;
            if (!inimigo(v, dono)) continue;
            double d = v.getLocation().distanceSquared(topo);
            if (d < md && v.hasLineOfSight(topo.clone())) { md = d; melhor = v; }
        }
        return melhor;
    }

    private boolean inimigo(LivingEntity v, Dados.Reino dono) {
        if (v instanceof Monster) return true;
        if (v instanceof Player pl) {
            if (pl.getGameMode() == GameMode.CREATIVE || pl.getGameMode() == GameMode.SPECTATOR) return false;
            Dados.Reino r = p.armazem.reinoDe(pl.getUniqueId());
            return r != null && r != dono && p.armazem.relacao(dono.id, r.id) == Mundo.Relacao.GUERRA;
        }
        return false;
    }

    // ================================================================ arquivo

    private void carregar() {
        YamlConfiguration y = YamlConfiguration.loadConfiguration(arquivo);
        for (String s : y.getStringList("torres")) {
            String[] c = s.split(";");
            if (c.length != 5) continue;
            try { torres.add(new Torre(c[0], Integer.parseInt(c[1]), Integer.parseInt(c[2]), Integer.parseInt(c[3]), c[4])); }
            catch (NumberFormatException ignorada) { p.getLogger().warning("torres.yml: linha inválida " + s); }
        }
    }

    private void salvar() {
        YamlConfiguration y = new YamlConfiguration();
        List<String> l = new ArrayList<>();
        for (Torre t : torres) l.add(t.mundo() + ";" + t.x() + ";" + t.y() + ";" + t.z() + ";" + t.reino());
        y.set("torres", l);
        try { y.save(arquivo); } catch (Exception ex) { p.getLogger().warning("Não salvou torres.yml: " + ex.getMessage()); }
    }
}
