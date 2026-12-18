package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.menu.Menus;
import br.reinos.modelo.Dados;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.data.Ageable;
import org.bukkit.command.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;

/**
 * Sistema de Profissões Pessoais & Qualidade de Forja (/profissoes):
 *  - Independente da Classe! Sobe de nível (1..20) jogando normalmente:
 *      1) FERREIRO    — ao craftar armas/armaduras, pode forjar qualidade Refinado (+5%), Obra-Prima (+10%) ou Lendário (+15%)!
 *      2) PESCADOR    — chance crescente de pescar Baús do Tesouro (coroas, diamantes e Pedras Rúnicas!).
 *      3) ALQUIMISTA  — ao cozinhar/preparar poções/alimentos nobres, chance de produzir 1 item extra grátis!
 *      4) FAZENDEIRO  — ao colher plantações maduras, chance crescente de drop bônus + coroas extras!
 */
public final class MaestriaForja implements Listener, CommandExecutor {

    public enum Profissao {
        FERREIRO("ferreiro", "Ferreiro", "⚒", Material.ANVIL,
                "Crafte armas e armaduras para forjar itens Refinados, Obra-Prima ou Lendários (+5% a +15% bônus real)!"),
        PESCADOR("pescador", "Pescador", "🎣", Material.FISHING_ROD,
                "Pesque para aumentar a chance de fisgar Baús do Tesouro (coroas, diamantes e Pedras Rúnicas)!"),
        ALQUIMISTA("alquimista", "Alquimista & Cozinheiro", "⚗", Material.BREWING_STAND,
                "Prepare poções e comidas nobres com chance crescente de duplicar o resultado!"),
        FAZENDEIRO("fazendeiro", "Mestre Fazendeiro", "🌾", Material.GOLDEN_HOE,
                "Colha plantações maduras para aumentar chance de colheita bônus extra!");

        public final String chave;
        public final String nome;
        public final String iconeTxt;
        public final Material icone;
        public final String desc;

        Profissao(String chave, String nome, String iconeTxt, Material icone, String desc) {
            this.chave = chave;
            this.nome = nome;
            this.iconeTxt = iconeTxt;
            this.icone = icone;
            this.desc = desc;
        }
    }

    public enum Qualidade {
        COMUM("Comum", NamedTextColor.WHITE, 0.0),
        REFINADO("Refinado", NamedTextColor.GREEN, 0.05),
        OBRA_PRIMA("Obra-Prima", NamedTextColor.AQUA, 0.10),
        LENDARIO("Lendário", NamedTextColor.GOLD, 0.15);

        public final String nome;
        public final TextColor cor;
        public final double bonus;
        Qualidade(String nome, TextColor cor, double bonus) { this.nome = nome; this.cor = cor; this.bonus = bonus; }
    }

    private static final class HolderMenu implements InventoryHolder {
        Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    private final ReinosPlugin p;
    private final File arquivo;
    public final NamespacedKey kQualidade;
    private final Map<UUID, EnumMap<Profissao, Integer>> xpMapa = new HashMap<>();

    public MaestriaForja(ReinosPlugin p) {
        this.p = p;
        this.arquivo = new File(p.getDataFolder(), "profissoes.yml");
        this.kQualidade = new NamespacedKey(p, "qualidade_forja");
    }

    public void iniciar() {
        carregar();
        Bukkit.getPluginManager().registerEvents(this, p);
    }

    public static int nivelDeXp(int xp) {
        int n = 1;
        while (n < 20 && xp >= limiar(n + 1)) n++;
        return n;
    }

    public static int limiar(int nivel) {
        int n = Math.max(1, nivel) - 1;
        return 40 * n + 15 * n * n;
    }

    public int xp(UUID u, Profissao pr) {
        return xpMapa.computeIfAbsent(u, k -> new EnumMap<>(Profissao.class)).getOrDefault(pr, 0);
    }

    public int nivel(UUID u, Profissao pr) {
        return nivelDeXp(xp(u, pr));
    }

    private void ganharXp(Player pl, Profissao pr, int ganho) {
        if (ganho <= 0) return;
        EnumMap<Profissao, Integer> m = xpMapa.computeIfAbsent(pl.getUniqueId(), k -> new EnumMap<>(Profissao.class));
        int antes = nivelDeXp(m.getOrDefault(pr, 0));
        int novo = m.getOrDefault(pr, 0) + ganho;
        m.put(pr, novo);
        int depois = nivelDeXp(novo);
        if (depois > antes) {
            pl.sendMessage(Component.text("⚒ Profissão " + pr.nome + " subiu para o Nível " + depois + "!", NamedTextColor.GOLD));
            pl.playSound(pl.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.3f);
        }
        salvar();
    }

    /** Rola a qualidade do item forjado com base no nível de Ferreiro (1..20). */
    public static Qualidade rolarQualidade(int nivelFerreiro, double sorte01) {
        double pLend = Math.min(0.18, 0.01 + nivelFerreiro * 0.008);
        double pObra = Math.min(0.30, 0.04 + nivelFerreiro * 0.012);
        double pRef = Math.min(0.42, 0.12 + nivelFerreiro * 0.015);
        if (sorte01 < pLend) return Qualidade.LENDARIO;
        if (sorte01 < pLend + pObra) return Qualidade.OBRA_PRIMA;
        if (sorte01 < pLend + pObra + pRef) return Qualidade.REFINADO;
        return Qualidade.COMUM;
    }

    public static boolean ehEquipamentoForjavel(Material m) {
        if (m == null) return false;
        String n = m.name();
        return n.endsWith("_SWORD") || n.endsWith("_AXE") || n.endsWith("_PICKAXE") || n.endsWith("_SHOVEL")
                || n.endsWith("_HELMET") || n.endsWith("_CHESTPLATE") || n.endsWith("_LEGGINGS") || n.endsWith("_BOOTS")
                || m == Material.BOW || m == Material.CROSSBOW || m == Material.SHIELD;
    }

    private void aplicarQualidade(ItemStack it, Qualidade q, String ferreiro) {
        if (q == Qualidade.COMUM) return;
        String n = it.getType().name();
        boolean ehArmadura = n.endsWith("_HELMET") || n.endsWith("_CHESTPLATE") || n.endsWith("_LEGGINGS") || n.endsWith("_BOOTS");
        EquipmentSlotGroup slot = n.endsWith("_HELMET") ? EquipmentSlotGroup.HEAD
                : n.endsWith("_CHESTPLATE") ? EquipmentSlotGroup.CHEST
                : n.endsWith("_LEGGINGS") ? EquipmentSlotGroup.LEGS
                : n.endsWith("_BOOTS") ? EquipmentSlotGroup.FEET : EquipmentSlotGroup.MAINHAND;

        it.editMeta(meta -> {
            meta.getPersistentDataContainer().set(kQualidade, PersistentDataType.STRING, q.name());
            List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
            lore.add(Component.text("★ Qualidade: " + q.nome + " (+" + (int) Math.round(q.bonus * 100) + "%)", q.cor).decoration(TextDecoration.ITALIC, false));
            lore.add(Component.text("Forjado por: " + ferreiro, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
            meta.lore(lore);
            NamespacedKey modKey = new NamespacedKey(p, "forja_" + q.name().toLowerCase(Locale.ROOT));
            if (ehArmadura) {
                meta.addAttributeModifier(Attribute.ARMOR, new AttributeModifier(modKey, q.bonus * 10.0, AttributeModifier.Operation.ADD_NUMBER, slot));
            } else if (n.endsWith("_SWORD") || n.endsWith("_AXE")) {
                meta.addAttributeModifier(Attribute.ATTACK_DAMAGE, new AttributeModifier(modKey, q.bonus, AttributeModifier.Operation.ADD_SCALAR, slot));
            } else if (n.endsWith("_PICKAXE") || n.endsWith("_SHOVEL")) {
                meta.addAttributeModifier(Attribute.BLOCK_BREAK_SPEED, new AttributeModifier(modKey, q.bonus * 1.5, AttributeModifier.Operation.ADD_SCALAR, slot));
            }
        });
    }

    // ------------------------------------------------------------------ Listeners das 4 Profissões

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void craftar(CraftItemEvent e) {
        if (!(e.getWhoClicked() instanceof Player pl)) return;
        ItemStack res = e.getCurrentItem();
        if (res == null || res.getType().isAir()) return;

        if (ehEquipamentoForjavel(res.getType()) && !e.isShiftClick()) {
            int nv = nivel(pl.getUniqueId(), Profissao.FERREIRO);
            Qualidade q = rolarQualidade(nv, ThreadLocalRandom.current().nextDouble());
            if (q != Qualidade.COMUM) {
                aplicarQualidade(res, q, pl.getName());
                if (q == Qualidade.LENDARIO || q == Qualidade.OBRA_PRIMA) {
                    pl.sendMessage(Component.text("⚒ Forja " + q.nome + "! Você criou um equipamento superior!", q.cor));
                    pl.playSound(pl.getLocation(), Sound.BLOCK_ANVIL_USE, 0.8f, 1.3f);
                }
            }
            ganharXp(pl, Profissao.FERREIRO, 12);
        } else if (res.getType() == Material.GOLDEN_APPLE || res.getType() == Material.GOLDEN_CARROT
                || res.getType() == Material.CAKE || res.getType() == Material.PUMPKIN_PIE || res.getType() == Material.BREAD) {
            int nv = nivel(pl.getUniqueId(), Profissao.ALQUIMISTA);
            double chance = Math.min(0.40, 0.06 + nv * 0.017);
            if (ThreadLocalRandom.current().nextDouble() < chance) {
                pl.getInventory().addItem(new ItemStack(res.getType(), 1));
                pl.sendActionBar(Component.text("⚗ Maestria Alquimista: +1 item bônus!", NamedTextColor.AQUA));
            }
            ganharXp(pl, Profissao.ALQUIMISTA, 6);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void pescar(PlayerFishEvent e) {
        if (e.getState() != PlayerFishEvent.State.CAUGHT_FISH) return;
        Player pl = e.getPlayer();
        int nv = nivel(pl.getUniqueId(), Profissao.PESCADOR);
        ganharXp(pl, Profissao.PESCADOR, 10);

        double chanceTesouro = Math.min(0.30, 0.05 + nv * 0.012);
        if (ThreadLocalRandom.current().nextDouble() < chanceTesouro) {
            double r = ThreadLocalRandom.current().nextDouble();
            if (r < 0.12 && p.runas != null) {
                pl.getInventory().addItem(p.runas.criarPedraAleatoria());
                pl.sendMessage(Component.text("🎣 Baú Submerso! Você pescou uma Pedra Rúnica rara!", NamedTextColor.LIGHT_PURPLE));
            } else if (r < 0.27 && p.cacaTesouro != null) {
                pl.getInventory().addItem(p.cacaTesouro.criarMapa());
                pl.sendMessage(Component.text("🎣 Baú Submerso! Você pescou um Mapa do Tesouro Lacrado!", NamedTextColor.GOLD));
            } else if (r < 0.45) {
                pl.getInventory().addItem(new ItemStack(Material.DIAMOND, 1));
                pl.sendMessage(Component.text("🎣 Baú Submerso! Você pescou +1 Diamante!", NamedTextColor.AQUA));
            } else {
                int cor = 15 + nv * 2;
                Dados.Jogador j = p.armazem.jogador(pl.getUniqueId(), pl.getName());
                j.coroas += cor;
                p.armazem.salvar();
                pl.sendMessage(Component.text("🎣 Baú Submerso! Você encontrou +" + cor + " coroas!", NamedTextColor.GOLD));
            }
            pl.playSound(pl.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.3f);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void colher(BlockBreakEvent e) {
        Player pl = e.getPlayer();
        if (pl.getGameMode() != GameMode.SURVIVAL) return;
        if (!(e.getBlock().getBlockData() instanceof Ageable ag) || ag.getAge() < ag.getMaximumAge()) return;
        int nv = nivel(pl.getUniqueId(), Profissao.FAZENDEIRO);
        ganharXp(pl, Profissao.FAZENDEIRO, 4);
        double chance = Math.min(0.45, 0.08 + nv * 0.018);
        if (ThreadLocalRandom.current().nextDouble() < chance) {
            for (ItemStack d : e.getBlock().getDrops(pl.getInventory().getItemInMainHand(), pl)) {
                if (d != null && !d.getType().isAir()) {
                    e.getBlock().getWorld().dropItemNaturally(e.getBlock().getLocation().add(0.5, 0.3, 0.5), new ItemStack(d.getType(), 1));
                    break;
                }
            }
        }
    }

    // ------------------------------------------------------------------ persistência & GUI

    private void carregar() {
        xpMapa.clear();
        if (!arquivo.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(arquivo);
        for (String uStr : y.getKeys(false)) {
            try {
                UUID u = UUID.fromString(uStr);
                ConfigurationSection s = y.getConfigurationSection(uStr);
                if (s == null) continue;
                EnumMap<Profissao, Integer> m = new EnumMap<>(Profissao.class);
                for (Profissao pr : Profissao.values()) m.put(pr, s.getInt(pr.chave, 0));
                xpMapa.put(u, m);
            } catch (Exception ignored) {}
        }
    }

    private void salvar() {
        YamlConfiguration y = new YamlConfiguration();
        for (var e : xpMapa.entrySet()) {
            for (var p2 : e.getValue().entrySet()) {
                if (p2.getValue() > 0) y.set(e.getKey().toString() + "." + p2.getKey().chave, p2.getValue());
            }
        }
        try { y.save(arquivo); } catch (IOException ignored) {}
    }

    public void abrir(Player pl) {
        HolderMenu h = new HolderMenu();
        Inventory inv = Bukkit.createInventory(h, 27, Menus.titulo(Menus.TALENTOS, "Profissões & Forja"));
        h.inv = inv;
        int[] slots = {10, 12, 14, 16};
        Profissao[] vals = Profissao.values();
        for (int i = 0; i < vals.length; i++) {
            Profissao pr = vals[i];
            int x = xp(pl.getUniqueId(), pr);
            int nv = nivelDeXp(x);
            int prox = nv >= 20 ? x : limiar(nv + 1);
            List<String> lore = new ArrayList<>();
            lore.add("Nível " + nv + "/20 · XP: " + x + (nv < 20 ? "/" + prox : " (MÁX)"));
            lore.add("");
            lore.add(pr.desc);
            if (pr == Profissao.FERREIRO) {
                lore.add("Chance Lendário: " + (int) Math.round(Math.min(18, 1 + nv * 0.8)) + "% · Obra-Prima: " + (int) Math.round(Math.min(30, 4 + nv * 1.2)) + "%");
            }
            ItemStack it = new ItemStack(pr.icone);
            it.setData(DataComponentTypes.ITEM_NAME, Component.text(pr.iconeTxt + " " + pr.nome + " (Nv. " + nv + ")", NamedTextColor.GOLD));
            it.setData(DataComponentTypes.LORE, ItemLore.lore(lore.stream()
                    .map(s -> Component.text(s, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)).toList()));
            it.unsetData(DataComponentTypes.ATTRIBUTE_MODIFIERS);
            inv.setItem(slots[i], it);
        }
        pl.openInventory(inv);
    }

    @EventHandler public void clicar(InventoryClickEvent e) { if (e.getView().getTopInventory().getHolder() instanceof HolderMenu) e.setCancelled(true); }
    @EventHandler public void arrastar(InventoryDragEvent e) { if (e.getView().getTopInventory().getHolder() instanceof HolderMenu) e.setCancelled(true); }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        if (s instanceof Player pl) abrir(pl);
        return true;
    }
}
