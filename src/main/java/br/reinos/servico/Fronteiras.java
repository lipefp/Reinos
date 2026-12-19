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
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

/** Territory entry notifications. Uses the same territory lookup and diplomacy as protection. */
public final class Fronteiras implements Listener {
    private final ReinosPlugin p;
    private final Map<UUID, String> atual = new HashMap<>();
    private final Map<UUID, String> ultimo = new HashMap<>();
    private final Map<UUID, Long> avisadoEm = new HashMap<>();

    public Fronteiras(ReinosPlugin p) { this.p = p; }

    public static String relacao(boolean proprio, boolean aliado, Mundo.Relacao tratado) {
        if (proprio) return "Seu reino";
        if (tratado == Mundo.Relacao.GUERRA) return "Inimigo";
        return aliado || tratado == Mundo.Relacao.ALIANCA ? "Aliado" : "Neutro";
    }

    public String combate(Player pl, Dados.Reino destino) {
        Dados.Reino meu = p.armazem.reinoDe(pl.getUniqueId());
        if (meu == destino || p.reinos.aliados(meu, destino)) return "Combate entre aliados bloqueado";
        boolean guerra = meu != null && p.armazem.relacao(meu.id, destino.id) == Mundo.Relacao.GUERRA;
        if (destino.npc) return guerra ? "Em guerra · guardas hostis" : "Visita pacífica · guardas neutros";
        if (!guerra && p.getConfig().getBoolean("guerra.pvp-so-em-guerra", true)) return "PvP bloqueado com este reino";
        if (meu != null && meu.nivel - destino.nivel >= 2 && p.getConfig().getBoolean("guerra.proteger-pequenos", true)) return "Reino menor protegido de você";
        if (meu != null && destino.nivel - meu.nivel >= 2 && p.getConfig().getBoolean("guerra.proteger-pequenos", true)) return "Você está protegido deste reino";
        return guerra ? "Em guerra · PvP permitido" : "PvP permitido pelas regras do servidor";
    }

    public String soberano(Dados.Reino r) {
        if (r.npc) return (r.sexoRei == 'F' ? "Rainha " : "Rei ") + (r.nomeRei == null ? "do reino" : r.nomeRei);
        Dados.Jogador j = r.dono == null ? null : p.armazem.jogadores.get(r.dono);
        String nome = j != null ? j.nome : r.dono == null ? "Sem soberano" : Bukkit.getOfflinePlayer(r.dono).getName();
        return (j != null && j.sexo == 'F' ? "Rainha " : "Rei ") + (nome == null ? "do reino" : nome);
    }

    private void verificar(Player pl, Location l) {
        if (l == null || l.getWorld() == null || !p.getConfig().getBoolean("territorio.aviso-entrada", true)) return;
        Dados.Reino r = p.reinos.reinoEm(l.getWorld().getName(), l.getBlockX(), l.getBlockZ());
        String id = r == null ? "" : r.id;
        String anterior = atual.put(pl.getUniqueId(), id);
        if (id.equals(anterior)) return;
        if (r == null) {
            if (anterior != null && !anterior.isEmpty()) pl.sendActionBar(Component.text("Terras livres", NamedTextColor.GRAY));
            return;
        }
        long agora = System.nanoTime();
        long intervalo = Math.max(0, p.getConfig().getLong("territorio.intervalo-aviso-segundos", 12)) * 1_000_000_000L;
        if (id.equals(ultimo.get(pl.getUniqueId())) && agora - avisadoEm.getOrDefault(pl.getUniqueId(), 0L) < intervalo) return;
        ultimo.put(pl.getUniqueId(), id);
        avisadoEm.put(pl.getUniqueId(), agora);
        Dados.Reino meu = p.armazem.reinoDe(pl.getUniqueId());
        Mundo.Relacao tratado = meu == null ? Mundo.Relacao.NEUTRO : p.armazem.relacao(meu.id, r.id);
        String rel = relacao(meu == r, p.reinos.aliados(meu, r), tratado);
        NamedTextColor cor = rel.equals("Inimigo") ? NamedTextColor.RED : rel.equals("Neutro") ? NamedTextColor.YELLOW : NamedTextColor.GREEN;
        String subtitulo = soberano(r) + " · " + rel;
        if (p.getConfig().getBoolean("territorio.mostrar-nivel", true)) subtitulo += " · " + Regras.nomeNivel(r.nivel);
        pl.showTitle(Title.title(Component.text(r.nome, NamedTextColor.GOLD), Component.text(subtitulo, cor),
            Title.Times.times(Duration.ofMillis(350), Duration.ofSeconds(4), Duration.ofMillis(700))));
        if (p.getConfig().getBoolean("territorio.mostrar-combate", true)) pl.sendActionBar(Component.text(combate(pl, r), cor));
        if (p.getConfig().getBoolean("territorio.som-entrada", true))
            pl.playSound(pl.getLocation(), rel.equals("Inimigo") ? org.bukkit.Sound.EVENT_RAID_HORN : org.bukkit.Sound.BLOCK_NOTE_BLOCK_CHIME,
                rel.equals("Inimigo") ? 0.6f : 0.5f, rel.equals("Inimigo") ? 1.0f : 1.4f);
    }

    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void mover(PlayerMoveEvent e) {
        if (e instanceof PlayerTeleportEvent || e.getTo() == null) return;
        if (e.getFrom().getBlockX() == e.getTo().getBlockX() && e.getFrom().getBlockZ() == e.getTo().getBlockZ()) return;
        verificar(e.getPlayer(), e.getTo());
    }
    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void teleportar(PlayerTeleportEvent e) { verificar(e.getPlayer(), e.getTo()); }
    @EventHandler public void entrar(PlayerJoinEvent e) {
        Bukkit.getScheduler().runTaskLater(p, () -> { if (e.getPlayer().isOnline()) verificar(e.getPlayer(), e.getPlayer().getLocation()); }, 60L);
    }
    @EventHandler public void sair(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId(); atual.remove(id); ultimo.remove(id); avisadoEm.remove(id);
    }
}
