package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.menu.Menus;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;

/**
 * Sistema 5 — Runas & Encantamentos Próprios do REINOS.
 *  - 6 Pedras Rúnicas raras (dropam em Chefes Mundiais, Postos Avançados e mineração profunda Y < 0):
 *      1) VAMPIRISMO        (Espadas/Machados/Tridentes) — cura 1,5 HP a cada golpe (recarga 3s)
 *      2) COLHEITA_AREA     (Enxadas)                    — colhe e replanta área 3x3 de plantações maduras!
 *      3) PASSOS_SILENCIOSOS(Botas)                      — -35% dano de queda e velocidade extra agachado
 *      4) ESCUDO_SOLAR      (Elmos)                      — reduz queimadura e fraqueza solar para raças noturnas
 *      5) IMA_ITENS         (Peitorais/Picaretas)        — puxa itens dropados num raio de 6 blocos
 *      6) TROVAO            (Armas/Arcos/Bestas)         — 18% de chance de raio visual + 3 de dano extra (recarga 6s)
 *  - Forja real na Bigorna: item compatível (slot 0) + Pedra Rúnica (slot 1) = item imbuído (custa 8 níveis XP, máx. 2 runas).
 */
public final class Runas implements Listener, CommandExecutor, TabCompleter {

    public enum TipoRuna {
        VAMPIRISMO("vampirismo", "Runa de Vampirismo", "🩸", Material.REDSTONE,
                "Espadas, Machados ou Tridentes", "Cura 1,5 HP a cada golpe (recarga 3s)."),
        COLHEITA_AREA("colheita_area", "Runa da Colheita", "🌾", Material.WHEAT,
                "Enxadas", "Colhe e replanta automaticamente uma área 3x3 de plantações maduras."),
        PASSOS_SILENCIOSOS("passos_silenciosos", "Runa dos Passos Silenciosos", "🐾", Material.PHANTOM_MEMBRANE,
                "Botas", "-35% de dano de queda e passos furtivos mais ágeis."),
        ESCUDO_SOLAR("escudo_solar", "Runa do Escudo Solar", "☀", Material.GOLD_INGOT,
                "Elmos", "Protege raças noturnas contra o sol forte do Verão e reduz fogo solar."),
        IMA_ITENS("ima_itens", "Runa do Ímã", "🧲", Material.AMETHYST_SHARD,
                "Peitorais ou Picaretas", "Puxa automaticamente itens dropados num raio de 6 blocos."),
        TROVAO("trovao", "Runa do Trovão", "⚡", Material.LIGHTNING_ROD,
                "Espadas, Machados, Arcos, Bestas ou Tridentes", "18% de chance de invocar um raio (+3 dano, recarga 6s).");

        public final String chave;
        public final String nome;
        public final String iconeTxt;
        public final Material materialPedra;
        public final String alvoTexto;
        public final String efeitoTexto;

        TipoRuna(String chave, String nome, String iconeTxt, Material materialPedra, String alvoTexto, String efeitoTexto) {
            this.chave = chave;
            this.nome = nome;
            this.iconeTxt = iconeTxt;
            this.materialPedra = materialPedra;
            this.alvoTexto = alvoTexto;
            this.efeitoTexto = efeitoTexto;
        }

        public static TipoRuna porChave(String s) {
            if (s == null) return null;
            for (TipoRuna t : values()) {
                if (t.chave.equalsIgnoreCase(s) || t.name().equalsIgnoreCase(s)) return t;
            }
            return null;
        }
    }

    private static final class HolderGuia implements InventoryHolder {
        Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    private final ReinosPlugin p;
    public final NamespacedKey kPedra;
    public final NamespacedKey kRunas;
    private final Map<UUID, Long> cdVamp = new HashMap<>();
    private final Map<UUID, Long> cdTrovao = new HashMap<>();
    private final Set<UUID> colhendoArea = new HashSet<>();

    public Runas(ReinosPlugin p) {
        this.p = p;
        this.kPedra = new NamespacedKey(p, "pedra_runica");
        this.kRunas = new NamespacedKey(p, "runas_aplicadas");
    }

    public void iniciar() {
        Bukkit.getPluginManager().registerEvents(this, p);
        Bukkit.getScheduler().runTaskTimer(p, this::tiquePassivas, 20L, 12L);
    }

    public ItemStack criarPedra(TipoRuna tipo) {
        ItemStack it = new ItemStack(tipo.materialPedra);
        it.setData(DataComponentTypes.ITEM_NAME, Component.text("✦ Pedra Rúnica: " + tipo.nome, NamedTextColor.LIGHT_PURPLE));
        List<Component> lore = List.of(
                Component.text(tipo.iconeTxt + " " + tipo.efeitoTexto, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                Component.text("Aplicável em: " + tipo.alvoTexto, NamedTextColor.AQUA).decoration(TextDecoration.ITALIC, false),
                Component.text("Combine na Bigorna (8 níveis XP)!", NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false)
        );
        it.setData(DataComponentTypes.LORE, ItemLore.lore(lore));
        it.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        it.editMeta(m -> m.getPersistentDataContainer().set(kPedra, PersistentDataType.STRING, tipo.chave));
        return it;
    }

    public ItemStack criarPedraAleatoria() {
        TipoRuna[] vals = TipoRuna.values();
        return criarPedra(vals[ThreadLocalRandom.current().nextInt(vals.length)]);
    }

    public TipoRuna pedraDe(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return null;
        return TipoRuna.porChave(it.getItemMeta().getPersistentDataContainer().get(kPedra, PersistentDataType.STRING));
    }

    public Set<TipoRuna> runasDoItem(ItemStack it) {
        EnumSet<TipoRuna> set = EnumSet.noneOf(TipoRuna.class);
        if (it == null || !it.hasItemMeta()) return set;
        String raw = it.getItemMeta().getPersistentDataContainer().get(kRunas, PersistentDataType.STRING);
        if (raw == null || raw.isBlank()) return set;
        for (String s : raw.split(",")) {
            TipoRuna t = TipoRuna.porChave(s.trim());
            if (t != null) set.add(t);
        }
        return set;
    }

    public boolean temRunaArmadura(Player pl, TipoRuna tipo) {
        for (ItemStack armor : pl.getInventory().getArmorContents()) {
            if (runasDoItem(armor).contains(tipo)) return true;
        }
        return false;
    }

    public static boolean compativel(Material mat, TipoRuna tipo) {
        if (mat == null || tipo == null) return false;
        String n = mat.name();
        return switch (tipo) {
            case VAMPIRISMO -> n.endsWith("_SWORD") || n.endsWith("_AXE") || mat == Material.TRIDENT || mat == Material.MACE;
            case COLHEITA_AREA -> n.endsWith("_HOE");
            case PASSOS_SILENCIOSOS -> n.endsWith("_BOOTS");
            case ESCUDO_SOLAR -> n.endsWith("_HELMET") || mat == Material.TURTLE_HELMET;
            case IMA_ITENS -> n.endsWith("_CHESTPLATE") || n.endsWith("_PICKAXE");
            case TROVAO -> n.endsWith("_SWORD") || n.endsWith("_AXE") || mat == Material.BOW || mat == Material.CROSSBOW || mat == Material.TRIDENT;
        };
    }

    public ItemStack aplicarRuna(ItemStack base, TipoRuna tipo) {
        if (base == null || base.getType().isAir() || !compativel(base.getType(), tipo)) return null;
        Set<TipoRuna> atuais = runasDoItem(base);
        if (atuais.contains(tipo) || atuais.size() >= 2) return null;
        ItemStack res = base.clone();
        res.setAmount(1);
        atuais.add(tipo);
        String serial = String.join(",", atuais.stream().map(t -> t.chave).toList());
        res.editMeta(m -> {
            m.getPersistentDataContainer().set(kRunas, PersistentDataType.STRING, serial);
            List<Component> lore = m.lore() == null ? new ArrayList<>() : new ArrayList<>(m.lore());
            lore.add(Component.text("✦ " + tipo.iconeTxt + " " + tipo.nome, NamedTextColor.LIGHT_PURPLE).decoration(TextDecoration.ITALIC, false));
            m.lore(lore);
        });
        return res;
    }

    // ------------------------------------------------------------------ Bigorna (Anvil Forging)

    @EventHandler(priority = EventPriority.HIGH)
    public void prepararBigorna(PrepareAnvilEvent e) {
        AnvilInventory inv = e.getInventory();
        ItemStack base = inv.getFirstItem();
        ItemStack sac = inv.getSecondItem();
        if (base == null || sac == null) return;
        TipoRuna tipo = pedraDe(sac);
        if (tipo == null) return;
        ItemStack resultado = aplicarRuna(base, tipo);
        if (resultado == null) return;
        e.setResult(resultado);
        e.getView().setRepairCost(8);
    }

    // ------------------------------------------------------------------ Drop raro na mineração profunda (Y < 0)

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void quebrarBloco(BlockBreakEvent e) {
        Player pl = e.getPlayer();
        if (pl.getGameMode() != GameMode.SURVIVAL) return;
        Block b = e.getBlock();

        // 1. Drop raro de Pedra Rúnica ao minerar minérios de Deepslate abaixo de Y=0 (1,2%)
        String bn = b.getType().name();
        if (b.getY() < 0 && bn.startsWith("DEEPSLATE_") && bn.endsWith("_ORE")) {
            if (ThreadLocalRandom.current().nextDouble() < 0.012) {
                b.getWorld().dropItemNaturally(b.getLocation().add(0.5, 0.5, 0.5), criarPedraAleatoria());
                pl.sendMessage(Component.text("✦ Você desenterrou uma Pedra Rúnica rara das profundezas!", NamedTextColor.LIGHT_PURPLE));
                pl.playSound(pl.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.9f, 1.3f);
            }
        }

        // 2. Runa da Colheita 3x3 em Enxadas!
        ItemStack mao = pl.getInventory().getItemInMainHand();
        if (!colhendoArea.contains(pl.getUniqueId()) && runasDoItem(mao).contains(TipoRuna.COLHEITA_AREA)
                && b.getBlockData() instanceof Ageable ag && ag.getAge() >= ag.getMaximumAge()) {
            colhendoArea.add(pl.getUniqueId());
            try {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dz == 0) continue;
                        Block viz = b.getRelative(dx, 0, dz);
                        if (!(viz.getBlockData() instanceof Ageable vag) || vag.getAge() < vag.getMaximumAge()) continue;
                        Material tipoCrop = viz.getType();
                        for (ItemStack drop : viz.getDrops(mao, pl)) {
                            if (drop != null && !drop.getType().isAir()) {
                                viz.getWorld().dropItemNaturally(viz.getLocation().add(0.5, 0.3, 0.5), drop);
                            }
                        }
                        // Replanta automaticamente no estágio 0!
                        Ageable novo = (Ageable) Bukkit.createBlockData(tipoCrop);
                        novo.setAge(0);
                        viz.setBlockData(novo);
                    }
                }
            } finally {
                colhendoArea.remove(pl.getUniqueId());
            }
        }
    }

    // ------------------------------------------------------------------ Efeitos em combate & passivas

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void danoCombate(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof LivingEntity vitima)) return;
        Player atk = e.getDamager() instanceof Player pl ? pl
                : e.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player pl ? pl : null;
        if (atk == null || atk.equals(vitima)) return;
        ItemStack arma = atk.getInventory().getItemInMainHand();
        Set<TipoRuna> rs = runasDoItem(arma);
        if (rs.isEmpty()) return;
        long agora = System.currentTimeMillis();

        // Vampirismo
        if (rs.contains(TipoRuna.VAMPIRISMO) && agora - cdVamp.getOrDefault(atk.getUniqueId(), 0L) >= 3000L) {
            cdVamp.put(atk.getUniqueId(), agora);
            var maxHp = atk.getAttribute(Attribute.MAX_HEALTH);
            if (maxHp != null) {
                atk.setHealth(Math.min(maxHp.getValue(), atk.getHealth() + 1.5));
                atk.getWorld().spawnParticle(Particle.HEART, atk.getLocation().add(0, 1.5, 0), 2, 0.2, 0.2, 0.2);
            }
        }

        // Trovão
        if (rs.contains(TipoRuna.TROVAO) && agora - cdTrovao.getOrDefault(atk.getUniqueId(), 0L) >= 6000L
                && ThreadLocalRandom.current().nextDouble() < 0.18) {
            cdTrovao.put(atk.getUniqueId(), agora);
            vitima.getWorld().strikeLightningEffect(vitima.getLocation());
            e.setDamage(e.getDamage() + 3.0);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void queda(EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.FALL && e.getEntity() instanceof Player pl
                && temRunaArmadura(pl, TipoRuna.PASSOS_SILENCIOSOS)) {
            e.setDamage(e.getDamage() * 0.65);
        }
    }

    private void tiquePassivas() {
        for (Player pl : Bukkit.getOnlinePlayers()) {
            if (pl.getGameMode() != GameMode.SURVIVAL || pl.isDead()) continue;

            // 1. Runa do Ímã (peitoral ou picareta na mão): puxa itens em 6 blocos
            boolean ima = temRunaArmadura(pl, TipoRuna.IMA_ITENS)
                    || runasDoItem(pl.getInventory().getItemInMainHand()).contains(TipoRuna.IMA_ITENS);
            if (ima) {
                Location dst = pl.getLocation().add(0, 0.6, 0);
                for (Entity en : pl.getNearbyEntities(6, 4, 6)) {
                    if (en instanceof Item item && item.getPickupDelay() <= 0) {
                        var v = dst.toVector().subtract(item.getLocation().toVector());
                        if (v.lengthSquared() > 0.25) {
                            item.setVelocity(v.normalize().multiply(0.55));
                        }
                    }
                }
            }

            // 2. Runa do Escudo Solar (elmo): apaga fogo solar com frequência
            if (temRunaArmadura(pl, TipoRuna.ESCUDO_SOLAR) && pl.getFireTicks() > 0 && pl.getLocation().getBlock().getLightFromSky() >= 14) {
                pl.setFireTicks(0);
            }
        }
    }

    // ------------------------------------------------------------------ GUI /runas

    public void abrirGuia(Player pl) {
        HolderGuia h = new HolderGuia();
        Inventory inv = Bukkit.createInventory(h, 27, Menus.titulo(Menus.TALENTOS, "Runas do REINOS"));
        h.inv = inv;
        int[] slots = {10, 11, 12, 14, 15, 16};
        TipoRuna[] vals = TipoRuna.values();
        for (int i = 0; i < vals.length; i++) {
            inv.setItem(slots[i], criarPedra(vals[i]));
        }
        ItemStack info = new ItemStack(Material.ANVIL);
        info.setData(DataComponentTypes.ITEM_NAME, Component.text("Como Forjar Runas", NamedTextColor.GOLD));
        info.setData(DataComponentTypes.LORE, ItemLore.lore(List.of(
                Component.text("1. Obtenha Pedras Rúnicas em Chefes Mundiais,", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                Component.text("   Postos Avançados ou minerando Deepslate (Y < 0).", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                Component.text("2. Coloque seu equipamento + Pedra na Bigorna.", NamedTextColor.AQUA).decoration(TextDecoration.ITALIC, false),
                Component.text("3. Custo: 8 níveis XP (máx. 2 runas por item).", NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false)
        )));
        inv.setItem(22, info);
        pl.openInventory(inv);
    }

    @EventHandler public void clicar(InventoryClickEvent e) { if (e.getView().getTopInventory().getHolder() instanceof HolderGuia) e.setCancelled(true); }
    @EventHandler public void arrastar(InventoryDragEvent e) { if (e.getView().getTopInventory().getHolder() instanceof HolderGuia) e.setCancelled(true); }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        if (args.length >= 3 && args[0].equalsIgnoreCase("dar")) {
            if (!s.hasPermission("reinos.admin")) {
                s.sendMessage(Component.text("Apenas administradores.", NamedTextColor.RED));
                return true;
            }
            Player alvo = Bukkit.getPlayerExact(args[1]);
            TipoRuna tipo = TipoRuna.porChave(args[2]);
            if (alvo == null || tipo == null) {
                s.sendMessage(Component.text("Use: /runas dar <jogador> <vampirismo|colheita_area|passos_silenciosos|escudo_solar|ima_itens|trovao>", NamedTextColor.RED));
                return true;
            }
            alvo.getInventory().addItem(criarPedra(tipo));
            s.sendMessage(Component.text("✦ Entregue " + tipo.nome + " para " + alvo.getName() + ".", NamedTextColor.GREEN));
            return true;
        }
        if (s instanceof Player pl) {
            abrirGuia(pl);
        } else {
            s.sendMessage("Use /runas dar <jogador> <tipo> no console.");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String alias, String[] args) {
        if (!s.hasPermission("reinos.admin")) return List.of();
        if (args.length == 1) return List.of("dar");
        if (args.length == 2 && args[0].equalsIgnoreCase("dar")) return Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
        if (args.length == 3 && args[0].equalsIgnoreCase("dar")) {
            return Arrays.stream(TipoRuna.values()).map(t -> t.chave).toList();
        }
        return List.of();
    }
}
