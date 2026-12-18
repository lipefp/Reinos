package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import br.reinos.modelo.Raca;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.DyeColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerExpChangeEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Mascote exclusivo de cada raça (/mascote). O mascote segue o dono e dá um bônus enquanto estiver perto
 * (mascotes.distancia-bonus blocos). Não morre, não ataca jogadores, não é salvo no mundo (some ao sair,
 * ao morrer, ao trocar de mundo e ao desligar o servidor) e só existe um por jogador.
 *
 * Bônus de dano em porcentagem valem só contra criaturas, a menos que mascotes.bonus-dano-em-jogadores
 * seja true. Valores ficam aqui e em config.yml (mascotes.*) para o Miguel ajustar o balanceamento.
 */
public final class Mascotes implements CommandExecutor, Listener {

    private record Tipo(String nome, String bonus) {}

    private static final Map<Raca, Tipo> TIPOS = new EnumMap<>(Raca.class);
    static {
        TIPOS.put(Raca.HUMANO, new Tipo("Cão de Guarda Real", "+10% de experiência e um cão fiel contra monstros"));
        TIPOS.put(Raca.ANAO, new Tipo("Golem da Forja", "Pressa I; visão noturna abaixo de Y 50"));
        TIPOS.put(Raca.GNOMO, new Tipo("Lebre das Colinas", "Sorte I e Velocidade I"));
        TIPOS.put(Raca.ELFO, new Tipo("Falcão Silvestre", "Velocidade I e −25% de dano de queda"));
        TIPOS.put(Raca.ELFO_SOMBRIO, new Tipo("Pantera Umbral", "Visão noturna; +8% de dano à noite"));
        TIPOS.put(Raca.GOBLIN, new Tipo("Raposa Ladina", "Sorte I; +4 coroas por monstro abatido"));
        TIPOS.put(Raca.ORC, new Tipo("Javali de Guerra", "+6% de dano corpo a corpo"));
        TIPOS.put(Raca.MEIO_GIGANTE, new Tipo("Urso Titânico", "Resistência I"));
        TIPOS.put(Raca.DRACONIANO, new Tipo("Dragãozinho de Brasa", "Resistência ao fogo; incendeia monstros por perto"));
        TIPOS.put(Raca.MORTO_VIVO, new Tipo("Corcel Espectral", "Regeneração I no escuro; +6% de dano à noite"));
        TIPOS.put(Raca.TRITAO, new Tipo("Axolote Atlante", "Respiração aquática; Regeneração I na água"));
        TIPOS.put(Raca.LICANTROPO, new Tipo("Lobo Alfa Sombrio", "Velocidade I e +8% de dano à noite"));
        TIPOS.put(Raca.FADA, new Tipo("Abelhinha Feérica", "Queda lenta ao cair; Regeneração I fora de combate"));
        TIPOS.put(Raca.MUMIA, new Tipo("Camelo das Dunas", "Resistência ao fogo; +4 coroas por monstro abatido"));
        TIPOS.put(Raca.VAMPIRO, new Tipo("Morcego Carmesim", "Rouba 1 de vida a cada 5 s ao acertar"));
        TIPOS.put(Raca.SACI, new Tipo("Arara do Redemoinho", "Velocidade I e Pulo I"));
        TIPOS.put(Raca.ANANSI, new Tipo("Aranhinha Tecelã", "Lentidão I no alvo; +6% de dano em alvo lento"));
        TIPOS.put(Raca.KITSUNE, new Tipo("Raposa Espiritual", "Sorte I, Velocidade I e +10% de experiência"));
        TIPOS.put(Raca.VALHALLA, new Tipo("Corvo de Odin", "+6% de dano; Absorção ao abater"));
        TIPOS.put(Raca.ARBOREO, new Tipo("Broto Farejador", "Regeneração I pisando na natureza"));
    }

    private final ReinosPlugin p;
    private final NamespacedKey chave;
    private final Map<UUID, Entity> ativos = new HashMap<>();          // dono -> mascote
    private final Map<UUID, UUID> donos = new HashMap<>();             // mascote -> dono
    private final Map<UUID, Long> recarga = new HashMap<>();
    private final Map<UUID, Long> ultimoCombate = new HashMap<>();
    private final Map<UUID, Long> ultimoRoubo = new HashMap<>();
    private int voltas;

    public Mascotes(ReinosPlugin p) {
        this.p = p;
        this.chave = new NamespacedKey(p, "mascote");
        Bukkit.getScheduler().runTaskTimer(p, this::tique, 20L, 10L);
        Bukkit.getScheduler().runTask(p, this::limparOrfaos);
    }

    private boolean ligado() { return p.getConfig().getBoolean("mascotes.ativo", true); }
    private double raio() { return p.getConfig().getDouble("mascotes.distancia-bonus", 16.0); }

    // ================================================================ comando

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (!(s instanceof Player pl)) { s.sendMessage("Só jogadores."); return true; }
        if (!ligado()) { pl.sendMessage(Component.text("Mascotes estão desligados.", NamedTextColor.GRAY)); return true; }
        Dados.Jogador j = p.armazem.jogadores.get(pl.getUniqueId());
        if (j == null || j.raca == null) { pl.sendMessage(Component.text("Escolha sua raça antes de chamar um mascote.", NamedTextColor.GRAY)); return true; }
        Tipo t = TIPOS.get(j.raca);
        String acao = a.length == 0 ? (ativos.containsKey(pl.getUniqueId()) ? "guardar" : "chamar") : a[0].toLowerCase();
        switch (acao) {
            case "info" -> {
                pl.sendMessage(Component.text("Seu mascote: " + t.nome(), NamedTextColor.GOLD));
                pl.sendMessage(Component.text("Bônus perto dele: " + t.bonus(), NamedTextColor.YELLOW));
                pl.sendMessage(Component.text("/mascote chama ou guarda.", NamedTextColor.GRAY));
            }
            case "guardar" -> {
                if (remover(pl.getUniqueId())) pl.sendMessage(Component.text(t.nome() + " foi descansar.", NamedTextColor.GRAY));
                else pl.sendMessage(Component.text("Seu mascote não está com você.", NamedTextColor.GRAY));
            }
            default -> chamar(pl, j.raca, t);
        }
        return true;
    }

    private void chamar(Player pl, Raca r, Tipo t) {
        if (ativos.containsKey(pl.getUniqueId())) { pl.sendMessage(Component.text(t.nome() + " já está com você.", NamedTextColor.GRAY)); return; }
        if (pl.getWorld().getName().equals(Salao.MUNDO) || (p.salao != null && p.salao.dentro(pl))) {
            pl.sendMessage(Component.text("Mascotes não entram no salão.", NamedTextColor.GRAY)); return;
        }
        long agora = System.currentTimeMillis();
        long espera = p.getConfig().getLong("mascotes.recarga-segundos", 10) * 1000L;
        Long ult = recarga.get(pl.getUniqueId());
        if (ult != null && agora - ult < espera) {
            pl.sendMessage(Component.text("Espere " + ((espera - (agora - ult)) / 1000 + 1) + " s para chamar de novo.", NamedTextColor.GRAY)); return;
        }
        recarga.put(pl.getUniqueId(), agora);
        Entity e = criar(pl, r);
        if (e == null) { pl.sendMessage(Component.text("Não deu para chamar o mascote aqui.", NamedTextColor.RED)); return; }
        e.customName(Component.text(t.nome() + " de " + pl.getName(), NamedTextColor.GOLD));
        e.setCustomNameVisible(false);
        e.setInvulnerable(true);
        e.setPersistent(false);
        e.getPersistentDataContainer().set(chave, PersistentDataType.STRING, pl.getUniqueId().toString());
        if (e instanceof LivingEntity le) { le.setRemoveWhenFarAway(false); le.setCollidable(false); }
        ativos.put(pl.getUniqueId(), e);
        donos.put(e.getUniqueId(), pl.getUniqueId());
        pl.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, e.getLocation().add(0, .5, 0), 12, .4, .4, .4, 0);
        pl.sendMessage(Component.text(t.nome() + " chegou. " + t.bonus() + ".", NamedTextColor.GREEN));
    }

    private Location perto(Player pl) {
        Location l = pl.getLocation();
        Location atras = l.clone().subtract(l.getDirection().setY(0).normalize().multiply(1.5));
        return atras.getBlock().isPassable() ? atras : l;
    }

    private static void escala(LivingEntity le, double v) {
        AttributeInstance at = le.getAttribute(Attribute.SCALE);
        if (at != null) at.setBaseValue(v);
    }

    private static void filhote(Entity e) {
        if (e instanceof Breedable b) { b.setBaby(); b.setAgeLock(true); }
    }

    private Entity criar(Player pl, Raca r) {
        Location l = perto(pl);
        var w = pl.getWorld();
        return switch (r) {
            case HUMANO -> w.spawn(l, Wolf.class, x -> { x.setOwner(pl); x.setTamed(true); x.setCollarColor(DyeColor.BLUE); });
            case LICANTROPO -> w.spawn(l, Wolf.class, x -> { x.setOwner(pl); x.setTamed(true); x.setCollarColor(DyeColor.RED); });
            case ANAO -> w.spawn(l, IronGolem.class, x -> { x.setPlayerCreated(true); escala(x, .4); });
            case GNOMO -> w.spawn(l, Rabbit.class, x -> x.setRabbitType(Rabbit.Type.BROWN));
            case ELFO -> w.spawn(l, Parrot.class, x -> { x.setVariant(Parrot.Variant.GREEN); x.setOwner(pl); x.setTamed(true); });
            case SACI -> w.spawn(l, Parrot.class, x -> { x.setVariant(Parrot.Variant.RED); x.setOwner(pl); x.setTamed(true); });
            case VALHALLA -> w.spawn(l, Parrot.class, x -> { x.setVariant(Parrot.Variant.GRAY); x.setOwner(pl); x.setTamed(true); });
            case ELFO_SOMBRIO -> w.spawn(l, Cat.class, x -> { x.setCatType(Cat.Type.ALL_BLACK); x.setOwner(pl); x.setTamed(true); });
            case GOBLIN -> w.spawn(l, Fox.class, x -> x.setFoxType(Fox.Type.RED));
            case KITSUNE -> w.spawn(l, Fox.class, x -> x.setFoxType(Fox.Type.SNOW));
            case ORC -> w.spawn(l, Hoglin.class, x -> { x.setImmuneToZombification(true); x.setIsAbleToBeHunted(false); filhote(x); });
            case MEIO_GIGANTE -> w.spawn(l, PolarBear.class, Mascotes::filhote);
            case DRACONIANO -> w.spawn(l, Allay.class, x -> x.setCanDuplicate(false));
            case MORTO_VIVO -> w.spawn(l, SkeletonHorse.class, x -> { filhote(x); escala(x, .8); });
            case TRITAO -> w.spawn(l, Axolotl.class, x -> x.setVariant(Axolotl.Variant.CYAN));
            case FADA -> w.spawn(l, Bee.class, x -> x.setAnger(0));
            case MUMIA -> w.spawn(l, Camel.class, Mascotes::filhote);
            case VAMPIRO -> w.spawn(l, Bat.class, x -> x.setAwake(true));
            case ANANSI -> w.spawn(l, Spider.class, x -> escala(x, .45));
            case ARBOREO -> w.spawn(l, Sniffer.class, Mascotes::filhote);
        };
    }

    public boolean remover(UUID dono) {
        Entity e = ativos.remove(dono);
        if (e == null) return false;
        donos.remove(e.getUniqueId());
        if (e.isValid()) {
            e.getWorld().spawnParticle(Particle.POOF, e.getLocation().add(0, .4, 0), 8, .3, .3, .3, 0);
            e.remove();
        }
        return true;
    }

    public void limpar() {
        for (UUID u : new ArrayList<>(ativos.keySet())) remover(u);
    }

    /** Mascote que ficou no mundo (queda do servidor sem desligar direito). */
    private void limparOrfaos() {
        for (var w : Bukkit.getWorlds())
            for (Entity e : w.getEntities())
                if (e.getPersistentDataContainer().has(chave, PersistentDataType.STRING) && !donos.containsKey(e.getUniqueId())) e.remove();
    }

    public boolean ehMascote(Entity e) { return e != null && donos.containsKey(e.getUniqueId()); }

    private Entity mascotePerto(Player pl) {
        Entity e = ativos.get(pl.getUniqueId());
        if (e == null || !e.isValid() || !e.getWorld().equals(pl.getWorld())) return null;
        double r = raio();
        return e.getLocation().distanceSquared(pl.getLocation()) <= r * r ? e : null;
    }

    private Raca raca(Player pl) {
        Dados.Jogador j = p.armazem.jogadores.get(pl.getUniqueId());
        return j == null ? null : j.raca;
    }

    // ================================================================ seguir e bônus

    private void tique() {
        voltas++;
        for (UUID u : new ArrayList<>(ativos.keySet())) {
            Player pl = Bukkit.getPlayer(u);
            Entity e = ativos.get(u);
            if (pl == null || !pl.isOnline() || pl.isDead() || e == null || !e.isValid() || !ligado()) { remover(u); continue; }
            seguir(pl, e);
            Raca r = raca(pl);
            if (r == null || mascotePerto(pl) == null) continue;
            bonus(pl, r, e);
        }
    }

    private void seguir(Player pl, Entity e) {
        if (!e.getWorld().equals(pl.getWorld()) || e.getLocation().distanceSquared(pl.getLocation()) > 14 * 14) {
            e.teleport(perto(pl));
            return;
        }
        if (e instanceof Mob m) {
            if (m.getTarget() instanceof Player) m.setTarget(null);
            if (e instanceof Sittable s && s.isSitting()) s.setSitting(false);
            if (e.getLocation().distanceSquared(pl.getLocation()) > 3.5 * 3.5) m.getPathfinder().moveTo(pl.getLocation(), 1.25);
        }
        if (e instanceof Allay && voltas % 2 == 0)
            e.getWorld().spawnParticle(Particle.FLAME, e.getLocation().add(0, .3, 0), 2, .15, .15, .15, 0);
        if (e instanceof Bat && voltas % 2 == 0)
            e.getWorld().spawnParticle(Particle.DUST, e.getLocation(), 2, .15, .15, .15, 0, new Particle.DustOptions(org.bukkit.Color.fromRGB(190, 20, 40), 1f));
    }

    /** Renova o efeito só quando está acabando: renovar regeneração a cada tique cura rápido demais. */
    private static void efeito(Player pl, PotionEffectType t, int amp) {
        int dur = t == PotionEffectType.NIGHT_VISION ? 320 : 100;
        PotionEffect atual = pl.getPotionEffect(t);
        if (atual != null && atual.getAmplifier() >= amp && (atual.isInfinite() || atual.getDuration() > dur - 60)) return;
        if (atual != null && atual.getAmplifier() > amp) return;
        pl.addPotionEffect(new PotionEffect(t, dur, amp, true, false, true));
    }

    private boolean emCombate(Player pl) {
        Long t = ultimoCombate.get(pl.getUniqueId());
        return t != null && System.currentTimeMillis() - t < 8000L;
    }

    private void bonus(Player pl, Raca r, Entity mascote) {
        switch (r) {
            case ANAO -> { efeito(pl, PotionEffectType.HASTE, 0); if (pl.getLocation().getY() < 50) efeito(pl, PotionEffectType.NIGHT_VISION, 0); }
            case GNOMO, KITSUNE -> { efeito(pl, PotionEffectType.LUCK, 0); efeito(pl, PotionEffectType.SPEED, 0); }
            case ELFO -> efeito(pl, PotionEffectType.SPEED, 0);
            case ELFO_SOMBRIO -> efeito(pl, PotionEffectType.NIGHT_VISION, 0);
            case GOBLIN -> efeito(pl, PotionEffectType.LUCK, 0);
            case MEIO_GIGANTE -> efeito(pl, PotionEffectType.RESISTANCE, 0);
            case DRACONIANO -> {
                efeito(pl, PotionEffectType.FIRE_RESISTANCE, 0);
                if (voltas % 4 == 0)
                    for (Entity x : mascote.getNearbyEntities(3, 2, 3))
                        if (x instanceof Monster mo && !ehMascote(mo) && p.combate.pode(pl, mo)) mo.setFireTicks(Math.max(mo.getFireTicks(), 60));
            }
            case MORTO_VIVO -> { if (Racas.noite(pl) || pl.getLocation().getBlock().getLightLevel() < 8) efeito(pl, PotionEffectType.REGENERATION, 0); }
            case TRITAO -> { efeito(pl, PotionEffectType.WATER_BREATHING, 0); if (pl.isInWater()) efeito(pl, PotionEffectType.REGENERATION, 0); }
            case LICANTROPO -> { if (Racas.noite(pl)) efeito(pl, PotionEffectType.SPEED, 0); }
            case FADA -> {
                if (!pl.isOnGround() && pl.getFallDistance() > 2.5f && !pl.isFlying() && !pl.isGliding()) efeito(pl, PotionEffectType.SLOW_FALLING, 0);
                if (!emCombate(pl)) efeito(pl, PotionEffectType.REGENERATION, 0);
            }
            case MUMIA -> efeito(pl, PotionEffectType.FIRE_RESISTANCE, 0);
            case SACI -> { efeito(pl, PotionEffectType.SPEED, 0); efeito(pl, PotionEffectType.JUMP_BOOST, 0); }
            case ARBOREO -> { if (naNatureza(pl)) efeito(pl, PotionEffectType.REGENERATION, 0); }
            default -> { }
        }
    }

    private static boolean naNatureza(Player pl) {
        Material m = pl.getLocation().subtract(0, .2, 0).getBlock().getType();
        if (m.name().endsWith("_LEAVES")) return true;
        return switch (m) {
            case GRASS_BLOCK, DIRT, COARSE_DIRT, ROOTED_DIRT, PODZOL, MYCELIUM, MOSS_BLOCK, MUD, MUDDY_MANGROVE_ROOTS, FARMLAND -> true;
            default -> false;
        };
    }

    // ================================================================ eventos

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void dano(EntityDamageByEntityEvent e) {
        Entity atk = e.getDamager();
        if (atk instanceof Projectile pr && pr.getShooter() instanceof Entity en) atk = en;
        if (ehMascote(atk) && (e.getEntity() instanceof Player || ehMascote(e.getEntity()))) { e.setCancelled(true); return; }   // mascote não fere jogador
        if (ehMascote(e.getEntity())) { e.setCancelled(true); return; }
        if (e.getEntity() instanceof Player v) ultimoCombate.put(v.getUniqueId(), System.currentTimeMillis());
        if (!(e.getDamager() instanceof Player pl) || !(e.getEntity() instanceof LivingEntity alvo)) return;   // só corpo a corpo
        ultimoCombate.put(pl.getUniqueId(), System.currentTimeMillis());
        Raca r = raca(pl);
        if (r == null || mascotePerto(pl) == null) return;
        boolean emJogador = alvo instanceof Player;
        boolean pvpOk = !emJogador || p.getConfig().getBoolean("mascotes.bonus-dano-em-jogadores", false);
        double extra = 0;
        switch (r) {
            case ORC, VALHALLA -> extra = .06;
            case ELFO_SOMBRIO, LICANTROPO -> extra = Racas.noite(pl) ? .08 : 0;
            case MORTO_VIVO -> extra = Racas.noite(pl) ? .06 : 0;
            case ANANSI -> {
                if (alvo.hasPotionEffect(PotionEffectType.SLOWNESS)) extra = .06;
                PotionEffect s = alvo.getPotionEffect(PotionEffectType.SLOWNESS);
                if (s == null || (s.getAmplifier() == 0 && s.getDuration() < 30)) alvo.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 0, true, true, true));
            }
            case VAMPIRO -> {
                long agora = System.currentTimeMillis();
                Long ult = ultimoRoubo.get(pl.getUniqueId());
                if (ult == null || agora - ult >= 5000L) {
                    ultimoRoubo.put(pl.getUniqueId(), agora);
                    AttributeInstance max = pl.getAttribute(Attribute.MAX_HEALTH);
                    double teto = max == null ? 20 : max.getValue();
                    pl.setHealth(Math.min(teto, pl.getHealth() + 1.0));
                }
            }
            default -> { }
        }
        if (extra > 0 && pvpOk) e.setDamage(e.getDamage() * (1 + extra));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void queda(EntityDamageEvent e) {
        if (ehMascote(e.getEntity())) { e.setCancelled(true); return; }
        if (e.getCause() != EntityDamageEvent.DamageCause.FALL || !(e.getEntity() instanceof Player pl)) return;
        if (raca(pl) == Raca.ELFO && mascotePerto(pl) != null) e.setDamage(e.getDamage() * .75);
    }

    @EventHandler(ignoreCancelled = true)
    public void abate(EntityDeathEvent e) {
        Player pl = e.getEntity().getKiller();
        if (pl == null || mascotePerto(pl) == null) return;
        Raca r = raca(pl);
        if ((r == Raca.GOBLIN || r == Raca.MUMIA) && e.getEntity() instanceof Monster) {
            Dados.Jogador j = p.armazem.jogadores.get(pl.getUniqueId());
            int v = p.getConfig().getInt("mascotes.coroas-por-abate", 4);
            if (j != null && v > 0) {
                j.coroas += v;
                pl.sendActionBar(Component.text("+" + v + " coroas", NamedTextColor.GOLD));
            }
        }
        if (r == Raca.VALHALLA && (e.getEntity() instanceof Monster || e.getEntity() instanceof Player))
            pl.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 200, 0, true, false, true));
    }

    @EventHandler(ignoreCancelled = true)
    public void experiencia(PlayerExpChangeEvent e) {
        Player pl = e.getPlayer();
        Raca r = raca(pl);
        if ((r != Raca.HUMANO && r != Raca.KITSUNE) || e.getAmount() <= 0 || mascotePerto(pl) == null) return;
        double v = e.getAmount() * 1.10;
        int base = (int) v;
        e.setAmount(base + (ThreadLocalRandom.current().nextDouble() < v - base ? 1 : 0));
    }

    @EventHandler(ignoreCancelled = true)
    public void alvo(EntityTargetLivingEntityEvent e) {
        if (ehMascote(e.getEntity()) && (e.getTarget() instanceof Player || ehMascote(e.getTarget()))) e.setCancelled(true);
        else if (e.getTarget() != null && ehMascote(e.getTarget())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void interagir(PlayerInteractEntityEvent e) {
        if (ehMascote(e.getRightClicked())) e.setCancelled(true);   // sem sentar, montar, alimentar ou laçar
    }

    @EventHandler
    public void saiu(PlayerQuitEvent e) { remover(e.getPlayer().getUniqueId()); }

    @EventHandler
    public void morreu(PlayerDeathEvent e) { remover(e.getEntity().getUniqueId()); }

    @EventHandler
    public void mundo(PlayerChangedWorldEvent e) {
        if (ativos.containsKey(e.getPlayer().getUniqueId())) {
            remover(e.getPlayer().getUniqueId());
            e.getPlayer().sendMessage(Component.text("Seu mascote ficou para trás. Use /mascote para chamar de novo.", NamedTextColor.GRAY));
        }
    }
}
