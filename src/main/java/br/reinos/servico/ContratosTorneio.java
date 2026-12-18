package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import java.io.File;
import java.io.IOException;
import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.command.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Sistema 6 — Contratos Semanais entre Reinos & Torneio de Duelos (Mata-Mata).
 *  Parte A (/contrato):
 *   - Desafio semanal rotativo entre todos os reinos (Caçada Imperial, Grande Celeiro, Lâminas da Glória, Forja dos Reis).
 *   - Ao fechar a semana: premia o reino vencedor com +1.500 coroas no tesouro e o título temporário "★ Reino Campeão"!
 *  Parte B (/torneio):
 *   - Abre inscrições de 60s (/torneio entrar) para uma chave mata-mata de duelos seguros no Spawn!
 *   - Ninguém morre nem perde itens; o vencedor ganha coroas, XP de aventura e fama global.
 */
public final class ContratosTorneio implements Listener, CommandExecutor, TabCompleter {

    public enum TipoContrato {
        CACADA("Caçada Imperial", "Abater o maior número de monstros hostis"),
        COLHEITA("Grande Celeiro", "Colher o maior número de plantações maduras"),
        DUELOS("Lâminas da Glória", "Vencer o maior número de duelos e partidas de torneio"),
        MINERACAO("Forja dos Reis", "Minerar o maior número de minérios");

        public final String titulo;
        public final String objetivo;
        TipoContrato(String titulo, String objetivo) { this.titulo = titulo; this.objetivo = objetivo; }
    }

    private static final long DURACAO_SEMANA_MS = 7L * 24L * 3600_000L;
    private static final int PREMIO_CONTRATO = 1500;

    private final ReinosPlugin p;
    private final File arquivo;

    // Estado do Contrato Semanal
    public TipoContrato contratoAtual = TipoContrato.CACADA;
    public long inicioContratoMs = System.currentTimeMillis();
    public final Map<String, Integer> pontosReino = new HashMap<>();
    public String reinoCampeaoId = null;

    // Estado do Torneio de Duelos
    private boolean inscricoesAbertas = false;
    private boolean emAndamento = false;
    private int premioTorneio = 500;
    private final List<UUID> inscritos = new ArrayList<>();
    private final Queue<UUID> filaRodada = new ArrayDeque<>();
    private final List<UUID> proximaRodada = new ArrayList<>();
    private int numeroRodada = 0;
    private UUID lutaA = null, lutaB = null;
    private long lutaInicioMs = 0L;
    private final Map<UUID, Location> retornoPos = new HashMap<>();

    public ContratosTorneio(ReinosPlugin p) {
        this.p = p;
        this.arquivo = new File(p.getDataFolder(), "contratos.yml");
    }

    public void iniciar() {
        carregar();
        Bukkit.getPluginManager().registerEvents(this, p);
        Bukkit.getScheduler().runTaskTimer(p, this::tique, 40L, 40L);
    }

    public boolean ehCampeaoSemanal(Dados.Reino r) {
        return r != null && r.id.equals(reinoCampeaoId);
    }

    public void registrarProgresso(Player pl, TipoContrato tipo, int qtd) {
        if (pl == null || tipo != contratoAtual || qtd <= 0) return;
        Dados.Reino r = p.armazem.reinoDe(pl.getUniqueId());
        if (r == null || r.npc) return;
        pontosReino.merge(r.id, qtd, Integer::sum);
    }

    private void tique() {
        long agora = System.currentTimeMillis();
        if (agora - inicioContratoMs >= DURACAO_SEMANA_MS) {
            encerrarEGirarContrato();
        }
        // Limite de 3 minutos por luta de torneio
        if (emAndamento && lutaA != null && lutaB != null && agora - lutaInicioMs > 180_000L) {
            Player pa = Bukkit.getPlayer(lutaA), pb = Bukkit.getPlayer(lutaB);
            if (pa == null && pb != null) finalizarLuta(lutaB, "desistência");
            else if (pb == null && pa != null) finalizarLuta(lutaA, "desistência");
            else if (pa != null && pb != null) {
                UUID win = pa.getHealth() >= pb.getHealth() ? lutaA : lutaB;
                finalizarLuta(win, "decisão por vida restante");
            }
        }
    }

    public void encerrarEGirarContrato() {
        String vencId = pontosReino.entrySet().stream()
                .filter(e -> p.armazem.reinos.containsKey(e.getKey()) && e.getValue() > 0)
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey).orElse(null);

        if (vencId != null) {
            Dados.Reino venc = p.armazem.reinos.get(vencId);
            reinoCampeaoId = vencId;
            venc.tesouro += PREMIO_CONTRATO;
            p.armazem.salvar();
            Bukkit.broadcast(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.GOLD));
            Bukkit.broadcast(Component.text(" 🏆 CONTRATO SEMANAL ENCERRADO: " + contratoAtual.titulo + "!", NamedTextColor.GOLD));
            Bukkit.broadcast(Component.text(" ★ Reino Campeão: " + venc.nome + " (+" + PREMIO_CONTRATO + " coroas no tesouro)!", NamedTextColor.YELLOW));
            Bukkit.broadcast(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.GOLD));
        }

        TipoContrato[] vals = TipoContrato.values();
        contratoAtual = vals[(contratoAtual.ordinal() + 1) % vals.length];
        inicioContratoMs = System.currentTimeMillis();
        pontosReino.clear();
        salvar();
        Bukkit.broadcast(Component.text("📜 Novo Contrato Semanal iniciado: " + contratoAtual.titulo
                + " — " + contratoAtual.objetivo + "! Veja o ranking em /contrato.", NamedTextColor.AQUA));
    }

    // ------------------------------------------------------------------ Listeners de Progresso do Contrato

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void abateMonstro(EntityDeathEvent e) {
        if (e.getEntity() instanceof Monster && e.getEntity().getKiller() != null) {
            registrarProgresso(e.getEntity().getKiller(), TipoContrato.CACADA, 1);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void minerar(BlockBreakEvent e) {
        if (e.getPlayer().getGameMode() == GameMode.SURVIVAL && e.getBlock().getType().name().endsWith("_ORE")) {
            registrarProgresso(e.getPlayer(), TipoContrato.MINERACAO, 1);
        }
    }

    // ------------------------------------------------------------------ Torneio de Duelos (Mata-Mata)

    public boolean emLutaTorneio(Player x, Player y) {
        if (!emAndamento || lutaA == null || lutaB == null) return false;
        UUID ux = x.getUniqueId(), uy = y.getUniqueId();
        return (ux.equals(lutaA) && uy.equals(lutaB)) || (ux.equals(lutaB) && uy.equals(lutaA));
    }

    public boolean participandoLuta(UUID u) {
        return emAndamento && (u.equals(lutaA) || u.equals(lutaB));
    }

    private void abrirTorneio(CommandSender criador, int premio) {
        if (inscricoesAbertas || emAndamento) {
            criador.sendMessage(Component.text("Já existe um Torneio de Duelos aberto ou em andamento!", NamedTextColor.RED));
            return;
        }
        inscricoesAbertas = true;
        emAndamento = false;
        premioTorneio = Math.max(100, Math.min(10000, premio));
        inscritos.clear();
        filaRodada.clear();
        proximaRodada.clear();
        retornoPos.clear();
        numeroRodada = 0;

        Bukkit.broadcast(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.GOLD));
        Bukkit.broadcast(Component.text(" ⚔ TORNEIO DE DUELOS ABERTO! Prêmio: " + premioTorneio + " coroas!", NamedTextColor.GOLD));
        Bukkit.broadcast(Component.text(" Digite /torneio entrar em até 60 segundos! (Ninguém morre nem perde itens)", NamedTextColor.GREEN));
        Bukkit.broadcast(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.GOLD));

        Bukkit.getScheduler().runTaskLater(p, this::iniciarChave, 60L * 20L);
    }

    private void iniciarChave() {
        if (!inscricoesAbertas) return;
        inscricoesAbertas = false;
        inscritos.removeIf(u -> Bukkit.getPlayer(u) == null);
        if (inscritos.size() < 2) {
            Bukkit.broadcast(Component.text("⚔ Torneio cancelado: precisava de pelo menos 2 lutadores inscritos.", NamedTextColor.GRAY));
            inscritos.clear();
            return;
        }
        emAndamento = true;
        Collections.shuffle(inscritos);
        filaRodada.addAll(inscritos);
        numeroRodada = 1;
        Bukkit.broadcast(Component.text("⚔ Torneio iniciado com " + inscritos.size() + " lutadores! Rodada 1 começando...", NamedTextColor.GOLD));
        proximaLuta();
    }

    private void proximaLuta() {
        if (!emAndamento) return;
        // Limpa offline
        filaRodada.removeIf(u -> Bukkit.getPlayer(u) == null);
        if (filaRodada.size() == 1) {
            UUID bye = filaRodada.poll();
            proximaRodada.add(bye);
            Player pb = Bukkit.getPlayer(bye);
            if (pb != null) pb.sendMessage(Component.text("⚔ Você avançou direto para a próxima rodada (chave ímpar)!", NamedTextColor.AQUA));
        }
        if (filaRodada.isEmpty()) {
            proximaRodada.removeIf(u -> Bukkit.getPlayer(u) == null);
            if (proximaRodada.size() <= 1) {
                coroarCampeao(proximaRodada.isEmpty() ? null : proximaRodada.get(0));
                return;
            }
            numeroRodada++;
            filaRodada.addAll(proximaRodada);
            proximaRodada.clear();
            Bukkit.broadcast(Component.text("⚔ Rodada " + numeroRodada + " do Torneio (" + filaRodada.size() + " lutadores restantes)!", NamedTextColor.GOLD));
            proximaLuta();
            return;
        }

        lutaA = filaRodada.poll();
        lutaB = filaRodada.poll();
        Player pa = Bukkit.getPlayer(lutaA), pb = Bukkit.getPlayer(lutaB);
        if (pa == null || pb == null) {
            if (pa != null) proximaRodada.add(lutaA);
            if (pb != null) proximaRodada.add(lutaB);
            lutaA = lutaB = null;
            proximaLuta();
            return;
        }

        lutaInicioMs = System.currentTimeMillis();
        retornoPos.putIfAbsent(lutaA, pa.getLocation().clone());
        retornoPos.putIfAbsent(lutaB, pb.getLocation().clone());

        World w = Bukkit.getWorlds().get(0);
        Location sp = w.getSpawnLocation();
        int yA = w.getHighestBlockYAt(sp.getBlockX() - 6, sp.getBlockZ()) + 1;
        int yB = w.getHighestBlockYAt(sp.getBlockX() + 6, sp.getBlockZ()) + 1;
        pa.teleport(new Location(w, sp.getBlockX() - 5.5, yA, sp.getBlockZ() + 0.5, -90f, 0f));
        pb.teleport(new Location(w, sp.getBlockX() + 6.5, yB, sp.getBlockZ() + 0.5, 90f, 0f));
        curarTotal(pa);
        curarTotal(pb);
        Bukkit.broadcast(Component.text("⚔ [Torneio R" + numeroRodada + "] " + pa.getName() + " VS " + pb.getName() + "!", NamedTextColor.GOLD));
    }

    private void finalizarLuta(UUID vencedor, String motivo) {
        UUID a = lutaA, b = lutaB;
        lutaA = null;
        lutaB = null;
        Player pa = a == null ? null : Bukkit.getPlayer(a);
        Player pb = b == null ? null : Bukkit.getPlayer(b);
        if (pa != null) curarTotal(pa);
        if (pb != null) curarTotal(pb);

        // Quem perdeu volta para onde estava
        UUID perdedor = vencedor == null ? null : (vencedor.equals(a) ? b : a);
        if (perdedor != null) {
            Player pp = Bukkit.getPlayer(perdedor);
            Location ret = retornoPos.remove(perdedor);
            if (pp != null && ret != null) pp.teleport(ret);
        }
        if (vencedor != null) {
            proximaRodada.add(vencedor);
            Player pv = Bukkit.getPlayer(vencedor);
            if (pv != null) {
                registrarProgresso(pv, TipoContrato.DUELOS, 1);
                Bukkit.broadcast(Component.text("⚔ " + pv.getName() + " venceu a luta (" + motivo + ") e avança!", NamedTextColor.GREEN));
            }
        }
        Bukkit.getScheduler().runTaskLater(p, this::proximaLuta, 60L);
    }

    private void coroarCampeao(UUID campId) {
        emAndamento = false;
        lutaA = lutaB = null;
        if (campId != null) {
            Player camp = Bukkit.getPlayer(campId);
            Location ret = retornoPos.remove(campId);
            if (camp != null) {
                if (ret != null) camp.teleport(ret);
                Dados.Jogador j = p.armazem.jogador(camp.getUniqueId(), camp.getName());
                j.coroas += premioTorneio;
                p.armazem.salvar();
                if (p.perfil != null) p.perfil.somar(camp.getUniqueId(), Perfil.Stat.DUELOS, 1);
                if (p.aventura != null) p.aventura.atividade(camp, "torneio_campeao");
                Bukkit.broadcast(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.GOLD));
                Bukkit.broadcast(Component.text(" 🏆 CAMPEÃO DO TORNEIO DE DUELOS: " + camp.getName() + "!", NamedTextColor.GOLD));
                Bukkit.broadcast(Component.text(" Prêmio: +" + premioTorneio + " coroas e glória eterna!", NamedTextColor.YELLOW));
                Bukkit.broadcast(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.GOLD));
                camp.playSound(camp.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1.1f);
            }
        }
        retornoPos.clear();
        inscritos.clear();
    }

    private static void curarTotal(Player pl) {
        var max = pl.getAttribute(Attribute.MAX_HEALTH);
        if (max != null) pl.setHealth(max.getValue());
        pl.setFoodLevel(20);
        pl.setFireTicks(0);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void danoTorneio(EntityDamageEvent e) {
        if (!emAndamento || !(e.getEntity() instanceof Player vit)) return;
        if (!participandoLuta(vit.getUniqueId())) return;
        if (e instanceof EntityDamageByEntityEvent ed) {
            Player atk = ed.getDamager() instanceof Player pl ? pl
                    : ed.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player pl ? pl : null;
            if (atk != null && !emLutaTorneio(atk, vit)) {
                e.setCancelled(true);
                return;
            }
        }
        if (e.getFinalDamage() >= vit.getHealth()) {
            e.setCancelled(true);
            vit.setHealth(1.0);
            UUID win = vit.getUniqueId().equals(lutaA) ? lutaB : lutaA;
            finalizarLuta(win, "nocaute técnico");
        }
    }

    @EventHandler
    public void saiuTorneio(PlayerQuitEvent e) {
        UUID u = e.getPlayer().getUniqueId();
        inscritos.remove(u);
        if (participandoLuta(u)) {
            UUID win = u.equals(lutaA) ? lutaB : lutaA;
            finalizarLuta(win, "desconectou");
        }
    }

    // ------------------------------------------------------------------ Persistência contratos.yml

    private void carregar() {
        if (!arquivo.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(arquivo);
        try {
            contratoAtual = TipoContrato.valueOf(y.getString("atual", "CACADA"));
        } catch (Exception ignored) { contratoAtual = TipoContrato.CACADA; }
        inicioContratoMs = y.getLong("inicioMs", System.currentTimeMillis());
        reinoCampeaoId = y.getString("campeao", null);
        pontosReino.clear();
        ConfigurationSection sec = y.getConfigurationSection("pontos");
        if (sec != null) {
            for (String k : sec.getKeys(false)) pontosReino.put(k, sec.getInt(k));
        }
    }

    public void salvar() {
        YamlConfiguration y = new YamlConfiguration();
        y.set("atual", contratoAtual.name());
        y.set("inicioMs", inicioContratoMs);
        y.set("campeao", reinoCampeaoId);
        for (var e : pontosReino.entrySet()) y.set("pontos." + e.getKey(), e.getValue());
        try { y.save(arquivo); } catch (IOException ignored) {}
    }

    // ------------------------------------------------------------------ Comandos /contrato e /torneio

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        if (cmd.getName().equalsIgnoreCase("contrato")) {
            if (args.length >= 1 && args[0].equalsIgnoreCase("girar")) {
                if (!s.hasPermission("reinos.admin")) {
                    s.sendMessage(Component.text("Apenas administradores.", NamedTextColor.RED));
                    return true;
                }
                encerrarEGirarContrato();
                return true;
            }
            long faltaH = Math.max(0L, (DURACAO_SEMANA_MS - (System.currentTimeMillis() - inicioContratoMs)) / 3600_000L);
            s.sendMessage(Component.text("━━━━ 📜 Contrato Semanal: " + contratoAtual.titulo + " ━━━━", NamedTextColor.GOLD));
            s.sendMessage(Component.text("Objetivo: " + contratoAtual.objetivo + " · Prêmio: +" + PREMIO_CONTRATO + " coroas + título ★ Reino Campeão", NamedTextColor.GRAY));
            s.sendMessage(Component.text("Tempo restante: ~" + faltaH + " hora(s)", NamedTextColor.AQUA));
            List<Map.Entry<String, Integer>> top = pontosReino.entrySet().stream()
                    .filter(e -> p.armazem.reinos.containsKey(e.getKey()))
                    .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                    .limit(5).toList();
            if (top.isEmpty()) {
                s.sendMessage(Component.text("Nenhum reino pontuou ainda nesta semana!", NamedTextColor.YELLOW));
            } else {
                int pos = 1;
                for (var e : top) {
                    Dados.Reino r = p.armazem.reinos.get(e.getKey());
                    s.sendMessage(Component.text(" #" + pos++ + " " + r.nome + " — " + e.getValue() + " pontos", NamedTextColor.YELLOW));
                }
            }
            if (reinoCampeaoId != null && p.armazem.reinos.containsKey(reinoCampeaoId)) {
                s.sendMessage(Component.text("★ Atual Reino Campeão: " + p.armazem.reinos.get(reinoCampeaoId).nome, NamedTextColor.GREEN));
            }
            return true;
        }

        // /torneio
        if (args.length == 0) {
            s.sendMessage(Component.text("━━━━ ⚔ Torneio de Duelos ━━━━", NamedTextColor.GOLD));
            s.sendMessage(Component.text("• /torneio abrir [premio] — abre inscrições de 60s para mata-mata no Spawn", NamedTextColor.GRAY));
            s.sendMessage(Component.text("• /torneio entrar — entra no torneio aberto (ninguém morre nem perde itens)", NamedTextColor.GRAY));
            s.sendMessage(Component.text("• /torneio sair — sai da inscrição antes de começar", NamedTextColor.GRAY));
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("abrir")) {
            int premio = 500;
            if (args.length >= 2) {
                try { premio = Integer.parseInt(args[1]); } catch (NumberFormatException ignored) {}
            }
            if (!s.hasPermission("reinos.admin")) premio = 500;
            abrirTorneio(s, premio);
            return true;
        }
        if (!(s instanceof Player pl)) { s.sendMessage("Use dentro do jogo."); return true; }
        if (sub.equals("entrar")) {
            if (!inscricoesAbertas) {
                pl.sendMessage(Component.text("Não há torneio com inscrições abertas. Use /torneio abrir!", NamedTextColor.RED));
                return true;
            }
            if (inscritos.contains(pl.getUniqueId())) {
                pl.sendMessage(Component.text("Você já está inscrito!", NamedTextColor.YELLOW));
                return true;
            }
            inscritos.add(pl.getUniqueId());
            Bukkit.broadcast(Component.text("⚔ " + pl.getName() + " entrou no Torneio de Duelos! (" + inscritos.size() + " inscritos)", NamedTextColor.GREEN));
            return true;
        }
        if (sub.equals("sair")) {
            if (inscritos.remove(pl.getUniqueId())) {
                pl.sendMessage(Component.text("Você saiu das inscrições do torneio.", NamedTextColor.YELLOW));
            } else {
                pl.sendMessage(Component.text("Você não está inscrito em nenhum torneio aberto.", NamedTextColor.GRAY));
            }
            return true;
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String alias, String[] args) {
        if (cmd.getName().equalsIgnoreCase("contrato")) {
            return s.hasPermission("reinos.admin") && args.length == 1 ? List.of("girar") : List.of();
        }
        if (args.length == 1) return List.of("abrir", "entrar", "sair");
        return List.of();
    }
}
