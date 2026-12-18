package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.menu.Menus;
import br.reinos.modelo.Dados;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.*;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Eventos Dinâmicos de Mundo, Feira Itinerante no Spawn & Festival/Banquete do Reino:
 *  1) Feira Itinerante (/feira): Mercador Viajante aparece no Spawn por 20 min com itens raros, Runas e Caixas Surpresa!
 *  2) Invasão de Horda (/eventos horda): ondas cooperativas fora do Spawn; todos os defensores ganham coroas e Runas!
 *  3) Festival/Banquete do Reino (/festival): o rei gasta 150 coroas para celebrar 15 min de festa na vila
 *     (fogos, Pressa I + Velocidade I + Regeneração I para visitantes e +25% felicidade dos cidadãos!).
 */
public final class EventosMundo implements Listener, CommandExecutor, TabCompleter {

    private record OfertaFeira(ItemStack item, String titulo, int preco) {}

    private static final class HolderFeira implements InventoryHolder {
        final List<OfertaFeira> ofertas;
        Inventory inv;
        HolderFeira(List<OfertaFeira> ofertas) { this.ofertas = ofertas; }
        @Override public Inventory getInventory() { return inv; }
    }

    private final ReinosPlugin p;
    private UUID mercadorId = null;
    private long feiraAteMs = 0L;
    private long proximaFeiraAutoMs = System.currentTimeMillis() + 60L * 60_000L;
    private List<OfertaFeira> ofertasAtuais = new ArrayList<>();

    // Invasão de Horda
    private final Set<UUID> hordaMobs = new HashSet<>();
    private final Set<UUID> defensoresHorda = new HashSet<>();
    private long hordaAteMs = 0L;

    public EventosMundo(ReinosPlugin p) {
        this.p = p;
    }

    public void iniciar() {
        Bukkit.getPluginManager().registerEvents(this, p);
        Bukkit.getScheduler().runTaskTimer(p, this::tique, 40L, 40L);
    }

    private World mundoPrincipal() {
        for (World w : Bukkit.getWorlds()) if (w.getEnvironment() == World.Environment.NORMAL) return w;
        return Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0);
    }

    // ------------------------------------------------------------------ Feira Itinerante

    public void abrirFeira() {
        World w = mundoPrincipal();
        if (w == null) return;
        fecharFeira();

        Location sp = w.getSpawnLocation();
        int y = w.getHighestBlockYAt(sp.getBlockX() + 4, sp.getBlockZ() + 4) + 1;
        Location loc = new Location(w, sp.getBlockX() + 4.5, y, sp.getBlockZ() + 4.5);

        WanderingTrader wt = w.spawn(loc, WanderingTrader.class, m -> {
            m.customName(Component.text("🎪 Feira Itinerante · Mercador Viajante", NamedTextColor.GOLD, TextDecoration.BOLD));
            m.setCustomNameVisible(true);
            m.setAI(false);
            m.setInvulnerable(true);
            m.setRemoveWhenFarAway(false);
            m.setGlowing(true);
        });
        mercadorId = wt.getUniqueId();
        feiraAteMs = System.currentTimeMillis() + 20L * 60_000L;
        proximaFeiraAutoMs = System.currentTimeMillis() + 75L * 60_000L;

        ofertasAtuais = new ArrayList<>();
        ofertasAtuais.add(new OfertaFeira(new ItemStack(Material.GOLDEN_APPLE, 4), "4× Maçã Dourada", 140));
        ofertasAtuais.add(new OfertaFeira(new ItemStack(Material.EXPERIENCE_BOTTLE, 16), "16× Frasco de XP", 120));
        ofertasAtuais.add(new OfertaFeira(new ItemStack(Material.TOTEM_OF_UNDYING, 1), "Totem da Imortalidade", 380));
        ofertasAtuais.add(new OfertaFeira(new ItemStack(Material.NETHERITE_SCRAP, 2), "2× Fragmento de Netherite", 420));
        if (p.runas != null) {
            ofertasAtuais.add(new OfertaFeira(p.runas.criarPedraAleatoria(), "✦ Pedra Rúnica Misteriosa", 550));
        }

        Bukkit.broadcast(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.GOLD));
        Bukkit.broadcast(Component.text(" 🎪 A FEIRA ITINERANTE CHEGOU AO SPAWN! (Fica 20 minutos)", NamedTextColor.GOLD));
        Bukkit.broadcast(Component.text(" Fale com o Mercador Viajante ou digite /feira para ver itens raros e Pedras Rúnicas!", NamedTextColor.YELLOW));
        Bukkit.broadcast(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.GOLD));
    }

    private void fecharFeira() {
        if (mercadorId != null) {
            Entity en = Bukkit.getEntity(mercadorId);
            if (en != null) en.remove();
            mercadorId = null;
        }
        feiraAteMs = 0L;
    }

    public void abrirGuiFeira(Player pl) {
        if (System.currentTimeMillis() > feiraAteMs || ofertasAtuais.isEmpty()) {
            pl.sendMessage(Component.text("🎪 A Feira Itinerante não está no Spawn agora! Volte em breve.", NamedTextColor.GRAY));
            return;
        }
        HolderFeira h = new HolderFeira(ofertasAtuais);
        Inventory inv = Bukkit.createInventory(h, 27, Menus.titulo(Menus.MERCADO, "Feira Itinerante do Spawn"));
        h.inv = inv;
        int[] slots = {11, 12, 13, 14, 15};
        for (int i = 0; i < ofertasAtuais.size() && i < slots.length; i++) {
            OfertaFeira o = ofertasAtuais.get(i);
            ItemStack show = o.item().clone();
            show.setData(DataComponentTypes.ITEM_NAME, Component.text(o.titulo(), NamedTextColor.GOLD));
            show.setData(DataComponentTypes.LORE, ItemLore.lore(List.of(
                    Component.text("Preço: " + o.preco() + " coroas", NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false),
                    Component.text("▶ Clique para comprar!", NamedTextColor.GREEN).decoration(TextDecoration.ITALIC, false)
            )));
            inv.setItem(slots[i], show);
        }
        pl.openInventory(inv);
    }

    @EventHandler
    public void interagirFeirante(PlayerInteractEntityEvent e) {
        if (mercadorId != null && mercadorId.equals(e.getRightClicked().getUniqueId())) {
            e.setCancelled(true);
            abrirGuiFeira(e.getPlayer());
        }
    }

    @EventHandler
    public void clicarFeira(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof HolderFeira h)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player pl)) return;
        int idx = e.getRawSlot() - 11;
        if (idx < 0 || idx >= h.ofertas.size()) return;
        OfertaFeira o = h.ofertas.get(idx);
        Dados.Jogador j = p.armazem.jogador(pl.getUniqueId(), pl.getName());
        if (j.coroas < o.preco()) {
            pl.sendMessage(Component.text("Faltam coroas! Precisa de " + o.preco() + ".", NamedTextColor.RED));
            return;
        }
        j.coroas -= o.preco();
        p.armazem.salvar();
        pl.getInventory().addItem(o.item().clone()).values().forEach(s -> pl.getWorld().dropItem(pl.getLocation(), s));
        pl.sendMessage(Component.text("🎪 Comprou " + o.titulo() + " por " + o.preco() + " coroas!", NamedTextColor.GREEN));
        pl.playSound(pl.getLocation(), Sound.ENTITY_VILLAGER_YES, 0.9f, 1.2f);
    }

    @EventHandler public void arrastarFeira(InventoryDragEvent e) { if (e.getView().getTopInventory().getHolder() instanceof HolderFeira) e.setCancelled(true); }

    // ------------------------------------------------------------------ Invasão de Horda

    public void iniciarHorda(Location centro) {
        if (!hordaMobs.isEmpty()) return;
        World w = centro.getWorld();
        if (w == null) return;
        hordaMobs.clear();
        defensoresHorda.clear();
        hordaAteMs = System.currentTimeMillis() + 8L * 60_000L;

        EntityType[] tipos = {EntityType.PILLAGER, EntityType.VINDICATOR, EntityType.ZOMBIE, EntityType.SKELETON, EntityType.RAVAGER};
        for (int i = 0; i < 16; i++) {
            double ang = (Math.PI * 2 * i) / 16.0;
            int mx = centro.getBlockX() + (int) Math.round(Math.cos(ang) * 14);
            int mz = centro.getBlockZ() + (int) Math.round(Math.sin(ang) * 14);
            int my = w.getHighestBlockYAt(mx, mz) + 1;
            EntityType et = (i == 15) ? EntityType.RAVAGER : tipos[i % 4];
            LivingEntity m = (LivingEntity) w.spawnEntity(new Location(w, mx + 0.5, my, mz + 0.5), et);
            m.customName(Component.text("🔥 Invasor da Horda", NamedTextColor.RED));
            m.setRemoveWhenFarAway(false);
            hordaMobs.add(m.getUniqueId());
        }
        Bukkit.broadcast(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.DARK_RED));
        Bukkit.broadcast(Component.text(" 🔥 INVASÃO DE HORDA! 16 invasores surgiram em ["
                + centro.getBlockX() + ", " + centro.getBlockY() + ", " + centro.getBlockZ() + "]!", NamedTextColor.RED));
        Bukkit.broadcast(Component.text(" Reúnam os reinos para defender! Todos que abaterem invasores ganham coroas e chance de Runa!", NamedTextColor.GOLD));
        Bukkit.broadcast(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.DARK_RED));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void morteHorda(EntityDeathEvent e) {
        if (!hordaMobs.remove(e.getEntity().getUniqueId())) return;
        if (e.getEntity().getKiller() != null) defensoresHorda.add(e.getEntity().getKiller().getUniqueId());
        if (hordaMobs.isEmpty()) {
            for (UUID u : defensoresHorda) {
                Player pl = Bukkit.getPlayer(u);
                if (pl == null) continue;
                Dados.Jogador j = p.armazem.jogador(pl.getUniqueId(), pl.getName());
                j.coroas += 140;
                if (p.runas != null && ThreadLocalRandom.current().nextDouble() < 0.35) {
                    pl.getInventory().addItem(p.runas.criarPedraAleatoria());
                }
                pl.sendMessage(Component.text("🏆 Horda derrotada! Você recebeu +140 coroas pela defesa!", NamedTextColor.GOLD));
            }
            p.armazem.salvar();
            Bukkit.broadcast(Component.text("🏆 A Invasão de Horda foi repelida pelos defensores de REINOS!", NamedTextColor.GREEN));
            defensoresHorda.clear();
        }
    }

    // ------------------------------------------------------------------ Festival / Banquete do Reino

    public void iniciarFestival(Player rei) {
        Dados.Reino r = p.armazem.reinoDe(rei.getUniqueId());
        if (r == null || !rei.getUniqueId().equals(r.dono)) {
            rei.sendMessage(Component.text("Apenas o soberano pode organizar um Festival do Reino!", NamedTextColor.RED));
            return;
        }
        long agora = p.armazem.agora();
        if (r.festaAte > agora) {
            rei.sendMessage(Component.text("Seu reino já está em festa!", NamedTextColor.YELLOW));
            return;
        }
        if (r.tesouro < 150) {
            rei.sendMessage(Component.text("O tesouro do reino precisa de 150 coroas para dar um Festival (/reino tesouro depositar).", NamedTextColor.RED));
            return;
        }
        r.tesouro -= 150;
        r.festaAte = agora + 15L * 60_000L;
        r.lealdade = Math.min(100, r.lealdade + 25);
        p.armazem.salvar();

        Bukkit.broadcast(Component.text("🎆 FESTIVAL EM " + r.nome.toUpperCase(Locale.ROOT)
                + "! Visite a vila nos próximos 15 min para receber Velocidade, Pressa e Regeneração! (+25% felicidade!)", NamedTextColor.GOLD));
        Location c = p.vida.centro(r);
        if (c != null) {
            c.getWorld().spawn(c.clone().add(0, 2, 0), Firework.class);
        }
    }

    private void tique() {
        long agora = System.currentTimeMillis();
        // Feira automática periódica se houver jogadores online
        if (feiraAteMs > 0 && agora > feiraAteMs) {
            fecharFeira();
            Bukkit.broadcast(Component.text("🎪 A Feira Itinerante partiu para outras terras!", NamedTextColor.GRAY));
        } else if (feiraAteMs == 0 && !Bukkit.getOnlinePlayers().isEmpty() && agora >= proximaFeiraAutoMs) {
            abrirFeira();
        }

        // Limpa horda expirada
        if (!hordaMobs.isEmpty() && agora > hordaAteMs) {
            for (UUID id : hordaMobs) { Entity e = Bukkit.getEntity(id); if (e != null) e.remove(); }
            hordaMobs.clear();
            defensoresHorda.clear();
        }

        // Buffs de Festival para quem visita um reino em festa
        long agoraReino = p.armazem.agora();
        for (Player pl : Bukkit.getOnlinePlayers()) {
            Dados.Reino r = p.reinos.reinoEm(pl.getWorld().getName(), pl.getLocation().getBlockX(), pl.getLocation().getBlockZ());
            if (r != null && r.festaAte > agoraReino) {
                pl.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 80, 0, true, false, false));
                pl.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 80, 0, true, false, false));
                pl.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 80, 0, true, false, false));
            }
        }
    }

    // ------------------------------------------------------------------ Comandos /feira, /festival, /eventos

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        String n = cmd.getName().toLowerCase(Locale.ROOT);
        if (n.equals("feira")) {
            if (args.length >= 1 && args[0].equalsIgnoreCase("abrir") && s.hasPermission("reinos.admin")) {
                abrirFeira();
                return true;
            }
            if (s instanceof Player pl) abrirGuiFeira(pl);
            return true;
        }
        if (n.equals("festival")) {
            if (s instanceof Player pl) iniciarFestival(pl);
            return true;
        }
        // /eventos
        if (args.length >= 1 && args[0].equalsIgnoreCase("horda") && s.hasPermission("reinos.admin")) {
            Location l = (s instanceof Player pl) ? pl.getLocation() : (mundoPrincipal() == null ? null : mundoPrincipal().getSpawnLocation().clone().add(320, 0, 0));
            if (l != null) iniciarHorda(l);
            return true;
        }
        if (args.length >= 1 && args[0].equalsIgnoreCase("feira") && s.hasPermission("reinos.admin")) {
            abrirFeira();
            return true;
        }
        s.sendMessage(Component.text("━━━━ 🎉 Eventos do REINOS ━━━━", NamedTextColor.GOLD));
        s.sendMessage(Component.text("• /feira — Abre a loja da Feira Itinerante quando estiver no Spawn", NamedTextColor.GRAY));
        s.sendMessage(Component.text("• /festival — (Rei) Inicia 15 min de Festival na vila (150 coroas, buffs + +25% felicidade)", NamedTextColor.GRAY));
        if (s.hasPermission("reinos.admin")) {
            s.sendMessage(Component.text("• Admin: /eventos feira | /eventos horda", NamedTextColor.AQUA));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String alias, String[] args) {
        if (!s.hasPermission("reinos.admin")) return List.of();
        if (cmd.getName().equalsIgnoreCase("feira")) return args.length == 1 ? List.of("abrir") : List.of();
        if (cmd.getName().equalsIgnoreCase("eventos")) return args.length == 1 ? List.of("feira", "horda") : List.of();
        return List.of();
    }
}
