package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import br.reinos.regras.Regras;
import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;

/**
 * Sistema 2 — Territórios Neutros Disputáveis (Postos Avançados & Minas Ricas).
 *  - Gera até 4 postos neutros ao redor do mundo (Mina de Oricalco, Ruína Estelar, Porto Antigo, Forja Ancestral).
 *  - Qualquer reino pode capturar ficando a <= 12 blocos da Bandeira de Domínio por 60 segundos sem rivais na área.
 *  - Enquanto dominar, o posto gera coroas direto para o tesouro e recursos/itens raros direto no Baú de Estoque!
 *  - Incentiva disputas territoriais, alianças e PvP saudável sem destruir a base principal de ninguém.
 */
public final class PostosAvancados implements CommandExecutor, TabCompleter {

    public enum TipoPosto {
        MINA_ORICALCO("Mina de Oricalco", "⛏", Material.DEEPSLATE_DIAMOND_ORE, Material.BLUE_BANNER, 45,
                "ferro", Material.IRON_INGOT, 8, Material.DIAMOND, 1),
        RUINA_ESTELAR("Ruína Estelar", "✦", Material.AMETHYST_BLOCK, Material.PURPLE_BANNER, 50,
                "ouro", Material.AMETHYST_SHARD, 12, Material.EXPERIENCE_BOTTLE, 4),
        PORTO_ANTIGO("Porto Antigo", "⚓", Material.PRISMARINE_BRICKS, Material.CYAN_BANNER, 60,
                "comida", Material.EMERALD, 3, Material.GOLDEN_CARROT, 8),
        FORJA_ANCESTRAL("Forja Ancestral", "🔥", Material.MAGMA_BLOCK, Material.RED_BANNER, 55,
                "ouro", Material.GOLD_INGOT, 6, Material.BLAZE_POWDER, 4);

        public final String nomePadrao;
        public final String icone;
        public final Material blocoBase;
        public final Material bandeira;
        public final int coroasPorCiclo;
        public final String categoriaEstoque;
        public final Material itemComum;
        public final int qtdComum;
        public final Material itemRaro;
        public final int qtdRaro;

        TipoPosto(String nomePadrao, String icone, Material blocoBase, Material bandeira, int coroasPorCiclo,
                  String categoriaEstoque, Material itemComum, int qtdComum, Material itemRaro, int qtdRaro) {
            this.nomePadrao = nomePadrao;
            this.icone = icone;
            this.blocoBase = blocoBase;
            this.bandeira = bandeira;
            this.coroasPorCiclo = coroasPorCiclo;
            this.categoriaEstoque = categoriaEstoque;
            this.itemComum = itemComum;
            this.qtdComum = qtdComum;
            this.itemRaro = itemRaro;
            this.qtdRaro = qtdRaro;
        }
    }

    public static final class Posto {
        public final String id;
        public String nome;
        public TipoPosto tipo;
        public String mundo;
        public int x, y, z;
        public String donoReinoId;          // null = neutro
        public String capturandoReinoId;
        public int progressoSeg;            // 0..TEMPO_CAPTURA
        public long ultimoPagamento;
        public UUID hologramaId;

        public Posto(String id, String nome, TipoPosto tipo, String mundo, int x, int y, int z) {
            this.id = id;
            this.nome = nome;
            this.tipo = tipo;
            this.mundo = mundo;
            this.x = x;
            this.y = y;
            this.z = z;
            this.ultimoPagamento = System.currentTimeMillis();
        }
    }

    public static final int RAIO_CAPTURA = 12;
    public static final int TEMPO_CAPTURA_SEG = 60;
    public static final long INTERVALO_PAGAMENTO_MS = 10 * 60_000L; // a cada 10 min

    private final ReinosPlugin p;
    private final File arquivo;
    public final Map<String, Posto> postos = new LinkedHashMap<>();

    public PostosAvancados(ReinosPlugin p) {
        this.p = p;
        this.arquivo = new File(p.getDataFolder(), "postos.yml");
    }

    public void iniciar() {
        carregar();
        if (postos.isEmpty() && p.getConfig().getBoolean("postos.gerar-automatico", true)) {
            Bukkit.getScheduler().runTaskLater(p, this::gerarPadraoSeVazio, 120L);
        }
        Bukkit.getScheduler().runTaskTimer(p, this::tique, 40L, 20L);
    }

    private World mundoPrincipal() {
        for (World w : Bukkit.getWorlds()) {
            if (w.getEnvironment() == World.Environment.NORMAL) return w;
        }
        return Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0);
    }

    public void gerarPadraoSeVazio() {
        if (!postos.isEmpty()) return;
        World w = mundoPrincipal();
        if (w == null) return;
        Location sp = w.getSpawnLocation();
        int dist = Math.max(420, p.getConfig().getInt("postos.distancia-spawn", 550));
        int[][] dirs = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};
        TipoPosto[] tipos = TipoPosto.values();
        for (int i = 0; i < tipos.length; i++) {
            int px = sp.getBlockX() + dirs[i][0] * dist;
            int pz = sp.getBlockZ() + dirs[i][1] * dist;
            int py = w.getHighestBlockYAt(px, pz) + 1;
            if (py < 60) py = 64;
            Posto po = criarPosto(tipos[i], tipos[i].nomePadrao, w, px, py, pz);
            if (po != null) {
                p.getLogger().info("REINOS: Posto Avançado gerado — " + po.nome + " em " + px + ", " + py + ", " + pz);
            }
        }
        salvar();
    }

    public Posto criarPosto(TipoPosto tipo, String nome, World w, int x, int y, int z) {
        String id = tipo.name().toLowerCase(Locale.ROOT) + "_" + (postos.size() + 1);
        Posto po = new Posto(id, nome, tipo, w.getName(), x, y, z);
        postos.put(id, po);
        construirBandeira(po);
        atualizarHolograma(po);
        salvar();
        return po;
    }

    private void construirBandeira(Posto po) {
        World w = Bukkit.getWorld(po.mundo);
        if (w == null) return;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                w.getBlockAt(po.x + dx, po.y - 1, po.z + dz).setType(
                        (dx == 0 && dz == 0) ? po.tipo.blocoBase : Material.POLISHED_DEEPSLATE, false);
                w.getBlockAt(po.x + dx, po.y, po.z + dz).setType(Material.AIR, false);
            }
        }
        w.getBlockAt(po.x, po.y, po.z).setType(po.tipo.blocoBase, false);
        w.getBlockAt(po.x, po.y + 1, po.z).setType(Material.DARK_OAK_FENCE, false);
        w.getBlockAt(po.x, po.y + 2, po.z).setType(Material.DARK_OAK_FENCE, false);
        w.getBlockAt(po.x, po.y + 3, po.z).setType(po.tipo.bandeira, false);
    }

    private void atualizarHolograma(Posto po) {
        World w = Bukkit.getWorld(po.mundo);
        if (w == null || !w.isChunkLoaded(po.x >> 4, po.z >> 4)) return;
        Location loc = new Location(w, po.x + 0.5, po.y + 4.4, po.z + 0.5);
        TextDisplay td = null;
        if (po.hologramaId != null && Bukkit.getEntity(po.hologramaId) instanceof TextDisplay ex && ex.isValid()) {
            td = ex;
        } else {
            // Limpa hologramas antigos no local
            for (Entity e : w.getNearbyEntities(loc, 2, 3, 2)) {
                if (e instanceof TextDisplay && e.getScoreboardTags().contains("reinos_posto_" + po.id)) {
                    e.remove();
                }
            }
            td = w.spawn(loc, TextDisplay.class, d -> {
                d.setBillboard(Display.Billboard.CENTER);
                d.setShadowed(true);
                d.addScoreboardTag("reinos_posto_" + po.id);
                d.setPersistent(true);
            });
            po.hologramaId = td.getUniqueId();
        }
        Dados.Reino dono = po.donoReinoId == null ? null : p.armazem.reinos.get(po.donoReinoId);
        String linhaDono = dono == null ? "§7Neutro (Livre para capturar!)" : "§6Domínio: §e" + dono.nome;
        String linhaProg = "";
        if (po.capturandoReinoId != null && po.progressoSeg > 0) {
            Dados.Reino cap = p.armazem.reinos.get(po.capturandoReinoId);
            int pct = Math.min(100, po.progressoSeg * 100 / TEMPO_CAPTURA_SEG);
            linhaProg = "\n§aCapturando (" + (cap == null ? "?" : cap.nome) + "): §f" + pct + "%";
        }
        td.text(Component.text(po.tipo.icone + " " + po.nome + "\n", NamedTextColor.GOLD)
                .append(Component.text(linhaDono.replace("§7", "").replace("§6", "").replace("§e", ""),
                        dono == null ? NamedTextColor.GRAY : NamedTextColor.YELLOW))
                .append(Component.text(linhaProg.replace("§a", "").replace("§f", ""), NamedTextColor.GREEN)));
    }

    private void tique() {
        long agora = System.currentTimeMillis();
        boolean mudou = false;

        for (Posto po : postos.values()) {
            World w = Bukkit.getWorld(po.mundo);
            if (w == null) continue;

            // 1. Pagamento periódico ao reino dono (mesmo com chunk descarregado, se houver membro online)
            if (po.donoReinoId != null && agora - po.ultimoPagamento >= INTERVALO_PAGAMENTO_MS) {
                Dados.Reino dono = p.armazem.reinos.get(po.donoReinoId);
                if (dono == null) {
                    po.donoReinoId = null;
                    mudou = true;
                } else {
                    boolean temOnline = dono.membros.stream().anyMatch(u -> Bukkit.getPlayer(u) != null);
                    po.ultimoPagamento = agora;
                    if (temOnline) {
                        entregarProducao(po, dono);
                        mudou = true;
                    }
                }
            }

            if (!w.isChunkLoaded(po.x >> 4, po.z >> 4)) continue;

            // 2. Verifica jogadores na área de captura
            Set<String> reinosPresentes = new HashSet<>();
            List<Player> naArea = new ArrayList<>();
            for (Player pl : w.getPlayers()) {
                if (pl.getGameMode() != GameMode.SURVIVAL || pl.isDead()) continue;
                double d = Math.hypot(pl.getLocation().getX() - (po.x + 0.5), pl.getLocation().getZ() - (po.z + 0.5));
                if (d <= RAIO_CAPTURA && Math.abs(pl.getLocation().getY() - po.y) <= 10) {
                    Dados.Reino r = p.armazem.reinoDe(pl.getUniqueId());
                    if (r != null) {
                        reinosPresentes.add(r.id);
                        naArea.add(pl);
                    }
                }
            }

            if (reinosPresentes.size() == 1) {
                String candId = reinosPresentes.iterator().next();
                if (!candId.equals(po.donoReinoId)) {
                    if (!candId.equals(po.capturandoReinoId)) {
                        po.capturandoReinoId = candId;
                        po.progressoSeg = 1;
                        Dados.Reino cand = p.armazem.reinos.get(candId);
                        Bukkit.broadcast(Component.text("⚔ " + (cand == null ? "Um reino" : cand.nome)
                                + " começou a capturar " + po.tipo.icone + " " + po.nome
                                + " (" + po.x + ", " + po.z + ")!", NamedTextColor.GOLD));
                    } else {
                        po.progressoSeg++;
                    }
                    int pct = Math.min(100, po.progressoSeg * 100 / TEMPO_CAPTURA_SEG);
                    for (Player pl : naArea) {
                        pl.sendActionBar(Component.text("⚑ Capturando " + po.nome + ": " + pct + "%", NamedTextColor.GREEN));
                    }
                    if (po.progressoSeg >= TEMPO_CAPTURA_SEG) {
                        po.donoReinoId = candId;
                        po.capturandoReinoId = null;
                        po.progressoSeg = 0;
                        po.ultimoPagamento = agora;
                        Dados.Reino novo = p.armazem.reinos.get(candId);
                        Bukkit.broadcast(Component.text("⚑ " + (novo == null ? "Um reino" : novo.nome)
                                + " conquistou o Posto Avançado " + po.tipo.icone + " " + po.nome + "!", NamedTextColor.GOLD));
                        for (Player pl : naArea) {
                            pl.playSound(pl.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.9f, 1.1f);
                        }
                        mudou = true;
                    }
                    atualizarHolograma(po);
                }
            } else if (reinosPresentes.size() > 1) {
                for (Player pl : naArea) {
                    pl.sendActionBar(Component.text("⚔ Posto contestado! Expulse os rivais para capturar.", NamedTextColor.RED));
                }
            } else if (po.progressoSeg > 0) {
                po.progressoSeg = Math.max(0, po.progressoSeg - 2);
                if (po.progressoSeg == 0) po.capturandoReinoId = null;
                atualizarHolograma(po);
            }
        }
        if (mudou) salvar();
    }

    private void entregarProducao(Posto po, Dados.Reino r) {
        int coroasGanhas = (int) Math.round(po.tipo.coroasPorCiclo * (p.senado != null ? p.senado.multCoroasPostos() : 1.0));
        r.tesouro += coroasGanhas;
        // Deposita recurso comum e raro no Baú de Estoque (ou estoque virtual se sem baú)
        if (p.estoqueBau != null && p.estoqueBau.temBau(r)) {
            p.estoqueBau.depositarItem(r, new ItemStack(po.tipo.itemComum, po.tipo.qtdComum));
            p.estoqueBau.depositarItem(r, new ItemStack(po.tipo.itemRaro, po.tipo.qtdRaro));
            // 12% de chance de gerar uma Pedra Rúnica aleatória no baú da vila!
            if (p.runas != null && ThreadLocalRandom.current().nextDouble() < 0.12) {
                p.estoqueBau.depositarItem(r, p.runas.criarPedraAleatoria());
            }
        } else {
            r.estoque.merge(po.tipo.categoriaEstoque, po.tipo.qtdComum + po.tipo.qtdRaro, Integer::sum);
        }
        p.armazem.salvar();
        for (UUID u : r.membros) {
            Player pl = Bukkit.getPlayer(u);
            if (pl != null) {
                pl.sendMessage(Component.text(po.tipo.icone + " " + po.nome + " gerou +"
                        + po.tipo.coroasPorCiclo + " coroas no tesouro e recursos para " + r.nome + "!", NamedTextColor.GOLD));
            }
        }
    }

    // ------------------------------------------------------------------ persistência

    public void carregar() {
        postos.clear();
        if (!arquivo.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(arquivo);
        ConfigurationSection sec = y.getConfigurationSection("postos");
        if (sec == null) return;
        for (String id : sec.getKeys(false)) {
            ConfigurationSection s = sec.getConfigurationSection(id);
            if (s == null) continue;
            try {
                TipoPosto tipo = TipoPosto.valueOf(s.getString("tipo", "MINA_ORICALCO"));
                Posto po = new Posto(id, s.getString("nome", tipo.nomePadrao), tipo,
                        s.getString("mundo", "world"), s.getInt("x"), s.getInt("y"), s.getInt("z"));
                po.donoReinoId = s.getString("dono", null);
                po.ultimoPagamento = s.getLong("ultimoPagamento", System.currentTimeMillis());
                postos.put(id, po);
            } catch (Exception ignored) {}
        }
    }

    public void salvar() {
        YamlConfiguration y = new YamlConfiguration();
        for (Posto po : postos.values()) {
            String k = "postos." + po.id + ".";
            y.set(k + "nome", po.nome);
            y.set(k + "tipo", po.tipo.name());
            y.set(k + "mundo", po.mundo);
            y.set(k + "x", po.x);
            y.set(k + "y", po.y);
            y.set(k + "z", po.z);
            y.set(k + "dono", po.donoReinoId);
            y.set(k + "ultimoPagamento", po.ultimoPagamento);
        }
        try {
            y.save(arquivo);
        } catch (IOException ex) {
            p.getLogger().warning("Falha ao salvar postos.yml: " + ex.getMessage());
        }
    }

    // ------------------------------------------------------------------ comando /posto

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        if (args.length >= 1 && args[0].equalsIgnoreCase("criar")) {
            if (!(s instanceof Player pl) || !pl.hasPermission("reinos.admin")) {
                s.sendMessage(Component.text("Apenas administradores dentro do jogo podem criar postos.", NamedTextColor.RED));
                return true;
            }
            TipoPosto tipo = TipoPosto.MINA_ORICALCO;
            if (args.length >= 2) {
                try { tipo = TipoPosto.valueOf(args[1].toUpperCase(Locale.ROOT)); } catch (Exception ignored) {}
            }
            String nome = args.length >= 3 ? String.join(" ", Arrays.copyOfRange(args, 2, args.length)) : tipo.nomePadrao;
            Location l = pl.getLocation();
            Posto po = criarPosto(tipo, nome, l.getWorld(), l.getBlockX(), l.getBlockY(), l.getBlockZ());
            pl.sendMessage(Component.text("⚑ Posto criado: " + po.tipo.icone + " " + po.nome + " em " + po.x + ", " + po.y + ", " + po.z, NamedTextColor.GREEN));
            return true;
        }
        if (args.length >= 1 && args[0].equalsIgnoreCase("gerar")) {
            if (!s.hasPermission("reinos.admin")) {
                s.sendMessage(Component.text("Apenas administradores.", NamedTextColor.RED));
                return true;
            }
            gerarPadraoSeVazio();
            s.sendMessage(Component.text("Postos verificados (" + postos.size() + " ativos).", NamedTextColor.GOLD));
            return true;
        }
        if (args.length >= 2 && args[0].equalsIgnoreCase("remover")) {
            if (!s.hasPermission("reinos.admin")) {
                s.sendMessage(Component.text("Apenas administradores.", NamedTextColor.RED));
                return true;
            }
            Posto rem = postos.remove(args[1]);
            if (rem == null) {
                s.sendMessage(Component.text("Posto não encontrado: " + args[1], NamedTextColor.RED));
            } else {
                if (rem.hologramaId != null && Bukkit.getEntity(rem.hologramaId) != null) {
                    Bukkit.getEntity(rem.hologramaId).remove();
                }
                salvar();
                s.sendMessage(Component.text("Posto removido: " + rem.nome, NamedTextColor.YELLOW));
            }
            return true;
        }

        s.sendMessage(Component.text("━━━━ ⚑ Postos Avançados & Minas Ricas ━━━━", NamedTextColor.GOLD));
        if (postos.isEmpty()) {
            s.sendMessage(Component.text("Nenhum posto ativo no momento.", NamedTextColor.GRAY));
            return true;
        }
        for (Posto po : postos.values()) {
            Dados.Reino dono = po.donoReinoId == null ? null : p.armazem.reinos.get(po.donoReinoId);
            String st = dono == null ? "Neutro" : "Domínio: " + dono.nome;
            s.sendMessage(Component.text(" " + po.tipo.icone + " " + po.nome + " ", NamedTextColor.YELLOW)
                    .append(Component.text("[" + po.x + ", " + po.y + ", " + po.z + "] ", NamedTextColor.AQUA))
                    .append(Component.text("— " + st + " (+" + po.tipo.coroasPorCiclo + " coroas/10min)", NamedTextColor.GRAY)));
        }
        s.sendMessage(Component.text("Fique a até 12 blocos da bandeira por 60s para conquistar para o seu reino!", NamedTextColor.GREEN));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String alias, String[] args) {
        if (!s.hasPermission("reinos.admin")) return List.of();
        if (args.length == 1) return List.of("criar", "gerar", "remover");
        if (args.length == 2 && args[0].equalsIgnoreCase("criar")) {
            return Arrays.stream(TipoPosto.values()).map(t -> t.name().toLowerCase(Locale.ROOT)).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("remover")) {
            return new ArrayList<>(postos.keySet());
        }
        return List.of();
    }
}
