package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import br.reinos.regras.Mundo;
import br.reinos.regras.Regras;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import net.kyori.adventure.title.Title.Times;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

public final class Fronteiras implements Listener {
   private final ReinosPlugin p;
   private final Map<UUID, String> atual = new HashMap<>();
   private final Map<UUID, String> ultimo = new HashMap<>();
   private final Map<UUID, Long> avisadoEm = new HashMap<>();

   public Fronteiras(ReinosPlugin p) {
      this.p = p;
   }

   public static String relacao(boolean proprio, boolean aliado, Mundo.Relacao tratado) {
      if (proprio) {
         return "Seu reino";
      } else if (tratado == Mundo.Relacao.GUERRA) {
         return "Inimigo";
      } else {
         return !aliado && tratado != Mundo.Relacao.ALIANCA ? "Neutro" : "Aliado";
      }
   }

   public String combate(Player pl, Dados.Reino destino) {
      Dados.Reino meu = this.p.armazem.reinoDe(pl.getUniqueId());
      if (meu != destino && !this.p.reinos.aliados(meu, destino)) {
         boolean guerra = meu != null && this.p.armazem.relacao(meu.id, destino.id) == Mundo.Relacao.GUERRA;
         if (destino.npc) {
            return guerra ? "Em guerra · guardas hostis" : "Visita pacífica · guardas neutros";
         } else if (!guerra && this.p.getConfig().getBoolean("guerra.pvp-so-em-guerra", true)) {
            return "PvP bloqueado com este reino";
         } else if (meu != null && meu.nivel - destino.nivel >= 2 && this.p.getConfig().getBoolean("guerra.proteger-pequenos", true)) {
            return "Reino menor protegido de você";
         } else if (meu != null && destino.nivel - meu.nivel >= 2 && this.p.getConfig().getBoolean("guerra.proteger-pequenos", true)) {
            return "Você está protegido deste reino";
         } else {
            return guerra ? "Em guerra · PvP permitido" : "PvP permitido pelas regras do servidor";
         }
      } else {
         return "Combate entre aliados bloqueado";
      }
   }

   public String soberano(Dados.Reino r) {
      if (r.npc) {
         return (r.sexoRei == 'F' ? "Rainha " : "Rei ") + (r.nomeRei == null ? "do reino" : r.nomeRei);
      } else {
         Dados.Jogador j = r.dono == null ? null : this.p.armazem.jogadores.get(r.dono);
         String nome = j != null ? j.nome : (r.dono == null ? "Sem soberano" : Bukkit.getOfflinePlayer(r.dono).getName());
         return (j != null && j.sexo == 'F' ? "Rainha " : "Rei ") + (nome == null ? "do reino" : nome);
      }
   }

   private void verificar(Player pl, Location l) {
      if (l != null && l.getWorld() != null && this.p.getConfig().getBoolean("territorio.aviso-entrada", true)) {
         Dados.Reino r = this.p.reinos.reinoEm(l.getWorld().getName(), l.getBlockX(), l.getBlockZ());
         String id = r == null ? "" : r.id;
         String anterior = this.atual.put(pl.getUniqueId(), id);
         if (!id.equals(anterior)) {
            if (r == null) {
               if (anterior != null && !anterior.isEmpty()) {
                  BarraAcao.enviar(pl, Component.text("Terras livres", NamedTextColor.GRAY));
               }
            } else {
               long agora = System.nanoTime();
               long intervalo = Math.max(0L, this.p.getConfig().getLong("territorio.intervalo-aviso-segundos", 12L)) * 1000000000L;
               if (!id.equals(this.ultimo.get(pl.getUniqueId())) || agora - this.avisadoEm.getOrDefault(pl.getUniqueId(), 0L) >= intervalo) {
                  this.ultimo.put(pl.getUniqueId(), id);
                  this.avisadoEm.put(pl.getUniqueId(), agora);
                  Dados.Reino meu = this.p.armazem.reinoDe(pl.getUniqueId());
                  Mundo.Relacao tratado = meu == null ? Mundo.Relacao.NEUTRO : this.p.armazem.relacao(meu.id, r.id);
                  String rel = relacao(meu == r, this.p.reinos.aliados(meu, r), tratado);
                  NamedTextColor cor = rel.equals("Inimigo") ? NamedTextColor.RED : (rel.equals("Neutro") ? NamedTextColor.YELLOW : NamedTextColor.GREEN);
                  String subtitulo = this.soberano(r) + " · " + rel;
                  if (this.p.getConfig().getBoolean("territorio.mostrar-nivel", true)) {
                     subtitulo = subtitulo + " · " + Regras.nomeNivel(r.nivel);
                  }

                  pl.showTitle(
                     Title.title(
                        Component.text(r.nome, NamedTextColor.GOLD),
                        Component.text(subtitulo, cor),
                        Times.times(Duration.ofMillis(350L), Duration.ofSeconds(4L), Duration.ofMillis(700L))
                     )
                  );
                  if (this.p.getConfig().getBoolean("territorio.mostrar-combate", true)) {
                     BarraAcao.enviar(pl, Component.text(this.combate(pl, r), cor));
                  }

                  if (this.p.getConfig().getBoolean("territorio.som-entrada", true) && !(rel.equals("Inimigo") && this.p.sons.alerta(pl))) {
                     pl.playSound(
                        pl.getLocation(),
                        rel.equals("Inimigo") ? Sound.EVENT_RAID_HORN : Sound.BLOCK_NOTE_BLOCK_CHIME,
                        rel.equals("Inimigo") ? 0.6F : 0.5F,
                        rel.equals("Inimigo") ? 1.0F : 1.4F
                     );
                  }
               }
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void mover(PlayerMoveEvent e) {
      if (!(e instanceof PlayerTeleportEvent) && e.getTo() != null) {
         if (e.getFrom().getBlockX() != e.getTo().getBlockX() || e.getFrom().getBlockZ() != e.getTo().getBlockZ()) {
            this.verificar(e.getPlayer(), e.getTo());
         }
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void teleportar(PlayerTeleportEvent e) {
      this.verificar(e.getPlayer(), e.getTo());
   }

   @EventHandler
   public void entrar(PlayerJoinEvent e) {
      Bukkit.getScheduler().runTaskLater(this.p, () -> {
         if (e.getPlayer().isOnline()) {
            this.verificar(e.getPlayer(), e.getPlayer().getLocation());
         }
      }, 60L);
   }

   @EventHandler
   public void sair(PlayerQuitEvent e) {
      UUID id = e.getPlayer().getUniqueId();
      this.atual.remove(id);
      this.ultimo.remove(id);
      this.avisadoEm.remove(id);
   }
}
