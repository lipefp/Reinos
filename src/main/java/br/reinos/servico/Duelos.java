package br.reinos.servico;

import br.reinos.ReinosPlugin;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.attribute.Attribute;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * PvP combinado e punição de quem foge da luta.
 *
 * Duelo: /duelo <jogador> convida; o outro aceita com /duelo aceitar (30 s). Vale sem guerra e até entre
 * aliados. Ninguém morre: quem chegaria a zero termina com meio coração, perde o duelo e os dois voltam à
 * vida cheia. Acaba também se alguém se afastar mais de duelo.distancia-max blocos, sair do servidor
 * (perde) ou passar duelo.duracao-max-segundos (empate). Terceiros não acertam quem está duelando.
 *
 * Fuga: quem sai do servidor até pvp.segundos-em-combate depois de levar ou dar dano em outro jogador
 * (fora de duelo) morre ao sair, soltando os itens como numa morte normal. Desligue com pvp.punir-fuga.
 */
public final class Duelos implements CommandExecutor, Listener {
    private record Duelo(UUID a, UUID b, long inicio) {
        boolean tem(UUID u) { return a.equals(u) || b.equals(u); }
        UUID outro(UUID u) { return a.equals(u) ? b : a; }
    }

    private final ReinosPlugin p;
    private final Map<UUID, UUID> convites = new HashMap<>();      // convidado -> quem convidou
    private final Map<UUID, Long> convitesEm = new HashMap<>();
    private final Map<UUID, Duelo> ativos = new HashMap<>();       // cada participante -> o duelo
    private final Map<UUID, Long> ultimoPvp = new HashMap<>();

    public Duelos(ReinosPlugin p) {
        this.p = p;
        Bukkit.getScheduler().runTaskTimer(p, this::vigiar, 20L, 20L);
    }

    public boolean duelando(Player x, Player y) {
        Duelo d = ativos.get(x.getUniqueId());
        return d != null && d.tem(y.getUniqueId());
    }

    // ================================================================ comando

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (!(s instanceof Player pl)) { s.sendMessage("Só jogadores."); return true; }
        if (!p.getConfig().getBoolean("duelo.ativo", true)) { pl.sendMessage(Component.text("Duelos estão desligados.", NamedTextColor.GRAY)); return true; }
        if (a.length == 0) { pl.sendMessage(Component.text("Use /duelo <jogador>, /duelo aceitar, /duelo recusar ou /duelo desistir.", NamedTextColor.GRAY)); return true; }
        switch (a[0].toLowerCase()) {
            case "aceitar" -> aceitar(pl);
            case "recusar" -> {
                UUID de = convites.remove(pl.getUniqueId());
                Player q = de == null ? null : Bukkit.getPlayer(de);
                if (q != null) q.sendMessage(Component.text(pl.getName() + " recusou o duelo.", NamedTextColor.GRAY));
                pl.sendMessage(Component.text(de == null ? "Nenhum convite." : "Convite recusado.", NamedTextColor.GRAY));
            }
            case "desistir" -> {
                Duelo d = ativos.get(pl.getUniqueId());
                if (d == null) pl.sendMessage(Component.text("Você não está em duelo.", NamedTextColor.GRAY));
                else terminar(d, d.outro(pl.getUniqueId()), pl.getName() + " desistiu");
            }
            default -> convidar(pl, a[0]);
        }
        return true;
    }

    private void convidar(Player pl, String nome) {
        Player alvo = Bukkit.getPlayerExact(nome);
        if (alvo == null || alvo.equals(pl)) { pl.sendMessage(Component.text("Jogador não está online.", NamedTextColor.RED)); return; }
        if (ativos.containsKey(pl.getUniqueId()) || ativos.containsKey(alvo.getUniqueId())) { pl.sendMessage(Component.text("Alguém já está em duelo.", NamedTextColor.RED)); return; }
        if (!pl.getWorld().equals(alvo.getWorld()) || pl.getLocation().distance(alvo.getLocation()) > p.getConfig().getDouble("duelo.distancia-convite", 30)) {
            pl.sendMessage(Component.text("Chegue mais perto para convidar.", NamedTextColor.RED)); return;
        }
        if (p.aventura.emCombate(pl) || p.aventura.emCombate(alvo)) { pl.sendMessage(Component.text("Não dá para duelar em combate.", NamedTextColor.RED)); return; }
        convites.put(alvo.getUniqueId(), pl.getUniqueId());
        convitesEm.put(alvo.getUniqueId(), System.currentTimeMillis());
        pl.sendMessage(Component.text("Convite de duelo enviado para " + alvo.getName() + ".", NamedTextColor.GOLD));
        alvo.sendMessage(Component.text("⚔ " + pl.getName() + " chamou você para um duelo. /duelo aceitar ou /duelo recusar (30 s). Ninguém morre nem perde itens.", NamedTextColor.GOLD));
    }

    private void aceitar(Player pl) {
        UUID de = convites.remove(pl.getUniqueId());
        Long em = convitesEm.remove(pl.getUniqueId());
        Player q = de == null ? null : Bukkit.getPlayer(de);
        if (q == null || em == null || System.currentTimeMillis() - em > 30_000) { pl.sendMessage(Component.text("Nenhum convite válido.", NamedTextColor.RED)); return; }
        if (ativos.containsKey(q.getUniqueId()) || ativos.containsKey(pl.getUniqueId())) { pl.sendMessage(Component.text("Alguém já está em duelo.", NamedTextColor.RED)); return; }
        Duelo d = new Duelo(q.getUniqueId(), pl.getUniqueId(), System.currentTimeMillis());
        ativos.put(d.a(), d);
        ativos.put(d.b(), d);
        Bukkit.broadcast(Component.text("⚔ Duelo: " + q.getName() + " contra " + pl.getName() + "!", NamedTextColor.GOLD));
    }

    // ================================================================ luta

    /** Golpe que mataria vira derrota com meio coração. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void golpe(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player v)) return;
        Duelo d = ativos.get(v.getUniqueId());
        if (d == null) return;
        if (e instanceof EntityDamageByEntityEvent ed) {
            Player atk = autor(ed);
            if (atk != null && !d.tem(atk.getUniqueId())) { e.setCancelled(true); atk.sendActionBar(Component.text("Não atrapalhe o duelo.", NamedTextColor.RED)); return; }
        }
        if (e.getFinalDamage() >= v.getHealth()) {
            e.setCancelled(true);
            v.setHealth(1);
            Player venc = Bukkit.getPlayer(d.outro(v.getUniqueId()));
            terminar(d, d.outro(v.getUniqueId()), (venc == null ? "?" : venc.getName()) + " venceu " + v.getName());
        }
    }

    /** Guarda quem trocou dano com outro jogador fora de duelo, para punir a fuga. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void marcar(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player v)) return;
        Player atk = autor(e);
        if (atk == null || atk.equals(v) || duelando(atk, v)) return;
        long agora = System.currentTimeMillis();
        ultimoPvp.put(v.getUniqueId(), agora);
        ultimoPvp.put(atk.getUniqueId(), agora);
    }

    private static Player autor(EntityDamageByEntityEvent e) {
        if (e.getDamager() instanceof Player pl) return pl;
        if (e.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player pl) return pl;
        return null;
    }

    private void vigiar() {
        long agora = System.currentTimeMillis();
        convitesEm.entrySet().removeIf(c -> { boolean velho = agora - c.getValue() > 30_000; if (velho) convites.remove(c.getKey()); return velho; });
        double max = p.getConfig().getDouble("duelo.distancia-max", 40);
        long dur = p.getConfig().getLong("duelo.duracao-max-segundos", 300) * 1000L;
        for (Duelo d : Map.copyOf(ativos).values()) {
            if (!ativos.containsKey(d.a())) continue;
            Player a = Bukkit.getPlayer(d.a()), b = Bukkit.getPlayer(d.b());
            if (a == null || b == null) continue;   // saída tratada no PlayerQuitEvent
            if (!a.getWorld().equals(b.getWorld()) || a.getLocation().distance(b.getLocation()) > max) terminar(d, null, "os duelistas se afastaram");
            else if (agora - d.inicio() > dur) terminar(d, null, "acabou o tempo");
        }
    }

    private void terminar(Duelo d, UUID vencedor, String motivo) {
        ativos.remove(d.a());
        ativos.remove(d.b());
        for (UUID u : new UUID[]{d.a(), d.b()}) {
            Player pl = Bukkit.getPlayer(u);
            if (pl == null || pl.isDead()) continue;
            var max = pl.getAttribute(Attribute.MAX_HEALTH);
            pl.setHealth(max == null ? 20 : max.getValue());
            pl.setFireTicks(0);
        }
        Bukkit.broadcast(Component.text("⚔ Fim do duelo: " + motivo + (vencedor == null ? " (empate)." : "."), NamedTextColor.GOLD));
        if (vencedor != null && p.perfil != null) p.perfil.somar(vencedor, Perfil.Stat.DUELOS, 1);
        if (vencedor != null && p.contratos != null) {
            Player pv = Bukkit.getPlayer(vencedor);
            if (pv != null) p.contratos.registrarProgresso(pv, ContratosTorneio.TipoContrato.DUELOS, 1);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void saiu(PlayerQuitEvent e) {
        Player pl = e.getPlayer();
        convites.remove(pl.getUniqueId());
        Duelo d = ativos.get(pl.getUniqueId());
        if (d != null) { terminar(d, d.outro(pl.getUniqueId()), pl.getName() + " saiu do servidor"); return; }
        Long t = ultimoPvp.remove(pl.getUniqueId());
        if (t == null || pl.isDead() || !p.getConfig().getBoolean("pvp.punir-fuga", true)) return;
        if (p.utilidades != null && p.getConfig().getBoolean("utilidades.anti-combat-log", true)) return;
        if (System.currentTimeMillis() - t > p.getConfig().getLong("pvp.segundos-em-combate", 15) * 1000L) return;
        pl.setHealth(0);   // morre ao sair: itens caem onde ele estava
        Bukkit.broadcast(Component.text("☠ " + pl.getName() + " fugiu no meio da luta e morreu.", NamedTextColor.RED));
    }
}
