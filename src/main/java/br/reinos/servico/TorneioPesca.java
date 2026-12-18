package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.PlayerFishEvent;

/**
 * Sistema 6 — Torneio de Pesca com Peso & Peixes Raros (/pesca):
 *  - Qualquer jogador/admin abre um Torneio de 10 minutos (/pesca abrir [premio]).
 *  - Cada peixe fisgado rola espécie, raridade e peso (1,0 kg até 28,0 kg Lendário!).
 *  - Ao fim dos 10 min, o Top 3 recebe coroas e o 1º lugar leva uma Pedra Rúnica + fama!
 */
public final class TorneioPesca implements Listener, CommandExecutor, TabCompleter {

    public record Peixe(String especie, String raridade, TextColor cor, double pesoKg) {}

    private static final String[] ESPECIES = {
            "Bacalhau Real", "Salmão das Corredeiras", "Peixe-Palhaço Dourado",
            "Baiacu Abissal", "Enguia Estelar", "Robalo Imperial", "Carpa de Cristal"
    };

    private final ReinosPlugin p;
    private boolean ativo = false;
    private long terminaEm = 0L;
    private int premioBase = 400;
    private BossBar barra = null;
    private final Map<UUID, Peixe> melhores = new HashMap<>();
    private final Map<UUID, String> nomes = new HashMap<>();

    public TorneioPesca(ReinosPlugin p) {
        this.p = p;
    }

    public void iniciar() {
        Bukkit.getPluginManager().registerEvents(this, p);
        Bukkit.getScheduler().runTaskTimer(p, this::tique, 20L, 20L);
    }

    /** Rola um peixe determinístico para uma sorte entre 0..1 (facilita testes). */
    public static Peixe rolarPeixe(double sorte01, int idxEspecie) {
        String esp = ESPECIES[Math.floorMod(idxEspecie, ESPECIES.length)];
        if (sorte01 >= 0.96) return new Peixe(esp, "Lendário", NamedTextColor.GOLD, Math.round((20.0 + (sorte01 - 0.96) * 200.0) * 10.0) / 10.0);
        if (sorte01 >= 0.85) return new Peixe(esp, "Épico", NamedTextColor.LIGHT_PURPLE, Math.round((14.5 + (sorte01 - 0.85) * 45.0) * 10.0) / 10.0);
        if (sorte01 >= 0.65) return new Peixe(esp, "Raro", NamedTextColor.AQUA, Math.round((9.5 + (sorte01 - 0.65) * 25.0) * 10.0) / 10.0);
        if (sorte01 >= 0.35) return new Peixe(esp, "Incomum", NamedTextColor.GREEN, Math.round((4.5 + (sorte01 - 0.35) * 16.0) * 10.0) / 10.0);
        return new Peixe(esp, "Comum", NamedTextColor.WHITE, Math.round((1.0 + sorte01 * 10.0) * 10.0) / 10.0);
    }

    private void abrir(int premio) {
        ativo = true;
        premioBase = Math.max(100, Math.min(5000, premio));
        terminaEm = System.currentTimeMillis() + 10L * 60_000L;
        melhores.clear();
        nomes.clear();
        barra = BossBar.bossBar(Component.text("🎣 TORNEIO DE PESCA · Prêmio: " + premioBase + " coroas!", NamedTextColor.AQUA),
                1.0f, BossBar.Color.BLUE, BossBar.Overlay.NOTCHED_10);
        Bukkit.broadcast(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.AQUA));
        Bukkit.broadcast(Component.text(" 🎣 TORNEIO DE PESCA ABERTO! (10 minutos · Prêmio: " + premioBase + " coroas + Runa!)", NamedTextColor.AQUA));
        Bukkit.broadcast(Component.text(" Pesque em qualquer rio/mar para competir pelo maior peixe! Veja o placar em /pesca!", NamedTextColor.YELLOW));
        Bukkit.broadcast(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.AQUA));
    }

    private void tique() {
        if (!ativo) return;
        long falta = Math.max(0L, (terminaEm - System.currentTimeMillis()) / 1000L);
        if (barra != null) {
            barra.progress((float) Math.max(0.0, Math.min(1.0, falta / 600.0)));
            var lider = melhores.entrySet().stream().max(Comparator.comparingDouble(e -> e.getValue().pesoKg())).orElse(null);
            String lTxt = lider == null ? "Nenhuma captura ainda" : nomes.get(lider.getKey()) + " (" + lider.getValue().pesoKg() + " kg)";
            barra.name(Component.text("🎣 Torneio de Pesca · " + (falta / 60) + ":" + String.format("%02d", falta % 60) + " · Líder: " + lTxt, NamedTextColor.AQUA));
            for (Player pl : Bukkit.getOnlinePlayers()) pl.showBossBar(barra);
        }
        if (falta <= 0) encerrar();
    }

    private void encerrar() {
        ativo = false;
        if (barra != null) {
            for (Player pl : Bukkit.getOnlinePlayers()) pl.hideBossBar(barra);
            barra = null;
        }
        List<Map.Entry<UUID, Peixe>> rank = melhores.entrySet().stream()
                .sorted(Comparator.<Map.Entry<UUID, Peixe>>comparingDouble(e -> e.getValue().pesoKg()).reversed())
                .limit(3).toList();
        Bukkit.broadcast(Component.text("━━━━ 🎣 FIM DO TORNEIO DE PESCA ━━━━", NamedTextColor.AQUA));
        if (rank.isEmpty()) {
            Bukkit.broadcast(Component.text("Ninguém fisgou um peixe nesta edição!", NamedTextColor.GRAY));
            return;
        }
        double[] fracs = {1.0, 0.5, 0.25};
        for (int i = 0; i < rank.size(); i++) {
            UUID u = rank.get(i).getKey();
            Peixe px = rank.get(i).getValue();
            int pr = (int) Math.round(premioBase * fracs[i]);
            String nome = nomes.getOrDefault(u, "?");
            Dados.Jogador j = p.armazem.jogador(u, nome);
            j.coroas += pr;
            Player on = Bukkit.getPlayer(u);
            if (i == 0 && on != null && p.runas != null) {
                on.getInventory().addItem(p.runas.criarPedraAleatoria());
            }
            Bukkit.broadcast(Component.text(" #" + (i + 1) + " " + nome + " — " + px.especie() + " " + px.raridade()
                    + " (" + px.pesoKg() + " kg) → +" + pr + " coroas" + (i == 0 ? " + Pedra Rúnica!" : "!"), px.cor()));
        }
        p.armazem.salvar();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void pescar(PlayerFishEvent e) {
        if (!ativo || e.getState() != PlayerFishEvent.State.CAUGHT_FISH) return;
        Player pl = e.getPlayer();
        Peixe px = rolarPeixe(ThreadLocalRandom.current().nextDouble(), ThreadLocalRandom.current().nextInt(ESPECIES.length));
        nomes.put(pl.getUniqueId(), pl.getName());
        pl.sendMessage(Component.text("🎣 Você fisgou: " + px.especie() + " [" + px.raridade() + "] — " + px.pesoKg() + " kg!", px.cor()));

        Peixe anterior = melhores.get(pl.getUniqueId());
        if (anterior == null || px.pesoKg() > anterior.pesoKg()) {
            double recordeGlobal = melhores.values().stream().mapToDouble(Peixe::pesoKg).max().orElse(0.0);
            melhores.put(pl.getUniqueId(), px);
            if (px.pesoKg() > recordeGlobal) {
                Bukkit.broadcast(Component.text("🎣 NOVO RECORDE NO TORNEIO! " + pl.getName() + " fisgou um(a) "
                        + px.especie() + " " + px.raridade() + " de " + px.pesoKg() + " kg!", px.cor()));
            }
        }
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        if (args.length >= 1 && args[0].equalsIgnoreCase("abrir")) {
            if (ativo) { s.sendMessage(Component.text("Já há um Torneio de Pesca em andamento!", NamedTextColor.RED)); return true; }
            int pr = 400;
            if (args.length >= 2 && s.hasPermission("reinos.admin")) {
                try { pr = Integer.parseInt(args[1]); } catch (NumberFormatException ignored) {}
            }
            abrir(pr);
            return true;
        }
        s.sendMessage(Component.text("━━━━ 🎣 Torneio de Pesca ━━━━", NamedTextColor.AQUA));
        if (!ativo) {
            s.sendMessage(Component.text("Nenhum torneio aberto agora. Use /pesca abrir para começar um de 10 minutos!", NamedTextColor.GRAY));
            return true;
        }
        List<Map.Entry<UUID, Peixe>> top = melhores.entrySet().stream()
                .sorted(Comparator.<Map.Entry<UUID, Peixe>>comparingDouble(e -> e.getValue().pesoKg()).reversed())
                .limit(5).toList();
        if (top.isEmpty()) s.sendMessage(Component.text("Nenhum peixe fisgado ainda!", NamedTextColor.YELLOW));
        int pos = 1;
        for (var e : top) {
            s.sendMessage(Component.text(" #" + pos++ + " " + nomes.getOrDefault(e.getKey(), "?")
                    + " — " + e.getValue().especie() + " (" + e.getValue().pesoKg() + " kg · " + e.getValue().raridade() + ")", e.getValue().cor()));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String alias, String[] args) {
        return args.length == 1 ? List.of("abrir") : List.of();
    }
}
