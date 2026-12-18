package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import br.reinos.regras.Mundo;
import java.util.*;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.PlayerDeathEvent;

/**
 * Sistema 5 — Cerco Oficial de Guerra (/cerco):
 *  - Reinos em GUERRA oficial podem iniciar um Cerco de 15 minutos na fronteira do defensor (sem quebrar bases!).
 *  - Um Estandarte de Cerco brilhante aparece na borda do território; dominar a zona (<=12 blocos) e abater rivais dá pontos!
 *  - Primeiro a 100 pontos (ou maior pontuação ao fim de 15 min) vence:
 *      • Atacante vence: leva indenização de guerra (20% do tesouro defensor, até 800 coroas, mínimo 150) + fama global!
 *      • Defensor vence: ganha +250 coroas no tesouro e +15% de felicidade!
 */
public final class Cerco implements Listener, CommandExecutor, TabCompleter {

    private static final class CercoAtivo {
        final String atacanteId;
        final String defensorId;
        final Location bandeira;
        final BossBar barra;
        UUID hologramaId;
        int ptsAtacante;
        int ptsDefensor;
        final long terminaEm;

        CercoAtivo(String atacanteId, String defensorId, Location bandeira, BossBar barra, long terminaEm) {
            this.atacanteId = atacanteId;
            this.defensorId = defensorId;
            this.bandeira = bandeira;
            this.barra = barra;
            this.terminaEm = terminaEm;
        }
    }

    private static final long DURACAO_CERCO_MS = 15L * 60_000L;
    private static final long RECARGA_ALVO_MS = 2L * 3600_000L;
    private static final int META_PONTOS = 100;

    private final ReinosPlugin p;
    private CercoAtivo ativo = null;
    private final Map<String, Long> recargaDefensor = new HashMap<>();

    public Cerco(ReinosPlugin p) {
        this.p = p;
    }

    public void iniciar() {
        Bukkit.getPluginManager().registerEvents(this, p);
        Bukkit.getScheduler().runTaskTimer(p, this::tique, 20L, 20L);
    }

    private void tique() {
        CercoAtivo c = ativo;
        if (c == null) return;
        Dados.Reino atk = p.armazem.reinos.get(c.atacanteId);
        Dados.Reino def = p.armazem.reinos.get(c.defensorId);
        if (atk == null || def == null || p.diplomacia.relacao(atk, def) != Mundo.Relacao.GUERRA) {
            encerrar(null, "a guerra terminou");
            return;
        }
        long agora = System.currentTimeMillis();
        long faltaSeg = Math.max(0L, (c.terminaEm - agora) / 1000L);

        int nAtk = 0, nDef = 0;
        for (Player pl : c.bandeira.getWorld().getPlayers()) {
            if (pl.getGameMode() != GameMode.SURVIVAL || pl.isDead()) continue;
            if (pl.getLocation().distanceSquared(c.bandeira) <= 12.0 * 12.0) {
                Dados.Reino r = p.armazem.reinoDe(pl.getUniqueId());
                if (r == null) continue;
                if (r.id.equals(atk.id) || p.diplomacia.relacao(r, atk) == Mundo.Relacao.ALIANCA) nAtk++;
                else if (r.id.equals(def.id) || p.diplomacia.relacao(r, def) == Mundo.Relacao.ALIANCA) nDef++;
            }
        }
        if (nAtk > nDef) c.ptsAtacante += 2;
        else if (nDef > nAtk) c.ptsDefensor += 2;

        c.barra.name(Component.text("⚔ CERCO: " + atk.nome + " [" + c.ptsAtacante + "] vs " + def.nome + " [" + c.ptsDefensor
                + "] · " + (faltaSeg / 60) + ":" + String.format("%02d", faltaSeg % 60), NamedTextColor.GOLD));
        c.barra.progress((float) Math.max(0.0, Math.min(1.0, Math.max(c.ptsAtacante, c.ptsDefensor) / (double) META_PONTOS)));
        for (Player pl : Bukkit.getOnlinePlayers()) pl.showBossBar(c.barra);

        if (c.ptsAtacante >= META_PONTOS) {
            encerrar(atk, "dominou o Estandarte de Cerco");
        } else if (c.ptsDefensor >= META_PONTOS) {
            encerrar(def, "repeliu o cerco na fronteira");
        } else if (agora >= c.terminaEm) {
            encerrar(c.ptsAtacante > c.ptsDefensor ? atk : def, "tempo esgotado");
        }
    }

    private void encerrar(Dados.Reino vencedor, String motivo) {
        CercoAtivo c = ativo;
        if (c == null) return;
        ativo = null;
        for (Player pl : Bukkit.getOnlinePlayers()) pl.hideBossBar(c.barra);
        if (c.hologramaId != null && Bukkit.getEntity(c.hologramaId) != null) Bukkit.getEntity(c.hologramaId).remove();
        // Remove banner físico
        if (c.bandeira.getBlock().getType().name().endsWith("_BANNER")) c.bandeira.getBlock().setType(Material.AIR, false);

        Dados.Reino atk = p.armazem.reinos.get(c.atacanteId);
        Dados.Reino def = p.armazem.reinos.get(c.defensorId);
        if (vencedor != null && atk != null && def != null) {
            if (vencedor.id.equals(atk.id)) {
                double saque = Math.min(800.0, Math.round(def.tesouro * 0.20));
                def.tesouro = Math.max(0.0, def.tesouro - saque);
                double premio = Math.max(150.0, saque);
                atk.tesouro += premio;
                Bukkit.broadcast(Component.text("⚔ CERCO VENCIDO POR " + atk.nome + " (" + motivo + ")! Indenização: +"
                        + Diplomacia.fmt(premio) + " coroas!", NamedTextColor.GOLD));
            } else {
                def.tesouro += 250.0;
                def.lealdade = Math.min(100, def.lealdade + 15);
                Bukkit.broadcast(Component.text("🛡 " + def.nome + " DEFENDEU O CERCO (" + motivo
                        + ")! +250 coroas no tesouro e +15% felicidade!", NamedTextColor.GREEN));
            }
            p.armazem.salvar();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void abateNoCerco(PlayerDeathEvent e) {
        CercoAtivo c = ativo;
        if (c == null || e.getEntity().getKiller() == null) return;
        if (!e.getEntity().getWorld().equals(c.bandeira.getWorld())
                || e.getEntity().getLocation().distanceSquared(c.bandeira) > 40.0 * 40.0) return;
        Dados.Reino rk = p.armazem.reinoDe(e.getEntity().getKiller().getUniqueId());
        if (rk == null) return;
        if (rk.id.equals(c.atacanteId)) c.ptsAtacante += 15;
        else if (rk.id.equals(c.defensorId)) c.ptsDefensor += 15;
    }

    private Dados.Reino acharReino(String nome) {
        for (Dados.Reino r : p.armazem.reinos.values()) if (r.nome.equalsIgnoreCase(nome)) return r;
        return null;
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        if (!(s instanceof Player pl)) { s.sendMessage("Use dentro do jogo."); return true; }
        if (args.length >= 2 && args[0].equalsIgnoreCase("iniciar")) {
            if (ativo != null) { pl.sendMessage(Component.text("Já existe um Cerco oficial em andamento!", NamedTextColor.RED)); return true; }
            Dados.Reino meu = p.armazem.reinoDe(pl.getUniqueId());
            Dados.Reino alvo = acharReino(args[1]);
            if (meu == null || alvo == null || alvo.npc || meu.id.equals(alvo.id)) {
                pl.sendMessage(Component.text("Use /cerco iniciar <reino_inimigo>.", NamedTextColor.RED));
                return true;
            }
            if (p.diplomacia.relacao(meu, alvo) != Mundo.Relacao.GUERRA) {
                pl.sendMessage(Component.text("Vocês precisam estar em GUERRA oficial (/diplomacia) para iniciar um Cerco!", NamedTextColor.RED));
                return true;
            }
            boolean defOn = alvo.membros.stream().anyMatch(u -> Bukkit.getPlayer(u) != null);
            if (!defOn && !pl.hasPermission("reinos.admin")) {
                pl.sendMessage(Component.text("Pelo menos 1 membro de " + alvo.nome + " precisa estar online para iniciar um Cerco justo!", NamedTextColor.RED));
                return true;
            }
            long falta = recargaDefensor.getOrDefault(alvo.id, 0L) - System.currentTimeMillis();
            if (falta > 0 && !pl.hasPermission("reinos.admin")) {
                pl.sendMessage(Component.text(alvo.nome + " tem proteção pós-cerco por mais " + (falta / 60_000L + 1) + " min.", NamedTextColor.YELLOW));
                return true;
            }
            Location centroDef = p.vida.centro(alvo);
            if (centroDef == null) return true;
            // Coloca o Estandarte de Cerco exatamente na fronteira do reino defensor!
            World w = centroDef.getWorld();
            int bx = centroDef.getBlockX() + alvo.raio();
            int bz = centroDef.getBlockZ();
            int by = Math.max(63, w.getHighestBlockYAt(bx, bz) + 1);
            Location banner = new Location(w, bx + 0.5, by, bz + 0.5);
            banner.getBlock().setType(Material.RED_BANNER, false);

            BossBar bar = BossBar.bossBar(Component.text("⚔ CERCO: " + meu.nome + " vs " + alvo.nome, NamedTextColor.GOLD),
                    0f, BossBar.Color.RED, BossBar.Overlay.NOTCHED_10);
            CercoAtivo ca = new CercoAtivo(meu.id, alvo.id, banner, bar, System.currentTimeMillis() + DURACAO_CERCO_MS);
            TextDisplay td = w.spawn(banner.clone().add(0, 2.3, 0), TextDisplay.class, d -> {
                d.text(Component.text("⚔ ESTANDARTE DE CERCO\n", NamedTextColor.RED)
                        .append(Component.text(meu.nome + " vs " + alvo.nome, NamedTextColor.GOLD)));
                d.setBillboard(Display.Billboard.CENTER);
                d.setShadowed(true);
            });
            ca.hologramaId = td.getUniqueId();
            ativo = ca;
            recargaDefensor.put(alvo.id, System.currentTimeMillis() + RECARGA_ALVO_MS);

            Bukkit.broadcast(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.DARK_RED));
            Bukkit.broadcast(Component.text(" ⚔ CERCO OFICIAL INICIADO: " + meu.nome + " sitiou " + alvo.nome + "!", NamedTextColor.RED));
            Bukkit.broadcast(Component.text(" Estandarte na fronteira: [" + bx + ", " + by + ", " + bz + "] · Duração: 15 min (Meta: 100 pts)!", NamedTextColor.GOLD));
            Bukkit.broadcast(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.DARK_RED));
            return true;
        }
        if (ativo == null) {
            pl.sendMessage(Component.text("⚔ Nenhum Cerco em andamento. Em guerra, use /cerco iniciar <reino>!", NamedTextColor.GRAY));
        } else {
            Dados.Reino a = p.armazem.reinos.get(ativo.atacanteId), d = p.armazem.reinos.get(ativo.defensorId);
            pl.sendMessage(Component.text("⚔ Cerco ativo: " + (a == null ? "?" : a.nome) + " [" + ativo.ptsAtacante + "] vs "
                    + (d == null ? "?" : d.nome) + " [" + ativo.ptsDefensor + "] em ["
                    + ativo.bandeira.getBlockX() + ", " + ativo.bandeira.getBlockY() + ", " + ativo.bandeira.getBlockZ() + "]!", NamedTextColor.GOLD));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String alias, String[] args) {
        if (args.length == 1) return List.of("iniciar", "status");
        if (args.length == 2 && args[0].equalsIgnoreCase("iniciar")) {
            return p.armazem.reinos.values().stream().filter(r -> !r.npc).map(r -> r.nome).toList();
        }
        return List.of();
    }
}
