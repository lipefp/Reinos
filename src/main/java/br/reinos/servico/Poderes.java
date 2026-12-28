package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import br.reinos.modelo.Progresso;
import br.reinos.modelo.Raca;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

public final class Poderes implements Listener, CommandExecutor {
   private final ReinosPlugin p;
   private final NamespacedKey furia;
   private final Map<UUID, Long> preparados = new HashMap<>();
   private final Map<UUID, Long> furiosos = new HashMap<>();
   private final Map<UUID, Long> mantos = new HashMap<>();
   private final Map<UUID, Poderes.Marca> marcas = new HashMap<>();
   private final Map<UUID, List<Poderes.Controle>> controles = new HashMap<>();
   private final Map<UUID, Long> enfaixados = new HashMap<>();
   private final Set<String> ajustando = new HashSet<>();
   private static final Set<PotionEffectType> NEGATIVOS = Set.of(
      PotionEffectType.POISON,
      PotionEffectType.WITHER,
      PotionEffectType.SLOWNESS,
      PotionEffectType.WEAKNESS,
      PotionEffectType.BLINDNESS,
      PotionEffectType.DARKNESS,
      PotionEffectType.HUNGER,
      PotionEffectType.MINING_FATIGUE,
      PotionEffectType.NAUSEA,
      PotionEffectType.UNLUCK,
      PotionEffectType.LEVITATION
   );

   public static Poderes.Descricao descricao(Raca r) {
      return switch (r) {
         case HUMANO -> new Poderes.Descricao("Tenacidade", "Passiva: veneno, lentidão, fraqueza e outros efeitos negativos duram 25% menos.", 0);
         case ANAO -> new Poderes.Descricao("Pele de Pedra", "Resistência I por 8 segundos.", 60);
         case GNOMO -> new Poderes.Descricao("Disparada", "Velocidade II por 5 segundos.", 35);
         case ELFO -> new Poderes.Descricao(
            "Flecha Élfica", "Próximo disparo de arco em até 10s: +25% de dano, mais velocidade, menos queda e revela o inimigo atingido por 4s.", 45
         );
         case ELFO_SOMBRIO -> new Poderes.Descricao("Manto Sombrio", "Invisibilidade por 6 segundos; atacar encerra o manto.", 50);
         case GOBLIN -> new Poderes.Descricao("Truque Sujo", "Fumaça e cegueira por 3 segundos nos inimigos a até 4 blocos.", 45);
         case ORC -> new Poderes.Descricao("Fúria Orc", "+20% de dano corpo a corpo por 8s, recebendo +20% de dano durante a fúria.", 60);
         case MEIO_GIGANTE -> new Poderes.Descricao("Pisada Sísmica", "Empurra inimigos a até 4 blocos, sem quebrar construções.", 45);
         case DRACONIANO -> new Poderes.Descricao(
            "Sopro de Fogo", "Cone de fogo de 6 blocos: causa 4 de dano aos inimigos à frente, sem incendiar o terreno.", 50
         );
         case MORTO_VIVO -> new Poderes.Descricao("Drenar Vida", "Próximo golpe corpo a corpo em até 8s recupera 35% do dano, limitado a 3 de vida.", 55);
         case TRITAO -> new Poderes.Descricao("Prisão das Marés", "Bolha visual deixa um inimigo a até 12 blocos lento por 4s, inclusive em terra.", 45);
         case LICANTROPO -> new Poderes.Descricao(
            "Caçada Selvagem",
            "Marque um inimigo pelo cheiro; use novamente em até 12s para dar um bote. Acertar causa 5 de dano e três pulsos de sangramento. Bote mais longo na forma de fera.",
            65
         );
         case FADA -> new Poderes.Descricao("Encanto Feérico", "Um inimigo a até 12 blocos levita por 2s num círculo mágico e desce suavemente.", 50);
         case MUMIA -> new Poderes.Descricao("Faixas da Tumba", "Faixas prendem um inimigo visível a até 12 blocos por 2s. Ele ainda pode atacar.", 45);
         case VAMPIRO -> new Poderes.Descricao(
            "Mordida Vampírica",
            "Próximo golpe corpo a corpo em até 8s causa +2 de dano e recupera 35% do dano, até 3 de vida. Passiva: pular 2x ou /poder morcego à noite.",
            55
         );
         case SACI -> new Poderes.Descricao("Redemoinho", "Impulso rápido de vento com Velocidade II por 5s.", 40);
         case ANANSI -> new Poderes.Descricao("Teia de Anansi", "Lentidão e controle sobre inimigos próximos por 4s.", 45);
         case KITSUNE -> new Poderes.Descricao("Ilusão da Raposa", "Invisibilidade breve e Velocidade II por 4s.", 50);
         case VALHALLA -> new Poderes.Descricao("Égide de Valhalla", "Resistência I e Absorção por 6s.", 55);
         case ARBOREO -> new Poderes.Descricao("Raízes Protetoras", "Regeneração II e Resistência I por 6s.", 55);
      };
   }

   public Poderes(ReinosPlugin p) {
      this.p = p;
      this.furia = new NamespacedKey(p, "furia_orc");
   }

   public static int duracaoHumana(int ticks) {
      return ticks <= 0 ? ticks : Math.max(1, (int)Math.ceil(ticks * 0.75));
   }

   private void msg(Player pl, String s) {
      pl.sendMessage(Component.text(s, NamedTextColor.GOLD));
   }

   private Raca raca(Player pl) {
      Dados.Jogador j = this.p.armazem.jogadores.get(pl.getUniqueId());
      return j == null ? null : j.raca;
   }

   private void efeito(LivingEntity e, PotionEffectType t, int ticks, int amp) {
      e.addPotionEffect(new PotionEffect(t, ticks, amp, true, true, true));
   }

   private void controlar(Player autor, LivingEntity alvo, PotionEffectType t, int ticks, int amp) {
      if (this.p.combate.pode(autor, alvo)) {
         PotionEffect antigo = alvo.getPotionEffect(t);
         if (antigo == null || antigo.getAmplifier() <= amp && (antigo.getAmplifier() != amp || antigo.getDuration() <= ticks)) {
            this.efeito(alvo, t, ticks, amp);
            this.p.aventura.marcarCombate(autor);
            if (alvo instanceof Player pl) {
               this.p.aventura.marcarCombate(pl);
            }

            this.controles
               .computeIfAbsent(alvo.getUniqueId(), k -> new ArrayList<>())
               .add(new Poderes.Controle(autor.getUniqueId(), t, amp, System.currentTimeMillis() + ticks * 50L));
         }
      }
   }

   public LivingEntity alvo(Player pl, double distancia) {
      RayTraceResult hit = pl.getWorld()
         .rayTraceEntities(
            pl.getEyeLocation(), pl.getEyeLocation().getDirection(), distancia, 0.5, e -> e instanceof LivingEntity lex && this.p.combate.pode(pl, lex)
         );
      return hit != null && hit.getHitEntity() instanceof LivingEntity le && pl.hasLineOfSight(le) ? le : null;
   }

   private List<LivingEntity> perto(Player pl, double raio) {
      return pl.getNearbyEntities(raio, raio, raio)
         .stream()
         .filter(e -> e instanceof LivingEntity le && this.p.combate.pode(pl, le) && pl.hasLineOfSight(le))
         .map(e -> (LivingEntity)e)
         .toList();
   }

   private void fx(Location l, Particle tipo, int qtd) {
      l.getWorld().spawnParticle(tipo, l, qtd, 0.4, 0.5, 0.4, 0.01);
   }

   public int recarga(Raca r) {
      return Math.max(5, Math.min(600, this.p.getConfig().getInt("poderes.recarga-segundos." + r.chave(), descricao(r).recarga())));
   }

   public boolean usar(Player pl) {
      if (this.p.aventura.jogando(pl) && !pl.isDead()) {
         this.p.morcego.encerrarSeAtivo(pl);
         Raca r = this.raca(pl);
         if (r == Raca.HUMANO) {
            this.msg(pl, descricao(r).texto());
            return false;
         } else if (!this.p.getConfig().getBoolean("poderes.ativos", true)) {
            this.msg(pl, "Poderes ativos estão desabilitados neste servidor.");
            return false;
         } else {
            long agora = System.currentTimeMillis();
            Progresso a = this.p.aventura.jogador(pl).aventura;
            if (r == Raca.LICANTROPO && this.marcas.containsKey(pl.getUniqueId())) {
               return this.bote(pl);
            } else if (a.recargaRacial > agora) {
               this.msg(pl, "Poder recarregando: " + (a.recargaRacial - agora + 999L) / 1000L + "s.");
               return false;
            } else {
               LivingEntity alvo = null;
               if (r == Raca.TRITAO || r == Raca.FADA || r == Raca.LICANTROPO || r == Raca.MUMIA) {
                  alvo = this.alvo(pl, r == Raca.LICANTROPO ? 24.0 : 12.0);
                  if (alvo == null) {
                     this.msg(pl, "Mire num inimigo visível e dentro do alcance.");
                     return false;
                  }
               }

               switch (r) {
                  case ANAO:
                     this.efeito(pl, PotionEffectType.RESISTANCE, 160, 0);
                     break;
                  case GNOMO:
                     this.efeito(pl, PotionEffectType.SPEED, 100, 1);
                     break;
                  case ELFO:
                     this.preparados.put(pl.getUniqueId(), agora + 10000L);
                     this.msg(pl, "Arco preparado: dispare em até 10 segundos. Errar também consome o poder.");
                     break;
                  case ELFO_SOMBRIO:
                     this.efeito(pl, PotionEffectType.INVISIBILITY, 120, 0);
                     this.mantos.put(pl.getUniqueId(), agora + 6000L);
                     break;
                  case GOBLIN:
                     for (LivingEntity ex : this.perto(pl, 4.0)) {
                        this.controlar(pl, ex, PotionEffectType.BLINDNESS, 60, 0);
                     }

                     this.fx(pl.getLocation().add(0.0, 1.0, 0.0), Particle.LARGE_SMOKE, 35);
                     break;
                  case ORC:
                     this.furiosos.put(pl.getUniqueId(), agora + 8000L);
                     AttributeInstance at = pl.getAttribute(Attribute.ATTACK_DAMAGE);
                     if (at != null) {
                        at.getModifiers().stream().filter(m -> m.getKey().equals(this.furia)).toList().forEach(at::removeModifier);
                        at.addModifier(new AttributeModifier(this.furia, 0.2, Operation.ADD_SCALAR));
                     }

                     this.fx(pl.getLocation(), Particle.ANGRY_VILLAGER, 12);
                     break;
                  case MEIO_GIGANTE:
                     for (LivingEntity ex : this.perto(pl, 4.0)) {
                        Vector d = ex.getLocation().toVector().subtract(pl.getLocation().toVector()).setY(0);
                        if (d.lengthSquared() > 0.01) {
                           ex.setVelocity(d.normalize().multiply(1.1).setY(0.35));
                        }

                        this.p.aventura.marcarCombate(pl);
                        if (ex instanceof Player o) {
                           this.p.aventura.marcarCombate(o);
                        }
                     }

                     this.fx(pl.getLocation(), Particle.CLOUD, 35);
                     break;
                  case DRACONIANO:
                     Vector dir = pl.getEyeLocation().getDirection();

                     this.p.efeitos.sopro(pl, 6.0, 0.75);

                     for (LivingEntity e : this.perto(pl, 6.0)) {
                        Vector d = e.getEyeLocation().toVector().subtract(pl.getEyeLocation().toVector());
                        if (d.lengthSquared() > 0.001 && dir.dot(d.normalize()) > 0.75) {
                           e.damage(4.0, pl);
                        }
                     }
                     break;
                  case MORTO_VIVO:
                  case VAMPIRO:
                     this.preparados.put(pl.getUniqueId(), agora + 8000L);
                     this.msg(pl, "Seu próximo golpe corpo a corpo pode drenar vida.");
                     break;
                  case TRITAO:
                     this.controlar(pl, alvo, PotionEffectType.SLOWNESS, 80, 2);
                     this.fx(alvo.getLocation().add(0.0, 1.0, 0.0), Particle.SPLASH, 50);
                     break;
                  case LICANTROPO:
                     this.marcas.put(pl.getUniqueId(), new Poderes.Marca(alvo.getUniqueId(), agora + 12000L));
                     this.msg(pl, "Cheiro marcado. Use /poder novamente para dar o bote.");
                     break;
                  case FADA:
                     this.controlar(pl, alvo, PotionEffectType.LEVITATION, 40, 0);
                     this.efeito(alvo, PotionEffectType.SLOW_FALLING, 120, 0);
                     this.circulo(alvo.getLocation(), Particle.END_ROD);
                     break;
                  case MUMIA:
                     this.controlar(pl, alvo, PotionEffectType.SLOWNESS, 40, 6);
                     this.enfaixados.put(alvo.getUniqueId(), agora + 2000L);
                     this.circulo(alvo.getLocation(), Particle.END_ROD);
                     break;
                  default:
                     return false;
               }

               double multArvore = this.p.arvore == null ? 1.0 : this.p.arvore.multRecarga(pl);
               a.recargaRacial = agora + Math.round(this.recarga(r) * 1000L * multArvore);
               this.p.armazem.salvar();
               BarraAcao.enviar(pl, Component.text("✦ " + descricao(r).nome(), NamedTextColor.GOLD));
               return true;
            }
         }
      } else {
         this.msg(pl, "Conclua a origem e use o poder fora do Salão, em sobrevivência.");
         return false;
      }
   }

   private void circulo(Location l, Particle pa) {
      for (int i = 0; i < 20; i++) {
         double a = i * Math.PI / 10.0;
         this.fx(l.clone().add(Math.cos(a) * 1.1, 0.2, Math.sin(a) * 1.1), pa, 1);
      }
   }

   private boolean bote(Player pl) {
      Poderes.Marca m = this.marcas.get(pl.getUniqueId());
      if (m.ate() >= System.currentTimeMillis() && Bukkit.getEntity(m.alvo()) instanceof LivingEntity alvo && this.p.combate.pode(pl, alvo)) {
         double alcance = Racas.noite(pl) ? 11.0 : 8.0;
         if (pl.getLocation().distanceSquared(alvo.getLocation()) > alcance * alcance || !pl.hasLineOfSight(alvo)) {
            this.msg(pl, "Aproxime-se e mantenha visão do alvo. Alcance do bote: " + (int)alcance + " blocos.");
            return false;
         } else if (pl.isInsideVehicle()) {
            this.msg(pl, "Desmonte antes de dar o bote.");
            return false;
         } else {
            this.marcas.remove(pl.getUniqueId());
            Location partida = pl.getLocation();
            Vector d = alvo.getLocation().toVector().subtract(partida.toVector());
            if (d.lengthSquared() > 0.01) {
               pl.setVelocity(d.normalize().multiply(1.35).setY(0.3));
            }

            int[] ticks = new int[]{0};
            Bukkit.getScheduler()
               .runTaskTimer(
                  this.p,
                  t -> {
                     ticks[0] += 2;
                     if (pl.isOnline()
                        && !pl.isDead()
                        && this.raca(pl) == Raca.LICANTROPO
                        && this.p.combate.pode(pl, alvo)
                        && partida.getWorld().equals(pl.getWorld())
                        && ticks[0] <= 16
                        && !(pl.getLocation().distanceSquared(partida) > alcance * alcance)) {
                        if (pl.getLocation().distanceSquared(alvo.getLocation()) <= 4.0 && pl.hasLineOfSight(alvo)) {
                           alvo.damage(5.0, pl);
                           this.fx(alvo.getLocation(), Particle.DAMAGE_INDICATOR, 8);
                           this.sangrar(pl, alvo);
                           t.cancel();
                        }
                     } else {
                        t.cancel();
                     }
                  },
                  1L,
                  2L
               );
            return true;
         }
      } else {
         this.marcas.remove(pl.getUniqueId());
         this.msg(pl, "O cheiro se perdeu.");
         return false;
      }
   }

   private void sangrar(Player pl, LivingEntity alvo) {
      int[] n = new int[]{0};
      Bukkit.getScheduler().runTaskTimer(this.p, t -> {
         if (++n[0] <= 3 && pl.isOnline() && this.p.combate.pode(pl, alvo)) {
            alvo.damage(1.0, pl);
            this.fx(alvo.getLocation(), Particle.DAMAGE_INDICATOR, 2);
         } else {
            t.cancel();
         }
      }, 20L, 20L);
   }

   public void tique() {
      long agora = System.currentTimeMillis();

      for (Player pl : Bukkit.getOnlinePlayers()) {
         if (this.furiosos.getOrDefault(pl.getUniqueId(), 0L) <= agora || this.raca(pl) != Raca.ORC) {
            this.limparFuria(pl);
         }

         Poderes.Marca m = this.marcas.get(pl.getUniqueId());
         if (m != null) {
            Entity e = Bukkit.getEntity(m.alvo());
            if (m.ate() >= agora && e instanceof LivingEntity le && this.p.combate.pode(pl, le) && this.raca(pl) == Raca.LICANTROPO) {
               Location l = pl.getLocation().add(0.0, 0.2, 0.0);
               Vector d = e.getLocation().toVector().subtract(l.toVector());
               if (!(d.lengthSquared() < 0.01)) {
                  d.normalize();

                  for (int i = 1; i <= 5; i++) {
                     pl.spawnParticle(Particle.END_ROD, l.clone().add(d.clone().multiply(i)), 1, 0.0, 0.0, 0.0, 0.0);
                  }
               }
            } else {
               this.marcas.remove(pl.getUniqueId());
            }
         }
      }

      this.preparados.entrySet().removeIf(ex -> (Long)ex.getValue() < agora);
      this.mantos.entrySet().removeIf(ex -> (Long)ex.getValue() < agora);
      this.enfaixados.entrySet().removeIf(ex -> (Long)ex.getValue() < agora);
      this.controles.entrySet().removeIf(entry -> {
         if (Bukkit.getEntity(entry.getKey()) instanceof LivingEntity lex) {
            entry.getValue().removeIf(c -> {
               if (c.ate() < agora) {
                  return true;
               } else {
                  Player autor = Bukkit.getPlayer(c.autor());
                  if (autor != null && this.p.combate.pode(autor, lex)) {
                     return false;
                  } else {
                     PotionEffect ef = lex.getPotionEffect(c.tipo());
                     if (ef != null && ef.getAmplifier() == c.amp() && ef.getDuration() <= Math.max(0L, (c.ate() - agora) / 50L + 5L)) {
                        lex.removePotionEffect(c.tipo());
                     }

                     return true;
                  }
               }
            });
            return entry.getValue().isEmpty();
         } else {
            return true;
         }
      });
   }

   public boolean estenderFuria(Player pl, long ms) {
      Long ate = this.furiosos.get(pl.getUniqueId());
      if (ate != null && ate > System.currentTimeMillis()) {
         this.furiosos.put(pl.getUniqueId(), ate + ms);
         return true;
      } else {
         return false;
      }
   }

   /** O bote do licantropo gasta a marca e pode ser usado com a recarga já correndo. */
   public boolean segundoUso(Player pl) {
      Poderes.Marca m = this.marcas.get(pl.getUniqueId());
      return m != null && m.ate() > System.currentTimeMillis();
   }

   public void adiantarRecarga(Player pl, long ms) {
      Progresso a = this.p.aventura.jogador(pl).aventura;
      a.recargaRacial = ms < 0L ? 0L : Math.max(0L, a.recargaRacial - ms);
   }

   public void limparFuria(Player pl) {
      AttributeInstance at = pl.getAttribute(Attribute.ATTACK_DAMAGE);
      if (at != null) {
         at.getModifiers().stream().filter(m -> m.getKey().equals(this.furia)).toList().forEach(at::removeModifier);
      }

      this.furiosos.remove(pl.getUniqueId());
   }

   public void limpar() {
      for (Player pl : Bukkit.getOnlinePlayers()) {
         this.limparFuria(pl);
      }

      this.preparados.clear();
      this.marcas.clear();
   }

   @EventHandler(
      priority = EventPriority.NORMAL
   )
   public void atalho(PlayerInteractEvent e) {
      if (e.getAction() == Action.LEFT_CLICK_AIR && e.getHand() == EquipmentSlot.HAND && e.getPlayer().isSneaking()) {
         if (this.p.getConfig().getBoolean("poderes.atalho-agachar-clique-esquerdo", true)
            && this.raca(e.getPlayer()) != null
            && this.raca(e.getPlayer()) != Raca.HUMANO
            && this.p.aventura.jogando(e.getPlayer())) {
            this.usar(e.getPlayer());
         }
      }
   }

   @EventHandler
   public void saiu(PlayerQuitEvent e) {
      UUID id = e.getPlayer().getUniqueId();
      this.limparFuria(e.getPlayer());
      this.marcas.remove(id);
      this.preparados.remove(id);
      this.mantos.remove(id);
   }

   @EventHandler(
      priority = EventPriority.HIGHEST,
      ignoreCancelled = true
   )
   public void danoRecebido(EntityDamageEvent e) {
      if (e.getEntity() instanceof Player pl) {
         if (this.furiosos.getOrDefault(pl.getUniqueId(), 0L) > System.currentTimeMillis()) {
            e.setDamage(e.getDamage() * 1.2);
         }

         if (this.raca(pl) == Raca.MUMIA && Set.of(DamageCause.FIRE, DamageCause.FIRE_TICK, DamageCause.LAVA).contains(e.getCause())) {
            e.setDamage(e.getDamage() * 1.25);
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void mordida(EntityDamageByEntityEvent e) {
      if (e.getDamager() instanceof Player pl
         && this.raca(pl) == Raca.VAMPIRO
         && this.preparados.getOrDefault(pl.getUniqueId(), 0L) > System.currentTimeMillis()
         && e.getEntity() instanceof LivingEntity alvo
         && this.p.combate.pode(pl, alvo)) {
         e.setDamage(e.getDamage() + 2.0);
      }
   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void faixas(PlayerMoveEvent e) {
      if (this.enfaixados.getOrDefault(e.getPlayer().getUniqueId(), 0L) >= System.currentTimeMillis()
         && e.getPlayer().hasPotionEffect(PotionEffectType.SLOWNESS)) {
         if (e.getFrom().getX() != e.getTo().getX() || e.getFrom().getZ() != e.getTo().getZ()) {
            Location to = e.getTo().clone();
            to.setX(e.getFrom().getX());
            to.setZ(e.getFrom().getZ());
            e.setTo(to);
         }
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void atacar(EntityDamageByEntityEvent e) {
      Player pl = e.getDamager() instanceof Player ax ? ax : (e.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player a ? a : null);
      if (pl != null && !(e.getFinalDamage() <= 0.0) && e.getEntity() instanceof LivingEntity alvo && this.p.combate.pode(pl, alvo)) {
         if (this.mantos.remove(pl.getUniqueId()) != null) {
            pl.removePotionEffect(PotionEffectType.INVISIBILITY);
         }

         if (e.getDamager() instanceof Player
            && (this.raca(pl) == Raca.MORTO_VIVO || this.raca(pl) == Raca.VAMPIRO)
            && this.preparados.getOrDefault(pl.getUniqueId(), 0L) > System.currentTimeMillis()) {
            this.preparados.remove(pl.getUniqueId());
            double cura = Math.min(3.0, e.getFinalDamage() * 0.35);
            Bukkit.getScheduler().runTask(this.p, () -> {
               if (pl.isOnline() && !pl.isDead()) {
                  pl.setHealth(Math.min(pl.getAttribute(Attribute.MAX_HEALTH).getValue(), pl.getHealth() + cura));
               }
            });
         }

         if (e.getDamager() instanceof AbstractArrow axx && axx.getPersistentDataContainer().has(new NamespacedKey(this.p, "flecha_elfica"))) {
            this.controlar(pl, alvo, PotionEffectType.GLOWING, 80, 0);
         }
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void arco(EntityShootBowEvent e) {
      if (e.getEntity() instanceof Player pl
         && this.raca(pl) == Raca.ELFO
         && e.getBow() != null
         && e.getBow().getType() == Material.BOW
         && e.getProjectile() instanceof AbstractArrow a
         && this.preparados.getOrDefault(pl.getUniqueId(), 0L) >= System.currentTimeMillis()) {
         this.preparados.remove(pl.getUniqueId());
         a.setDamage(a.getDamage() * 1.25);
         a.setVelocity(a.getVelocity().multiply(1.25));
         a.setGravity(false);
         a.getPersistentDataContainer().set(new NamespacedKey(this.p, "flecha_elfica"), PersistentDataType.BYTE, (byte)1);
         Bukkit.getScheduler().runTaskLater(this.p, () -> {
            if (a.isValid()) {
               a.setGravity(true);
            }
         }, 8L);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void tenacidade(EntityPotionEffectEvent e) {
      if (e.getEntity() instanceof Player pl
         && this.raca(pl) == Raca.HUMANO
         && this.p.getConfig().getBoolean("poderes.tenacidade-humana", true)
         && e.getNewEffect() != null) {
         PotionEffect efeito = e.getNewEffect();
         String chave = pl.getUniqueId() + "_" + efeito.getType().getKey();
         if (NEGATIVOS.contains(efeito.getType())
            && efeito.getDuration() >= 4
            && !this.ajustando.contains(chave)
            && (
               e.getAction() == org.bukkit.event.entity.EntityPotionEffectEvent.Action.ADDED
                  || e.getAction() == org.bukkit.event.entity.EntityPotionEffectEvent.Action.CHANGED
            )
            && (e.getAction() != org.bukkit.event.entity.EntityPotionEffectEvent.Action.CHANGED || e.isOverride())) {
            e.setCancelled(true);
            this.ajustando.add(chave);
            Bukkit.getScheduler()
               .runTask(
                  this.p,
                  () -> {
                     try {
                        if (pl.isOnline()) {
                           pl.addPotionEffect(
                              new PotionEffect(
                                 efeito.getType(),
                                 duracaoHumana(efeito.getDuration()),
                                 efeito.getAmplifier(),
                                 efeito.isAmbient(),
                                 efeito.hasParticles(),
                                 efeito.hasIcon()
                              )
                           );
                        }
                     } finally {
                        this.ajustando.remove(chave);
                     }
                  }
               );
         }
      }
   }

   @Override
   public boolean onCommand(CommandSender s, Command c, String l, String[] args) {
      if (s instanceof Player pl) {
         Raca r = this.raca(pl);
         if (r == null) {
            this.msg(pl, "Escolha sua origem primeiro.");
            return true;
         } else {
            if (args.length > 0 && args[0].equalsIgnoreCase("morcego")) {
               if (r == Raca.VAMPIRO) {
                  this.p.morcego.alternar(pl);
               } else {
                  this.msg(pl, "A forma de morcego pertence ao vampiro.");
               }
            } else if (args.length > 0) {
               Poderes.Descricao d = descricao(r);
               this.msg(
                  pl,
                  d.nome() + ": " + d.texto() + (r == Raca.HUMANO ? "" : " Recarga: " + this.recarga(r) + "s. Use /poder ou agache + clique esquerdo no ar.")
               );
            } else {
               this.usar(pl);
            }

            return true;
         }
      } else {
         s.sendMessage("Use dentro do jogo.");
         return true;
      }
   }

   private record Controle(UUID autor, PotionEffectType tipo, int amp, long ate) {
   }

   public record Descricao(String nome, String texto, int recarga) {
   }

   private record Marca(UUID alvo, long ate) {
   }
}
