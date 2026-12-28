package br.reinos.colonia;

import br.reinos.ReinosPlugin;
import br.reinos.menu.Menus;
import br.reinos.modelo.Dados;
import br.reinos.modelo.Raca;
import br.reinos.regras.Regras;
import br.reinos.servico.Diplomacia;
import io.papermc.paper.datacomponent.DataComponentTypes;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipInputStream;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/**
 * Piloto da Renaissance A06: consulta e navegação das construções.
 * Não registra, paga, evolui, vincula nem retira. Quem administra continua sendo o atril (MenuHuts).
 */
public final class PainelHuts implements Listener {
    public static final String CHAVE = "interface.painel-huts";
    private static final int FUNDO = 4;
    private static final TextColor OURO = TextColor.color(0xE0B04A);
    private static final TextColor VERDE = TextColor.color(0x6EDC6E);
    private static final TextColor LARANJA = TextColor.color(0xF0A03C);
    private static final int[] FILTROS = {12, 13, 14, 15, 16};

    private static final String FUNDO_LISTA = "\uf808\ue008\uf880\uf820\uf808\uf801";
    private static final String PROVA_NO_PACK = "assets/reinos/items/interface/coroa.json";

    private final ReinosPlugin plugin;
    private final HutsJogo jogo;
    private final boolean arteNoJar;

    public PainelHuts(ReinosPlugin plugin, HutsJogo jogo) {
        this.plugin = plugin;
        this.jogo = jogo;
        this.arteNoJar = temArte();
    }

    private boolean temArte() {
        try (InputStream in = plugin.getResource("REINOS-pack.zip")) {
            if (in == null) return false;
            ZipInputStream zip = new ZipInputStream(in);
            for (var e = zip.getNextEntry(); e != null; e = zip.getNextEntry()) if (e.getName().equals(PROVA_NO_PACK)) return true;
            return false;
        } catch (IOException erro) {
            return false;
        }
    }

    /** Só usa a arte nova se o cliente recebe o pack deste JAR. Senão, itens do jogo e o fundo que já existia. */
    private boolean arte() { return arteNoJar && plugin.servidorPack != null && plugin.servidorPack.renaissance(); }

    private Component tituloLista(String texto) {
        if (!arte()) return Menus.titulo(FUNDO, texto);
        return Component.text(FUNDO_LISTA, NamedTextColor.WHITE).font(Key.key("reinos", "gui"))
            .append(Component.text(texto, OURO).font(Key.key("minecraft", "default")));
    }

    private static final class Tela implements InventoryHolder {
        final Player jogador;
        final Dados.Reino reino;
        final Inventory inventario;
        final Map<Integer, Runnable> acoes = new HashMap<>();
        final boolean arte;
        boolean usada;

        Tela(Player jogador, Dados.Reino reino, Component titulo, boolean arte) {
            this.arte = arte;
            this.jogador = jogador;
            this.reino = reino;
            inventario = Bukkit.createInventory(this, 54, titulo);
        }

        @Override public Inventory getInventory() { return inventario; }

        void item(int slot, String icone, Material material, int quantidade, String nome, TextColor cor, Runnable acao, String... detalhes) {
            ItemStack item = new ItemStack(material, Math.max(1, Math.min(material.getMaxStackSize(), quantidade)));
            item.editMeta(meta -> {
                meta.displayName(Component.text(nome, cor).decoration(TextDecoration.ITALIC, false));
                meta.lore(Arrays.stream(detalhes).map(linha -> Component.text(linha, NamedTextColor.GRAY)
                    .decoration(TextDecoration.ITALIC, false)).toList());
                meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            });
            if (arte) item.setData(DataComponentTypes.ITEM_MODEL, Key.key("reinos", "interface/" + icone));
            inventario.setItem(slot, item);
            if (acao != null) acoes.put(slot, acao);
        }
    }

    public void abrir(Player p) {
        if (!plugin.getConfig().getBoolean(CHAVE, false)) {
            p.sendMessage("O painel de construções está desligado neste servidor. Use o atril.");
            return;
        }
        Dados.Reino r = jogo.reino(p);
        if (r == null) {
            p.sendMessage("Entre em um reino primeiro.");
            return;
        }
        lista(p, r, null, 0);
    }

    @EventHandler public void arrastar(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Tela) e.setCancelled(true);
    }

    @EventHandler public void clicar(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Tela tela)) return;
        // Cancela tudo, inclusive shift, tecla numérica, descarte e o inventário de baixo.
        e.setCancelled(true);
        if (e.getWhoClicked() != tela.jogador || e.getClick() != ClickType.LEFT && e.getClick() != ClickType.RIGHT) return;
        Runnable acao = tela.acoes.get(e.getRawSlot());
        // Cada tela aceita um clique: o segundo, no mesmo tique, não repete a ação.
        if (acao == null || tela.usada) return;
        tela.usada = true;
        Player p = tela.jogador;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!p.isOnline() || p.getOpenInventory().getTopInventory().getHolder() != tela) return;
            if (jogo.reino(p) != tela.reino || !plugin.getConfig().getBoolean(CHAVE, false)) {
                p.closeInventory();
                return;
            }
            plugin.sons.clique(p);
            acao.run();
        });
    }

    /** Sem o plugin os cliques deixam de ser cancelados. Fecha antes para nenhum ícone virar item. */
    @EventHandler public void desligar(PluginDisableEvent e) {
        if (e.getPlugin() == plugin) fechar(Bukkit.getOnlinePlayers());
    }

    public void fechar(Iterable<? extends Player> jogadores) {
        for (Player p : jogadores)
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof Tela) p.closeInventory();
    }

    static String nome(Hut.Tipo tipo) {
        return switch (tipo) {
            case SEDE -> "Sede";
            case RESIDENCIA -> "Residência";
            case LENHADOR -> "Lenhador";
            case ARMAZEM -> "Armazém";
            case CONSTRUTOR -> "Construtor";
        };
    }

    private static String desenho(Hut.Tipo tipo) {
        return switch (tipo) {
            case SEDE -> "sino";
            case RESIDENCIA -> "cama";
            case LENHADOR -> "machado";
            case ARMAZEM -> "bau";
            case CONSTRUTOR -> "tijolo";
        };
    }

    private static Material icone(Hut.Tipo tipo) {
        return switch (tipo) {
            case SEDE -> Material.BELL;
            case RESIDENCIA -> Material.RED_BED;
            case LENHADOR -> Material.IRON_AXE;
            case ARMAZEM -> Material.CHEST;
            case CONSTRUTOR -> Material.BRICKS;
        };
    }

    /** Linha 0 da tela principal: nível, população, tesouro e construções. Telas secundárias não repetem. */
    private void indicadores(Tela t, List<Hut> huts) {
        Dados.Reino r = t.reino;
        t.item(1, "coroa", Material.GOLD_BLOCK, r.nivel, "Nível " + r.nivel + " · " + Regras.nomeNivel(r.nivel), OURO, null,
            "Reino: " + r.nome, "Membros: " + r.membros.size());
        int presentes = plugin.vida.entidades(r, "cidadao").size();
        t.item(3, "povo", Material.PLAYER_HEAD, r.cidadaos(), "População: " + r.cidadaos(), OURO, () -> cidadaos(t.jogador, r, 0),
            "Vagas de cidadão neste nível.", "Na vila agora: " + presentes, "Clique para ver os cidadãos.");
        t.item(5, "moeda", Material.GOLD_NUGGET, 1, "Tesouro: " + Diplomacia.fmt(r.tesouro) + " coroas", OURO, null,
            "Coroas guardadas pelo reino.");
        Map<Hut.Tipo, Integer> total = ResumoHuts.contar(huts);
        List<String> linhas = new ArrayList<>();
        for (Hut.Tipo tipo : Hut.Tipo.values()) linhas.add(nome(tipo) + ": " + total.get(tipo));
        t.item(7, "casa", Material.MAP, huts.size(), "Construções: " + huts.size(), OURO, null, linhas.toArray(String[]::new));
    }

    private ResumoHuts.Situacao situacao(Dados.Reino r, Hut h) {
        int depositos = 0, livres = 0;
        if (h.tipo() == Hut.Tipo.ARMAZEM) {
            var resumo = plugin.estoqueBau.resumo(r, h);
            depositos = resumo.depositos();
            livres = resumo.livres();
        }
        return ResumoHuts.situacao(h, new ResumoHuts.Leitura(depositos, livres,
            plugin.estoqueBau.temBau(r), plugin.vida.racaDo(r) == Raca.TRITAO));
    }

    private static TextColor cor(ResumoHuts.Estado estado) {
        return switch (estado) {
            case EM_ORDEM -> VERDE;
            case PENDENTE -> LARANJA;
            case FORA_DE_ALCANCE -> NamedTextColor.GRAY;
        };
    }

    private void lista(Player p, Dados.Reino r, Hut.Tipo filtro, int pedida) {
        List<Hut> todas = jogo.listar(r), huts = ResumoHuts.filtrar(todas, filtro);
        int pagina = ResumoHuts.ajustarPagina(pedida, huts.size());
        Tela t = new Tela(p, r, tituloLista("Construções · " + (filtro == null ? "Todas" : nome(filtro))), arte());
        indicadores(t, todas);
        t.item(10, "filtro", Material.HOPPER, 1, "Todas", filtro == null ? NamedTextColor.WHITE : OURO,
            filtro == null ? null : () -> lista(p, r, null, 0), filtro == null ? "Filtro atual." : "Clique para mostrar todas.");
        Map<Hut.Tipo, Integer> total = ResumoHuts.contar(todas);
        for (Hut.Tipo tipo : Hut.Tipo.values()) {
            boolean atual = tipo == filtro;
            t.item(FILTROS[tipo.ordinal()], desenho(tipo), icone(tipo), 1, nome(tipo) + ": " + total.get(tipo),
                atual ? NamedTextColor.WHITE : OURO, atual ? null : () -> lista(p, r, tipo, 0),
                atual ? "Filtro atual." : "Clique para filtrar.");
        }
        int slot = 18;
        for (Hut h : ResumoHuts.pagina(huts, pagina)) {
            ResumoHuts.Situacao s = situacao(r, h);
            t.item(slot++, desenho(h.tipo()), icone(h.tipo()), h.nivel(), nome(h.tipo()) + " · Nível " + h.nivel(), cor(s.estado()),
                () -> detalhe(p, r, h.id(), filtro, pagina), s.texto(), "Clique para ver.");
        }
        if (huts.isEmpty()) t.item(31, "perg", Material.PAPER, 1, "Nenhuma construção aqui", NamedTextColor.WHITE, null,
            "O soberano registra uma clicando", "num atril vazio com a mão vazia.");
        t.item(46, "barril", Material.BARREL, 1, "Estoque do reino", OURO, () -> plugin.menuHuts.estoque(p, r, null),
            "Abre a tela de estoque atual.");
        if (pagina > 0) t.item(48, "voltar", Material.ARROW, 1, "Página anterior", NamedTextColor.WHITE, () -> lista(p, r, filtro, pagina - 1));
        t.item(49, "relogio", Material.CLOCK, 1, "Página " + (pagina + 1) + " de " + ResumoHuts.paginas(huts.size()), OURO,
            () -> lista(p, r, filtro, pagina), "Clique para atualizar.");
        if (pagina + 1 < ResumoHuts.paginas(huts.size()))
            t.item(50, "prox", Material.ARROW, 1, "Próxima página", NamedTextColor.WHITE, () -> lista(p, r, filtro, pagina + 1));
        t.item(53, "fechar", Material.BARRIER, 1, "Fechar", NamedTextColor.RED, p::closeInventory);
        p.openInventory(t.inventario);
    }

    /** Benefício seguinte, exigências e custo, sempre lidos do contrato. Aqui nada é cobrado. */
    private static void melhoria(Tela t, Hut h, ProgressoHut.Melhoria m) {
        List<String> faltas = ResumoHuts.faltas(m);
        boolean nivel = m.nivelReinoAtual() >= m.nivelReinoMinimo(), custo = m.madeiraDisponivel() >= m.custo();
        t.item(24, "estrela", Material.EXPERIENCE_BOTTLE, m.beneficios().nivel(), "No nível " + m.beneficios().nivel(), OURO, null,
            ResumoHuts.beneficio(h.tipo(), m.beneficios()));
        t.item(29, "coroa", Material.GOLD_BLOCK, m.nivelReinoMinimo(), "Exige reino no nível " + m.nivelReinoMinimo(),
            nivel ? VERDE : LARANJA, null, "Seu reino: nível " + m.nivelReinoAtual());
        t.item(31, "madeira", Material.OAK_LOG, m.custo(), "Custa " + m.custo() + " de " + m.categoriaCusto(),
            custo ? VERDE : LARANJA, null, "No estoque: " + m.madeiraDisponivel());
        t.item(33, m.disponivel() ? "ok" : "cadeado", m.disponivel() ? Material.LIME_CONCRETE : Material.ORANGE_CONCRETE, 1,
            m.disponivel() ? "Pronta para melhorar" : "Ainda não pode melhorar", m.disponivel() ? VERDE : LARANJA, null,
            m.disponivel() ? new String[]{"O soberano confirma no atril."} : faltas.toArray(String[]::new));
    }

    private void detalhe(Player p, Dados.Reino r, String id, Hut.Tipo filtro, int pagina) {
        // Busca de novo: outra pessoa pode ter mudado ou apagado a construção.
        List<Hut> todas = jogo.listar(r);
        Hut h = todas.stream().filter(x -> x.id().equals(id)).findFirst().orElse(null);
        if (h == null) {
            p.sendMessage("Essa construção não existe mais.");
            lista(p, r, filtro, pagina);
            return;
        }
        ResumoHuts.Situacao s = situacao(r, h);
        ProgressoHut g = jogo.progresso(r, h);
        // Tela secundária: baú comum do pack, sem fundo próprio, molduras ou indicadores.
        Tela t = new Tela(p, r, Component.text(nome(h.tipo()) + " · Nível " + g.atual().nivel()), arte());
        t.item(13, desenho(h.tipo()), icone(h.tipo()), h.nivel(), nome(h.tipo()) + " · Nível " + h.nivel() + " de 5", OURO, null,
            (h.area().maxX() - h.area().minX() + 1) + " × " + (h.area().maxZ() - h.area().minZ() + 1) + " blocos de terreno");
        t.item(20, "perg", Material.PAPER, 1, "Agora", OURO, null, ResumoHuts.beneficio(h.tipo(), g.atual()));
        if (h.tipo() == Hut.Tipo.ARMAZEM) {
            t.item(22, "barril", Material.BARREL, 1, "Espaços livres: " + g.vagasLivres() + " de " + g.vagasFisicas(), OURO, null,
                "Baús ao alcance: " + g.recipientesAcessiveis(), "Anexos: " + g.anexosVinculados() + " de " + g.atual().limiteAnexos());
        }
        g.proxima().ifPresentOrElse(m -> melhoria(t, h, m), () ->
            t.item(24, "estrela", Material.NETHER_STAR, 1, "Nível máximo", VERDE, null, "Não há outra melhoria."));
        t.item(38, "povo", Material.PLAYER_HEAD, h.trabalhadores().size(), "Equipe: " + h.trabalhadores().size(), OURO, null,
            h.trabalhadores().isEmpty() ? "Ninguém vinculado." : "Cidadãos: " + String.join(", ", nomes(r, h.trabalhadores())));
        t.item(40, switch (s.estado()) {
            case EM_ORDEM -> "ok";
            case PENDENTE -> "alerta";
            case FORA_DE_ALCANCE -> "olho";
        }, switch (s.estado()) {
            case EM_ORDEM -> Material.LIME_DYE;
            case PENDENTE -> Material.ORANGE_DYE;
            case FORA_DE_ALCANCE -> Material.GRAY_DYE;
        }, 1, s.texto(), cor(s.estado()), () -> detalhe(p, r, id, filtro, pagina), "Clique para atualizar.");
        t.item(42, "atril", Material.LECTERN, 1, "Atril em " + h.x() + ", " + h.y() + ", " + h.z(), OURO, null,
            "Administre a construção por ele.");
        t.item(45, "voltar", Material.ARROW, 1, "Voltar", NamedTextColor.WHITE, () -> lista(p, r, filtro, pagina));
        if (h.tipo() == Hut.Tipo.RESIDENCIA) t.item(49, "cama", Material.RED_BED, 1, "Camas e moradores", OURO, () -> residencias(p, r), "Situação das moradias do reino.");
        t.item(53, "fechar", Material.BARRIER, 1, "Fechar", NamedTextColor.RED, p::closeInventory);
        p.openInventory(t.inventario);
    }

    /** Cidadãos presentes, pelo índice que identifica cada um. */
    private Map<Integer, Entity> presentes(Dados.Reino r) {
        Map<Integer, Entity> m = new TreeMap<>();
        for (Entity e : plugin.vida.entidades(r, "cidadao")) {
            int i = e.getPersistentDataContainer().getOrDefault(plugin.vida.kIndice, PersistentDataType.INTEGER, -1);
            if (i >= 0) m.putIfAbsent(i, e);
        }
        return m;
    }

    /** Primeiro nome, como aparece sobre a cabeça. Quem está longe fica com o número. */
    private static String nome(Entity e, int indice) {
        if (e == null || e.customName() == null) return "Cidadão #" + indice;
        String texto = PlainTextComponentSerializer.plainText().serialize(e.customName()).split(" · ")[0].replace("❗", "").trim();
        return texto.isEmpty() ? "Cidadão #" + indice : texto;
    }

    private List<String> nomes(Dados.Reino r, List<Integer> indices) {
        Map<Integer, Entity> vivos = presentes(r);
        return indices.stream().map(i -> nome(vivos.get(i), i)).toList();
    }

    private static Regras.Profissao oficio(String gravado) {
        for (Regras.Profissao p : Regras.Profissao.values()) if (p.name().equalsIgnoreCase(gravado)) return p;
        return null;
    }

    private static String desenho(Regras.Profissao p) {
        return p == null ? "povo" : switch (p) {
            case LENHADOR -> "machado";
            case COLETOR -> "esmeralda";
            case FAZENDEIRO -> "pao";
            case CACADOR -> "couro";
            case MINERADOR -> "pedra";
            case FERREIRO -> "ferro";
            case GUARDA -> "escudo";
        };
    }

    private static Material icone(Regras.Profissao p) {
        return p == null ? Material.PLAYER_HEAD : switch (p) {
            case LENHADOR -> Material.IRON_AXE;
            case COLETOR -> Material.SWEET_BERRIES;
            case FAZENDEIRO -> Material.IRON_HOE;
            case CACADOR -> Material.BOW;
            case MINERADOR -> Material.IRON_PICKAXE;
            case FERREIRO -> Material.ANVIL;
            case GUARDA -> Material.SHIELD;
        };
    }

    private void cidadaos(Player p, Dados.Reino r, int pedida) {
        Map<Integer, Entity> vivos = presentes(r);
        List<Hut> huts = jogo.listar(r);
        List<Integer> indices = List.copyOf(vivos.keySet());
        int pagina = ResumoHuts.ajustarPagina(pedida, indices.size()), inicio = pagina * ResumoHuts.POR_PAGINA;
        Tela t = new Tela(p, r, Component.text("Cidadãos · " + r.nome), arte());
        t.item(4, "povo", Material.PLAYER_HEAD, vivos.size(), "Na vila agora: " + vivos.size(), OURO, null,
            "Vagas neste nível: " + r.cidadaos(), "Quem está longe não aparece aqui.");
        int slot = 9;
        for (int i : indices.subList(inicio, Math.min(indices.size(), inicio + ResumoHuts.POR_PAGINA))) {
            Entity e = vivos.get(i);
            Regras.Profissao of = oficio(plugin.vida.profissao(e));
            Hut posto = huts.stream().filter(h -> h.trabalhadores().contains(i)).findFirst().orElse(null);
            t.item(slot++, desenho(of), icone(of), 1, nome(e, i), VERDE,
                posto == null ? null : () -> detalhe(p, r, posto.id(), null, 0),
                "Ofício: " + (of == null ? "nenhum" : of.nome()),
                posto == null ? "Sem posto fixo" : "Posto: " + nome(posto.tipo()) + " · Nível " + posto.nivel(),
                posto == null ? "Número " + i : "Número " + i + ". Clique para ver o posto.");
        }
        if (vivos.isEmpty()) t.item(22, "perg", Material.PAPER, 1, "Nenhum cidadão por perto", NamedTextColor.WHITE, null,
            "Veja as moradias ou volte à vila.");
        t.item(45, "voltar", Material.ARROW, 1, "Voltar", NamedTextColor.WHITE, () -> lista(p, r, null, 0));
        t.item(47, "cama", Material.RED_BED, 1, "Residências", OURO, () -> residencias(p, r), "Camas, limite e o que falta.");
        if (pagina > 0) t.item(48, "voltar", Material.ARROW, 1, "Página anterior", NamedTextColor.WHITE, () -> cidadaos(p, r, pagina - 1));
        t.item(49, "relogio", Material.CLOCK, 1, "Página " + (pagina + 1) + " de " + ResumoHuts.paginas(indices.size()), OURO,
            () -> cidadaos(p, r, pagina), "Clique para atualizar.");
        if (pagina + 1 < ResumoHuts.paginas(indices.size()))
            t.item(50, "prox", Material.ARROW, 1, "Próxima página", NamedTextColor.WHITE, () -> cidadaos(p, r, pagina + 1));
        t.item(53, "fechar", Material.BARRIER, 1, "Fechar", NamedTextColor.RED, p::closeInventory);
        p.openInventory(t.inventario);
    }

    /** Lê a mesma vistoria de /reino moradia. */
    private void residencias(Player p, Dados.Reino r) {
        var m = plugin.evolucao.resumoMoradias(r);
        int moradores = presentes(r).size();
        List<Hut> registros = ResumoHuts.filtrar(jogo.listar(r), Hut.Tipo.RESIDENCIA);
        Tela t = new Tela(p, r, Component.text("Residências · " + r.nome), arte());
        t.item(11, "cama", Material.RED_BED, m.camas(), "Camas prontas: " + m.camas(), m.camas() > moradores ? VERDE : LARANJA, null,
            "Moradias aprovadas: " + m.residencias(), "Cada cama abriga um cidadão.");
        t.item(13, "povo", Material.PLAYER_HEAD, moradores, "Moradores: " + moradores + " de " + r.cidadaos(), OURO, null,
            "Limite do nível " + r.nivel + ": " + r.cidadaos(), ResumoHuts.proximoPasso(moradores, m.camas(), r.cidadaos()));
        t.item(15, "casa", Material.LECTERN, registros.size(), "Residências registradas: " + registros.size(), OURO,
            registros.isEmpty() ? null : () -> lista(p, r, Hut.Tipo.RESIDENCIA, 0),
            registros.isEmpty() ? "Nenhuma com atril." : "Clique para ver os níveis.");
        int slot = 28;
        for (var falha : new TreeMap<>(m.recusadas()).entrySet()) {
            if (falha.getValue() <= 0 || slot > 35) continue;
            ResumoHuts.Recusa x = ResumoHuts.recusa(falha.getKey());
            t.item(slot++, "alerta", Material.ORANGE_DYE, falha.getValue(), x.problema() + ": " + falha.getValue(), LARANJA, null, x.conserto());
        }
        if (slot == 28) t.item(31, m.camas() > 0 ? "ok" : "perg", m.camas() > 0 ? Material.LIME_DYE : Material.PAPER, 1,
            m.camas() > 0 ? "Nenhuma cama recusada" : "Nenhuma cama encontrada", m.camas() > 0 ? VERDE : NamedTextColor.WHITE, null,
            m.camas() > 0 ? "Todas as camas vistas servem." : "Ponha uma cama num cômodo com teto, piso e porta.");
        t.item(45, "voltar", Material.ARROW, 1, "Voltar", NamedTextColor.WHITE, () -> cidadaos(p, r, 0));
        t.item(49, "relogio", Material.CLOCK, 1, m.examinando() ? "Vistoria em andamento" : "Atualizar", OURO, () -> residencias(p, r),
            m.examinando() ? "Mostrando a leitura anterior." : "A vistoria se refaz a cada 15 segundos.");
        t.item(53, "fechar", Material.BARRIER, 1, "Fechar", NamedTextColor.RED, p::closeInventory);
        p.openInventory(t.inventario);
    }
}
