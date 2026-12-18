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
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;

/**
 * Sistema de Bestiário & Coleção do Aventureiro (/bestiario):
 *  - Registra abates em 18 entradas clássicas + Chefes Mundiais!
 *  - Ao atingir a meta de cada criatura (10 abates comuns ou 1 Chefe), libera MAESTRIA:
 *      +5% de dano permanente contra aquele monstro + +40 coroas na hora!
 *  - Marcos globais (5 / 10 / 15 maestrias completas): +150 coroas e +1 Ponto Bônus permanente na Árvore de Habilidades (/talentos)!
 */
public final class Bestiario implements Listener, CommandExecutor {

    public record Entrada(String id, String nome, EntityType tipo, Material icone, int meta, boolean chefe) {}

    public static final List<Entrada> ENTRADAS = List.of(
            new Entrada("zombie", "Zumbi", EntityType.ZOMBIE, Material.ROTTEN_FLESH, 10, false),
            new Entrada("skeleton", "Esqueleto", EntityType.SKELETON, Material.BONE, 10, false),
            new Entrada("creeper", "Creeper", EntityType.CREEPER, Material.GUNPOWDER, 10, false),
            new Entrada("spider", "Aranha", EntityType.SPIDER, Material.SPIDER_EYE, 10, false),
            new Entrada("enderman", "Enderman", EntityType.ENDERMAN, Material.ENDER_PEARL, 10, false),
            new Entrada("witch", "Bruxa", EntityType.WITCH, Material.GLASS_BOTTLE, 5, false),
            new Entrada("phantom", "Fantasma", EntityType.PHANTOM, Material.PHANTOM_MEMBRANE, 8, false),
            new Entrada("drowned", "Afogado", EntityType.DROWNED, Material.TRIDENT, 10, false),
            new Entrada("pillager", "Saqueador", EntityType.PILLAGER, Material.CROSSBOW, 10, false),
            new Entrada("blaze", "Blaze", EntityType.BLAZE, Material.BLAZE_ROD, 10, false),
            new Entrada("wither_skeleton", "Esqueleto Wither", EntityType.WITHER_SKELETON, Material.WITHER_SKELETON_SKULL, 10, false),
            new Entrada("ghast", "Ghast", EntityType.GHAST, Material.GHAST_TEAR, 5, false),
            new Entrada("guardian", "Guardião", EntityType.GUARDIAN, Material.PRISMARINE_SHARD, 8, false),
            new Entrada("ravager", "Devastador", EntityType.RAVAGER, Material.SADDLE, 3, false),
            new Entrada("warden", "Warden", EntityType.WARDEN, Material.SCULK_CATALYST, 1, true),
            new Entrada("lorde_vampiro", "Lorde Vampiro Ancestral", null, Material.REDSTONE_BLOCK, 1, true),
            new Entrada("leviata_atlante", "Leviatã Atlante", null, Material.HEART_OF_THE_SEA, 1, true),
            new Entrada("colosso_forja", "Colosso da Forja", null, Material.NETHERITE_INGOT, 1, true)
    );

    private static final Map<EntityType, Entrada> POR_TIPO = new EnumMap<>(EntityType.class);
    private static final Map<String, Entrada> POR_ID = new LinkedHashMap<>();
    static {
        for (Entrada e : ENTRADAS) {
            POR_ID.put(e.id(), e);
            if (e.tipo() != null) POR_TIPO.put(e.tipo(), e);
        }
    }

    private static final class HolderBest implements InventoryHolder {
        Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    private final ReinosPlugin p;
    private final File arquivo;
    private final Map<UUID, Map<String, Integer>> abates = new HashMap<>();

    public Bestiario(ReinosPlugin p) {
        this.p = p;
        this.arquivo = new File(p.getDataFolder(), "bestiario.yml");
    }

    public void iniciar() {
        carregar();
        Bukkit.getPluginManager().registerEvents(this, p);
    }

    public int contagem(UUID u, String id) {
        return abates.computeIfAbsent(u, k -> new HashMap<>()).getOrDefault(id, 0);
    }

    public int maestriasCompletas(UUID u) {
        int c = 0;
        for (Entrada e : ENTRADAS) if (contagem(u, e.id()) >= e.meta()) c++;
        return c;
    }

    public static int pontosBonusPorMaestrias(int maestrias) {
        return maestrias / 5; // +1 ponto na Árvore de Habilidades a cada 5 maestrias (até +3)!
    }

    public void registrar(Player pl, String entradaId) {
        if (pl == null || !POR_ID.containsKey(entradaId)) return;
        Entrada e = POR_ID.get(entradaId);
        Map<String, Integer> m = abates.computeIfAbsent(pl.getUniqueId(), k -> new HashMap<>());
        int antes = m.getOrDefault(entradaId, 0);
        int depois = antes + 1;
        m.put(entradaId, depois);

        if (antes < e.meta() && depois >= e.meta()) {
            Dados.Jogador j = p.armazem.jogador(pl.getUniqueId(), pl.getName());
            j.coroas += e.chefe() ? 100 : 40;
            int tot = maestriasCompletas(pl.getUniqueId());
            int bonusEsperado = pontosBonusPorMaestrias(tot);
            if (bonusEsperado > j.aventura.pontosBonusArvore) {
                j.aventura.pontosBonusArvore = bonusEsperado;
                pl.sendMessage(Component.text("📖 MARCO DO BESTIÁRIO (" + tot + " maestrias)! Você ganhou +1 PONTO BÔNUS permanente em /talentos!", NamedTextColor.LIGHT_PURPLE));
            }
            p.armazem.salvar();
            pl.sendMessage(Component.text("📖 Bestiário: Maestria em " + e.nome() + " concluída! (+5% dano contra ele e +"
                    + (e.chefe() ? 100 : 40) + " coroas)", NamedTextColor.GOLD));
            pl.playSound(pl.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.7f, 1.25f);
        }
        salvar();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void abate(EntityDeathEvent e) {
        Player killer = e.getEntity().getKiller();
        if (killer == null) return;
        if (p.chefes != null) {
            String ch = e.getEntity().getPersistentDataContainer().get(p.chefes.kChefe, org.bukkit.persistence.PersistentDataType.STRING);
            if (ch != null && POR_ID.containsKey(ch)) {
                registrar(killer, ch);
                return;
            }
        }
        Entrada en = POR_TIPO.get(e.getEntityType());
        if (en != null) registrar(killer, en.id());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void bonusDanoBestiario(EntityDamageByEntityEvent e) {
        Player atk = e.getDamager() instanceof Player pl ? pl
                : e.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player pl ? pl : null;
        if (atk == null) return;
        Entrada en = POR_TIPO.get(e.getEntityType());
        if (en != null && contagem(atk.getUniqueId(), en.id()) >= en.meta()) {
            e.setDamage(e.getDamage() * 1.05);
        }
    }

    // ------------------------------------------------------------------ persistência & GUI

    private void carregar() {
        abates.clear();
        if (!arquivo.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(arquivo);
        for (String uStr : y.getKeys(false)) {
            try {
                UUID u = UUID.fromString(uStr);
                ConfigurationSection s = y.getConfigurationSection(uStr);
                if (s == null) continue;
                Map<String, Integer> m = new HashMap<>();
                for (String k : s.getKeys(false)) m.put(k, s.getInt(k));
                abates.put(u, m);
            } catch (Exception ignored) {}
        }
    }

    private void salvar() {
        YamlConfiguration y = new YamlConfiguration();
        for (var e : abates.entrySet()) {
            for (var c : e.getValue().entrySet()) {
                if (c.getValue() > 0) y.set(e.getKey().toString() + "." + c.getKey(), c.getValue());
            }
        }
        try { y.save(arquivo); } catch (IOException ignored) {}
    }

    public void abrir(Player pl) {
        HolderBest h = new HolderBest();
        Inventory inv = Bukkit.createInventory(h, 45, Menus.titulo(Menus.TALENTOS, "Bestiário do Aventureiro"));
        h.inv = inv;

        int tot = maestriasCompletas(pl.getUniqueId());
        int bonusPts = pontosBonusPorMaestrias(tot);
        ItemStack resumo = new ItemStack(Material.WRITTEN_BOOK);
        resumo.setData(DataComponentTypes.ITEM_NAME, Component.text("📖 Progresso: " + tot + "/" + ENTRADAS.size() + " Maestrias", NamedTextColor.GOLD));
        resumo.setData(DataComponentTypes.LORE, ItemLore.lore(List.of(
                Component.text("Cada maestria dá +5% de dano contra a criatura + coroas!", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                Component.text("A cada 5 maestrias: +1 Ponto Bônus permanente em /talentos!", NamedTextColor.LIGHT_PURPLE).decoration(TextDecoration.ITALIC, false),
                Component.text("Pontos bônus conquistados: +" + bonusPts, NamedTextColor.GREEN).decoration(TextDecoration.ITALIC, false)
        )));
        inv.setItem(4, resumo);

        int[] slots = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 29, 30, 32, 33};
        for (int i = 0; i < ENTRADAS.size() && i < slots.length; i++) {
            Entrada en = ENTRADAS.get(i);
            int qtd = contagem(pl.getUniqueId(), en.id());
            boolean ok = qtd >= en.meta();
            ItemStack it = new ItemStack(en.icone());
            it.setData(DataComponentTypes.ITEM_NAME, Component.text((ok ? "✔ " : "• ") + en.nome(), ok ? NamedTextColor.GREEN : NamedTextColor.YELLOW));
            it.setData(DataComponentTypes.LORE, ItemLore.lore(List.of(
                    Component.text("Abates: " + qtd + " / " + en.meta(), NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                    Component.text(ok ? "✦ Maestria ativa: +5% dano contra " + en.nome() : "Complete para ganhar coroas e +5% dano!",
                            ok ? NamedTextColor.AQUA : NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false)
            )));
            if (ok) it.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
            it.unsetData(DataComponentTypes.ATTRIBUTE_MODIFIERS);
            inv.setItem(slots[i], it);
        }
        pl.openInventory(inv);
    }

    @EventHandler public void clicar(InventoryClickEvent e) { if (e.getView().getTopInventory().getHolder() instanceof HolderBest) e.setCancelled(true); }
    @EventHandler public void arrastar(InventoryDragEvent e) { if (e.getView().getTopInventory().getHolder() instanceof HolderBest) e.setCancelled(true); }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        if (s instanceof Player pl) abrir(pl);
        return true;
    }
}
