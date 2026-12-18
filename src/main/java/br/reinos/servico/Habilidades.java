/*
 * Decompiled with CFR 0.152.
 */
package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Classe;
import br.reinos.modelo.Dados;
import br.reinos.regras.Regras;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.AbstractHorse;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Bee;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Damageable;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Horse;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Phantom;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Skeleton;
import org.bukkit.entity.SmallFireball;
import org.bukkit.entity.Snowball;
import org.bukkit.entity.Snowman;
import org.bukkit.entity.Tameable;
import org.bukkit.entity.Wither;
import org.bukkit.entity.Wolf;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

public final class Habilidades
implements Listener {
    private final ReinosPlugin p;
    private final Map<UUID, UUID> donoInvocado = new HashMap<UUID, UUID>();
    private final Map<UUID, Long> golpeCostas = new HashMap<UUID, Long>();
    private final Map<UUID, Long> veneno = new HashMap<UUID, Long>();
    public final Set<UUID> arrombando = new HashSet<UUID>();
    private static final int[] RECARGA_S = new int[]{15, 25, 45};

    public Habilidades(ReinosPlugin p) {
        this.p = p;
    }

    @EventHandler
    public void clique(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Player pl = e.getPlayer();
        if (pl.isSneaking()) {
            ItemStack mao = pl.getInventory().getItemInMainHand();
            if (mao != null && !mao.getType().isAir() && mao.getType().isBlock()) {
                return;
            }
            if ((mao == null || mao.getType().isAir()) && e.getAction() == Action.RIGHT_CLICK_BLOCK) {
                ItemStack off = pl.getInventory().getItemInOffHand();
                if (off != null && !off.getType().isAir() && off.getType().isBlock()) {
                    return;
                }
            }
            if (this.usar(pl, 1)) {
                e.setCancelled(true);
            }
        }
    }

    @EventHandler
    public void soltarItem(org.bukkit.event.player.PlayerDropItemEvent e) {
        if (e.getPlayer().isSneaking() && this.usar(e.getPlayer(), 3)) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void trocaMao(PlayerSwapHandItemsEvent e) {
        if (e.getPlayer().isSneaking() && this.usar(e.getPlayer(), 2)) {
            e.setCancelled(true);
        }
    }

    private static boolean arma(ItemStack it) {
        if (it == null) {
            return false;
        }
        String n = it.getType().name();
        return n.endsWith("_SWORD") || n.endsWith("_AXE") || n.equals("BOW") || n.equals("CROSSBOW") || n.equals("TRIDENT") || n.equals("MACE") || n.endsWith("_SPEAR") || n.equals("BLAZE_ROD") || n.equals("STICK");
    }

    public boolean usar(Player pl, int n) {
        if(p.morcego.ativa(pl)){p.morcego.encerrar(pl);return false;}
        if(n<1||n>3||!this.p.aventura.jogando(pl))return false;
        int nivel;
        Dados.Jogador j = this.p.armazem.jogadores.get(pl.getUniqueId());
        if (j == null || j.classe == null) {
            return false;
        }
        Dados.Reino r = this.p.armazem.reinoDe(pl.getUniqueId());
        int n2 = nivel = r == null ? 1 : r.nivel;
        if (!Regras.habilidadeLiberada(n, nivel, j.aventura.nivel()) && !pl.hasPermission("reinos.admin.habilidades")) {
            if (n != 3) {
                this.aviso(pl, j.classe.habilidades[n - 1] + " libera com " + Regras.requisitoHabilidade(n) + " (você: nível " + j.aventura.nivel() + ").");
            }
            return false;
        }
        String chaveRecarga=j.classe.name()+"_"+n;
        long cd=j.aventura.recargasClasse.getOrDefault(chaveRecarga,0L);
        long agora = System.currentTimeMillis();
        if (agora < cd) {
            this.aviso(pl, j.classe.habilidades[n - 1] + " recarregando: " + ((cd - agora) / 1000L + 1L) + "s");
            return true;
        }
        boolean ok = this.executar(pl, j.classe, n);
        if (ok) {
            long recargaBase = br.reinos.regras.ProgressaoHabilidades.recargaMillis(RECARGA_S[n - 1] * 1000L, nivel);
            double multArvore = this.p.arvore == null ? 1.0 : this.p.arvore.multRecarga(pl);
            j.aventura.recargasClasse.put(chaveRecarga, agora + Math.round(recargaBase * j.aventura.recarga(j.classe) * multArvore));
            this.p.aventura.habilidade(pl,n);
            this.p.armazem.salvar();
            pl.sendActionBar(Component.text("\u2726 " + j.classe.habilidades[n - 1], (TextColor)NamedTextColor.GOLD));
        }
        return ok;
    }

    private int tempo(Player pl,int ticks) {
        Dados.Reino r = this.p.armazem.reinoDe(pl.getUniqueId());
        int nivel = r == null ? 1 : r.nivel;
        return Math.max(1, (int)Math.round(br.reinos.regras.ProgressaoHabilidades.ticks(ticks, nivel) * this.p.aventura.duracao(pl)));
    }
    private double alcance(Player pl,double base) { return base*this.p.aventura.alcance(pl); }

    private void aviso(Player pl, String s) {
        pl.sendActionBar(Component.text(s, (TextColor)NamedTextColor.GRAY));
    }

    private boolean aliado(Player pl, Entity e) {
        Tameable t;
        if (e.equals(pl)) {
            return true;
        }
        if (pl.getUniqueId().equals(this.donoInvocado.get(e.getUniqueId()))) {
            return true;
        }
        if (e instanceof Tameable && pl.equals((t = (Tameable)e).getOwner())) {
            return true;
        }
        if (e instanceof Player) {
            Player o = (Player)e;
            return this.p.reinos.mesmoLado(pl.getUniqueId(), o.getUniqueId());
        }
        return false;
    }

    private List<LivingEntity> inimigosPerto(Player pl, double raio) {
        raio *= this.p.aventura.alcance(pl);
        ArrayList<LivingEntity> l = new ArrayList<LivingEntity>();
        for (Entity e : pl.getNearbyEntities(raio, raio, raio)) {
            if (!(e instanceof LivingEntity)) continue;
            LivingEntity le = (LivingEntity)e;
            if (e instanceof ArmorStand || this.aliado(pl, e) || !this.p.combate.pode(pl,le) || !pl.hasLineOfSight(le)) continue;
            l.add(le);
        }
        return l;
    }

    private List<Player> aliadosPerto(Player pl, double raio) {
        raio *= this.p.aventura.alcance(pl);
        ArrayList<Player> l = new ArrayList<Player>(List.of(pl));
        for (Entity e : pl.getNearbyEntities(raio, raio, raio)) {
            Player o;
            if (!(e instanceof Player) || !this.aliado(pl, o = (Player)e)) continue;
            l.add(o);
        }
        return l;
    }

    private LivingEntity alvo(Player pl, double dist) {
        dist *= this.p.aventura.alcance(pl);
        RayTraceResult res = pl.getWorld().rayTraceEntities(pl.getEyeLocation(), pl.getLocation().getDirection(), dist, 0.6, e -> e instanceof LivingEntity && !e.equals(pl) && !(e instanceof ArmorStand));
        return res == null || !pl.hasLineOfSight(res.getHitEntity()) ? null : (LivingEntity)res.getHitEntity();
    }

    private void fx(Location l, Particle pa, int n) {
        l.getWorld().spawnParticle(pa, l.clone().add(0.0, 1.0, 0.0), n, 0.6, 0.6, 0.6, 0.02);
    }

    private void som(Player pl, Sound s) {
        pl.getWorld().playSound(pl.getLocation(), s, 1.0f, 1.0f);
    }

    private void buff(Player pl, Collection<Player> ps, PotionEffectType t, int seg, int amp) {
        for (Player o : ps) {
            o.addPotionEffect(new PotionEffect(t, this.tempo(pl, seg * 20), amp));
        }
    }

    private <T extends Mob> void invocar(Player pl, Class<T> tipo, int qtd, int seg, String nome) {
        for (int i = 0; i < qtd; ++i) {
            Location l = pl.getLocation().add(Math.cos((double)i * 2.1) * 1.5, 0.0, Math.sin((double)i * 2.1) * 1.5);
            Mob m = pl.getWorld().spawn(l, tipo, mob -> {
                mob.customName(Component.text(nome + " de " + pl.getName(), (TextColor)NamedTextColor.GRAY));
                mob.setCustomNameVisible(false);
                mob.setPersistent(false);
                if (mob instanceof Tameable) {
                    Tameable t = (Tameable)mob;
                    t.setTamed(true);
                    t.setOwner(pl);
                }
                if (mob instanceof Bee) {
                    Bee b = (Bee)mob;
                    b.setAnger(0);
                }
            });
            p.invocacoes.registrar(m,pl,this.tempo(pl,seg*20));
            this.donoInvocado.put(m.getUniqueId(), pl.getUniqueId());
            LivingEntity alvo = this.inimigosPerto(pl, 12.0).stream().filter(e -> !(e instanceof Player)).findFirst().orElse(null);
            if (alvo != null) {
                m.setTarget(alvo);
            }
            Bukkit.getScheduler().runTaskLater((Plugin)this.p, () -> {
                this.donoInvocado.remove(m.getUniqueId());
                if (m.isValid()) {
                    this.fx(m.getLocation(), Particle.SMOKE, 15);
                    m.remove();
                }
            }, (long)this.tempo(pl,seg*20));
        }
    }

    private void totem(Player pl, Material bloco, int seg, Consumer<Location> pulso) {
        Location l = pl.getLocation().getBlock().getLocation().add(0.5, 0.0, 0.5);
        BlockDisplay d = pl.getWorld().spawn(l, BlockDisplay.class, bd -> bd.setBlock(bloco.createBlockData()));
        int[] n = new int[]{0};
        Bukkit.getScheduler().runTaskTimer((Plugin)this.p, t -> {
            int n2 = n[0];
            n[0] = n2 + 1;
            if (n2 >= this.tempo(pl,seg*20) / 40 || !d.isValid()) {
                d.remove();
                t.cancel();
                return;
            }
            pulso.accept(l);
            this.fx(l, Particle.HAPPY_VILLAGER, 6);
        }, 0L, 40L);
    }

    private void armadilha(Player pl) {
        Location l = pl.getLocation();
        this.fx(l, Particle.CRIT, 20);
        int[] n = new int[]{0};
        Bukkit.getScheduler().runTaskTimer((Plugin)this.p, t -> {
            int n2 = n[0];
            n[0] = n2 + 1;
            if (n2 > 60) {
                t.cancel();
                return;
            }
            for (Entity e : l.getWorld().getNearbyEntities(l, this.alcance(pl,1.8), 1.5, this.alcance(pl,1.8))) {
                if (!(e instanceof LivingEntity)) continue;
                LivingEntity le = (LivingEntity)e;
                if (this.aliado(pl, e) || !this.p.combate.pode(pl,le)) continue;
                le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, this.tempo(pl, 100), 3));
                le.damage(4.0, pl);
                this.fx(l, Particle.CRIT, 30);
                t.cancel();
                return;
            }
        }, 10L, 10L);
    }

    private boolean executar(Player pl, Classe c, int n) {
        Vector dir = pl.getLocation().getDirection();
        switch (c) {
            case GUERREIRO: {
                if (n == 1) {
                    pl.setVelocity(dir.clone().setY(0.2).multiply(1.6));
                    Bukkit.getScheduler().runTaskLater((Plugin)this.p, () -> this.inimigosPerto(pl, 2.5).forEach(e -> e.damage(6.0, pl)), 8L);
                    this.som(pl, Sound.ENTITY_PLAYER_ATTACK_SWEEP);
                    break;
                }
                if (n == 2) {
                    for (LivingEntity e2 : this.inimigosPerto(pl, 10.0)) {
                        if (e2 instanceof Mob) {
                            Mob m = (Mob)e2;
                            m.setTarget(pl);
                        }
                        e2.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, this.tempo(pl, 160), 0));
                    }
                    this.som(pl, Sound.ENTITY_RAVAGER_ROAR);
                    break;
                }
                pl.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, this.tempo(pl, 120), 1));
                this.fx(pl.getLocation(), Particle.ENCHANTED_HIT, 30);
                this.som(pl, Sound.ITEM_SHIELD_BLOCK);
                break;
            }
            case BERSERKER: {
                if (n == 1) {
                    double max = pl.getAttribute(Attribute.MAX_HEALTH).getValue();
                    int amp = pl.getHealth() < max * 0.35 ? 2 : (pl.getHealth() < max * 0.7 ? 1 : 0);
                    pl.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, this.tempo(pl, 200), amp));
                    this.fx(pl.getLocation(), Particle.ANGRY_VILLAGER, 10);
                    break;
                }
                if (n == 2) {
                    this.inimigosPerto(pl, 3.5).forEach(e -> {
                        e.damage(7.0, pl);
                        e.setVelocity(e.getLocation().toVector().subtract(pl.getLocation().toVector()).normalize().multiply(0.8).setY(0.3));
                    });
                    this.fx(pl.getLocation(), Particle.SWEEP_ATTACK, 12);
                    this.som(pl, Sound.ENTITY_PLAYER_ATTACK_SWEEP);
                    break;
                }
                pl.setVelocity(new Vector(0.0, 1.1, 0.0));
                Bukkit.getScheduler().runTaskLater((Plugin)this.p, () -> {
                    pl.setVelocity(new Vector(0.0, -1.6, 0.0));
                    Bukkit.getScheduler().runTaskLater((Plugin)this.p, () -> {
                        this.inimigosPerto(pl, 4.0).forEach(e -> e.damage(9.0, pl));
                        this.fx(pl.getLocation(), Particle.EXPLOSION, 3);
                        this.som(pl, Sound.ENTITY_GENERIC_EXPLODE);
                    }, 8L);
                }, 12L);
                break;
            }
            case PALADINO: {
                if (n == 1) {
                    pl.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, this.tempo(pl, 200), 1));
                } else if (n == 2) {
                    this.buff(pl, this.aliadosPerto(pl, 8.0), PotionEffectType.RESISTANCE, 12, 0);
                } else {
                    for (LivingEntity e3 : this.inimigosPerto(pl, 8.0)) {
                        if (!(e3 instanceof Zombie) && !(e3 instanceof Skeleton) && !(e3 instanceof Phantom) && !(e3 instanceof Wither)) continue;
                        e3.damage(14.0, pl);
                        this.fx(e3.getLocation(), Particle.END_ROD, 20);
                    }
                }
                this.fx(pl.getLocation(), Particle.END_ROD, 20);
                this.som(pl, Sound.BLOCK_BEACON_POWER_SELECT);
                break;
            }
            case CAVALEIRO: {
                if (n == 1) {
                    Entity v = pl.getVehicle();
                    if (!(v instanceof AbstractHorse)) {
                        this.aviso(pl, "A carga exige estar montado.");
                        return false;
                    }
                    AbstractHorse h = (AbstractHorse)v;
                    h.setVelocity(dir.clone().setY(0.1).multiply(1.8));
                    Bukkit.getScheduler().runTaskLater((Plugin)this.p, () -> this.inimigosPerto(pl, 3.0).forEach(e -> e.damage(8.0, pl)), 10L);
                    break;
                }
                if (n == 2) {
                    Horse h = pl.getWorld().spawn(pl.getLocation(), Horse.class, cv -> {
                        cv.setTamed(true);
                        cv.setOwner(pl);
                        cv.getInventory().setSaddle(new ItemStack(Material.SADDLE));
                        cv.customName(Component.text("Cavalo de " + pl.getName()));
                    });
                    p.invocacoes.registrar(h,pl,this.tempo(pl,2400));
                    h.addPassenger(pl);
                    this.som(pl, Sound.ENTITY_HORSE_AMBIENT);
                    break;
                }
                this.inimigosPerto(pl, 4.0).forEach(e -> {
                    e.damage(5.0, pl);
                    e.setVelocity(e.getLocation().toVector().subtract(pl.getLocation().toVector()).normalize().multiply(1.2).setY(0.5));
                });
                this.fx(pl.getLocation(), Particle.CLOUD, 30);
                break;
            }
            case ARQUEIRO: {
                if (n == 1) {
                    Block b = pl.getTargetBlockExact((int)this.alcance(pl,30));
                    Location l2 = b == null ? pl.getLocation().add(dir.clone().multiply(12)) : b.getLocation();
                    for (int i = 0; i < 16; ++i) {
                        Location s = l2.clone().add(Math.random() * 6.0 - 3.0, 12.0, Math.random() * 6.0 - 3.0);
                        Arrow a = pl.getWorld().spawnArrow(s, new Vector(0, -1, 0), 1.2f, 4.0f);
                        a.setShooter(pl);
                        a.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
                    }
                } else if (n == 2) {
                    Arrow a = pl.launchProjectile(Arrow.class, dir.clone().multiply(3));
                    a.setPierceLevel(4);
                    a.setDamage(6.0);
                    a.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
                } else {
                    pl.setVelocity(dir.clone().multiply(-1.4).setY(0.5));
                }
                this.som(pl, Sound.ENTITY_ARROW_SHOOT);
                break;
            }
            case CACADOR: {
                if (n == 1) {
                    this.invocar(pl, Wolf.class, 2, 60, "Lobo");
                    break;
                }
                if (n == 2) {
                    this.armadilha(pl);
                    break;
                }
                LivingEntity a = this.alvo(pl, 30.0);
                if (a == null || !this.p.combate.pode(pl,a)) {
                    this.aviso(pl, "Mire em um alvo.");
                    return false;
                }
                a.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, this.tempo(pl, 300), 0));
                break;
            }
            case LADINO: {
                if (n == 1) {
                    pl.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, this.tempo(pl, 120), 0));
                    this.fx(pl.getLocation(), Particle.SMOKE, 30);
                    break;
                }
                if (n == 2) {
                    this.golpeCostas.put(pl.getUniqueId(), System.currentTimeMillis() + this.tempo(pl,120)*50L);
                    break;
                }
                this.arrombando.add(pl.getUniqueId());
                Bukkit.getScheduler().runTaskLater((Plugin)this.p, () -> this.arrombando.remove(pl.getUniqueId()), (long)this.tempo(pl,200));
                pl.sendMessage(Component.text("Por 10 segundos voc\u00ea consegue abrir ba\u00fas em territ\u00f3rios inimigos.", (TextColor)NamedTextColor.GRAY));
                break;
            }
            case ASSASSINO: {
                if (n == 1) {
                    this.veneno.put(pl.getUniqueId(), System.currentTimeMillis() + this.tempo(pl,200)*50L);
                    break;
                }
                if (n == 2) {
                    LivingEntity a = this.alvo(pl, 12.0);
                    if (a == null || !this.p.combate.pode(pl,a)) {
                        this.aviso(pl, "Mire em um alvo pr\u00f3ximo.");
                        return false;
                    }
                    Location atras = a.getLocation().subtract(a.getLocation().getDirection().setY(0).normalize().multiply(1.5));
                    atras.setDirection(a.getLocation().toVector().subtract(atras.toVector()));
                    pl.teleport(atras);
                    this.fx(atras, Particle.PORTAL, 30);
                    break;
                }
                LivingEntity a = this.alvo(pl, 4.0);
                if (a == null || !this.p.combate.pode(pl,a)) {
                    this.aviso(pl, "Chegue perto do alvo.");
                    return false;
                }
                double max = a.getAttribute(Attribute.MAX_HEALTH).getValue();
                a.damage(a.getHealth() < max * 0.3 ? 40.0 : 6.0, pl);
                break;
            }
            case MAGO: {
                if (n == 1) {
                    SmallFireball f = pl.launchProjectile(SmallFireball.class, dir.clone().multiply(1.5));
                    f.setIsIncendiary(false);
                } else if (n == 2) {
                    for (LivingEntity e4 : this.inimigosPerto(pl, 6.0)) {
                        e4.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, this.tempo(pl, 80), 5));
                        this.fx(e4.getLocation(), Particle.HAPPY_VILLAGER, 15);
                    }
                } else {
                    Location t;
                    Location dest = pl.getLocation();
                    for (int i = 1; i <= (int)this.alcance(pl,8) && (t = pl.getLocation().add(dir.clone().setY(0).normalize().multiply(i))).getBlock().isPassable() && t.clone().add(0.0, 1.0, 0.0).getBlock().isPassable(); ++i) {
                        dest = t;
                    }
                    this.fx(pl.getLocation(), Particle.PORTAL, 30);
                    pl.teleport(dest.setDirection(dir));
                }
                this.som(pl, Sound.ENTITY_EVOKER_CAST_SPELL);
                break;
            }
            case NECROMANTE: {
                if (n == 1) {
                    this.invocar(pl, Skeleton.class, 2, 60, "Esqueleto");
                } else if (n == 2) {
                    LivingEntity a = this.alvo(pl, 15.0);
                    if (a == null || !this.p.combate.pode(pl,a)) {
                        this.aviso(pl, "Mire em um alvo.");
                        return false;
                    }
                    a.damage(5.0, pl);
                    double max = pl.getAttribute(Attribute.MAX_HEALTH).getValue();
                    pl.setHealth(Math.min(max, pl.getHealth() + 5.0));
                    this.fx(a.getLocation(), Particle.DAMAGE_INDICATOR, 10);
                } else {
                    this.invocar(pl, Zombie.class, 1, 60, "Servo");
                }
                this.som(pl, Sound.ENTITY_WITHER_SKELETON_AMBIENT);
                break;
            }
            case DRUIDA: {
                if (n == 1) {
                    this.invocar(pl, Bee.class, 2, 45, "Abelha");
                    this.invocar(pl, Wolf.class, 1, 45, "Lobo");
                    break;
                }
                if (n == 2) {
                    for (Player o : this.aliadosPerto(pl, 6.0)) {
                        double max = o.getAttribute(Attribute.MAX_HEALTH).getValue();
                        o.setHealth(Math.min(max, o.getHealth() + 6.0));
                        this.fx(o.getLocation(), Particle.HEART, 5);
                    }
                    break;
                }
                int raio = (int)this.alcance(pl,5);
                Location c0 = pl.getLocation();
                for (int dx = -raio; dx <= raio; ++dx) {
                    for (int dy = -2; dy <= 2; ++dy) {
                        for (int dz = -raio; dz <= raio; ++dz) {
                            Ageable ag;
                            Block b = c0.clone().add(dx, dy, dz).getBlock();
                            Dados.Reino dono=p.reinos.reinoEm(b.getWorld().getName(),b.getX(),b.getZ());
                            if(!p.reinos.temAcesso(pl.getUniqueId(),dono))continue;
                            BlockData blockData = b.getBlockData();
                            if (!(blockData instanceof Ageable) || (ag = (Ageable)blockData).getAge() >= ag.getMaximumAge()) continue;
                            ag.setAge(ag.getMaximumAge());
                            b.setBlockData(ag);
                        }
                    }
                }
                this.fx(c0, Particle.HAPPY_VILLAGER, 40);
                break;
            }
            case XAMA: {
                if (n == 1) {
                    this.totem(pl, Material.MOSS_BLOCK, 16, l -> this.aliadosPerto(pl, 6.0).forEach(o -> {
                        if (o.getWorld().equals(l.getWorld()) && o.getLocation().distance((Location)l) < this.alcance(pl,6)) {
                            o.setHealth(Math.min(o.getAttribute(Attribute.MAX_HEALTH).getValue(), o.getHealth() + 2.0));
                        }
                    }));
                    break;
                }
                if (n == 2) {
                    this.totem(pl, Material.MAGMA_BLOCK, 12, l -> l.getWorld().getNearbyEntities((Location)l, this.alcance(pl,5), 3.0, this.alcance(pl,5)).forEach(e -> {
                        if (e instanceof LivingEntity) {
                            LivingEntity le = (LivingEntity)e;
                            if (!this.aliado(pl, (Entity)e) && this.p.combate.pode(pl,le)) {
                                le.damage(3.0, pl);
                            }
                        }
                    }));
                    break;
                }
                this.totem(pl, Material.LIGHT_BLUE_GLAZED_TERRACOTTA, 16, l -> this.aliadosPerto(pl, 6.0).forEach(o -> o.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, this.tempo(pl, 60), 1))));
                break;
            }
            case CLERIGO: {
                if (n == 1) {
                    LivingEntity a = this.alvo(pl, 10.0);
                    LivingEntity quem = a != null && this.aliado(pl, a) ? a : pl;
                    quem.setHealth(Math.min(quem.getAttribute(Attribute.MAX_HEALTH).getValue(), quem.getHealth() + 8.0));
                    this.fx(quem.getLocation(), Particle.HEART, 8);
                } else if (n == 2) {
                    this.buff(pl, this.aliadosPerto(pl, 8.0), PotionEffectType.RESISTANCE, 15, 0);
                    this.buff(pl, this.aliadosPerto(pl, 8.0), PotionEffectType.REGENERATION, 8, 0);
                } else {
                    Player maisFraco = this.aliadosPerto(pl, 10.0).stream().min(Comparator.comparingDouble(Damageable::getHealth)).orElse(pl);
                    maisFraco.setHealth(maisFraco.getAttribute(Attribute.MAX_HEALTH).getValue());
                    this.fx(maisFraco.getLocation(), Particle.TOTEM_OF_UNDYING, 40);
                }
                this.som(pl, Sound.BLOCK_AMETHYST_BLOCK_CHIME);
                break;
            }
            case BARDO: {
                PotionEffectType t = n == 1 ? PotionEffectType.SPEED : (n == 2 ? PotionEffectType.STRENGTH : PotionEffectType.REGENERATION);
                this.buff(pl, this.aliadosPerto(pl, 10.0), t, n == 3 ? 10 : 15, 0);
                this.fx(pl.getLocation(), Particle.NOTE, 20);
                pl.getWorld().playSound(pl.getLocation(), Sound.BLOCK_NOTE_BLOCK_HARP, 1.0f, n == 1 ? 1.4f : (n == 2 ? 0.8f : 1.1f));
                break;
            }
            case ALQUIMISTA: {
                if (n == 1) {
                    Snowball s = pl.launchProjectile(Snowball.class, dir.clone().multiply(1.4));
                    s.setItem(new ItemStack(Material.SPLASH_POTION));
                    s.setMetadata("reinos_explosiva", new FixedMetadataValue((Plugin)this.p, pl.getUniqueId().toString()));
                } else if (n == 2) {
                    AreaEffectCloud n2 = pl.getWorld().spawn(pl.getLocation(), AreaEffectCloud.class);
                    n2.setRadius((float)this.alcance(pl,3.5));
                    n2.setDuration(this.tempo(pl,160));
                    n2.setSource(pl);
                    n2.addCustomEffect(new PotionEffect(PotionEffectType.INSTANT_HEALTH, this.tempo(pl, 1), 0), true);
                } else {
                    PotionEffectType[] tipos = new PotionEffectType[]{PotionEffectType.STRENGTH, PotionEffectType.SPEED, PotionEffectType.RESISTANCE, PotionEffectType.FIRE_RESISTANCE, PotionEffectType.REGENERATION};
                    pl.addPotionEffect(new PotionEffect(tipos[new Random().nextInt(tipos.length)], this.tempo(pl, 600), 1));
                }
                this.som(pl, Sound.ENTITY_SPLASH_POTION_THROW);
                break;
            }
            case ENGENHEIRO: {
                if (n == 1) {
                    this.invocar(pl, Snowman.class, 1, 60, "Torreta");
                    break;
                }
                if (n == 2) {
                    this.armadilha(pl);
                    break;
                }
                Block b = pl.getTargetBlockExact((int)this.alcance(pl,25));
                if (b == null) {
                    this.aviso(pl, "Mire num ponto a at\u00e9 25 blocos.");
                    return false;
                }
                Location l3 = b.getLocation().add(0.5, 1.0, 0.5);
                this.fx(l3, Particle.EXPLOSION, 4);
                l3.getWorld().playSound(l3, Sound.ENTITY_GENERIC_EXPLODE, 1.0f, 1.0f);
                l3.getWorld().getNearbyEntities(l3, this.alcance(pl,3.5), 3.0, this.alcance(pl,3.5)).forEach(e -> {
                    if (e instanceof LivingEntity) {
                        LivingEntity le = (LivingEntity)e;
                        if (!this.aliado(pl, (Entity)e) && this.p.combate.pode(pl,le)) {
                            le.damage(10.0, pl);
                        }
                    }
                });
            }
        }
        return true;
    }

    @EventHandler(priority=org.bukkit.event.EventPriority.HIGH,ignoreCancelled=true)
    public void dano(EntityDamageByEntityEvent e) {
        Long vn;
        Player pl;
        Entity entity;
        block7: {
            block6: {
                entity = e.getDamager();
                if (!(entity instanceof Player)) break block6;
                pl = (Player)entity;
                entity = e.getEntity();
                if (entity instanceof LivingEntity) break block7;
            }
            return;
        }
        LivingEntity alvo = (LivingEntity)entity;
        if(!this.p.combate.pode(pl,alvo))return;
        long agora = System.currentTimeMillis();
        Long gc = this.golpeCostas.get(pl.getUniqueId());
        if (gc != null && gc > agora) {
            Vector paraAtacante;
            Vector olhar = alvo.getLocation().getDirection().setY(0).normalize();
            if (olhar.dot(paraAtacante = pl.getLocation().toVector().subtract(alvo.getLocation().toVector()).setY(0).normalize()) < -0.3) {
                e.setDamage(e.getDamage() * 2.5);
                this.fx(alvo.getLocation(), Particle.CRIT, 20);
            }
            this.golpeCostas.remove(pl.getUniqueId());
        }
        if ((vn = this.veneno.get(pl.getUniqueId())) != null && vn > agora) {
            alvo.addPotionEffect(new PotionEffect(PotionEffectType.POISON, this.tempo(pl, 80), 1));
        }
    }

    @EventHandler
    public void pocaoExplosiva(ProjectileHitEvent e) {
        Snowball s;
        Projectile projectile = e.getEntity();
        if (!(projectile instanceof Snowball) || !(s = (Snowball)projectile).hasMetadata("reinos_explosiva")) {
            return;
        }
        Location l = s.getLocation();
        Player pl = Bukkit.getPlayer(UUID.fromString(s.getMetadata("reinos_explosiva").get(0).asString()));
        this.fx(l, Particle.EXPLOSION, 3);
        l.getWorld().playSound(l, Sound.ENTITY_GENERIC_EXPLODE, 0.8f, 1.3f);
        l.getWorld().getNearbyEntities(l, pl==null?3:this.alcance(pl,3), 3.0, pl==null?3:this.alcance(pl,3)).forEach(en -> {
            if (en instanceof LivingEntity) {
                LivingEntity le = (LivingEntity)en;
                if (pl != null && !this.aliado(pl, (Entity)en) && this.p.combate.pode(pl,le)) {
                    le.damage(8.0, pl);
                }
            }
        });
    }

    @EventHandler
    public void alvoInvocado(EntityTargetLivingEntityEvent e) {
        UUID dono = this.donoInvocado.get(e.getEntity().getUniqueId());
        if (dono == null || e.getTarget() == null) {
            return;
        }
        Player pl = Bukkit.getPlayer(dono);
        if (pl == null || !this.p.combate.pode(pl,e.getTarget())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority=org.bukkit.event.EventPriority.HIGHEST,ignoreCancelled=true)
    public void danoInvocado(EntityDamageByEntityEvent e) {
        Entity origem=e.getDamager();
        if(origem instanceof Projectile pr && pr.getShooter() instanceof Entity en)origem=en;
        UUID id=this.donoInvocado.get(origem.getUniqueId());
        if(id!=null && e.getEntity() instanceof LivingEntity alvo){Player dono=Bukkit.getPlayer(id);if(dono==null||!this.p.combate.pode(dono,alvo))e.setCancelled(true);}
    }

    public void limpar() {
        for (UUID id : new ArrayList<UUID>(this.donoInvocado.keySet())) {
            Entity en = Bukkit.getEntity(id);
            if (en == null) continue;
            en.remove();
        }
        this.donoInvocado.clear();
    }
}

