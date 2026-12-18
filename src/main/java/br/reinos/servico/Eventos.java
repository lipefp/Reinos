package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import br.reinos.regras.Intriga;
import br.reinos.regras.Mundo;
import br.reinos.regras.Regras;
import br.reinos.regras.TrocaDiaria;
import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.server.BroadcastMessageEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

/**
 * Conteúdo do mundo (0.4.2):
 *  - Pedidos dos cidadãos: alguns moradores pedem itens por dia do jogo (limite fixo, não acumula).
 *  - Caravanas: um reino NPC manda uma caravana ao seu reino uma vez por dia real, quando alguém do reino está lá.
 *    Dá para negociar, escoltar contra salteadores ou saquear (com consequência diplomática).
 *  - Títulos: conquistas viram títulos escolhidos com /titulo e aparecem no chat.
 *  - Crônicas: os anúncios do servidor viram a história de cada reino (/reino cronica dá o livro).
 * Tudo fica em eventos.yml; nada aqui depende de quanto tempo a pessoa joga.
 */
public final class Eventos implements Listener {
    private final ReinosPlugin p;
    private final File arquivo;
    private final YamlConfiguration y;
    private final Random rnd = new Random();
    private final NamespacedKey kCaravana, kBandido, kPedido;
    private final Map<UUID, Caravana> caravanas = new HashMap<>();   // mercador -> caravana
    private final Map<String, OfertaCidadao> ofertasCidadaos = new HashMap<>(); // identidade estável -> oferta do dia do jogo
    private int passo;

    private record OfertaCidadao(long dia, Material material, String nomeItem, int qtd, Material trocaMat, String trocaNome, int trocaQtd) {}
    private static final class TelaTrocaCidadao implements InventoryHolder {
        final Dados.Reino reino;
        final Entity cidadao;
        final String pedidoChave; // null se for oferta avulsa de cidadao
        final Material material;
        final String nomeItem;
        final int qtd;
        final Material trocaMat;
        final String trocaNome;
        final int trocaQtd;
        final String nomeCidadao;
        final long diaAoAbrir;
        Inventory inv;
        TelaTrocaCidadao(Dados.Reino r, Entity c, String chave, Material m, String nomeItem, int qtd,
                         Material trocaMat, String trocaNome, int trocaQtd, String nomeCidadao) {
            this.reino = r; this.cidadao = c; this.pedidoChave = chave; this.material = m;
            this.nomeItem = nomeItem; this.qtd = qtd;
            this.trocaMat = trocaMat; this.trocaNome = trocaNome; this.trocaQtd = trocaQtd;
            this.nomeCidadao = nomeCidadao;
            this.diaAoAbrir = TrocaDiaria.dia(c.getWorld().getFullTime());
        }
        @Override public Inventory getInventory() { return inv; }
    }

    private record RecompensaEscambo(Material mat, String nome, int min, int max, int nivel) {}
    private static final List<RecompensaEscambo> ESCAMBOS = List.of(
            new RecompensaEscambo(Material.WHEAT, "trigo", 6, 14, 1),
            new RecompensaEscambo(Material.BREAD, "pão", 3, 7, 1),
            new RecompensaEscambo(Material.CARROT, "cenouras", 6, 14, 1),
            new RecompensaEscambo(Material.POTATO, "batatas", 6, 14, 1),
            new RecompensaEscambo(Material.COOKED_BEEF, "bifes assados", 2, 5, 1),
            new RecompensaEscambo(Material.COOKED_MUTTON, "carneiro assado", 3, 6, 1),
            new RecompensaEscambo(Material.COOKED_PORKCHOP, "porco assado", 2, 5, 1),
            new RecompensaEscambo(Material.WHITE_WOOL, "lã branca", 4, 10, 1),
            new RecompensaEscambo(Material.LEATHER, "couro", 2, 6, 1),
            new RecompensaEscambo(Material.EGG, "ovos", 4, 10, 1),
            new RecompensaEscambo(Material.OAK_LOG, "toras de carvalho", 6, 14, 1),
            new RecompensaEscambo(Material.COBBLESTONE, "pedregulhos", 12, 24, 1),
            new RecompensaEscambo(Material.APPLE, "maçãs", 3, 8, 1),
            new RecompensaEscambo(Material.HONEY_BOTTLE, "frascos de mel", 1, 3, 2),
            new RecompensaEscambo(Material.PUMPKIN_PIE, "tortas de abóbora", 2, 4, 2),
            new RecompensaEscambo(Material.IRON_INGOT, "barras de ferro", 2, 4, 2),
            new RecompensaEscambo(Material.ARROW, "flechas", 8, 20, 2),
            new RecompensaEscambo(Material.EXPERIENCE_BOTTLE, "frascos de XP", 2, 4, 3));

    private RecompensaEscambo escolherEscambo(Random rng, Material pedidoMat, int nivel) {
        List<RecompensaEscambo> cand = ESCAMBOS.stream()
                .filter(e -> e.nivel() <= Math.max(1, nivel) && e.mat() != pedidoMat).toList();
        if (cand.isEmpty()) return ESCAMBOS.get(0);
        return cand.get(rng.nextInt(cand.size()));
    }

    public static String nomeEspecifico(String cat) {
        return switch (cat == null ? "" : cat) {
            case "madeira" -> "Tora de Carvalho";
            case "pedra" -> "Pedregulho";
            case "comida" -> "Pão";
            case "couro" -> "Couro";
            case "ferro" -> "Lingote de Ferro";
            case "ouro" -> "Lingote de Ouro";
            case "diamante" -> "Diamante";
            default -> cat;
        };
    }
    private final List<String[]> cronicaPendente = Collections.synchronizedList(new ArrayList<>());

    private static final PlainTextComponentSerializer PLANO = PlainTextComponentSerializer.plainText();

    public Eventos(ReinosPlugin p) {
        this.p = p;
        this.arquivo = new File(p.getDataFolder(), "eventos.yml");
        this.y = YamlConfiguration.loadConfiguration(arquivo);
        this.kCaravana = new NamespacedKey(p, "caravana");
        this.kBandido = new NamespacedKey(p, "bandido");
        this.kPedido = new NamespacedKey(p, "pedido");
    }

    public void iniciar() {
        Bukkit.getPluginManager().registerEvents(this, p);
        Bukkit.getScheduler().runTaskTimer(p, this::tiquePedidos, 200L, 600L);
        Bukkit.getScheduler().runTaskTimer(p, this::tiqueCaravanas, 100L, 20L);
        Bukkit.getScheduler().runTaskTimer(p, this::gravarCronicas, 40L, 40L);
        Bukkit.getScheduler().runTaskTimer(p, this::salvar, 1200L, 1200L);
    }

    public void desligar() {
        for (Caravana c : new ArrayList<>(caravanas.values())) c.remover();
        caravanas.clear();
        gravarCronicas();
        salvar();
    }

    public void salvar() {
        try { br.reinos.dados.ArquivoAtomico.salvar(y, arquivo); }
        catch (IOException e) { p.getLogger().log(Level.SEVERE, "Falha ao salvar eventos.yml", e); }
    }

    private long dia() { return Math.floorDiv(p.armazem.agora(), Regras.DIA); }
    private boolean ligado(String chave) { return p.getConfig().getBoolean("eventos." + chave, true); }

    // ------------------------------------------------------------------ títulos

    private String pj(UUID u) { return "jogadores." + u + "."; }
    public int contador(UUID u, String nome) { return y.getInt(pj(u) + nome, 0); }
    public void somar(UUID u, String nome) {
        int antes = contador(u, nome);
        y.set(pj(u) + nome, antes + 1);
        Player pl = Bukkit.getPlayer(u);
        Dados.Jogador j = p.armazem.jogadores.get(u);
        if (pl == null || j == null) return;
        List<String> depois = titulos(j);
        y.set(pj(u) + nome, antes);
        List<String> antesT = titulos(j);
        y.set(pj(u) + nome, antes + 1);
        for (String t : depois) if (!antesT.contains(t)) {
            pl.sendMessage(Component.text("✦ Novo título: " + t + "! Use /titulo para exibir.", NamedTextColor.LIGHT_PURPLE));
            pl.playSound(pl.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.7f, 1.2f);
        }
    }

    private static String g(Dados.Jogador j, String m, String f) { return j.sexo == 'F' ? f : m; }

    /** Títulos liberados: alguns por conquistas contadas aqui, outros pelo estado do reino. */
    public List<String> titulos(Dados.Jogador j) {
        List<String> t = new ArrayList<>();
        Dados.Reino r = p.armazem.reinoDe(j.id);
        if (r != null && j.id.equals(r.dono)) {
            t.add(g(j, "Fundador", "Fundadora"));
            if (r.nivel >= 4) t.add(g(j, "Senhor da Fortaleza", "Senhora da Fortaleza"));
            if (r.nivel >= 5) t.add(g(j, "Grande Monarca", "Grande Monarca"));
        }
        if (r != null) {
            boolean aliado = false, guerra = false;
            for (Dados.Reino o : p.armazem.reinos.values()) {
                if (o == r) continue;
                Mundo.Relacao rel = p.diplomacia.relacao(r, o);
                if (rel == Mundo.Relacao.ALIANCA) aliado = true;
                if (rel == Mundo.Relacao.GUERRA) guerra = true;
            }
            if (aliado) t.add(g(j, "Diplomata", "Diplomata"));
            if (guerra) t.add(g(j, "Senhor da Guerra", "Senhora da Guerra"));
        }
        Dados.Casamento c = p.armazem.casamentoDe(j.id);
        if (c != null && c.herdeiros.stream().anyMatch(h -> !h.bastardo())) t.add(g(j, "Pai da Dinastia", "Mãe da Dinastia"));
        if (contador(j.id, "pedidos") >= 10) t.add(g(j, "Benfeitor do Povo", "Benfeitora do Povo"));
        if (contador(j.id, "escoltas") >= 3) t.add(g(j, "Guardião das Estradas", "Guardiã das Estradas"));
        if (contador(j.id, "negocios") >= 5) t.add(g(j, "Mercador", "Mercadora"));
        if (contador(j.id, "saques") >= 1) t.add(g(j, "Salteador", "Salteadora"));
        if (contador(j.id, "bandidos") >= 10) t.add(g(j, "Caçador de Salteadores", "Caçadora de Salteadores"));
        return t;
    }

    public String tituloEscolhido(Dados.Jogador j) {
        String t = y.getString(pj(j.id) + "titulo");
        return t != null && titulos(j).contains(t) ? t : null;
    }

    public void comandoTitulo(Player pl, String[] a) {
        Dados.Jogador j = p.armazem.jogador(pl.getUniqueId(), pl.getName());
        List<String> lib = titulos(j);
        if (a.length == 0) {
            pl.sendMessage(Component.text("— Seus títulos —", NamedTextColor.GOLD));
            if (lib.isEmpty()) pl.sendMessage(Component.text("Nenhum ainda. Atenda pedidos dos cidadãos, escolte caravanas, funde e faça crescer seu reino...", NamedTextColor.GRAY));
            String atual = tituloEscolhido(j);
            for (String t : lib) pl.sendMessage(Component.text((t.equals(atual) ? " ▶ " : " · ") + t, t.equals(atual) ? NamedTextColor.YELLOW : NamedTextColor.WHITE));
            pl.sendMessage(Component.text("Progresso: pedidos " + contador(j.id, "pedidos") + "/10 · escoltas " + contador(j.id, "escoltas") + "/3 · negócios " + contador(j.id, "negocios") + "/5 · salteadores " + contador(j.id, "bandidos") + "/10", NamedTextColor.DARK_GRAY));
            pl.sendMessage(Component.text("/titulo <nome> para exibir · /titulo nenhum para tirar", NamedTextColor.GRAY));
            return;
        }
        String pedido = String.join(" ", a);
        if (pedido.equalsIgnoreCase("nenhum")) { y.set(pj(j.id) + "titulo", null); pl.sendMessage(Component.text("Título removido.", NamedTextColor.GRAY)); return; }
        for (String t : lib) if (t.equalsIgnoreCase(pedido) || t.toLowerCase(Locale.ROOT).startsWith(pedido.toLowerCase(Locale.ROOT))) {
            y.set(pj(j.id) + "titulo", t);
            pl.sendMessage(Component.text("Agora você é «" + t + "».", NamedTextColor.GOLD));
            return;
        }
        pl.sendMessage(Component.text("Você ainda não tem esse título. Veja /titulo.", NamedTextColor.RED));
    }

    public List<String> titulosTab(Player pl) {
        Dados.Jogador j = p.armazem.jogadores.get(pl.getUniqueId());
        List<String> l = new ArrayList<>(j == null ? List.of() : titulos(j));
        l.add("nenhum");
        return l;
    }

    // ------------------------------------------------------------------ crônicas

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void anuncio(BroadcastMessageEvent e) {
        String txt = PLANO.serialize(e.message()).trim();
        if (txt.length() < 6) return;
        cronicaPendente.add(new String[]{String.valueOf(System.currentTimeMillis()), txt.replaceFirst("^[»⚔⛨☠✦⚑\\s]+", "")});
    }

    private void gravarCronicas() {
        List<String[]> l;
        synchronized (cronicaPendente) { l = new ArrayList<>(cronicaPendente); cronicaPendente.clear(); }
        for (String[] x : l) {
            for (Dados.Reino r : p.armazem.reinos.values()) {
                if (r.nome != null && x[1].contains(r.nome)) registrar(r, Long.parseLong(x[0]), x[1]);
            }
        }
    }

    public void registrar(Dados.Reino r, long quando, String texto) {
        String k = "cronicas." + r.id;
        List<String> l = new ArrayList<>(y.getStringList(k));
        if (!l.isEmpty() && l.get(l.size() - 1).endsWith("|" + texto)) return;
        l.add(quando + "|" + texto);
        while (l.size() > 120) l.remove(0);
        y.set(k, l);
    }

    public List<String> cronica(Dados.Reino r) {
        List<String> l = new ArrayList<>();
        SimpleDateFormat f = new SimpleDateFormat("dd/MM");
        l.add(f.format(new Date(r.fundadoEm)) + " — Fundação de " + r.nome + (r.npc ? " (reino de " + r.racaNpc.masculino + "s)" : "") + ".");
        for (String s : y.getStringList("cronicas." + r.id)) {
            int i = s.indexOf('|');
            if (i < 0) continue;
            l.add(f.format(new Date(Long.parseLong(s.substring(0, i)))) + " — " + s.substring(i + 1));
        }
        return l;
    }

    public ItemStack livroCronica(Dados.Reino r) {
        ItemStack livro = new ItemStack(Material.WRITTEN_BOOK);
        BookMeta m = (BookMeta) livro.getItemMeta();
        String titulo = "Crônica de " + r.nome;
        m.setTitle(titulo.length() > 32 ? titulo.substring(0, 32) : titulo);
        m.setAuthor("Escribas de " + r.nome);
        List<Component> paginas = new ArrayList<>();
        StringBuilder pag = new StringBuilder("§l" + r.nome + "§r\n" + Regras.nomeNivel(r.nivel) + "\n\n");
        for (String linha : cronica(r)) {
            if (pag.length() + linha.length() > 230) { paginas.add(Component.text(pag.toString())); pag = new StringBuilder(); }
            pag.append(linha).append("\n\n");
        }
        if (pag.length() > 0) paginas.add(Component.text(pag.toString()));
        m.addPages(paginas.subList(Math.max(0, paginas.size() - 90), paginas.size()).toArray(new Component[0]));
        livro.setItemMeta(m);
        return livro;
    }

    public void comandoCronica(Player pl, String[] a) {
        Dados.Reino r = null;
        if (a.length > 1) {
            String nome = String.join(" ", Arrays.copyOfRange(a, 1, a.length));
            for (Dados.Reino o : p.armazem.reinos.values()) if (o.nome.equalsIgnoreCase(nome)) r = o;
        } else r = p.armazem.reinoDe(pl.getUniqueId());
        if (r == null) { pl.sendMessage(Component.text("Use /reino cronica <reino> (ou entre num reino).", NamedTextColor.RED)); return; }
        gravarCronicas();
        Map<Integer, ItemStack> sobra = pl.getInventory().addItem(livroCronica(r));
        sobra.values().forEach(i -> pl.getWorld().dropItem(pl.getLocation(), i));
        pl.sendMessage(Component.text("Os escribas entregam a Crônica de " + r.nome + ".", NamedTextColor.GOLD));
    }

    // ------------------------------------------------------------------ pedidos dos cidadãos

    private record Tipo(Material m, String nome, int min, int max, int nivel) {}
    private static final List<Tipo> TIPOS = List.of(
            new Tipo(Material.BREAD, "pão", 4, 10, 1), new Tipo(Material.TORCH, "tochas", 12, 24, 1),
            new Tipo(Material.COAL, "carvão", 6, 16, 1), new Tipo(Material.WHITE_WOOL, "lã branca", 4, 10, 1),
            new Tipo(Material.COOKED_BEEF, "carne assada", 3, 8, 1), new Tipo(Material.ARROW, "flechas", 12, 32, 1),
            new Tipo(Material.LEATHER, "couro", 3, 8, 1), new Tipo(Material.APPLE, "maçãs", 3, 8, 1),
            new Tipo(Material.IRON_INGOT, "barras de ferro", 3, 8, 2), new Tipo(Material.GLASS, "vidro", 8, 16, 2),
            new Tipo(Material.LANTERN, "lanternas", 1, 3, 2), new Tipo(Material.BOOK, "livros", 2, 4, 2),
            new Tipo(Material.CANDLE, "velas", 2, 6, 2), new Tipo(Material.BRICK, "tijolos", 12, 24, 3),
            new Tipo(Material.GOLD_INGOT, "barras de ouro", 2, 5, 3), new Tipo(Material.SHIELD, "um escudo", 1, 1, 3),
            new Tipo(Material.CAKE, "um bolo", 1, 1, 2), new Tipo(Material.PUMPKIN_PIE, "tortas de abóbora", 2, 4, 2));

    private String pr(Dados.Reino r) { return "pedidos." + r.id; }

    public int pedidosPorDia() { return Math.max(0, p.getConfig().getInt("eventos.pedidos-por-dia", 3)); }

    private void tiquePedidos() {
        if (!ligado("pedidos")) return;
        for (Dados.Reino r : p.armazem.reinos.values()) {
            if (r.npc) continue;
            Location c = p.vida.centro(r);
            if (c == null || !c.getWorld().isChunkLoaded(c.getBlockX() >> 4, c.getBlockZ() >> 4)) continue;
            List<Entity> cid = p.vida.entidades(r, "cidadao");
            if (cid.isEmpty()) continue;
            long hoje = TrocaDiaria.dia(c.getWorld().getFullTime());
            if (y.getLong(pr(r) + ".dia", -1) != hoje) gerarPedidos(r, cid, hoje);
            marcar(r, cid);
        }
    }

    public void gerarPedidos(Dados.Reino r, List<Entity> cid, long hoje) {
        for (Entity e : cid) limparNome(e);
        y.set(pr(r), null);
        y.set(pr(r) + ".dia", hoje);
        List<Tipo> possiveis = TIPOS.stream().filter(t -> t.nivel() <= r.nivel).toList();
        List<Entity> sorteio = new ArrayList<>(cid);
        Collections.shuffle(sorteio, rnd);
        int n = Math.min(pedidosPorDia(), sorteio.size());
        for (int i = 0; i < n; i++) {
            Tipo t = possiveis.get(rnd.nextInt(possiveis.size()));
            int q = t.min() + rnd.nextInt(t.max() - t.min() + 1);
            RecompensaEscambo esc = escolherEscambo(rnd, t.m(), r.nivel);
            int eq = esc.min() + rnd.nextInt(esc.max() - esc.min() + 1);
            String k = pr(r) + ".lista." + i;
            y.set(k + ".cidadao", sorteio.get(i).getUniqueId().toString());
            y.set(k + ".material", t.m().name());
            y.set(k + ".nome", t.nome());
            y.set(k + ".qtd", q);
            y.set(k + ".trocaMat", esc.mat().name());
            y.set(k + ".trocaNome", esc.nome());
            y.set(k + ".trocaQtd", eq);
            y.set(k + ".feito", false);
        }
        marcar(r, cid);
        salvar();
        for (UUID u : r.membros) {
            Player pl = Bukkit.getPlayer(u);
            if (pl != null && n > 0) pl.sendMessage(Component.text("❗ " + n + " cidadãos de " + r.nome + " têm pedidos hoje. Procure o ❗ sobre a cabeça deles (ou /reino pedidos).", NamedTextColor.GOLD));
        }
    }

    private ConfigurationSection lista(Dados.Reino r) { return y.getConfigurationSection(pr(r) + ".lista"); }

    private void marcar(Dados.Reino r, List<Entity> cid) {
        ConfigurationSection l = lista(r);
        if (l == null) return;
        Set<String> comPedido = new HashSet<>();
        for (String k : l.getKeys(false)) comPedido.add(l.getString(k + ".cidadao"));
        for (String k : l.getKeys(false)) {
            ConfigurationSection s = l.getConfigurationSection(k);
            if (s == null) continue;
            Entity e = Bukkit.getEntity(UUID.fromString(s.getString("cidadao")));
            if (s.getBoolean("feito")) { if (e != null) limparNome(e); continue; }
            if (e == null || !e.isValid()) {   // o morador sumiu: outro herda o pedido
                Entity novo = cid.stream().filter(x -> !comPedido.contains(x.getUniqueId().toString())).findFirst().orElse(null);
                if (novo == null) continue;
                s.set("cidadao", novo.getUniqueId().toString());
                comPedido.add(novo.getUniqueId().toString());
                e = novo;
            }
            if (!e.getPersistentDataContainer().has(kPedido)) {
                String nome = e.customName() == null ? "Cidadão" : PLANO.serialize(e.customName());
                e.getPersistentDataContainer().set(kPedido, PersistentDataType.STRING, nome);
                e.customName(Component.text("❗ ", NamedTextColor.GOLD).append(Component.text(nome, NamedTextColor.YELLOW)));
            }
        }
    }

    private void limparNome(Entity e) {
        String antigo = e.getPersistentDataContainer().get(kPedido, PersistentDataType.STRING);
        if (antigo == null) return;
        e.getPersistentDataContainer().remove(kPedido);
        e.customName(Component.text(antigo, NamedTextColor.YELLOW));
    }

    private String identidadeCidadao(Dados.Reino r, Entity cidadao) {
        int indice=cidadao.getPersistentDataContainer().getOrDefault(p.vida.kIndice,PersistentDataType.INTEGER,0);
        return TrocaDiaria.cidadao(cidadao.getWorld().getUID(),r.id,indice);
    }
    private String registroTroca(Player pl,Dados.Reino r,Entity cidadao) {
        return TrocaDiaria.registro(pl.getUniqueId(),identidadeCidadao(r,cidadao));
    }
    private boolean podeTrocarHoje(Player pl,Dados.Reino r,Entity cidadao) {
        return TrocaDiaria.disponivel(y.getLong(registroTroca(pl,r,cidadao),-1),TrocaDiaria.dia(cidadao.getWorld().getFullTime()));
    }

    /** Chamado quando alguém clica num cidadão. Abre janela de troca estilo villager para aceitar ou recusar. */
    public boolean clicouCidadao(Player pl, Entity en, Dados.Reino r) {
        if (!podeTrocarHoje(pl,r,en)) {
            pl.sendMessage(Component.text("Você já negociou com este cidadão hoje. A troca renova ao amanhecer no Minecraft.",NamedTextColor.GRAY));
            return true;
        }
        String nomeCid = PLANO.serialize(Objects.requireNonNullElse(en.customName(), Component.text("Cidadão"))).replace("❗ ", "");
        // 1. Verifica se o cidadão tem um pedido oficial do reino
        ConfigurationSection l = lista(r);
        if (l != null) {
            for (String k : l.getKeys(false)) {
                ConfigurationSection s = l.getConfigurationSection(k);
                if (s == null || s.getBoolean("feito") || !en.getUniqueId().toString().equals(s.getString("cidadao"))) continue;
                Material m = Material.matchMaterial(s.getString("material", "BREAD"));
                if (m == null) m = Material.BREAD;
                int q = Math.max(1, s.getInt("qtd", 1));
                Material tm = Material.matchMaterial(s.getString("trocaMat", ""));
                String tn = s.getString("trocaNome");
                int tq = s.getInt("trocaQtd", 0);
                if (tm == null || tn == null || tq <= 0) {
                    RecompensaEscambo esc = escolherEscambo(new Random(k.hashCode() + r.id.hashCode()), m, r.nivel);
                    tm = esc.mat();
                    tn = esc.nome();
                    tq = esc.min();
                    s.set("trocaMat", tm.name());
                    s.set("trocaNome", tn);
                    s.set("trocaQtd", tq);
                }
                if (!r.membros.contains(pl.getUniqueId())) {
                    pl.sendMessage(Component.text(nomeCid + " precisa de " + q + "x " + s.getString("nome") + ", mas só negocia este pedido com membros de " + r.nome + ".", NamedTextColor.GRAY));
                    return true;
                }
                abrirTrocaCidadao(pl, r, en, k, m, s.getString("nome", m.name()), q, tm, tn, tq, nomeCid);
                return true;
            }
        }
        // 2. Qualquer outro cidadão também oferece uma troca diária (escambo de itens, sem coroas)
        if (!r.membros.contains(pl.getUniqueId()) && p.diplomacia.relacao(p.armazem.reinoDe(pl.getUniqueId()), r) == Mundo.Relacao.GUERRA) {
            pl.sendMessage(Component.text(nomeCid + " se recusa a negociar em tempo de guerra.", NamedTextColor.RED));
            return true;
        }
        long hoje = TrocaDiaria.dia(en.getWorld().getFullTime());
        String identidade = identidadeCidadao(r,en);
        OfertaCidadao of = ofertasCidadaos.get(identidade);
        if (of == null || of.dia() != hoje) {
            List<Tipo> possiveis = TIPOS.stream().filter(t -> t.nivel() <= Math.max(1, r.nivel)).toList();
            Random rCid = new Random((long)identidade.hashCode() * 31 + hoje);
            Tipo t = possiveis.get(rCid.nextInt(possiveis.size()));
            int q = t.min() + rCid.nextInt(t.max() - t.min() + 1);
            RecompensaEscambo esc = escolherEscambo(rCid, t.m(), r.nivel);
            int eq = esc.min() + rCid.nextInt(esc.max() - esc.min() + 1);
            of = new OfertaCidadao(hoje, t.m(), t.nome(), q, esc.mat(), esc.nome(), eq);
            ofertasCidadaos.put(identidade, of);
        }
        abrirTrocaCidadao(pl, r, en, null, of.material(), of.nomeItem(), of.qtd(), of.trocaMat(), of.trocaNome(), of.trocaQtd(), nomeCid);
        return true;
    }

    private static int contarMaterial(Player pl, Material m) {
        int tem = 0;
        for (ItemStack it : pl.getInventory().getStorageContents()) {
            if (it != null && it.getType() == m) tem += it.getAmount();
        }
        return tem;
    }

    private static void removerMaterial(Player pl, Material m, int qtd) {
        int falta = qtd;
        for (ItemStack it : pl.getInventory().getStorageContents()) {
            if (it == null || falta <= 0 || it.getType() != m) continue;
            int tirar = Math.min(falta, it.getAmount());
            it.setAmount(it.getAmount() - tirar);
            falta -= tirar;
        }
    }

    private void abrirTrocaCidadao(Player pl, Dados.Reino r, Entity en, String chavePedido, Material m, String nomeItem, int qtd,
                                   Material trocaMat, String trocaNome, int trocaQtd, String nomeCid) {
        TelaTrocaCidadao h = new TelaTrocaCidadao(r, en, chavePedido, m, nomeItem, qtd, trocaMat, trocaNome, trocaQtd, nomeCid);
        h.inv = Bukkit.createInventory(h, 27, Component.text("Escambo · " + nomeCid));
        ItemStack vidro = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta vm = vidro.getItemMeta();
        vm.displayName(Component.text(" "));
        vidro.setItemMeta(vm);
        for (int i = 0; i < 27; i++) h.inv.setItem(i, vidro);

        int tem = contarMaterial(pl, m);
        boolean pode = tem >= qtd;

        ItemStack pedido = new ItemStack(m, Math.min(64, Math.max(1, qtd)));
        ItemMeta pm = pedido.getItemMeta();
        pm.displayName(Component.text("Você entrega: " + qtd + "x " + nomeItem, NamedTextColor.GOLD));
        pm.lore(List.of(
                Component.text("Item específico pedido por " + nomeCid, NamedTextColor.GRAY),
                Component.text("Você tem no inventário: " + tem + "/" + qtd, pode ? NamedTextColor.GREEN : NamedTextColor.RED)));
        pedido.setItemMeta(pm);
        h.inv.setItem(11, pedido);

        String falaHumor = r.lealdade < 35
                ? "\"A cota de " + r.cotaVila + "% está pesada... mas posso trocar itens.\""
                : "\"Troco " + trocaQtd + "x " + trocaNome + " da minha produção por " + qtd + "x " + nomeItem + "!\"";
        ItemStack seta = new ItemStack(Material.PAPER);
        ItemMeta sm = seta.getItemMeta();
        sm.displayName(Component.text(nomeCid + " de " + r.nome, NamedTextColor.YELLOW));
        sm.lore(List.of(
                Component.text(falaHumor, NamedTextColor.WHITE),
                Component.text("Felicidade: " + r.lealdade + "% (" + Intriga.humor(r.lealdade) + ") · Cota da vila: " + r.cotaVila + "%", NamedTextColor.AQUA),
                Component.text("Cidadãos fazem escambo (sem coroas).", NamedTextColor.GRAY),
                Component.text("Coroas vêm dos impostos ou do Mercador da Vila.", NamedTextColor.DARK_GRAY)));
        seta.setItemMeta(sm);
        h.inv.setItem(13, seta);

        ItemStack recompensa = new ItemStack(trocaMat, Math.min(64, Math.max(1, trocaQtd)));
        ItemMeta rm = recompensa.getItemMeta();
        rm.displayName(Component.text("Você recebe: " + trocaQtd + "x " + trocaNome, NamedTextColor.GREEN));
        rm.lore(chavePedido != null
                ? List.of(
                        Component.text("+" + trocaQtd + "x " + trocaNome + " da produção do cidadão", NamedTextColor.GREEN),
                        Component.text("+4 felicidade/lealdade para " + r.nome, NamedTextColor.AQUA),
                        Component.text("Sem coroas (escambo direto)", NamedTextColor.DARK_GRAY))
                : List.of(
                        Component.text("+" + trocaQtd + "x " + trocaNome + " da produção do cidadão", NamedTextColor.GREEN),
                        Component.text("+1 felicidade/lealdade para " + r.nome, NamedTextColor.AQUA),
                        Component.text("Sem coroas (escambo direto)", NamedTextColor.DARK_GRAY)));
        recompensa.setItemMeta(rm);
        h.inv.setItem(15, recompensa);

        ItemStack aceitar = new ItemStack(pode ? Material.LIME_CONCRETE : Material.YELLOW_CONCRETE);
        ItemMeta am = aceitar.getItemMeta();
        am.displayName(Component.text(pode ? "✔ Aceitar escambo" : "✖ Faltam itens (" + tem + "/" + qtd + ")", pode ? NamedTextColor.GREEN : NamedTextColor.RED));
        am.lore(List.of(Component.text(pode ? "Clique para trocar " + qtd + "x " + nomeItem + " por " + trocaQtd + "x " + trocaNome : "Traga " + qtd + "x " + nomeItem + " no inventário", NamedTextColor.GRAY)));
        aceitar.setItemMeta(am);
        h.inv.setItem(21, aceitar);

        ItemStack recusar = new ItemStack(Material.RED_CONCRETE);
        ItemMeta xm = recusar.getItemMeta();
        xm.displayName(Component.text("✖ Recusar / Fechar", NamedTextColor.RED));
        xm.lore(List.of(Component.text("Não faz a troca agora", NamedTextColor.GRAY)));
        recusar.setItemMeta(xm);
        h.inv.setItem(23, recusar);

        pl.openInventory(h.inv);
    }

    @EventHandler
    public void cliqueTrocaCidadao(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof TelaTrocaCidadao h)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player pl) || e.getClickedInventory() != e.getInventory()) return;
        if (e.getRawSlot() == 23) {
            pl.closeInventory();
            return;
        }
        if (e.getRawSlot() != 21) return;
        if (h.cidadao == null || !h.cidadao.isValid() || !pl.getWorld().equals(h.cidadao.getWorld())
                || pl.getLocation().distanceSquared(h.cidadao.getLocation()) > 64) {
            pl.closeInventory(); return;
        }
        long hoje=TrocaDiaria.dia(h.cidadao.getWorld().getFullTime());
        if (!TrocaDiaria.ofertaAtual(h.diaAoAbrir,hoje) || !podeTrocarHoje(pl,h.reino,h.cidadao)) {
            pl.sendMessage(Component.text("Essa oferta expirou ou você já negociou hoje. Reabra a conversa com o cidadão.",NamedTextColor.GRAY));
            pl.closeInventory(); return;
        }
        if (p.diplomacia.relacao(p.armazem.reinoDe(pl.getUniqueId()),h.reino)==Mundo.Relacao.GUERRA
                || h.pedidoChave!=null && !h.reino.membros.contains(pl.getUniqueId())) {
            pl.closeInventory(); return;
        }
        if (contarMaterial(pl, h.material) < h.qtd) {
            pl.sendMessage(Component.text("Você precisa de " + h.qtd + "x " + h.nomeItem + " no inventário.", NamedTextColor.RED));
            pl.playSound(pl.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
            return;
        }
        if (h.pedidoChave != null) {
            ConfigurationSection l = lista(h.reino);
            ConfigurationSection s = l == null ? null : l.getConfigurationSection(h.pedidoChave);
            if (s == null || s.getBoolean("feito") || !h.cidadao.getUniqueId().toString().equals(s.getString("cidadao"))
                    || !h.material.name().equals(s.getString("material")) || h.qtd != s.getInt("qtd")) {
                pl.sendMessage(Component.text("Esse pedido já foi atendido.", NamedTextColor.GRAY));
                pl.closeInventory();
                return;
            }
            removerMaterial(pl, h.material, h.qtd);
            pl.getInventory().addItem(new ItemStack(h.trocaMat, h.trocaQtd))
                    .values().forEach(sobra -> pl.getWorld().dropItem(pl.getLocation(), sobra));
            s.set("feito", true);
            if (h.cidadao != null && h.cidadao.isValid()) limparNome(h.cidadao);
            h.reino.lealdade = Intriga.clamp(h.reino.lealdade + 4);
            p.armazem.salvar();
            pl.sendMessage(Component.text("✔ Escambo feito com " + h.nomeCidadao + "! Recebeu " + h.trocaQtd + "x " + h.trocaNome
                    + " e felicidade de " + h.reino.nome + " subiu para " + h.reino.lealdade + "%.", NamedTextColor.GREEN));
            somar(pl.getUniqueId(), "pedidos");
        } else {
            OfertaCidadao of = h.cidadao == null ? null : ofertasCidadaos.get(identidadeCidadao(h.reino,h.cidadao));
            if (of == null || of.dia()!=hoje || of.material()!=h.material || of.qtd()!=h.qtd || of.trocaMat()!=h.trocaMat || of.trocaQtd()!=h.trocaQtd) {
                pl.sendMessage(Component.text("Essa troca já foi concluída hoje.", NamedTextColor.GRAY));
                pl.closeInventory();
                return;
            }
            removerMaterial(pl, h.material, h.qtd);
            pl.getInventory().addItem(new ItemStack(h.trocaMat, h.trocaQtd))
                    .values().forEach(sobra -> pl.getWorld().dropItem(pl.getLocation(), sobra));
            h.reino.lealdade = Intriga.clamp(h.reino.lealdade + 1);
            p.armazem.salvar();
            pl.sendMessage(Component.text("✔ Você trocou " + h.qtd + "x " + h.nomeItem + " com " + h.nomeCidadao
                    + " por " + h.trocaQtd + "x " + h.trocaNome + " (+1 felicidade).", NamedTextColor.GREEN));
            somar(pl.getUniqueId(), "negocios");
        }
        y.set(registroTroca(pl,h.reino,h.cidadao),hoje);
        salvar();
        pl.playSound(pl.getLocation(), Sound.ENTITY_VILLAGER_YES, 1f, 1f);
        if (h.cidadao != null && h.cidadao.isValid()) {
            h.cidadao.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, h.cidadao.getLocation().add(0, 1.8, 0), 12, 0.4, 0.4, 0.4);
        }
        pl.closeInventory();
    }

    @EventHandler
    public void arrastarTroca(org.bukkit.event.inventory.InventoryDragEvent e) {
        if(e.getInventory().getHolder() instanceof TelaTrocaCidadao) e.setCancelled(true);
    }

    public void comandoPedidos(Player pl) {
        Dados.Reino r = p.armazem.reinoDe(pl.getUniqueId());
        if (r == null) { pl.sendMessage(Component.text("Você não está em um reino.", NamedTextColor.RED)); return; }
        ConfigurationSection l = lista(r);
        pl.sendMessage(Component.text("— Pedidos de hoje em " + r.nome + " (renovam ao amanhecer no jogo) —", NamedTextColor.GOLD));
        if (l == null || l.getKeys(false).isEmpty()) { pl.sendMessage(Component.text("Nenhum ainda. Os pedidos aparecem quando alguém do reino está perto do centro.", NamedTextColor.GRAY)); return; }
        for (String k : l.getKeys(false)) {
            ConfigurationSection s = l.getConfigurationSection(k);
            Entity e = Bukkit.getEntity(UUID.fromString(s.getString("cidadao")));
            String quem = e == null ? "um cidadão" : PLANO.serialize(Objects.requireNonNullElse(e.customName(), Component.text("cidadão"))).replace("❗ ", "");
            pl.sendMessage(Component.text((s.getBoolean("feito") ? " ✔ " : " ❗ ") + quem + ": " + s.getInt("qtd") + " " + s.getString("nome"), s.getBoolean("feito") ? NamedTextColor.DARK_GREEN : NamedTextColor.YELLOW));
        }
    }

    // ------------------------------------------------------------------ caravanas

    private final class Caravana {
        final Dados.Reino origem, destino;
        WanderingTrader mercador;
        final List<Entity> lhamas = new ArrayList<>();
        final List<UUID> bandidos = new ArrayList<>();
        final Set<UUID> defensores = new HashSet<>();
        final Set<Integer> vendidas = new HashSet<>();
        final boolean emboscada;
        final long inicio = System.currentTimeMillis();
        double distInicial, melhor = Double.MAX_VALUE;
        long ultimoProgresso = System.currentTimeMillis(), chegouEm;
        boolean chegou, bandidosSoltos;
        int bandidosMortos;
        final List<String> ofertas = new ArrayList<>();

        Caravana(Dados.Reino origem, Dados.Reino destino, boolean emboscada) { this.origem = origem; this.destino = destino; this.emboscada = emboscada; }

        void remover() {
            if (mercador != null) { caravanas.remove(mercador.getUniqueId()); mercador.remove(); }
            lhamas.forEach(Entity::remove);
            for (UUID u : bandidos) { Entity b = Bukkit.getEntity(u); if (b != null) b.remove(); }
        }
    }

    private void tiqueCaravanas() {
        long agora = System.currentTimeMillis();
        for (Caravana c : new ArrayList<>(caravanas.values())) andar(c, agora);
        if (!ligado("caravanas") || ++passo % 15 != 0) return;   // uma checagem a cada 15 s
        long hoje = dia();
        for (Dados.Reino r : p.armazem.reinos.values()) {
            if (r.npc || r.mundo == null || y.getLong("caravanas." + r.id, -1) == hoje) continue;
            if (caravanas.values().stream().anyMatch(c -> c.destino == r)) continue;
            if (!alguemPerto(r, 72)) continue;
            // aparece em algum momento enquanto há gente no reino (média ~10 min), uma vez por dia real
            if (rnd.nextDouble() > p.getConfig().getDouble("eventos.chance-caravana", 0.025)) continue;
            enviarCaravana(r, null);
        }
    }

    private boolean alguemPerto(Dados.Reino r, double raio) {
        Location c = p.vida.centro(r);
        if (c == null) return false;
        for (UUID u : r.membros) {
            Player pl = Bukkit.getPlayer(u);
            if (pl != null && pl.getWorld().equals(c.getWorld()) && pl.getLocation().distanceSquared(c) < raio * raio) return true;
        }
        return false;
    }

    /** Força uma caravana (admin/teste) ou cria a do dia. Retorna mensagem de erro ou null. */
    public String enviarCaravana(Dados.Reino destino, Dados.Reino origemForcada) { return enviarCaravana(destino, origemForcada, 0); }

    public String enviarCaravana(Dados.Reino destino, Dados.Reino origemForcada, int distancia) {
        Location centro = p.vida.centro(destino);
        if (centro == null) return "Reino sem centro carregado.";
        Dados.Reino origem = origemForcada;
        if (origem == null) {
            List<Dados.Reino> npcs = new ArrayList<>(p.diplomacia.npcs());
            npcs.removeIf(n -> p.diplomacia.relacao(n, destino) == Mundo.Relacao.GUERRA);
            if (npcs.isEmpty()) return "Nenhum reino NPC em paz para mandar caravana.";
            origem = npcs.get(rnd.nextInt(npcs.size()));
        }
        // nasce a ~55 blocos, na direção do reino de origem
        double ang = Math.atan2(origem.z - destino.z, origem.x - destino.x);
        Location inicio = null;
        for (int tent = 0; tent < 16 && inicio == null; tent++) {
            double a = ang + (tent == 0 ? 0 : (rnd.nextDouble() - 0.5) * Math.PI);
            double d = distancia > 0 ? distancia : 48 + rnd.nextInt(14);
            inicio = seco(centro.getWorld(), (int) (centro.getX() + Math.cos(a) * d), (int) (centro.getZ() + Math.sin(a) * d));
        }
        if (inicio == null) return "Não achei chão seco perto do reino.";
        y.set("caravanas." + destino.id, dia());
        boolean emboscada = rnd.nextDouble() < p.getConfig().getDouble("eventos.chance-emboscada", 0.45);
        Caravana c = new Caravana(origem, destino, emboscada);
        Dados.Reino o = origem;
        c.mercador = inicio.getWorld().spawn(inicio, WanderingTrader.class, t -> {
            t.customName(Component.text("Mercador de " + o.nome, NamedTextColor.AQUA));
            t.setCustomNameVisible(true);
            t.setPersistent(false);
            t.setDespawnDelay(20 * 60 * 30);
            t.setRemoveWhenFarAway(false);
            t.getPersistentDataContainer().set(kCaravana, PersistentDataType.STRING, o.id + "|" + destino.id);
        });
        for (int i = 0; i < 2; i++) {
            TraderLlama l = inicio.getWorld().spawn(inicio.clone().add(rnd.nextDouble() * 2 - 1, 0, rnd.nextDouble() * 2 - 1), TraderLlama.class, ll -> {
                ll.setPersistent(false);
                ll.setRemoveWhenFarAway(false);
                ll.setTamed(true);
                ll.getPersistentDataContainer().set(kCaravana, PersistentDataType.STRING, o.id + "|" + destino.id);
            });
            l.setLeashHolder(c.mercador);
            c.lhamas.add(l);
        }
        p.corpos.vestir(c.mercador, origem, "mercador", rnd.nextInt(8));
        c.distInicial = inicio.distance(centro);
        // ofertas: o que a caravana vende e compra (uma vez cada)
        List<String> cats = new ArrayList<>(List.of("madeira", "pedra", "comida", "couro", "ferro", "ouro"));
        Collections.shuffle(cats, rnd);
        c.ofertas.addAll(cats.subList(0, 4));
        caravanas.put(c.mercador.getUniqueId(), c);
        for (UUID u : destino.membros) {
            Player pl = Bukkit.getPlayer(u);
            if (pl == null) continue;
            pl.sendMessage(Component.text("⚑ Uma caravana de " + origem.nome + " se aproxima de " + destino.nome + " pelo " + rumo(ang) + ". Proteja-a no caminho e negocie quando chegar.", NamedTextColor.AQUA));
            pl.playSound(pl.getLocation(), Sound.EVENT_RAID_HORN, 0.25f, 1.6f);
        }
        return null;
    }

    private static String rumo(double ang) {
        String[] r = {"leste", "sudeste", "sul", "sudoeste", "oeste", "noroeste", "norte", "nordeste"};
        int i = (int) Math.round(ang / (Math.PI / 4));
        return r[Math.floorMod(i, 8)];
    }

    private Location seco(World w, int x, int z) {
        if (!w.isChunkLoaded(x >> 4, z >> 4)) return null;
        int yy = w.getHighestBlockYAt(x, z);
        Material m = w.getBlockAt(x, yy, z).getType();
        if (m == Material.WATER || m == Material.LAVA || m.name().endsWith("LEAVES") || !m.isSolid()) return null;
        return new Location(w, x + 0.5, yy + 1, z + 0.5);
    }

    private void andar(Caravana c, long agora) {
        if (c.mercador == null || !c.mercador.isValid()) {
            if (c.mercador != null && c.mercador.isDead()) return;   // a morte é tratada no evento
            c.remover();
            return;
        }
        Location centro = p.vida.centro(c.destino);
        if (centro == null) { c.remover(); return; }
        Location aqui = c.mercador.getLocation();
        double d = aqui.getWorld().equals(centro.getWorld()) ? aqui.distance(centro) : 9999;
        if (!c.chegou) {
            if (d < 7 || agora - c.inicio > 8 * 60_000L) { chegada(c); return; }
            if (d < c.melhor - 1) { c.melhor = d; c.ultimoProgresso = agora; }
            if (agora - c.ultimoProgresso > 8000) {   // empacou: avança alguns blocos pelo chão
                Location alvo = aqui.clone().add(centro.clone().subtract(aqui).toVector().normalize().multiply(5));
                Location chao = seco(aqui.getWorld(), alvo.getBlockX(), alvo.getBlockZ());
                if (chao != null) { c.mercador.teleport(chao); c.lhamas.forEach(l -> l.teleport(chao)); }
                c.ultimoProgresso = agora;
                c.melhor = Math.min(c.melhor, d);
            }
            boolean atacado = c.bandidosSoltos && c.bandidos.stream().map(Bukkit::getEntity).anyMatch(b -> b != null && b.isValid());
            if (!atacado) c.mercador.getPathfinder().moveTo(centro, 0.55);
            else c.mercador.getPathfinder().moveTo(centro, 0.7);
            if (c.emboscada && !c.bandidosSoltos && d < c.distInicial * 0.7) soltarBandidos(c);
        } else {
            if (d > 8) c.mercador.getPathfinder().moveTo(centro, 0.5);
            if (agora - c.chegouEm > 5 * 60_000L) {
                for (UUID u : c.destino.membros) { Player pl = Bukkit.getPlayer(u); if (pl != null) pl.sendMessage(Component.text("⚑ A caravana de " + c.origem.nome + " partiu.", NamedTextColor.GRAY)); }
                c.remover();
            }
        }
    }

    private void soltarBandidos(Caravana c) {
        c.bandidosSoltos = true;
        Location m = c.mercador.getLocation();
        int n = 2 + Math.min(3, c.destino.nivel);
        for (int i = 0; i < n; i++) {
            double a = rnd.nextDouble() * Math.PI * 2;
            Location l = seco(m.getWorld(), (int) (m.getX() + Math.cos(a) * 12), (int) (m.getZ() + Math.sin(a) * 12));
            if (l == null) continue;
            Class<? extends Mob> tipo = Vindicator.class;   // sem bestas: a besta carregada derrubava clientes 26.3
            Mob b = l.getWorld().spawn(l, tipo, mob -> {
                mob.customName(Component.text("Salteador", NamedTextColor.RED));
                mob.setCustomNameVisible(true);
                mob.setPersistent(false);
                mob.setRemoveWhenFarAway(false);
                mob.getPersistentDataContainer().set(kBandido, PersistentDataType.STRING, c.mercador.getUniqueId().toString());
                if (mob instanceof Raider r) r.setPatrolLeader(false);
            });
            b.setTarget(c.mercador);
            c.bandidos.add(b.getUniqueId());
        }
        for (Player pl : m.getWorld().getPlayers()) {
            if (pl.getLocation().distanceSquared(m) < 96 * 96) {
                pl.sendMessage(Component.text("⚔ Salteadores atacam a caravana de " + c.origem.nome + "! Defenda o mercador.", NamedTextColor.RED));
                pl.playSound(pl.getLocation(), Sound.EVENT_RAID_HORN, 0.6f, 1f);
            }
        }
    }

    private void chegada(Caravana c) {
        c.chegou = true;
        c.chegouEm = System.currentTimeMillis();
        long vivos = c.bandidos.stream().map(Bukkit::getEntity).filter(b -> b != null && b.isValid()).count();
        boolean defendida = c.bandidosSoltos && vivos == 0 && c.bandidosMortos > 0;
        String cat = c.ofertas.get(0);
        int qtd = (int) Math.max(8, Math.round(60 / Mundo.PRECO_BASE.getOrDefault(cat, 1.0)));
        if (defendida) qtd *= 2;
        c.destino.estoque.merge(cat, qtd, Integer::sum);
        p.diplomacia.mudarRep(c.origem, c.destino, defendida ? 10 : 4);
        String msg = "⚑ A caravana de " + c.origem.nome + " chegou a " + c.destino.nome + (defendida ? " sã e salva graças aos defensores" : "") + ": presente de " + qtd + " de " + cat + ".";
        Bukkit.broadcast(Component.text(msg, NamedTextColor.AQUA));
        for (UUID u : c.defensores) {
            Dados.Jogador j = p.armazem.jogadores.get(u);
            if (j == null) continue;
            j.coroas += 20;
            somar(u, "escoltas");
            Player pl = Bukkit.getPlayer(u);
            if (pl != null) pl.sendMessage(Component.text("Escolta cumprida: +20 coroas.", NamedTextColor.GREEN));
        }
        for (UUID u : c.destino.membros) {
            Player pl = Bukkit.getPlayer(u);
            if (pl != null) pl.sendMessage(Component.text("O mercador fica 5 minutos no centro do reino. Clique nele para negociar.", NamedTextColor.GRAY));
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void clique(PlayerInteractEntityEvent e) {
        Entity alvo = e.getRightClicked();
        Entity dono = p.corpos.donoDe(alvo);
        if (dono != null) alvo = dono;
        Caravana c = caravanas.get(alvo.getUniqueId());
        if (c == null) {
            if (alvo.getPersistentDataContainer().has(kCaravana)) e.setCancelled(true);   // lhamas da caravana não abrem baú
            return;
        }
        e.setCancelled(true);
        if (e.getHand() != org.bukkit.inventory.EquipmentSlot.HAND) return;
        abrirNegocio(e.getPlayer(), c);
    }

    private static final class Balcao implements InventoryHolder {
        final Caravana c; final Map<Integer, Object[]> acoes = new HashMap<>(); Inventory inv;
        Balcao(Caravana c) { this.c = c; }
        @Override public Inventory getInventory() { return inv; }
    }

    private static Material icone(String cat) {
        return switch (cat) {
            case "madeira" -> Material.OAK_LOG; case "pedra" -> Material.COBBLESTONE; case "comida" -> Material.BREAD;
            case "couro" -> Material.LEATHER; case "ferro" -> Material.IRON_INGOT; case "ouro" -> Material.GOLD_INGOT;
            default -> Material.EMERALD;
        };
    }

    private void abrirNegocio(Player pl, Caravana c) {
        Dados.Reino meu = p.armazem.reinoDe(pl.getUniqueId());
        if (meu != c.destino) { pl.sendMessage(Component.text("O mercador só negocia com quem é de " + c.destino.nome + ".", NamedTextColor.GRAY)); return; }
        if (!c.chegou) { pl.sendMessage(Component.text("\"Primeiro me leve em segurança até o centro do reino!\"", NamedTextColor.AQUA)); return; }
        Balcao b = new Balcao(c);
        b.inv = Bukkit.createInventory(b, 27, br.reinos.menu.Menus.titulo(br.reinos.menu.Menus.CARAVANA, "Caravana de " + c.origem.nome));
        int slot = 10;
        for (int i = 0; i < c.ofertas.size(); i++) {
            String cat = c.ofertas.get(i);
            double base = Mundo.PRECO_BASE.getOrDefault(cat, 1.0);
            int lote = (int) Math.max(8, Math.round(48 / base));
            boolean vende = i % 2 == 0;   // metade vende para o reino, metade compra do reino
            int preco = (int) Math.max(1, Math.round(base * lote * (vende ? 0.75 : 1.3)));
            boolean usado = c.vendidas.contains(i);
            ItemStack it = new ItemStack(usado ? Material.GRAY_DYE : icone(cat));
            ItemMeta m = it.getItemMeta();
            String nomeEsp = nomeEspecifico(cat);
            m.displayName(Component.text((vende ? "Comprar " : "Vender ") + lote + "x " + nomeEsp, usado ? NamedTextColor.DARK_GRAY : vende ? NamedTextColor.GREEN : NamedTextColor.GOLD));
            m.lore(List.of(
                    Component.text(vende ? "Paga " + preco + " coroas do tesouro (25% abaixo do normal)" : "Recebe " + preco + " coroas no tesouro (30% acima do normal)", NamedTextColor.GRAY),
                    Component.text(vende ? "O estoque do reino recebe " + lote + "x " + nomeEsp : "Sai do estoque do reino (tem " + c.destino.estoque.getOrDefault(cat, 0) + ")", NamedTextColor.GRAY),
                    Component.text(usado ? "Já negociado nesta visita" : "▶ Clique (uma vez por caravana)", usado ? NamedTextColor.DARK_GRAY : NamedTextColor.WHITE)));
            it.setItemMeta(m);
            b.inv.setItem(slot, it);
            b.acoes.put(slot, new Object[]{i, cat, lote, preco, vende});
            slot += 2;
        }
        ItemStack info = new ItemStack(Material.MAP);
        ItemMeta mi = info.getItemMeta();
        mi.displayName(Component.text("Tesouro de " + c.destino.nome + ": " + Diplomacia.fmt(c.destino.tesouro) + " coroas", NamedTextColor.YELLOW));
        info.setItemMeta(mi);
        b.inv.setItem(22, info);
        pl.openInventory(b.inv);
    }

    @EventHandler
    public void cliqueBalcao(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Balcao b)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player pl) || e.getClickedInventory() != e.getInventory()) return;
        Object[] a = b.acoes.get(e.getRawSlot());
        if (a == null) return;
        int i = (int) a[0]; String cat = (String) a[1]; int lote = (int) a[2]; int preco = (int) a[3]; boolean vende = (boolean) a[4];
        Caravana c = b.c;
        if (c.vendidas.contains(i) || !caravanas.containsValue(c)) return;
        Dados.Reino r = c.destino;
        if (vende) {
            if (r.tesouro < preco) { pl.sendMessage(Component.text("O tesouro não tem " + preco + " coroas.", NamedTextColor.RED)); return; }
            r.tesouro -= preco;
            r.estoque.merge(cat, lote, Integer::sum);
        } else {
            int tem = r.estoque.getOrDefault(cat, 0);
            if (tem < lote) { pl.sendMessage(Component.text("O estoque só tem " + tem + " de " + cat + ".", NamedTextColor.RED)); return; }
            r.estoque.put(cat, tem - lote);
            r.tesouro += preco;
        }
        c.vendidas.add(i);
        p.diplomacia.mudarRep(c.origem, r, 1);
        somar(pl.getUniqueId(), "negocios");
        if(p.aventura!=null)p.aventura.evento(pl,"mercado");
        pl.playSound(pl.getLocation(), Sound.ENTITY_WANDERING_TRADER_YES, 1f, 1f);
        pl.sendMessage(Component.text((vende ? "Comprou " : "Vendeu ") + lote + "x " + nomeEspecifico(cat) + " por " + preco + " coroas.", NamedTextColor.GREEN));
        abrirNegocio(pl, c);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void defesa(EntityDamageByEntityEvent e) {
        String dono = e.getEntity().getPersistentDataContainer().get(kBandido, PersistentDataType.STRING);
        if (dono == null) return;
        Player pl = e.getDamager() instanceof Player x ? x : e.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player x2 ? x2 : null;
        if (pl == null) return;
        Caravana c = caravanas.get(UUID.fromString(dono));
        if (c != null) c.defensores.add(pl.getUniqueId());
    }

    @EventHandler
    public void morte(EntityDeathEvent e) {
        Entity en = e.getEntity();
        if (en.getPersistentDataContainer().has(kBandido)) {
            e.getDrops().clear();
            e.getDrops().add(new ItemStack(Material.EMERALD, 1 + rnd.nextInt(2)));
            Player k = e.getEntity().getKiller();
            if (k != null) somar(k.getUniqueId(), "bandidos");
            String m = en.getPersistentDataContainer().get(kBandido, PersistentDataType.STRING);
            Caravana dela = m == null ? null : caravanas.get(UUID.fromString(m));
            if (dela != null) dela.bandidosMortos++;
            return;
        }
        Caravana c = caravanas.get(en.getUniqueId());
        if (c == null) return;
        e.getDrops().clear();
        Player k = e.getEntity().getKiller();
        caravanas.remove(en.getUniqueId());
        Bukkit.getScheduler().runTaskLater(p, c::remover, 40L);
        if (k == null) {
            Bukkit.broadcast(Component.text("☠ A caravana de " + c.origem.nome + " foi destruída por salteadores a caminho de " + c.destino.nome + ".", NamedTextColor.DARK_RED));
            return;
        }
        Dados.Jogador j = p.armazem.jogador(k.getUniqueId(), k.getName());
        Dados.Reino dele = p.armazem.reinoDe(k.getUniqueId());
        boolean guerra = dele != null && p.diplomacia.relacao(c.origem, dele) == Mundo.Relacao.GUERRA;
        int saque = 60 + rnd.nextInt(91);
        if (guerra) saque = saque * 3 / 2;
        j.coroas += saque;
        e.getDrops().add(new ItemStack(Material.EMERALD, 3 + rnd.nextInt(4)));
        somar(k.getUniqueId(), "saques");
        if (dele != null && !guerra && dele != c.origem) {
            p.diplomacia.mudarRep(c.origem, dele, -25);
            c.origem.rumor(p.armazem.agora(), k.getName() + " de " + dele.nome + " saqueou nossa caravana.");
        }
        Bukkit.broadcast(Component.text("☠ " + k.getName() + (dele != null ? " de " + dele.nome : "") + " saqueou a caravana de " + c.origem.nome + "!" + (guerra ? " (em guerra: sem perda de reputação)" : ""), NamedTextColor.DARK_RED));
        k.sendMessage(Component.text("Saque: +" + saque + " coroas." + (guerra || dele == null ? "" : " " + c.origem.nome + " não vai esquecer (reputação −25)."), NamedTextColor.GOLD));
    }

    public int caravanasAtivas() { return caravanas.size(); }
    public boolean caravanaChegou(Dados.Reino r) { return caravanas.values().stream().anyMatch(c -> c.destino == r && c.chegou); }
    public Entity mercadorDe(Dados.Reino r) { return caravanas.values().stream().filter(c -> c.destino == r).map(c -> (Entity) c.mercador).findFirst().orElse(null); }
    public boolean bandidosSoltos(Dados.Reino r) { return caravanas.values().stream().anyMatch(c -> c.destino == r && c.bandidosSoltos); }
}
