package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.regras.FormasEfeito;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.IntConsumer;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

/**
 * Partículas e sons dos poderes. Só aparência: dano, alcance e duração ficam em {@link Poderes} e {@link Habilidades}.
 * O que nasce em volta do jogador fica abaixo dos olhos, para não tapar a visão de quem usa.
 */
public final class EfeitosPoderes {
   private static final int ESCUDOS_TICKS = 26;
   private static final Color ACO = Color.fromRGB(206, 224, 240);
   private static final Color AZUL = Color.fromRGB(70, 130, 220);
   private static final Color BRASA = Color.fromRGB(255, 150, 40);
   private static final Color FULIGEM = Color.fromRGB(70, 30, 20);
   private static final Color GRITO = Color.fromRGB(230, 60, 50);
   private static final Color GRITO_FIM = Color.fromRGB(90, 10, 20);
   private final ReinosPlugin p;
   private final Random r = new Random();
   private final Set<Entity> objetos = new HashSet<>();

   public EfeitosPoderes(ReinosPlugin p) {
      this.p = p;
   }

   /** Draconiano: jato de fogo no mesmo cone que queima os alvos. */
   public void sopro(LivingEntity quem, double alcance, double cosseno) {
      Vector dir = quem.getEyeLocation().getDirection();
      this.som(quem, Sound.ENTITY_ENDER_DRAGON_GROWL, 0.35F, 1.7F);
      this.som(quem, Sound.ITEM_FIRECHARGE_USE, 0.9F, 0.7F);
      this.animar(quem, 10, 1, i -> {
         Location boca = quem.getEyeLocation().add(dir.clone().multiply(0.7)).subtract(0.0, 0.35, 0.0);
         World w = boca.getWorld();
         for (Vector v : FormasEfeito.cone(dir, 0.94, 12, this.r)) {
            this.jato(w, Particle.FLAME, boca, v, alcance * (0.05 + this.r.nextDouble() * 0.03));
         }
         for (Vector v : FormasEfeito.cone(dir, cosseno, 8, this.r)) {
            this.jato(w, Particle.SMALL_FLAME, boca, v, alcance * (0.035 + this.r.nextDouble() * 0.03));
         }
         for (Vector v : FormasEfeito.cone(dir, 0.97, 4, this.r)) {
            this.po(boca.clone().add(v.multiply(0.6 + this.r.nextDouble() * alcance * 0.4)), BRASA, FULIGEM, 1.3F);
         }
         if (i % 3 == 0) {
            w.spawnParticle(Particle.LAVA, boca.clone().add(dir.clone().multiply(alcance * 0.5)), 1, 0.6, 0.3, 0.6, 0.0);
            this.som(quem, Sound.ENTITY_BLAZE_SHOOT, 0.45F, 0.6F + i * 0.03F);
         }
      });
   }

   /** Guerreiro 1: rastro de aço enquanto avança. */
   public void investida(LivingEntity quem, int ticks) {
      this.som(quem, Sound.ITEM_TRIDENT_RIPTIDE_1, 0.5F, 1.5F);
      this.animar(quem, ticks, 1, i -> {
         Location l = quem.getLocation();
         l.getWorld().spawnParticle(Particle.CLOUD, l.clone().add(0.0, 0.1, 0.0), 2, 0.2, 0.0, 0.2, 0.02);
         for (Vector v : FormasEfeito.corte(l.getDirection(), 0.55, 0.0, 3)) {
            Vector lado = v.subtract(l.getDirection().setY(0).multiply(0.7));
            this.po(l.clone().add(lado).add(0.0, 0.5, 0.0), ACO, AZUL, 1.1F);
            this.po(l.clone().add(lado).add(0.0, 1.1, 0.0), ACO, AZUL, 1.1F);
         }
      });
   }

   /** Guerreiro 1: corte em meia-lua no fim da investida, do tamanho do alcance do golpe. */
   public void golpe(LivingEntity quem, double alcance, Collection<? extends LivingEntity> atingidos) {
      Location l = quem.getLocation().add(0.0, 0.95, 0.0);
      this.animar(quem, 3, 1, i -> {
         for (int faixa = 0; faixa < 4; faixa++) {
            List<Vector> arco = FormasEfeito.corte(l.getDirection(), alcance - faixa * 0.16, 0.7, 36);
            for (Vector v : arco.subList(i * 12, i * 12 + 12)) {
               this.po(l.clone().add(v), faixa == 0 ? Color.WHITE : ACO, AZUL, 1.7F - faixa * 0.35F);
            }
            if (faixa == 1) {
               l.getWorld().spawnParticle(Particle.SWEEP_ATTACK, l.clone().add(arco.get(i * 12 + 6)), 1, 0.0, 0.0, 0.0, 0.0);
            }
         }
      });
      this.som(quem, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.0F, 0.8F);
      for (LivingEntity e : atingidos) {
         e.getWorld().spawnParticle(Particle.CRIT, e.getLocation().add(0.0, e.getHeight() * 0.6, 0.0), 12, 0.2, 0.3, 0.2, 0.25);
      }
      if (!atingidos.isEmpty()) {
         this.som(quem, Sound.ENTITY_PLAYER_ATTACK_STRONG, 0.9F, 0.8F);
      }
   }

   /** Guerreiro 2: onda no chão que cresce até o alcance do grito e marca quem foi provocado. */
   public void grito(LivingEntity quem, double alcance, Collection<? extends LivingEntity> provocados) {
      Location centro = quem.getLocation().add(0.0, 0.2, 0.0);
      this.som(quem, Sound.ENTITY_RAVAGER_ROAR, 1.0F, 1.0F);
      this.animar(quem, 10, 1, i -> {
         double raio = alcance * (i + 1) / 10.0;
         for (Vector v : FormasEfeito.anel(raio, FormasEfeito.pontos(raio, 64), i * 0.15)) {
            this.po(centro.clone().add(v), GRITO, GRITO_FIM, 2.0F);
         }
      });
      for (LivingEntity e : provocados) {
         e.getWorld().spawnParticle(Particle.ANGRY_VILLAGER, e.getLocation().add(0.0, e.getHeight() + 0.3, 0.0), 3, 0.25, 0.1, 0.25, 0.0);
      }
   }

   /** Guerreiro 3: três escudos giram em volta por pouco mais de um segundo; depois, lascas de aço enquanto a resistência durar. */
   public void escudo(LivingEntity quem, int ticks) {
      this.som(quem, Sound.ITEM_SHIELD_BLOCK, 1.0F, 0.8F);
      this.som(quem, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.0F, 0.8F);
      int quadros = Math.min(ticks, ESCUDOS_TICKS) / 2;
      for (int k = 0; k < 3; k++) {
         double fase = k * Math.PI * 2.0 / 3.0;
         ItemDisplay d = quem.getWorld().spawn(this.orbita(quem, fase, 0), ItemDisplay.class, e -> {
            e.setItemStack(new ItemStack(Material.SHIELD));
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            e.setPersistent(false);
            e.setTeleportDuration(2);
            e.setBrightness(new Display.Brightness(15, 15));
         });
         this.objetos.add(d);
         this.animar(quem, quadros, 2, i -> d.teleport(this.orbita(quem, fase, i)), () -> {
            if (d.isValid()) {
               this.po(d.getLocation(), Color.WHITE, AZUL, 1.6F);
            }
            this.objetos.remove(d);
            d.remove();
         });
      }
      this.animar(quem, ticks / 4, 4, i -> {
         if (i * 4 > ESCUDOS_TICKS && !quem.isInvisible() && quem.hasPotionEffect(PotionEffectType.RESISTANCE)) {
            for (Vector v : FormasEfeito.anel(0.9, 2, i * 0.5)) {
               this.po(quem.getLocation().add(v).add(0.0, 0.9, 0.0), ACO, AZUL, 0.9F);
            }
         }
      });
   }

   private Location orbita(LivingEntity quem, double fase, int i) {
      Vector v = FormasEfeito.anel(1.15, 1, fase + i * 0.35).getFirst();
      return quem.getLocation().add(v).add(0.0, 0.85, 0.0).setDirection(v);
   }

   /** Ao desligar o plugin, as tarefas param sem avisar: tira do mundo o que ainda estiver girando. */
   public void limpar() {
      this.objetos.forEach(Entity::remove);
      this.objetos.clear();
   }

   /** Repete o quadro e para sozinho se a pessoa sair, morrer ou trocar de mundo. */
   private void animar(LivingEntity quem, int quadros, int intervalo, IntConsumer quadro) {
      this.animar(quem, quadros, intervalo, quadro, () -> {
      });
   }

   private void animar(LivingEntity quem, int quadros, int intervalo, IntConsumer quadro, Runnable fim) {
      World w = quem.getWorld();
      int[] i = new int[]{0};
      Bukkit.getScheduler().runTaskTimer(this.p, t -> {
         if (i[0] < quadros && quem.isValid() && !quem.isDead() && w.equals(quem.getWorld())) {
            quadro.accept(i[0]++);
         } else {
            t.cancel();
            fim.run();
         }
      }, 0L, intervalo);
   }

   private void po(Location l, Color de, Color para, float tamanho) {
      l.getWorld().spawnParticle(Particle.DUST_COLOR_TRANSITION, l, 1, 0.0, 0.0, 0.0, 0.0, new Particle.DustTransition(de, para, tamanho));
   }

   /** Quantidade zero faz o cliente ler o deslocamento como direção. */
   private void jato(World w, Particle tipo, Location l, Vector dir, double velocidade) {
      w.spawnParticle(tipo, l, 0, dir.getX(), dir.getY(), dir.getZ(), velocidade);
   }

   private void som(LivingEntity quem, Sound s, float volume, float tom) {
      quem.getWorld().playSound(quem.getLocation(), s, SoundCategory.PLAYERS, volume, tom);
   }
}
