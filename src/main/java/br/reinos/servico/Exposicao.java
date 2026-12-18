package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import br.reinos.modelo.Raca;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.entity.Trident;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Sol e água para as raças com fraqueza:
 * - Vampiros e mortos-vivos queimam no sol; elfos sombrios ficam ofuscados
 * (fraqueza, lentidão e escuridão).
 * O sol é mais forte ao meio-dia; sombra, chuva e tempestade protegem. Capacete
 * comum só atrasa e reduz o dano;
 * roupa de couro completa, Capuz das Sombras, Sombrinha na mão secundária,
 * Ataduras de Múmia e Elixir de Filtro
 * Solar protegem de verdade (os itens vêm do REINOS Mundo).
 * - Tritões têm uma barra de hidratação: cai em terra (3x em lugares quentes,
 * 10x no Nether), enche na água e na chuva.
 * Balde ajuda pouco e tem recarga; Cantil das Marés, Peitoral de Escamas e
 * Poção de Pele Anfíbia ajudam mais.
 */
public final class Exposicao implements Listener {
    private final ReinosPlugin p;
    private final NamespacedKey kExp, kHid, kFiltro, kAtaduras, kAnfibia, kBalde, kCargas, kMundo;
    private final Set<UUID> queimandoComCapacete = new HashSet<>();
    private final Map<UUID, Integer> passo = new HashMap<>();

    public Exposicao(ReinosPlugin p) {
        this.p = p;
        kExp = new NamespacedKey(p, "exposicao_sol");
        kHid = new NamespacedKey(p, "hidratacao");
        kFiltro = new NamespacedKey(p, "filtro_solar_ate");
        kAtaduras = new NamespacedKey(p, "ataduras_ate");
        kAnfibia = new NamespacedKey(p, "pele_anfibia_ate");
        kBalde = new NamespacedKey(p, "balde_ate");
        kCargas = new NamespacedKey(p, "cantil_cargas");
        kMundo = NamespacedKey.fromString("reinosmundo:item");
        Bukkit.getPluginManager().registerEvents(this, p);
        Bukkit.getScheduler().runTaskTimer(p, () -> Bukkit.getOnlinePlayers().forEach(this::tique), 20L, 20L);
    }

    private Raca raca(Player pl) {
        Dados.Jogador j = p.armazem.jogadores.get(pl.getUniqueId());
        return j == null ? null : j.raca;
    }

    static boolean sofreComSol(Raca r) {
        return r != null && r.sofreComSol();
    }

    private String idMundo(ItemStack it) {
        if (it == null || it.getType().isAir() || !it.hasItemMeta() || kMundo == null)
            return null;
        return it.getItemMeta().getPersistentDataContainer().get(kMundo, PersistentDataType.STRING);
    }

    private long agora() {
        return System.currentTimeMillis();
    }

    private double num(Player pl, NamespacedKey k, double padrao) {
        return pl.getPersistentDataContainer().getOrDefault(k, PersistentDataType.DOUBLE, padrao);
    }

    private long ate(Player pl, NamespacedKey k) {
        return pl.getPersistentDataContainer().getOrDefault(k, PersistentDataType.LONG, 0L);
    }

    private void tique(Player pl) {
        if (pl.getGameMode() == GameMode.CREATIVE || pl.getGameMode() == GameMode.SPECTATOR || pl.isDead())
            return;
        Raca r = raca(pl);
        if (r == null)
            return;
        int n = passo.merge(pl.getUniqueId(), 1, Integer::sum);
        if (sofreComSol(r))
            sol(pl, r, n);
        if (r == Raca.TRITAO)
            agua(pl, n);
    }

    // ================================================================ sol
    /** Força do sol agora (0 = sem sol; 1 = meio-dia). */
    static double intensidade(World w) {
        if (w.getEnvironment() != World.Environment.NORMAL || w.hasStorm())
            return 0;
        long t = Math.floorMod(w.getTime() + 500, 24000L); // 0 = nascer do sol
        if (t > 13000)
            return 0;
        return Math.max(0.15, Math.sin(Math.PI * t / 13000.0));
    }

    static boolean exposto(Player pl) {
        if (intensidade(pl.getWorld()) <= 0 || pl.isInWater())
            return false;
        Block olhos = pl.getEyeLocation().getBlock();
        return olhos.getLightFromSky() >= 14;
    }

    enum Protecao {
        NENHUMA, CAPACETE, TOTAL
    }

    private Protecao protecao(Player pl) {
        long t = agora();
        if (ate(pl, kFiltro) > t || ate(pl, kAtaduras) > t)
            return Protecao.TOTAL;
        var inv = pl.getInventory();
        if ("sombrinha".equals(idMundo(inv.getItemInOffHand())))
            return Protecao.TOTAL;
        ItemStack cab = inv.getHelmet();
        if ("capuz_sombrio".equals(idMundo(cab)))
            return Protecao.TOTAL;
        if (couro(cab) && couro(inv.getChestplate()) && couro(inv.getLeggings()) && couro(inv.getBoots()))
            return Protecao.TOTAL;
        if (cab != null && !cab.getType().isAir() && !p.racas.ehAcessorio(cab))
            return Protecao.CAPACETE;
        return Protecao.NENHUMA;
    }

    private static boolean couro(ItemStack it) {
        return it != null && it.getType().name().startsWith("LEATHER_");
    }

    private String motivo(Player pl) {
        long t = agora();
        if (ate(pl, kFiltro) > t)
            return "filtro solar " + (ate(pl, kFiltro) - t) / 60000 + "min";
        if (ate(pl, kAtaduras) > t)
            return "ataduras " + (ate(pl, kAtaduras) - t) / 60000 + "min";
        if ("sombrinha".equals(idMundo(pl.getInventory().getItemInOffHand())))
            return "sombrinha";
        if ("capuz_sombrio".equals(idMundo(pl.getInventory().getHelmet())))
            return "capuz";
        return "roupa de couro";
    }

    private void sol(Player pl, Raca r, int n) {
        PersistentDataContainer d = pl.getPersistentDataContainer();
        double exp = num(pl, kExp, 0);
        boolean sobEclipse = p.climaLocal != null && p.climaLocal.protegidoDoSol(pl.getLocation());
        boolean exp0 = !sobEclipse && exposto(pl);
        Protecao pr = exp0 ? protecao(pl) : Protecao.TOTAL;
        double forca = intensidade(pl.getWorld());
        if (exp0 && pr != Protecao.TOTAL)
            exp += 0.35 + 0.65 * forca;
        else
            exp = Math.max(0, exp - 2);
        d.set(kExp, PersistentDataType.DOUBLE, exp);
        boolean capacete = pr == Protecao.CAPACETE;
        if (r == Raca.ELFO_SOMBRIO) {
            double f = capacete ? 3 : 1;
            if (exp >= 3 * f)
                efeito(pl, PotionEffectType.WEAKNESS, 0);
            if (exp >= 10 * f)
                efeito(pl, PotionEffectType.SLOWNESS, 0);
            if (exp >= 20 * f)
                efeito(pl, PotionEffectType.DARKNESS, 0);
            if (exp >= 45 * f)
                efeito(pl, PotionEffectType.BLINDNESS, 0);
            if (exp0 && pr != Protecao.TOTAL && exp > 0)
                pl.sendActionBar(Component.text(
                        "☀ Ofuscado pelo sol" + (exp >= 20 * f ? ": a vista escurece!" : "")
                                + (capacete ? " · o capacete ajuda um pouco" : " · procure sombra"),
                        NamedTextColor.YELLOW));
            else if (exp0 && n % 15 == 0)
                pl.sendActionBar(Component.text("☂ Protegido do sol (" + motivo(pl) + ")", NamedTextColor.GRAY));
            return;
        }
        int limite = capacete ? 10 : 3;
        if (exp >= limite && exp0 && pr != Protecao.TOTAL) {
            pl.setFireTicks(Math.max(pl.getFireTicks(), 40));
            if (capacete)
                queimandoComCapacete.add(pl.getUniqueId());
            else
                queimandoComCapacete.remove(pl.getUniqueId());
            pl.sendActionBar(Component.text(
                    "☀ Queimando no sol!" + (capacete ? " O capacete reduz o dano pela metade." : " Procure sombra."),
                    NamedTextColor.RED));
        } else {
            queimandoComCapacete.remove(pl.getUniqueId());
            if (exp0 && pr != Protecao.TOTAL)
                pl.sendActionBar(
                        Component.text("☀ Sol: queima em " + (int) Math.ceil((limite - exp) / (0.35 + 0.65 * forca))
                                + "s" + (capacete ? " (o capacete atrasa)" : ""), NamedTextColor.GOLD));
            else if (exp0 && n % 15 == 0)
                pl.sendActionBar(Component.text("☂ Protegido do sol (" + motivo(pl) + ")", NamedTextColor.GRAY));
        }
    }

    private void efeito(Player pl, PotionEffectType t, int amp) {
        pl.addPotionEffect(new PotionEffect(t, 50, amp, true, false, true));
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void dano(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player pl))
            return;
        var c = e.getCause();
        if ((c == EntityDamageEvent.DamageCause.FIRE_TICK || c == EntityDamageEvent.DamageCause.FIRE)
                && queimandoComCapacete.contains(pl.getUniqueId()))
            e.setDamage(e.getDamage() * 0.5);
    }

    @EventHandler
    public void morte(PlayerDeathEvent e) {
        Player pl = e.getPlayer();
        var ultimo = pl.getLastDamageCause();
        if (raca(pl) != Raca.VAMPIRO || ultimo == null)
            return;
        var c = ultimo.getCause();
        if ((c == EntityDamageEvent.DamageCause.FIRE_TICK || c == EntityDamageEvent.DamageCause.FIRE)
                && num(pl, kExp, 0) >= 3) {
            ItemStack cinzas = itemMundo("cinzas_vampiro", 1 + new Random().nextInt(2));
            if (cinzas != null)
                e.getDrops().add(cinzas);
        }
        pl.getPersistentDataContainer().set(kExp, PersistentDataType.DOUBLE, 0.0);
    }

    // ================================================================ água
    // (tritões)
    private boolean quente(Player pl) {
        Block b = pl.getLocation().getBlock();
        return b.getTemperature() >= 1.5;
    }

    private static boolean marOuRio(Block b) {
        String k = b.getBiome().getKey().getKey();
        return k.contains("ocean") || k.contains("river") || k.contains("beach") || k.contains("recife")
                || k.contains("mar");
    }

    public double hidratacao(Player pl) {
        return num(pl, kHid, 100);
    }

    private void hidratar(Player pl, double v) {
        pl.getPersistentDataContainer().set(kHid, PersistentDataType.DOUBLE, Math.max(0, Math.min(100, v)));
    }

    private void agua(Player pl, int n) {
        double h = hidratacao(pl), antes = h;
        boolean molhado = pl.isInWaterOrRain() || (p.climaLocal != null && p.climaLocal.emChuvaLocal(pl.getLocation()));
        if (ate(pl, kAnfibia) > agora())
            h = 100;
        else if (molhado)
            h += 10;
        else {
            double perda = 1.0 / 3.0;
            if (pl.getWorld().getEnvironment() == World.Environment.NETHER)
                perda *= 10;
            else if (quente(pl))
                perda *= 3;
            if ("peitoral_escamas".equals(idMundo(pl.getInventory().getChestplate())))
                perda *= 0.5;
            h -= perda;
        }
        h = Math.max(0, Math.min(100, h));
        hidratar(pl, h);
        if (h < 30)
            efeito(pl, PotionEffectType.SLOWNESS, h < 10 ? 1 : 0);
        if (h < 10) {
            efeito(pl, PotionEffectType.WEAKNESS, 0);
            if (n % 3 == 0 && pl.getHealth() > 2.0)
                pl.damage(1.0);
        }
        if ((h < 100 || antes < 100) && (n % 2 == 0 || h < 30 || h > antes)) {
            int cheios = (int) Math.round(h / 10);
            NamedTextColor cor = h < 10 ? NamedTextColor.RED : h < 30 ? NamedTextColor.GOLD : NamedTextColor.AQUA;
            pl.sendActionBar(Component.text("💧 Hidratação " + (int) h + "% ", cor)
                    .append(Component.text("▮".repeat(cheios), cor))
                    .append(Component.text("▯".repeat(10 - cheios), NamedTextColor.DARK_GRAY))
                    .append(Component.text(h > antes ? "  ↑" : h < 30 ? "  procure água!" : "", cor)));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void balde(PlayerBucketEmptyEvent e) {
        Player pl = e.getPlayer();
        if (raca(pl) != Raca.TRITAO || e.getBucket() != Material.WATER_BUCKET)
            return;
        if (marOuRio(e.getBlock()))
            return;
        long falta = ate(pl, kBalde) - agora();
        if (falta > 0) {
            pl.sendActionBar(Component.text(
                    "💧 A pele ainda está úmida: o balde só ajuda de novo em " + (falta / 1000 + 1) + "s",
                    NamedTextColor.GRAY));
            return;
        }
        hidratar(pl, hidratacao(pl) + 20);
        pl.getPersistentDataContainer().set(kBalde, PersistentDataType.LONG, agora() + 60000);
        pl.sendActionBar(Component.text("💧 +20% de hidratação (água doce de balde ajuda pouco)", NamedTextColor.AQUA));
    }

    // ================================================================ itens
    @EventHandler(priority = EventPriority.HIGH)
    public void usar(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK)
            return;
        ItemStack it = e.getItem();
        String id = idMundo(it);
        if (id == null)
            return;
        Player pl = e.getPlayer();
        switch (id) {
            case "ataduras_mumia" -> {
                e.setCancelled(true);
                if (e.getHand() != EquipmentSlot.HAND && e.getHand() != EquipmentSlot.OFF_HAND)
                    return;
                if (!sofreComSol(raca(pl))) {
                    pl.sendActionBar(Component.text(
                            "As ataduras protegem do sol quem sofre com ele (vampiros, mortos-vivos e elfos sombrios).",
                            NamedTextColor.GRAY));
                    return;
                }
                it.setAmount(it.getAmount() - 1);
                pl.getPersistentDataContainer().set(kAtaduras, PersistentDataType.LONG,
                        Math.max(agora(), ate(pl, kAtaduras)) + 20 * 60000L);
                pl.getWorld().playSound(pl.getLocation(), Sound.ITEM_ARMOR_EQUIP_LEATHER, 1f, 0.8f);
                pl.sendMessage(Component.text("Você se enfaixou: protegido do sol por "
                        + (ate(pl, kAtaduras) - agora()) / 60000 + " minutos.", NamedTextColor.GOLD));
            }
            case "cantil_mares" -> {
                e.setCancelled(true);
                if (e.getHand() != EquipmentSlot.HAND)
                    return;
                int cargas = it.getItemMeta().getPersistentDataContainer().getOrDefault(kCargas,
                        PersistentDataType.INTEGER, 0);
                Block alvo = pl.getTargetBlockExact(5, FluidCollisionMode.ALWAYS);
                boolean aguaSalgada = alvo != null && alvo.getType() == Material.WATER && marOuRio(alvo)
                        || pl.isInWater() && marOuRio(pl.getLocation().getBlock());
                if (aguaSalgada && cargas < 3) {
                    cargas(it, 3);
                    pl.getWorld().playSound(pl.getLocation(), Sound.ITEM_BOTTLE_FILL, 1f, 1f);
                    pl.sendActionBar(Component.text("Cantil cheio: 3 goles", NamedTextColor.AQUA));
                    return;
                }
                if (alvo != null && alvo.getType() == Material.WATER && !aguaSalgada) {
                    pl.sendActionBar(Component.text("O cantil só se enche no mar ou num rio.", NamedTextColor.GRAY));
                    return;
                }
                if (cargas <= 0) {
                    pl.sendActionBar(Component.text("Cantil vazio. Encha no mar ou num rio.", NamedTextColor.GRAY));
                    return;
                }
                if (raca(pl) != Raca.TRITAO) {
                    pl.sendActionBar(
                            Component.text("Água salgada... só um tritão aproveita isso.", NamedTextColor.GRAY));
                    return;
                }
                if (hidratacao(pl) >= 100) {
                    pl.sendActionBar(Component.text("Você já está hidratado.", NamedTextColor.GRAY));
                    return;
                }
                cargas(it, cargas - 1);
                hidratar(pl, hidratacao(pl) + 50);
                pl.getWorld().playSound(pl.getLocation(), Sound.ENTITY_GENERIC_DRINK, 1f, 1f);
                pl.sendActionBar(Component.text("💧 +50% de hidratação · restam " + (cargas - 1) + " goles",
                        NamedTextColor.AQUA));
            }
            default -> {
            }
        }
    }

    private void cargas(ItemStack it, int n) {
        it.editMeta(m -> m.getPersistentDataContainer().set(kCargas, PersistentDataType.INTEGER, n));
        List<Component> lore = new ArrayList<>();
        lore.add(Component
                .text("3 goles: cada um devolve 50% de hidratação. Encha no mar ou num rio", NamedTextColor.GRAY)
                .decoration(TextDecoration.ITALIC, false));
        lore.add(Component.text("Goles: " + "●".repeat(n) + "○".repeat(3 - n), NamedTextColor.AQUA)
                .decoration(TextDecoration.ITALIC, false));
        it.setData(DataComponentTypes.LORE, ItemLore.lore(lore));
    }

    @EventHandler(ignoreCancelled = true)
    public void beber(PlayerItemConsumeEvent e) {
        String id = idMundo(e.getItem());
        if (id == null)
            return;
        Player pl = e.getPlayer();
        switch (id) {
            case "elixir_filtro_solar", "elixir_filtro_forte" -> {
                long min = id.equals("elixir_filtro_forte") ? 20 : 6;
                pl.getPersistentDataContainer().set(kFiltro, PersistentDataType.LONG,
                        Math.max(agora(), ate(pl, kFiltro)) + min * 60000L);
                pl.sendMessage(
                        Component.text("Filtro solar ativo por " + (ate(pl, kFiltro) - agora()) / 60000 + " minutos.",
                                NamedTextColor.GOLD));
            }
            case "pocao_pele_anfibia" -> {
                pl.getPersistentDataContainer().set(kAnfibia, PersistentDataType.LONG, agora() + 8 * 60000L);
                if (raca(pl) == Raca.TRITAO) {
                    hidratar(pl, 100);
                    pl.sendMessage(Component.text("Pele anfíbia: hidratação travada em 100% por 8 minutos.",
                            NamedTextColor.AQUA));
                }
            }
            default -> {
            }
        }
    }

    /** A sombrinha ocupa a mão secundária e impede arcos, bestas e tridentes. */
    @EventHandler(ignoreCancelled = true)
    public void arco(EntityShootBowEvent e) {
        if (e.getEntity() instanceof Player pl && "sombrinha".equals(idMundo(pl.getInventory().getItemInOffHand()))) {
            e.setCancelled(true);
            pl.sendActionBar(Component.text("Com a sombrinha na mão não dá para atirar.", NamedTextColor.GRAY));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void tridente(ProjectileLaunchEvent e) {
        if (e.getEntity() instanceof Trident t && t.getShooter() instanceof Player pl
                && "sombrinha".equals(idMundo(pl.getInventory().getItemInOffHand()))) {
            e.setCancelled(true);
            pl.sendActionBar(Component.text("Com a sombrinha na mão não dá para arremessar.", NamedTextColor.GRAY));
        }
    }

    /**
     * Ataduras só as múmias fazem; Pó de Fada só as fadas: o resto compra delas.
     */
    private Raca exigida(String id) {
        return switch (id == null ? "" : id) {
            case "ataduras_mumia" -> Raca.MUMIA;
            case "po_de_fada" -> Raca.FADA;
            default -> null;
        };
    }

    @EventHandler
    public void preparar(PrepareItemCraftEvent e) {
        ItemStack res = e.getInventory().getResult();
        Raca precisa = exigida(idMundo(res));
        if (precisa == null)
            return;
        if (!(e.getView().getPlayer() instanceof Player pl) || raca(pl) != precisa)
            e.getInventory().setResult(null);
    }

    @EventHandler(ignoreCancelled = true)
    public void fabricar(CraftItemEvent e) {
        Raca precisa = exigida(idMundo(e.getRecipe().getResult()));
        if (precisa == null)
            return;
        if (!(e.getWhoClicked() instanceof Player pl) || raca(pl) != precisa) {
            e.setCancelled(true);
            e.getWhoClicked().sendMessage(Component.text(
                    "Só " + (precisa == Raca.MUMIA ? "múmias" : "fadas") + " sabem fazer isso. Compre de quem sabe.",
                    NamedTextColor.RED));
        }
    }

    @EventHandler
    public void sair(PlayerQuitEvent e) {
        queimandoComCapacete.remove(e.getPlayer().getUniqueId());
        passo.remove(e.getPlayer().getUniqueId());
    }

    private ItemStack itemMundo(String id, int q) {
        try {
            var m = Bukkit.getPluginManager().getPlugin("ReinosMundo");
            if (m == null || !m.isEnabled())
                return null;
            Object itens = m.getClass().getField("itens").get(m);
            return (ItemStack) itens.getClass().getMethod("criar", String.class, int.class).invoke(itens, id, q);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            return null;
        }
    }

    /** Texto para /raca e /reinos ajuda. */
    public String estado(Player pl) {
        Raca r = raca(pl);
        if (r == Raca.TRITAO)
            return "Hidratação: " + (int) hidratacao(pl) + "%";
        if (sofreComSol(r))
            return "Sol: "
                    + (exposto(pl) ? (protecao(pl) == Protecao.TOTAL ? "protegido (" + motivo(pl) + ")" : "exposto")
                            : "na sombra");
        return null;
    }
}
