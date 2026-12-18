package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import br.reinos.modelo.Raca;
import br.reinos.regras.Regras;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockGrowEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Sistema 1 — Estações do Ano (Primavera, Verão, Outono e Inverno).
 *  - Ciclo automático a cada N dias de jogo (padrão: 4 dias Minecraft por estação).
 *  - Primavera: plantações crescem 2x mais rápido + chance de sementes raras ao quebrar mato/colheita.
 *  - Verão: sol mais intenso para raças sensíveis (valoriza Obelisco do Eclipse/Escudo Solar) + caravanas/mercadores pagam +20%.
 *  - Outono: colheita dobrada (2x drops de plantações maduras) — época ideal para abastecer o Baú de Estoque!
 *  - Inverno: noites mais longas (tempo noturno avança mais devagar), plantações 50% mais lentas e vilas consomem comida extra.
 */
public final class Estacoes implements Listener, CommandExecutor, TabCompleter {

    public enum Estacao {
        PRIMAVERA("Primavera", "🌸", TextColor.color(0x7AE582),
                "Plantações crescem 2x mais rápido e caem mais sementes raras."),
        VERAO("Verão", "☀", TextColor.color(0xFFB703),
                "Sol mais intenso (proteja-se com Obelisco do Eclipse!) e mercadores/caravanas pagam +20%."),
        OUTONO("Outono", "🍂", TextColor.color(0xFB8500),
                "Colheita dobrada (2x drops)! Hora de encher o Baú de Estoque antes do Inverno."),
        INVERNO("Inverno", "❄", TextColor.color(0x8ECAE6),
                "Noites mais longas, plantações mais lentas e o povo consome mais comida.");

        public final String nome;
        public final String icone;
        public final TextColor cor;
        public final String resumo;

        Estacao(String nome, String icone, TextColor cor, String resumo) {
            this.nome = nome;
            this.icone = icone;
            this.cor = cor;
            this.resumo = resumo;
        }
    }

    private static final Set<Material> PLANTACOES = Set.of(
            Material.WHEAT, Material.CARROTS, Material.POTATOES, Material.BEETROOTS,
            Material.NETHER_WART, Material.COCOA, Material.SWEET_BERRY_BUSH
    );
    private static final Material[] SEMENTES_RARAS = {
            Material.MELON_SEEDS, Material.PUMPKIN_SEEDS, Material.BEETROOT_SEEDS,
            Material.TORCHFLOWER_SEEDS, Material.PITCHER_POD, Material.COCOA_BEANS
    };

    private final ReinosPlugin p;
    private Estacao forcaManual = null;
    private Estacao ultimaAnunciada = null;
    private long ultimoDiaInvernoConsumido = -1;
    private boolean frearNoite = false;

    public Estacoes(ReinosPlugin p) {
        this.p = p;
    }

    public void iniciar() {
        Bukkit.getPluginManager().registerEvents(this, p);
        this.ultimaAnunciada = atual();
        Bukkit.getScheduler().runTaskTimer(p, this::tique, 40L, 40L);
    }

    public int diasPorEstacao() {
        return Math.max(1, p.getConfig().getInt("estacoes.dias-por-estacao", 4));
    }

    private World mundoPrincipal() {
        for (World w : Bukkit.getWorlds()) {
            if (w.getEnvironment() == World.Environment.NORMAL) return w;
        }
        return Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0);
    }

    /** Cálculo puro da estação para um dia de jogo (facilita testes). */
    public static Estacao calcular(long diaJogo, int diasPorEstacao) {
        int d = Math.max(1, diasPorEstacao);
        long idx = Math.floorDiv(Math.max(0L, diaJogo), d) % 4;
        return Estacao.values()[(int) idx];
    }

    public long diaJogoAtual() {
        World w = mundoPrincipal();
        return w == null ? 0L : Math.max(0L, w.getFullTime() / 24000L);
    }

    public int diaNaEstacao() {
        return (int) (diaJogoAtual() % diasPorEstacao()) + 1;
    }

    public Estacao atual() {
        if (forcaManual != null) return forcaManual;
        return calcular(diaJogoAtual(), diasPorEstacao());
    }

    /** Multiplicador de pagamento de vendas no Mercador/Caravanas (+20% no Verão). */
    public double multComercio() {
        return atual() == Estacao.VERAO ? 1.20 : 1.0;
    }

    /** Multiplicador de colheita (2x no Outono). */
    public int multColheita() {
        return atual() == Estacao.OUTONO ? 2 : 1;
    }

    private void tique() {
        World w = mundoPrincipal();
        if (w == null) return;

        Estacao e = atual();
        if (ultimaAnunciada != e) {
            ultimaAnunciada = e;
            anunciarEstacao(e);
        }

        // Inverno: noites mais longas (a cada 2 tiques de 40 ticks durante a noite, devolve 20 ticks)
        if (e == Estacao.INVERNO && Racas.noite(w)) {
            frearNoite = !frearNoite;
            if (frearNoite && Boolean.TRUE.equals(w.getGameRuleValue(GameRule.DO_DAYLIGHT_CYCLE))) {
                long t = w.getTime();
                if (t > 13200L && t < 22800L) {
                    w.setTime(t - 20L);
                }
            }
        }

        // Verão: sol mais intenso para raças que queimam no sol sem Obelisco do Eclipse / Runa Escudo Solar
        if (e == Estacao.VERAO && !Racas.noite(w)) {
            for (Player pl : Bukkit.getOnlinePlayers()) {
                if (pl.getGameMode() != GameMode.SURVIVAL || !pl.getWorld().equals(w)) continue;
                Dados.Jogador j = p.armazem.jogadores.get(pl.getUniqueId());
                if (j == null || j.raca == null) continue;
                if (!j.raca.queimaNoSol() && j.raca != Raca.ELFO_SOMBRIO) continue;
                if (pl.getLocation().getBlock().getLightFromSky() < 14 || pl.isInWater()) continue;
                if (p.climaLocal != null && p.climaLocal.protegidoDoSol(pl.getLocation())) continue;
                if (p.runas != null && p.runas.temRunaArmadura(pl, Runas.TipoRuna.ESCUDO_SOLAR)) continue;
                pl.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 65, 0, true, false, false));
                if (j.raca.queimaNoSol() && pl.getFireTicks() < 40) {
                    pl.setFireTicks(60);
                }
            }
        }

        // Inverno: consumo extra diário de comida nas vilas de jogadores
        if (e == Estacao.INVERNO) {
            long dia = diaJogoAtual();
            if (ultimoDiaInvernoConsumido != dia) {
                ultimoDiaInvernoConsumido = dia;
                consumoInvernoVilas();
            }
        }
    }

    private void consumoInvernoVilas() {
        for (Dados.Reino r : p.armazem.reinos.values()) {
            if (r.npc || r.cidadaos() <= 0) continue;
            int precisar = Math.max(2, r.cidadaos() * 2);
            int disponivel = p.estoqueBau != null ? p.estoqueBau.totalDisponivel(r, "comida") : r.estoque.getOrDefault("comida", 0);
            if (disponivel >= precisar) {
                if (p.estoqueBau != null) p.estoqueBau.retirar(r, "comida", precisar);
                else r.estoque.put("comida", Math.max(0, disponivel - precisar));
                avisarReino(r, Component.text("❄ Inverno: a vila consumiu " + precisar
                        + " alimentos do estoque e manteve o povo aquecido!", NamedTextColor.AQUA));
            } else {
                if (p.estoqueBau != null && disponivel > 0) p.estoqueBau.retirar(r, "comida", disponivel);
                r.estoque.put("comida", 0);
                r.lealdade = Math.max(10, r.lealdade - 8);
                avisarReino(r, Component.text("❄ Inverno rigoroso! Faltou comida no estoque de " + r.nome
                        + " (precisava de " + precisar + "). Lealdade caiu -8% (" + r.lealdade + "%).", NamedTextColor.RED));
            }
        }
        p.armazem.salvar();
    }

    private void avisarReino(Dados.Reino r, Component msg) {
        for (UUID u : r.membros) {
            Player pl = Bukkit.getPlayer(u);
            if (pl != null) pl.sendMessage(msg);
        }
    }

    private void anunciarEstacao(Estacao e) {
        Component titulo = Component.text(e.icone + " " + e.nome, e.cor);
        Component sub = Component.text(e.resumo, NamedTextColor.GRAY);
        for (Player pl : Bukkit.getOnlinePlayers()) {
            pl.showTitle(Title.title(titulo, sub));
            pl.sendMessage(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.DARK_GRAY));
            pl.sendMessage(Component.text("  " + e.icone + " Chegou a estação: " + e.nome + "!", e.cor));
            pl.sendMessage(Component.text("  " + e.resumo, NamedTextColor.GRAY));
            pl.sendMessage(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.DARK_GRAY));
            pl.playSound(pl.getLocation(), Sound.BLOCK_BELL_USE, 0.7f, e == Estacao.INVERNO ? 0.75f : 1.15f);
        }
    }

    // ------------------------------------------------------------------ eventos de colheita / crescimento

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void crescer(BlockGrowEvent e) {
        if (!(e.getNewState().getBlockData() instanceof Ageable ag)) return;
        Estacao st = atual();
        if (st == Estacao.INVERNO) {
            // 50% mais lento no inverno
            if (ThreadLocalRandom.current().nextBoolean()) {
                e.setCancelled(true);
            }
        } else if (st == Estacao.PRIMAVERA) {
            // Primavera: 50% de chance de avançar +1 estágio extra
            if (ag.getAge() < ag.getMaximumAge() && ThreadLocalRandom.current().nextBoolean()) {
                ag.setAge(Math.min(ag.getMaximumAge(), ag.getAge() + 1));
                e.getNewState().setBlockData(ag);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void quebrarPlanta(BlockBreakEvent e) {
        Player pl = e.getPlayer();
        if (pl.getGameMode() != GameMode.SURVIVAL) return;
        Block b = e.getBlock();
        Material m = b.getType();
        Estacao st = atual();

        // Primavera: chance de sementes raras ao cortar grama/plantas
        if (st == Estacao.PRIMAVERA && (m == Material.SHORT_GRASS || m == Material.TALL_GRASS || PLANTACOES.contains(m))) {
            if (ThreadLocalRandom.current().nextDouble() < 0.08) {
                Material seed = SEMENTES_RARAS[ThreadLocalRandom.current().nextInt(SEMENTES_RARAS.length)];
                b.getWorld().dropItemNaturally(b.getLocation().add(0.5, 0.5, 0.5), new ItemStack(seed, 1));
            }
        }

        // Outono: colheita dobrada de plantações maduras (+ conta para Contrato Semanal de alimentos!)
        boolean madura = false;
        if (b.getBlockData() instanceof Ageable ag && PLANTACOES.contains(m) && ag.getAge() >= ag.getMaximumAge()) {
            madura = true;
        } else if (m == Material.MELON || m == Material.PUMPKIN) {
            madura = true;
        }
        if (madura) {
            if (st == Estacao.OUTONO) {
                Collection<ItemStack> drops = b.getDrops(pl.getInventory().getItemInMainHand(), pl);
                for (ItemStack d : drops) {
                    if (d != null && !d.getType().isAir()) {
                        b.getWorld().dropItemNaturally(b.getLocation().add(0.5, 0.5, 0.5), d.clone());
                    }
                }
            }
            if (p.contratos != null) {
                p.contratos.registrarProgresso(pl, ContratosTorneio.TipoContrato.COLHEITA, st == Estacao.OUTONO ? 2 : 1);
            }
        }
    }

    // ------------------------------------------------------------------ comando /estacao

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        if (args.length >= 2 && args[0].equalsIgnoreCase("definir")) {
            if (!s.hasPermission("reinos.admin")) {
                s.sendMessage(Component.text("Apenas administradores podem alterar a estação.", NamedTextColor.RED));
                return true;
            }
            if (args[1].equalsIgnoreCase("auto")) {
                forcaManual = null;
                ultimaAnunciada = atual();
                s.sendMessage(Component.text("Estação voltou para o ciclo automático: " + ultimaAnunciada.nome, NamedTextColor.GREEN));
                return true;
            }
            try {
                Estacao nova = Estacao.valueOf(args[1].toUpperCase(Locale.ROOT));
                forcaManual = nova;
                ultimaAnunciada = nova;
                anunciarEstacao(nova);
                s.sendMessage(Component.text("Estação definida manualmente para " + nova.nome + " (use /estacao definir auto para voltar ao ciclo).", NamedTextColor.GOLD));
            } catch (IllegalArgumentException ex) {
                s.sendMessage(Component.text("Use: primavera, verao, outono, inverno ou auto.", NamedTextColor.RED));
            }
            return true;
        }

        Estacao e = atual();
        s.sendMessage(Component.text("━━━━ " + e.icone + " Estação Atual: " + e.nome + " ━━━━", e.cor));
        s.sendMessage(Component.text(e.resumo, NamedTextColor.GRAY));
        if (forcaManual != null) {
            s.sendMessage(Component.text("Modo manual ativo (admin).", NamedTextColor.YELLOW));
        } else {
            int falta = diasPorEstacao() - diaNaEstacao() + 1;
            Estacao prox = Estacao.values()[(e.ordinal() + 1) % 4];
            s.sendMessage(Component.text("Dia " + diaNaEstacao() + "/" + diasPorEstacao()
                    + " desta estação · Próxima: " + prox.icone + " " + prox.nome + " (em " + falta + " dia(s) de jogo).", NamedTextColor.AQUA));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String alias, String[] args) {
        if (!s.hasPermission("reinos.admin")) return List.of();
        if (args.length == 1) return List.of("definir");
        if (args.length == 2 && args[0].equalsIgnoreCase("definir")) {
            String pref = args[1].toLowerCase(Locale.ROOT);
            return List.of("primavera", "verao", "outono", "inverno", "auto").stream()
                    .filter(v -> v.startsWith(pref)).toList();
        }
        return List.of();
    }
}
