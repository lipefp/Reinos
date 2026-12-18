package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import br.reinos.modelo.Raca;
import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

/**
 * Passivas das armas raciais (tiers 1–3) e os passivos do Gnomo (Corpo Compacto e Olho de Joalheiro).
 * Todo dano extra em área passa por {@link Combate#pode}, então segue as mesmas regras de PvP e de reino.
 */
public final class PassivasArmas implements Listener {
    private final ReinosPlugin p;
    private final NamespacedKey kFlecha, kFera, kAliado;
    private boolean extra;                       // evita que dano extra (área, sangramento, magia) dispare passivas de novo
    private final Map<UUID, Long> esperas = new HashMap<>();
    private final Map<UUID, Long> cargaTelurica = new HashMap<>();
    private final Map<UUID, UUID> aliados = new HashMap<>();          // esqueleto aliado -> dono
    private final Map<UUID, BlockFace> faces = new HashMap<>();
    private final Set<String> colocados = Collections.newSetFromMap(new LinkedHashMap<>() {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Boolean> e) { return size() > 20000; }
    });
    private boolean minerando;

    public PassivasArmas(ReinosPlugin p) {
        this.p = p;
        kFlecha = new NamespacedKey(p, "flecha_racial");
        kFera = new NamespacedKey(p, "fera");
        kAliado = new NamespacedKey(p, "esqueleto_aliado");
        Bukkit.getScheduler().runTaskTimer(p, this::tique, 40L, 40L);
    }

    // ------------------------------------------------------------------ utilidades
    private record Em(Raca r, int t) {}
    private Em arma(ItemStack it) { Raca r = p.armas.raca(it); return r == null ? null : new Em(r, p.armas.nivel(it)); }
    private Em naMao(Player pl) { return arma(pl.getInventory().getItemInMainHand()); }
    private Raca raca(Player pl) { Dados.Jogador j = p.armazem.jogadores.get(pl.getUniqueId()); return j == null ? null : j.raca; }
    private boolean espera(Player pl, String o, long ms) {
        UUID k = UUID.nameUUIDFromBytes((pl.getUniqueId() + o).getBytes());
        long agora = System.currentTimeMillis();
        if (esperas.getOrDefault(k, 0L) > agora) return true;
        esperas.put(k, agora + ms); return false;
    }
    private static boolean chance(double c) { return Math.random() < c; }
    private static void fx(Location l, Particle pa, int n) { l.getWorld().spawnParticle(pa, l, n, .35, .35, .35, .02); }
    private void efeito(LivingEntity e, PotionEffectType t, int ticks, int amp) { e.addPotionEffect(new PotionEffect(t, ticks, amp, false, true, true)); }

    /** Dano extra seguindo as regras de combate. */
    private void ferir(Player pl, LivingEntity alvo, double dano) {
        if (dano <= 0 || !p.combate.pode(pl, alvo)) return;
        boolean antes = extra; extra = true;
        try { int nd = alvo.getNoDamageTicks(); alvo.setNoDamageTicks(0); alvo.damage(dano, pl); if (alvo.isValid()) alvo.setNoDamageTicks(Math.max(nd, alvo.getNoDamageTicks())); }
        finally { extra = antes; }
        if (alvo instanceof Player o) p.aventura.marcarCombate(o);
    }
    /** Inimigos válidos ao redor (monstros, jogadores e o mesmo tipo do alvo principal). */
    private List<LivingEntity> ao(Player pl, Location c, double raio, LivingEntity menos) {
        List<LivingEntity> l = new ArrayList<>();
        for (Entity e : c.getWorld().getNearbyEntities(c, raio, raio, raio))
            if (e instanceof LivingEntity le && le != menos && le != pl && (le instanceof Enemy || le instanceof Player || (menos != null && le.getType() == menos.getType()))
                    && !aliados.containsKey(le.getUniqueId()) && p.combate.pode(pl, le)) l.add(le);
        return l;
    }
    private void sangrar(Player pl, LivingEntity alvo, int pulsos) {
        int[] n = {0};
        Bukkit.getScheduler().runTaskTimer(p, t -> {
            if (++n[0] > pulsos || !pl.isOnline() || alvo.isDead() || !alvo.isValid()) { t.cancel(); return; }
            ferir(pl, alvo, 1); fx(alvo.getLocation().add(0, 1, 0), Particle.DAMAGE_INDICATOR, 2);
        }, 20, 20);
    }
    private void roubarVida(Player pl, double dano, double fracao) {
        double max = pl.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue();
        pl.setHealth(Math.min(max, pl.getHealth() + dano * fracao));
    }
    private static boolean pelasCostas(Player pl, LivingEntity v) {
        Vector olhar = v.getLocation().getDirection().setY(0), ate = v.getLocation().toVector().subtract(pl.getLocation().toVector()).setY(0);
        return olhar.lengthSquared() > 0 && ate.lengthSquared() > 0 && olhar.normalize().dot(ate.normalize()) > 0.5;
    }
    private static boolean quente(Player pl) {
        return pl.getWorld().getEnvironment() == World.Environment.NETHER || pl.getLocation().getBlock().getTemperature() >= 1.5;
    }

    // ------------------------------------------------------------------ golpes corpo a corpo
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void golpe(EntityDamageByEntityEvent e) {
        if (extra) return;
        if (e.getDamager() instanceof AbstractArrow a && a.getPersistentDataContainer().has(kFlecha) && e.getEntity() instanceof LivingEntity) { flechaAcertou(e, a); return; }
        if (e.getDamager() instanceof Trident tr && e.getEntity() instanceof LivingEntity v) { tridente(e, tr, v); return; }
        if (!(e.getDamager() instanceof Player pl) || !(e.getEntity() instanceof LivingEntity v) || e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        Em a = naMao(pl);
        if (a == null || a.r() == Raca.ELFO || a.r() == Raca.FADA || a.r() == Raca.GNOMO || a.r() == Raca.KITSUNE) return;
        int t = a.t();
        boolean cheio = pl.getAttackCooldown() > 0.85f;
        switch (a.r()) {
            case HUMANO -> { if (t >= 2 && v instanceof Monster) e.setDamage(e.getDamage() * 1.2); }
            case ANAO -> {
                if (t >= 2 && cheio) { Vector d = v.getLocation().toVector().subtract(pl.getLocation().toVector()).setY(0); if (d.lengthSquared() > .01) v.setVelocity(v.getVelocity().add(d.normalize().multiply(.6).setY(.25))); }
                if (t >= 3) quebrarEscudo(v, 100);
            }
            case GNOMO -> {
                if (t >= 3 && cheio && chance(.3)) {
                    fx(v.getLocation().add(0, 1, 0), Particle.WAX_ON, 14);
                    v.getWorld().playSound(v.getLocation(), Sound.BLOCK_AMETHYST_CLUSTER_BREAK, .8f, 1.3f);
                    for (LivingEntity o : ao(pl, v.getLocation(), 3, v)) ferir(pl, o, 3);
                }
            }
            case GOBLIN -> {
                double c = t == 1 ? .25 : .4;
                if (chance(c)) efeito(v, PotionEffectType.POISON, 80, t >= 3 ? 1 : 0);
                if (t >= 3 && cheio && chance(.2)) roubar(pl, v);
            }
            case ELFO_SOMBRIO -> {
                boolean costas = pelasCostas(pl, v), escuro = pl.getLocation().getBlock().getLightLevel() <= 7;
                boolean critico = t == 1 ? costas : (costas || escuro);
                if (critico && cheio) {
                    e.setDamage(e.getDamage() * (t == 1 ? 1.6 : t == 2 ? 1.8 : 2.2));
                    fx(v.getLocation().add(0, 1, 0), Particle.ENCHANTED_HIT, 10);
                    if (t >= 2) efeito(v, PotionEffectType.BLINDNESS, 40, 0);
                }
            }
            case ORC -> {
                quebrarEscudo(v, 100);
                if (t >= 2 && cheio) {
                    Vector dir = pl.getLocation().getDirection().setY(0).normalize();
                    for (LivingEntity o : ao(pl, pl.getLocation(), 3.5, v)) {
                        Vector d = o.getLocation().toVector().subtract(pl.getLocation().toVector()).setY(0);
                        if (d.lengthSquared() > .01 && dir.dot(d.normalize()) > .5) ferir(pl, o, e.getDamage() * .4);
                    }
                    fx(pl.getLocation().add(dir.multiply(1.5)).add(0, 1, 0), Particle.SWEEP_ATTACK, 3);
                    sangrar(pl, v, 4);
                }
            }
            case MEIO_GIGANTE -> {
                efeito(v, PotionEffectType.SLOWNESS, 60, 0);
                if (t >= 2 && cheio) {
                    fx(v.getLocation(), Particle.CLOUD, 30);
                    v.getWorld().playSound(v.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, .5f, .6f);
                    List<LivingEntity> onda = ao(pl, v.getLocation(), 3, v);
                    for (LivingEntity o : onda) {
                        ferir(pl, o, e.getDamage() * .4);
                        Vector d = o.getLocation().toVector().subtract(v.getLocation().toVector()).setY(0);
                        if (d.lengthSquared() > .01) o.setVelocity(d.normalize().multiply(.7).setY(t >= 3 ? .9 : .3));
                    }
                    if (t >= 3) Bukkit.getScheduler().runTask(p, () -> { if (v.isValid()) v.setVelocity(v.getVelocity().setY(.9)); });
                }
            }
            case DRACONIANO -> {
                v.setFireTicks(Math.max(v.getFireTicks(), t == 1 ? 60 : 100));
                if (t >= 3 && cheio) {
                    fx(v.getLocation().add(0, 1, 0), Particle.FLAME, 25);
                    for (LivingEntity o : ao(pl, v.getLocation(), 3, v)) { ferir(pl, o, 2); o.setFireTicks(Math.max(o.getFireTicks(), 60)); }
                }
            }
            case MORTO_VIVO -> {
                if (t >= 2 && cheio) { for (LivingEntity o : ao(pl, v.getLocation(), 2.5, v)) ferir(pl, o, e.getDamage() * .5); fx(v.getLocation().add(0, 1, 0), Particle.SWEEP_ATTACK, 2); }
                if (t >= 3) efeito(v, PotionEffectType.WITHER, 60, 1);
            }
            case TRITAO -> { if (pl.isInWater()) e.setDamage(e.getDamage() + 2.5); if (t >= 3) raio(pl, v, e); }
            case LICANTROPO -> {
                boolean fera = "sim".equals(pl.getPersistentDataContainer().get(kFera, PersistentDataType.STRING));
                if (Racas.noite(pl)) e.setDamage(e.getDamage() + (t == 1 ? 2 : 3));
                if (t >= 3 && fera) e.setDamage(e.getDamage() + 5);
                if (t >= 2 && cheio) sangrar(pl, v, 3);
                if (t >= 3) roubarVida(pl, e.getDamage(), .15);
            }
            case VAMPIRO -> {
                if (cheio) sangrar(pl, v, 3);
                if (t >= 2) roubarVida(pl, e.getDamage(), t == 2 ? .15 : .25);
            }
            case MUMIA -> {
                efeito(v, PotionEffectType.HUNGER, 100, t >= 2 ? 1 : 0);
                efeito(v, PotionEffectType.BLINDNESS, 20, 0);
                if (t >= 2) {
                    efeito(v, PotionEffectType.WEAKNESS, 80, 0);
                    for (LivingEntity o : ao(pl, v.getLocation(), 3, v)) { efeito(o, PotionEffectType.HUNGER, 100, 1); efeito(o, PotionEffectType.WEAKNESS, 80, 0); }
                }
                if (t >= 3 && cheio && chance(.2) && !espera(pl, "areia", 12000)) tempestade(pl, v.getLocation());
            }
            case SACI -> {
                if (!pl.isOnGround() && cheio) e.setDamage(e.getDamage() * 1.2);
                efeito(pl, PotionEffectType.SPEED, 40, 0);
                if (t >= 2 && cheio) {
                    Vector emp = v.getLocation().toVector().subtract(pl.getLocation().toVector()).setY(0);
                    if (emp.lengthSquared() > .01) v.setVelocity(v.getVelocity().add(emp.normalize().multiply(.45).setY(.25)));
                }
                if (t >= 3 && cheio && !espera(pl, "saci_vento", 4000)) rajada(pl, v.getLocation());
            }
            case ANANSI -> {
                if (v.hasPotionEffect(PotionEffectType.SLOWNESS)) e.setDamage(e.getDamage() * (t >= 3 ? 1.25 : 1.15));
                efeito(v, PotionEffectType.SLOWNESS, 50, t >= 2 ? 1 : 0);
                if (t >= 2 && chance(.35)) efeito(v, PotionEffectType.POISON, 60, 0);
            }
            case VALHALLA -> {
                if (t >= 2 && cheio) quebrarEscudo(v, 80);
                if (cheio && !espera(pl, "valhalla_aura", 5000)) {
                    efeito(pl, PotionEffectType.RESISTANCE, 60, 0);
                    if (t >= 2) for (Player al : pl.getWorld().getPlayers()) if (al != pl && al.getLocation().distanceSquared(pl.getLocation()) <= 64 && !p.combate.pode(pl, al)) efeito(al, PotionEffectType.ABSORPTION, 80, 0);
                }
            }
            case ARBOREO -> {
                efeito(v, PotionEffectType.SLOWNESS, 40, 0);
                if (cheio && !espera(pl, "arboreo_seiva", 4000)) {
                    Bukkit.getScheduler().runTaskLater(p, () -> {
                        if (!pl.isOnline() || pl.isDead()) return;
                        double max = pl.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue();
                        pl.setHealth(Math.min(max, pl.getHealth() + (t >= 3 ? 3.0 : 2.0)));
                        fx(pl.getLocation().add(0, 1, 0), Particle.HAPPY_VILLAGER, 8);
                    }, 30L);
                }
            }
            default -> {}
        }
    }

    private void quebrarEscudo(LivingEntity v, int ticks) {
        if (v instanceof Player o && o.isBlocking()) { o.setCooldown(Material.SHIELD, ticks); o.getWorld().playSound(o.getLocation(), Sound.ITEM_SHIELD_BREAK, 1f, 1f); }
    }

    private void roubar(Player pl, LivingEntity v) {
        Material[] valiosos = {Material.EMERALD, Material.GOLD_INGOT, Material.GOLD_NUGGET};
        if (v instanceof Player o) {
            for (Material m : valiosos) {
                int slot = o.getInventory().first(m);
                if (slot < 0) continue;
                ItemStack it = o.getInventory().getItem(slot);
                it.setAmount(it.getAmount() - 1);
                pl.getInventory().addItem(new ItemStack(m, 1)).values().forEach(s -> pl.getWorld().dropItem(pl.getLocation(), s));
                pl.sendActionBar(Component.text("Você surrupiou 1 " + m.name().toLowerCase(Locale.ROOT).replace('_', ' ') + "!", NamedTextColor.GOLD));
                return;
            }
        } else if (v instanceof Enemy) {
            v.getWorld().dropItemNaturally(v.getLocation(), new ItemStack(Material.GOLD_NUGGET, 1 + (int) (Math.random() * 2)));
        }
    }

    private void tempestade(Player pl, Location c) {
        int[] n = {0};
        c.getWorld().playSound(c, Sound.WEATHER_RAIN_ABOVE, 1f, .5f);
        Bukkit.getScheduler().runTaskTimer(p, t -> {
            if (++n[0] > 6 || !pl.isOnline()) { t.cancel(); return; }
            c.getWorld().spawnParticle(Particle.WHITE_ASH, c.clone().add(0, 1, 0), 120, 2.5, 1.2, 2.5, .05);
            for (LivingEntity o : ao(pl, c, 4, null)) { efeito(o, PotionEffectType.BLINDNESS, 40, 0); efeito(o, PotionEffectType.WITHER, 40, 0); ferir(pl, o, 1); }
        }, 0, 10);
    }

    private void raio(Player pl, LivingEntity v, EntityDamageByEntityEvent e) {
        boolean molhado = v.isInWater() || v.getWorld().hasStorm() && v.getLocation().getBlock().getLightFromSky() >= 14;
        if (!molhado || !chance(.3) || espera(pl, "raio", 5000)) return;
        v.getWorld().strikeLightningEffect(v.getLocation());
        e.setDamage(e.getDamage() + 4);
    }

    // ------------------------------------------------------------------ tridente arremessado
    private void tridente(EntityDamageByEntityEvent e, Trident tr, LivingEntity v) {
        Em a = arma(tr.getItemStack());
        if (a == null) return;
        double dano = ArmasRaciais.perfil(a.r()).dano(a.t());
        if (tr.getShooter() instanceof Player pl) { if (pl.isInWater() || v.isInWater()) dano += 2.5; e.setDamage(dano); if (a.t() >= 3) raio(pl, v, e); }
        else e.setDamage(dano);
    }

    // ------------------------------------------------------------------ arco élfico
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void disparo(EntityShootBowEvent e) {
        if (!(e.getEntity() instanceof Player pl) || !(e.getProjectile() instanceof AbstractArrow a)) return;
        Em em = arma(e.getBow());
        if (em == null || em.r() != Raca.ELFO) return;
        int t = em.t();
        a.setDamage(ArmasRaciais.perfil(Raca.ELFO).dano(t) / 3.0);   // flecha a toda força ≈ dano da tabela
        a.getPersistentDataContainer().set(kFlecha, PersistentDataType.INTEGER, t);
        a.setGravity(false);
        if (t >= 2) a.setPierceLevel(Math.max(1, a.getPierceLevel()));
        if (t >= 3) { e.setConsumeItem(false); a.setPickupStatus(AbstractArrow.PickupStatus.CREATIVE_ONLY); pl.updateInventory(); }
        Bukkit.getScheduler().runTaskLater(p, () -> { if (a.isValid() && !a.isInBlock()) a.remove(); }, t == 1 ? 50 : 70);
    }

    private void flechaAcertou(EntityDamageByEntityEvent e, AbstractArrow a) {
        int t = a.getPersistentDataContainer().getOrDefault(kFlecha, PersistentDataType.INTEGER, 1);
        if (t >= 3 && a.getShooter() instanceof Player pl) rajada(pl, e.getEntity().getLocation());
    }

    @EventHandler(ignoreCancelled = true)
    public void flechaBloco(ProjectileHitEvent e) {
        if (e.getHitBlock() == null || !(e.getEntity() instanceof AbstractArrow a) || !(a.getShooter() instanceof Player pl)) return;
        if (a.getPersistentDataContainer().getOrDefault(kFlecha, PersistentDataType.INTEGER, 0) >= 3) { rajada(pl, a.getLocation()); a.remove(); }
    }

    private void rajada(Player pl, Location c) {
        c.getWorld().spawnParticle(Particle.GUST, c.clone().add(0, .5, 0), 3, .5, .3, .5, 0);
        c.getWorld().playSound(c, Sound.ENTITY_BREEZE_WIND_BURST, .8f, 1.1f);
        for (LivingEntity o : ao(pl, c, 3, null)) {
            Vector d = o.getLocation().toVector().subtract(c.toVector()).setY(0);
            if (d.lengthSquared() < .01) d = new Vector(0, 0, 0);
            o.setVelocity(o.getVelocity().add((d.lengthSquared() > 0 ? d.normalize().multiply(.9) : d).setY(.5)));
        }
    }

    // ------------------------------------------------------------------ varinha da fada
    @EventHandler(priority = EventPriority.HIGH)
    public void varinha(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK)) return;
        Player pl = e.getPlayer();
        Em a = naMao(pl);
        if (a == null || (a.r() != Raca.FADA && a.r() != Raca.GNOMO && a.r() != Raca.KITSUNE) || !p.aventura.jogando(pl)) return;
        e.setCancelled(true);
        if (pl.hasCooldown(Material.BLAZE_ROD)) return;
        int t = a.t();
        if (a.r() == Raca.KITSUNE) {
            int cdTicks = t == 1 ? 26 : t == 2 ? 24 : t == 3 ? 22 : 20;
            pl.setCooldown(Material.BLAZE_ROD, cdTicks);
            double alcance = t == 1 ? 14 : t == 2 ? 18 : t == 3 ? 21 : 24;
            double dano = ArmasRaciais.perfil(Raca.KITSUNE).dano(t);
            Location olho = pl.getEyeLocation();
            Vector dir = olho.getDirection();
            RayTraceResult hit = pl.getWorld().rayTrace(olho, dir, alcance, FluidCollisionMode.NEVER, true, 0.45,
                    en -> en instanceof LivingEntity le && le != pl && !aliados.containsKey(le.getUniqueId()) && p.combate.pode(pl, le));
            double dist = hit == null ? alcance : hit.getHitPosition().distance(olho.toVector());
            for (double d = 1; d < dist; d += .6) pl.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, olho.clone().add(dir.clone().multiply(d)), 1, 0, 0, 0, 0);
            pl.getWorld().playSound(olho, Sound.ENTITY_BLAZE_SHOOT, .8f, 1.4f);
            if (hit == null || !(hit.getHitEntity() instanceof LivingEntity alvo)) return;
            ferir(pl, alvo, dano);
            p.aventura.marcarCombate(pl);
            fx(alvo.getLocation().add(0, 1, 0), Particle.FLAME, 10);
            if (t >= 3) efeito(alvo, PotionEffectType.BLINDNESS, 30, 0);
            if (t >= 4) alvo.setFireTicks(Math.max(alvo.getFireTicks(), 60));
            return;
        }
        if (a.r() == Raca.GNOMO) {
            int cdTicks = t == 1 ? 24 : t == 2 ? 22 : t == 3 ? 20 : 18;
            pl.setCooldown(Material.BLAZE_ROD, cdTicks);
            long agora = System.currentTimeMillis();
            long ult = cargaTelurica.getOrDefault(pl.getUniqueId(), 0L);
            boolean carregado = t >= 2 && ult > 0 && (agora - ult) >= 3000L;
            cargaTelurica.put(pl.getUniqueId(), agora);
            double alcance = t == 1 ? 12 : t == 2 ? 14 : t == 3 ? 17 : 20;
            double base = ArmasRaciais.perfil(Raca.GNOMO).dano(t);
            double mult = !carregado ? 1.0 : (t == 2 ? 1.25 : t == 3 ? 1.35 : 1.50);
            double dano = base * mult;
            Location olho = pl.getEyeLocation();
            Vector dir = olho.getDirection();
            RayTraceResult hit = pl.getWorld().rayTrace(olho, dir, alcance, FluidCollisionMode.NEVER, true, 0.4,
                    en -> en instanceof LivingEntity le && le != pl && !aliados.containsKey(le.getUniqueId()) && p.combate.pode(pl, le));
            double dist = hit == null ? alcance : hit.getHitPosition().distance(olho.toVector());
            Particle trilha = carregado ? Particle.WAX_ON : Particle.CRIT;
            for (double d = 1; d < dist; d += .6) pl.getWorld().spawnParticle(trilha, olho.clone().add(dir.clone().multiply(d)), carregado ? 2 : 1, 0, 0, 0, 0);
            pl.getWorld().playSound(olho, carregado ? Sound.BLOCK_AMETHYST_CLUSTER_BREAK : Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, carregado ? 1.1f : 1.5f);
            if (carregado) pl.sendActionBar(Component.text("✦ Carga Telúrica disparada!", NamedTextColor.GOLD));
            if (hit == null || !(hit.getHitEntity() instanceof LivingEntity alvo)) return;
            ferir(pl, alvo, dano);
            p.aventura.marcarCombate(pl);
            fx(alvo.getLocation().add(0, 1, 0), Particle.WAX_ON, carregado ? 16 : 8);
            if (carregado) {
                if (t == 2) {
                    Vector emp = dir.clone().setY(0);
                    if (emp.lengthSquared() > .01) alvo.setVelocity(alvo.getVelocity().add(emp.normalize().multiply(.45).setY(.2)));
                } else {
                    efeito(alvo, PotionEffectType.SLOWNESS, 40, 0);
                }
                if (t >= 4) {
                    for (LivingEntity o : ao(pl, alvo.getLocation(), 2.0, alvo)) {
                        ferir(pl, o, dano * 0.4);
                        fx(o.getLocation().add(0, 1, 0), Particle.CRIT, 6);
                    }
                }
            }
            return;
        }
        pl.setCooldown(Material.BLAZE_ROD, t == 1 ? 26 : t == 2 ? 24 : t == 3 ? 22 : 20);
        double alcanceFada = t == 1 ? 14 : t == 2 ? 18 : t == 3 ? 21 : 24;
        double dano = ArmasRaciais.perfil(Raca.FADA).dano(t);
        Location olho = pl.getEyeLocation();
        Vector dir = olho.getDirection();
        RayTraceResult hit = pl.getWorld().rayTrace(olho, dir, alcanceFada, FluidCollisionMode.NEVER, true, t >= 3 ? 1.1 : 0.35,
                en -> en instanceof LivingEntity le && le != pl && !aliados.containsKey(le.getUniqueId()) && p.combate.pode(pl, le));
        double dist = hit == null ? alcanceFada : hit.getHitPosition().distance(olho.toVector());
        for (double d = 1; d < dist; d += .6) pl.getWorld().spawnParticle(Particle.END_ROD, olho.clone().add(dir.clone().multiply(d)), 1, 0, 0, 0, 0);
        pl.getWorld().playSound(olho, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.6f);
        if (t >= 3) curarAliados(pl);
        if (hit == null || !(hit.getHitEntity() instanceof LivingEntity alvo)) return;
        ferir(pl, alvo, dano);
        p.aventura.marcarCombate(pl);
        fx(alvo.getLocation().add(0, 1, 0), Particle.WAX_OFF, 10);
        if (t >= 4) {
            int extras = 0;
            for (LivingEntity o : ao(pl, alvo.getLocation(), 6, alvo)) {
                if (extras++ >= 2) break;
                Location de = alvo.getLocation().add(0, 1, 0); Vector v = o.getLocation().add(0, 1, 0).toVector().subtract(de.toVector());
                for (double d = 0; d < v.length(); d += .5) pl.getWorld().spawnParticle(Particle.END_ROD, de.clone().add(v.clone().normalize().multiply(d)), 1, 0, 0, 0, 0);
                ferir(pl, o, dano * .5);
            }
            p.poderes.adiantarRecarga(pl, 2000);
        }
    }

    private void curarAliados(Player pl) {
        for (Player o : pl.getWorld().getPlayers())
            if (o.getLocation().distanceSquared(pl.getLocation()) <= 36 && (o == pl || p.combate.aliado(pl, o))) {
                double max = o.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue();
                if (o.getHealth() < max) { o.setHealth(Math.min(max, o.getHealth() + 1)); o.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, o.getLocation().add(0, 1.2, 0), 4, .3, .3, .3, 0); }
            }
    }

    // ------------------------------------------------------------------ abates
    @EventHandler(priority = EventPriority.HIGH)
    public void abate(EntityDeathEvent e) {
        Player pl = e.getEntity().getKiller();
        if (pl == null) return;
        Em a = naMao(pl);
        if (a == null) return;
        int t = a.t();
        switch (a.r()) {
            case HUMANO -> {
                e.setDroppedExp((int) Math.round(e.getDroppedExp() * (t == 1 ? 1.15 : 1.25)));
                if (t >= 3) { efeito(pl, PotionEffectType.STRENGTH, 120, 0); efeito(pl, PotionEffectType.RESISTANCE, 120, 0); }
            }
            case ELFO_SOMBRIO -> { if (t >= 3) { p.poderes.adiantarRecarga(pl, -1); pl.sendActionBar(Component.text("Manto Sombrio pronto de novo.", NamedTextColor.DARK_PURPLE)); } }
            case ORC -> { if (t >= 3 && p.poderes.estenderFuria(pl, 4000)) pl.sendActionBar(Component.text("A Fúria se estende!", NamedTextColor.RED)); }
            case MORTO_VIVO -> {
                double max = pl.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue();
                pl.setHealth(Math.min(max, pl.getHealth() + (t == 1 ? 2 : 3)));
                if (t >= 3 && chance(.3) && aliadosDe(pl) < 2) erguer(pl, e.getEntity().getLocation());
            }
            default -> {}
        }
    }

    private long aliadosDe(Player pl) { return aliados.values().stream().filter(pl.getUniqueId()::equals).count(); }

    private void erguer(Player pl, Location l) {
        Skeleton s = l.getWorld().spawn(l, Skeleton.class, sk -> {
            sk.customName(Component.text("Esqueleto de " + pl.getName(), NamedTextColor.GRAY));
            sk.setCustomNameVisible(false);
            sk.setPersistent(false); sk.setRemoveWhenFarAway(true);
            sk.getPersistentDataContainer().set(kAliado, PersistentDataType.STRING, pl.getUniqueId().toString());
            sk.getEquipment().setHelmet(new ItemStack(Material.LEATHER_HELMET)); sk.getEquipment().setHelmetDropChance(0);
            sk.getEquipment().setItemInMainHandDropChance(0);
        });
        p.invocacoes.registrar(s,pl,600);
        aliados.put(s.getUniqueId(), pl.getUniqueId());
        fx(l.clone().add(0, 1, 0), Particle.SOUL, 15);
        Bukkit.getScheduler().runTaskLater(p, () -> { aliados.remove(s.getUniqueId()); if (s.isValid()) { fx(s.getLocation().add(0, 1, 0), Particle.SMOKE, 10); s.remove(); } }, 600);
    }

    @EventHandler(ignoreCancelled = true)
    public void alvoDoAliado(EntityTargetLivingEntityEvent e) {
        UUID dono = aliados.get(e.getEntity().getUniqueId());
        if (dono != null) {
            Player pl = Bukkit.getPlayer(dono);
            if (pl == null || e.getTarget() == null || !(e.getTarget() instanceof Enemy || e.getTarget() instanceof Player) || !p.combate.pode(pl, e.getTarget())) e.setCancelled(true);
            return;
        }
        // monstros não perseguem o esqueleto aliado
        if (e.getTarget() != null && aliados.containsKey(e.getTarget().getUniqueId()) && !(e.getEntity() instanceof Player)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void aliadoAtaca(EntityDamageByEntityEvent e) {
        Entity atacante = e.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Entity en ? en : e.getDamager();
        UUID dono = aliados.get(atacante.getUniqueId());
        if (dono == null) return;
        Player pl = Bukkit.getPlayer(dono);
        if (pl == null || !(e.getEntity() instanceof LivingEntity v) || !p.combate.pode(pl, v)) e.setCancelled(true);
    }

    @EventHandler public void aliadoMorreu(EntityDeathEvent e) { if (aliados.remove(e.getEntity().getUniqueId()) != null) { e.getDrops().clear(); e.setDroppedExp(0); } }

    /** Quando o dono acerta algo, o esqueleto vai atrás. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void donoAtacou(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player pl) || !(e.getEntity() instanceof LivingEntity v) || aliados.isEmpty()) return;
        for (var en : aliados.entrySet()) if (en.getValue().equals(pl.getUniqueId()) && Bukkit.getEntity(en.getKey()) instanceof Skeleton s && p.combate.pode(pl, v)) s.setTarget(v);
    }

    // ------------------------------------------------------------------ mineração: anão 3x3 e gnomo joalheiro
    @EventHandler(ignoreCancelled = true)
    public void mirarBloco(PlayerInteractEvent e) { if (e.getAction() == Action.LEFT_CLICK_BLOCK && e.getBlockFace() != null) faces.put(e.getPlayer().getUniqueId(), e.getBlockFace()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void colocou(BlockPlaceEvent e) { if (joia(e.getBlockPlaced().getType())) colocados.add(chave(e.getBlockPlaced())); }

    private static String chave(Block b) { return b.getWorld().getName() + "," + b.getX() + "," + b.getY() + "," + b.getZ(); }
    private static boolean joia(Material m) {
        return switch (m) {
            case STONE, DEEPSLATE, TUFF, GRANITE, DIORITE, ANDESITE, CALCITE, GRAVEL, CLAY, DIRT, COARSE_DIRT, ROOTED_DIRT, MUD, SAND, RED_SAND -> true;
            default -> false;
        };
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void quebrou(BlockBreakEvent e) {
        Player pl = e.getPlayer();
        if (pl.getGameMode() != GameMode.SURVIVAL && pl.getGameMode() != GameMode.ADVENTURE) return;
        Block b = e.getBlock();
        boolean colocadoPorJogador = colocados.remove(chave(b));
        Em a = naMao(pl);
        // Gnomo — Olho de Joalheiro
        if (raca(pl) == Raca.GNOMO && joia(b.getType()) && !colocadoPorJogador) {
            double c = p.getConfig().getDouble("racas.gnomo.olho-de-joalheiro", 0.02) * (a != null && a.r() == Raca.GNOMO ? 2 : 1);
            if (chance(c)) {
                double sorte = Math.random();
                Material m = sorte < .5 ? Material.IRON_NUGGET : sorte < .8 ? Material.GOLD_NUGGET : sorte < .95 ? Material.AMETHYST_SHARD : Material.EMERALD;
                int n = m == Material.EMERALD ? 1 : 1 + (int) (Math.random() * 3);
                b.getWorld().dropItemNaturally(b.getLocation().add(.5, .5, .5), new ItemStack(m, n));
                b.getWorld().spawnParticle(Particle.WAX_ON, b.getLocation().add(.5, .5, .5), 8, .3, .3, .3, 0);
                b.getWorld().playSound(b.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, .7f, 1.4f);
            }
        }
        // Anão tier 3 — minera 3x3 (agachado: só 1 bloco)
        if (a != null && a.r() == Raca.ANAO && a.t() >= 3 && !minerando && !pl.isSneaking()) {
            ItemStack ferramenta = pl.getInventory().getItemInMainHand();
            if (!b.isPreferredTool(ferramenta)) return;
            BlockFace f = faces.getOrDefault(pl.getUniqueId(), BlockFace.UP);
            minerando = true;
            try {
                for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
                    if (i == 0 && j == 0) continue;
                    Block o = switch (f) {
                        case UP, DOWN -> b.getRelative(i, 0, j);
                        case NORTH, SOUTH -> b.getRelative(i, j, 0);
                        default -> b.getRelative(0, i, j);
                    };
                    if (o.getType().isAir() || o.isLiquid() || o.getType().getHardness() < 0 || o.getType().getHardness() > 50 || !o.isPreferredTool(ferramenta)) continue;
                    BlockBreakEvent ev = new BlockBreakEvent(o, pl);
                    if (!ev.callEvent()) continue;
                    if (ev.isDropItems()) o.breakNaturally(ferramenta, true); else o.setType(Material.AIR);
                    if (ev.getExpToDrop() > 0) o.getWorld().spawn(o.getLocation().add(.5, .5, .5), ExperienceOrb.class, x -> x.setExperience(ev.getExpToDrop()));
                }
            } finally { minerando = false; }
        }
    }

    // ------------------------------------------------------------------ Gnomo — Corpo Compacto: difícil de acertar
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void esquiva(EntityDamageByEntityEvent e) {
        if (extra || !(e.getEntity() instanceof Player pl) || raca(pl) != Raca.GNOMO) return;
        EntityDamageEvent.DamageCause c = e.getCause();
        if (c != EntityDamageEvent.DamageCause.ENTITY_ATTACK && c != EntityDamageEvent.DamageCause.PROJECTILE && c != EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK) return;
        if (!chance(p.getConfig().getDouble("racas.gnomo.esquiva", 0.12))) return;
        e.setCancelled(true);
        pl.getWorld().spawnParticle(Particle.CLOUD, pl.getLocation().add(0, .6, 0), 6, .2, .2, .2, .02);
        pl.sendActionBar(Component.text("Esquivou!", NamedTextColor.GREEN));
    }

    // ------------------------------------------------------------------ efeitos enquanto segura
    private void tique() {
        for (Player pl : Bukkit.getOnlinePlayers()) {
            Em a = naMao(pl);
            if (a == null || !p.aventura.jogando(pl)) continue;
            switch (a.r()) {
                case ELFO -> efeito(pl, PotionEffectType.SPEED, 60, 0);
                case VAMPIRO -> { if (a.t() >= 3 && Racas.noite(pl)) efeito(pl, PotionEffectType.SPEED, 60, 1); }
                case DRACONIANO -> { if (a.t() >= 3 && quente(pl)) efeito(pl, PotionEffectType.REGENERATION, 60, 0); }
                case TRITAO -> { if (a.t() >= 3 && pl.isInWater()) efeito(pl, PotionEffectType.DOLPHINS_GRACE, 60, 0); }
                case GNOMO -> { if (a.t() >= 3) minerios(pl); }
                default -> {}
            }
        }
        long agora = System.currentTimeMillis();
        esperas.values().removeIf(v -> v < agora);
    }

    /** Sonda Estelar: minérios por perto brilham só para quem segura. */
    private void minerios(Player pl) {
        Location c = pl.getLocation();
        int mostrados = 0;
        for (int x = -5; x <= 5 && mostrados < 24; x++) for (int y = -4; y <= 4 && mostrados < 24; y++) for (int z = -5; z <= 5 && mostrados < 24; z++) {
            Block b = c.getWorld().getBlockAt(c.getBlockX() + x, c.getBlockY() + y, c.getBlockZ() + z);
            if (b.getType().name().endsWith("_ORE") || b.getType() == Material.ANCIENT_DEBRIS || b.getType() == Material.AMETHYST_CLUSTER) {
                pl.spawnParticle(Particle.WAX_ON, b.getLocation().add(.5, .5, .5), 3, .3, .3, .3, 0);
                mostrados++;
            }
        }
    }
}
