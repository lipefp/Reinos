package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.menu.Menus;
import br.reinos.modelo.Dados;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import java.io.File;
import java.io.IOException;
import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.command.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Sistema de Relíquias Únicas do Servidor (Artefatos 1-de-1 que mudam de dono!).
 *  - Existem apenas 4 Relíquias Lendárias em todo o servidor (1 exemplar de cada!):
 *      1) Coroa do Eclipse        — Imunidade solar, Visão Noturna e +15% dano noturno.
 *      2) Cálice de Sangue Eterno — Roubo de vida (+2 HP / 4s), Regeneração I e -50% consumo de sangue!
 *      3) Orbe das Marés          — Poder do Conduto, Graça do Golfinho e +20% dano na água/chuva.
 *      4) Martelo Primordial      — Pressa II constante, +2 corações (Absorção) e +12% dano corpo a corpo.
 *  - /reliquias mostra quem detém cada relíquia, de qual reino é e a região aproximada!
 *  - Se o portador morrer em PvP, o assassino conquista a relíquia; se ficar 5 dias offline, ela volta a ficar disponível!
 */
public final class Reliquias implements Listener, CommandExecutor, TabCompleter {

    public enum TipoReliquia {
        COROA_ECLIPSE("coroa_eclipse", "Coroa do Eclipse", "🌑", Material.NETHERITE_HELMET,
                "Imunidade solar total, Visão Noturna e +15% de dano à noite/eclipse."),
        CALICE_SANGUE("calice_sangue", "Cálice de Sangue Eterno", "🩸", Material.TOTEM_OF_UNDYING,
                "Roubo de vida (+2 HP / 4s), Regeneração I e -50% gasto de sangue (Vampiros)!"),
        ORBE_MARES("orbe_mares", "Orbe das Marés", "🌊", Material.HEART_OF_THE_SEA,
                "Poder do Conduto, Graça do Golfinho e +20% de dano na água ou chuva."),
        MARTELO_PRIMORDIAL("martelo_primordial", "Martelo Primordial", "🔨", Material.MACE,
                "Pressa II constante, Resistência I e +12% de dano corpo a corpo.");

        public final String chave;
        public final String nome;
        public final String iconeTxt;
        public final Material material;
        public final String efeito;

        TipoReliquia(String chave, String nome, String iconeTxt, Material material, String efeito) {
            this.chave = chave;
            this.nome = nome;
            this.iconeTxt = iconeTxt;
            this.material = material;
            this.efeito = efeito;
        }

        public static TipoReliquia porChave(String s) {
            if (s == null) return null;
            for (TipoReliquia t : values()) if (t.chave.equalsIgnoreCase(s) || t.name().equalsIgnoreCase(s)) return t;
            return null;
        }
    }

    public static final class Registro {
        public UUID portador;
        public String nomePortador;
        public long vistoEm;
    }

    private static final class HolderMenu implements InventoryHolder {
        Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    private static final long EXPIRA_INATIVO_MS = 5L * 24L * 3600_000L;
    private final ReinosPlugin p;
    public final NamespacedKey kReliquia;
    private final File arquivo;
    public final EnumMap<TipoReliquia, Registro> registros = new EnumMap<>(TipoReliquia.class);
    private final Map<UUID, Long> cdCalice = new HashMap<>();

    public Reliquias(ReinosPlugin p) {
        this.p = p;
        this.kReliquia = new NamespacedKey(p, "reliquia_unica");
        this.arquivo = new File(p.getDataFolder(), "reliquias.yml");
    }

    public void iniciar() {
        carregar();
        Bukkit.getPluginManager().registerEvents(this, p);
        Bukkit.getScheduler().runTaskTimer(p, this::tique, 40L, 40L);
    }

    public ItemStack criarItem(TipoReliquia t) {
        ItemStack it = new ItemStack(t.material);
        it.setData(DataComponentTypes.ITEM_NAME, Component.text("👑 " + t.iconeTxt + " " + t.nome, NamedTextColor.GOLD, TextDecoration.BOLD));
        it.setData(DataComponentTypes.LORE, ItemLore.lore(List.of(
                Component.text("RELÍQUIA ÚNICA 1-DE-1 DO SERVIDOR", NamedTextColor.LIGHT_PURPLE).decoration(TextDecoration.ITALIC, false),
                Component.text(t.efeito, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                Component.text("Mantenha no inventário para ativar seu poder!", NamedTextColor.AQUA).decoration(TextDecoration.ITALIC, false),
                Component.text("Atenção: pode ser tomada em PvP e aparece em /reliquias.", NamedTextColor.RED).decoration(TextDecoration.ITALIC, false)
        )));
        it.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        it.editMeta(m -> m.getPersistentDataContainer().set(kReliquia, PersistentDataType.STRING, t.chave));
        return it;
    }

    public TipoReliquia deItem(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return null;
        return TipoReliquia.porChave(it.getItemMeta().getPersistentDataContainer().get(kReliquia, PersistentDataType.STRING));
    }

    public boolean jogadorPossui(Player pl, TipoReliquia t) {
        Registro r = registros.get(t);
        if (r == null || !pl.getUniqueId().equals(r.portador)) return false;
        for (ItemStack it : pl.getInventory().getContents()) {
            if (deItem(it) == t) return true;
        }
        return false;
    }

    public void atribuir(Player pl, TipoReliquia t) {
        Registro r = registros.computeIfAbsent(t, k -> new Registro());
        r.portador = pl.getUniqueId();
        r.nomePortador = pl.getName();
        r.vistoEm = System.currentTimeMillis();
        // Remove exemplares antigos de outros jogadores online
        for (Player outro : Bukkit.getOnlinePlayers()) {
            if (!outro.equals(pl)) removerDoInventario(outro, t);
        }
        if (!jogadorPossui(pl, t)) {
            pl.getInventory().addItem(criarItem(t)).values().forEach(s -> pl.getWorld().dropItem(pl.getLocation(), s));
        }
        salvar();
        Bukkit.broadcast(Component.text("👑 " + pl.getName() + " agora detém a Relíquia Única: "
                + t.iconeTxt + " " + t.nome + "! (/reliquias)", NamedTextColor.GOLD));
    }

    private void removerDoInventario(Player pl, TipoReliquia t) {
        ItemStack[] cts = pl.getInventory().getContents();
        for (int i = 0; i < cts.length; i++) {
            if (deItem(cts[i]) == t) pl.getInventory().setItem(i, null);
        }
    }

    /** Chamado quando um Chefe Mundial morre: se houver alguma Relíquia sem dono, sorteia e concede! */
    public TipoReliquia tentarConcederLivre(Player heroi) {
        if (heroi == null) return null;
        List<TipoReliquia> livres = new ArrayList<>();
        for (TipoReliquia t : TipoReliquia.values()) {
            Registro r = registros.get(t);
            if (r == null || r.portador == null) livres.add(t);
        }
        if (livres.isEmpty()) return null;
        TipoReliquia escolhida = livres.get(new Random().nextInt(livres.size()));
        atribuir(heroi, escolhida);
        return escolhida;
    }

    private void tique() {
        long agora = System.currentTimeMillis();
        for (TipoReliquia t : TipoReliquia.values()) {
            Registro r = registros.get(t);
            if (r == null || r.portador == null) continue;
            Player dono = Bukkit.getPlayer(r.portador);
            if (dono != null) {
                r.vistoEm = agora;
                r.nomePortador = dono.getName();
                if (jogadorPossui(dono, t)) aplicarAura(dono, t);
            } else if (agora - r.vistoEm > EXPIRA_INATIVO_MS) {
                r.portador = null;
                r.nomePortador = null;
                salvar();
                Bukkit.broadcast(Component.text("👑 A Relíquia " + t.iconeTxt + " " + t.nome
                        + " retornou ao mundo (portador inativo)! Derrote um Chefe Mundial para conquistá-la!", NamedTextColor.GOLD));
            }
        }
        // Anti-duplicação
        for (Player pl : Bukkit.getOnlinePlayers()) {
            for (ItemStack it : pl.getInventory().getContents()) {
                TipoReliquia t = deItem(it);
                if (t == null) continue;
                Registro r = registros.get(t);
                if (r == null || !pl.getUniqueId().equals(r.portador)) {
                    removerDoInventario(pl, t);
                }
            }
        }
    }

    private void aplicarAura(Player pl, TipoReliquia t) {
        switch (t) {
            case COROA_ECLIPSE -> {
                pl.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 300, 0, true, false, false));
                if (pl.getFireTicks() > 0 && pl.getLocation().getBlock().getLightFromSky() >= 14) pl.setFireTicks(0);
            }
            case CALICE_SANGUE -> pl.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 80, 0, true, false, false));
            case ORBE_MARES -> {
                pl.addPotionEffect(new PotionEffect(PotionEffectType.CONDUIT_POWER, 80, 0, true, false, false));
                if (pl.isInWater()) pl.addPotionEffect(new PotionEffect(PotionEffectType.DOLPHINS_GRACE, 80, 0, true, false, false));
            }
            case MARTELO_PRIMORDIAL -> {
                pl.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 80, 1, true, false, false));
                pl.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 80, 0, true, false, false));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void combateReliquia(EntityDamageByEntityEvent e) {
        Player atk = e.getDamager() instanceof Player pl ? pl
                : e.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player pl ? pl : null;
        if (atk == null) return;
        double mult = 1.0;
        if (jogadorPossui(atk, TipoReliquia.COROA_ECLIPSE)
                && (Racas.noite(atk) || (p.climaLocal != null && p.climaLocal.emNoiteLocal(atk.getLocation())))) {
            mult += 0.15;
        }
        if (jogadorPossui(atk, TipoReliquia.ORBE_MARES) && (atk.isInWater() || atk.getWorld().hasStorm())) {
            mult += 0.20;
        }
        if (jogadorPossui(atk, TipoReliquia.MARTELO_PRIMORDIAL) && e.getDamager() instanceof Player) {
            mult += 0.12;
        }
        if (mult > 1.0) e.setDamage(e.getDamage() * mult);

        if (jogadorPossui(atk, TipoReliquia.CALICE_SANGUE)) {
            long agora = System.currentTimeMillis();
            if (agora - cdCalice.getOrDefault(atk.getUniqueId(), 0L) >= 4000L) {
                cdCalice.put(atk.getUniqueId(), agora);
                var max = atk.getAttribute(Attribute.MAX_HEALTH);
                if (max != null) atk.setHealth(Math.min(max.getValue(), atk.getHealth() + 2.0));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void mortePortador(PlayerDeathEvent e) {
        Player vit = e.getEntity();
        Player killer = vit.getKiller();
        for (TipoReliquia t : TipoReliquia.values()) {
            Registro r = registros.get(t);
            if (r == null || !vit.getUniqueId().equals(r.portador)) continue;
            e.getDrops().removeIf(it -> deItem(it) == t);
            if (killer != null && !killer.equals(vit)) {
                atribuir(killer, t);
            } else {
                r.portador = null;
                r.nomePortador = null;
                salvar();
                Bukkit.broadcast(Component.text("👑 " + vit.getName() + " perdeu a Relíquia " + t.nome
                        + "! Ela voltou para os Chefes Mundiais!", NamedTextColor.GOLD));
            }
        }
    }

    // ------------------------------------------------------------------ persistência

    private void carregar() {
        registros.clear();
        if (!arquivo.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(arquivo);
        ConfigurationSection sec = y.getConfigurationSection("reliquias");
        if (sec == null) return;
        for (String k : sec.getKeys(false)) {
            TipoReliquia t = TipoReliquia.porChave(k);
            if (t == null) continue;
            Registro r = new Registro();
            String u = sec.getString(k + ".portador");
            if (u != null && !u.isBlank()) {
                try { r.portador = UUID.fromString(u); } catch (Exception ignored) {}
            }
            r.nomePortador = sec.getString(k + ".nome", null);
            r.vistoEm = sec.getLong(k + ".vistoEm", System.currentTimeMillis());
            registros.put(t, r);
        }
    }

    public void salvar() {
        YamlConfiguration y = new YamlConfiguration();
        for (var e : registros.entrySet()) {
            String k = "reliquias." + e.getKey().chave + ".";
            y.set(k + "portador", e.getValue().portador == null ? null : e.getValue().portador.toString());
            y.set(k + "nome", e.getValue().nomePortador);
            y.set(k + "vistoEm", e.getValue().vistoEm);
        }
        try { y.save(arquivo); } catch (IOException ignored) {}
    }

    // ------------------------------------------------------------------ GUI /reliquias

    public void abrir(Player pl) {
        HolderMenu h = new HolderMenu();
        Inventory inv = Bukkit.createInventory(h, 27, Menus.titulo(Menus.TALENTOS, "Relíquias Únicas (1-de-1)"));
        h.inv = inv;
        int[] slots = {10, 12, 14, 16};
        TipoReliquia[] vals = TipoReliquia.values();
        for (int i = 0; i < vals.length; i++) {
            TipoReliquia t = vals[i];
            Registro r = registros.get(t);
            List<String> lore = new ArrayList<>();
            lore.add(t.efeito);
            lore.add("");
            if (r == null || r.portador == null) {
                lore.add("Status: ✦ LIVRE NO MUNDO!");
                lore.add("Derrote um Chefe Mundial (/chefe) para conquistar!");
            } else {
                Player on = Bukkit.getPlayer(r.portador);
                Dados.Reino rk = p.armazem.reinoDe(r.portador);
                lore.add("Portador: " + (r.nomePortador == null ? "?" : r.nomePortador) + (on != null ? " (ONLINE)" : " (offline)"));
                lore.add("Reino: " + (rk == null ? "Sem reino" : rk.nome));
                if (on != null) {
                    int rx = (on.getLocation().getBlockX() / 100) * 100;
                    int rz = (on.getLocation().getBlockZ() / 100) * 100;
                    lore.add("Região aproximada: ~" + rx + ", ~" + rz + " (" + on.getWorld().getName() + ")");
                }
            }
            ItemStack it = new ItemStack(t.material);
            it.setData(DataComponentTypes.ITEM_NAME, Component.text("👑 " + t.iconeTxt + " " + t.nome, NamedTextColor.GOLD));
            it.setData(DataComponentTypes.LORE, ItemLore.lore(lore.stream()
                    .map(s -> Component.text(s, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)).toList()));
            it.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
            inv.setItem(slots[i], it);
        }
        pl.openInventory(inv);
    }

    @EventHandler public void clicar(InventoryClickEvent e) { if (e.getView().getTopInventory().getHolder() instanceof HolderMenu) e.setCancelled(true); }
    @EventHandler public void arrastar(InventoryDragEvent e) { if (e.getView().getTopInventory().getHolder() instanceof HolderMenu) e.setCancelled(true); }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        if (args.length >= 3 && args[0].equalsIgnoreCase("dar") && s.hasPermission("reinos.admin")) {
            Player alvo = Bukkit.getPlayerExact(args[1]);
            TipoReliquia t = TipoReliquia.porChave(args[2]);
            if (alvo == null || t == null) {
                s.sendMessage(Component.text("Use: /reliquias dar <jogador> <coroa_eclipse|calice_sangue|orbe_mares|martelo_primordial>", NamedTextColor.RED));
                return true;
            }
            atribuir(alvo, t);
            return true;
        }
        if (args.length >= 2 && args[0].equalsIgnoreCase("resetar") && s.hasPermission("reinos.admin")) {
            TipoReliquia t = TipoReliquia.porChave(args[1]);
            if (t != null) {
                registros.remove(t);
                for (Player on : Bukkit.getOnlinePlayers()) removerDoInventario(on, t);
                salvar();
                s.sendMessage(Component.text("Relíquia " + t.nome + " resetada para o mundo.", NamedTextColor.YELLOW));
            }
            return true;
        }
        if (s instanceof Player pl) abrir(pl);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String alias, String[] args) {
        if (!s.hasPermission("reinos.admin")) return List.of();
        if (args.length == 1) return List.of("dar", "resetar");
        if (args.length == 2 && args[0].equalsIgnoreCase("dar")) return Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
        if (args.length == 2 && args[0].equalsIgnoreCase("resetar")) return Arrays.stream(TipoReliquia.values()).map(t -> t.chave).toList();
        if (args.length == 3 && args[0].equalsIgnoreCase("dar")) return Arrays.stream(TipoReliquia.values()).map(t -> t.chave).toList();
        return List.of();
    }
}
