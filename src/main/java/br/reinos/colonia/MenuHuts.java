package br.reinos.colonia;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import br.reinos.regras.Regras;
import br.reinos.servico.BarraAcao;
import br.reinos.servico.EstoqueBau;
import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Lectern;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;

/** Painéis vanilla por jogador. Só as seleções de blocos sobrevivem ao fechamento do menu. */
public final class MenuHuts implements Listener {
    private final ReinosPlugin plugin;
    private final HutsJogo jogo;
    private final Map<UUID, Selecao> selecoes = new HashMap<>();
    private final Map<UUID, Previa> previas = new HashMap<>();

    private record Previa(Dados.Reino reino, Block atril, Hut.Tipo tipo, Area area) {}

    private enum Etapa { BAU_PRINCIPAL, ATRIL, DEPOSITO, CANTOS }
    private record Selecao(Dados.Reino reino, Etapa etapa, Block atril, Hut.Tipo tipo, Block canto, Hut hut, String categoria) {}

    public MenuHuts(ReinosPlugin plugin, HutsJogo jogo) {
        this.plugin = plugin;
        this.jogo = jogo;
    }

    private static final class Tela implements InventoryHolder {
        final Player jogador;
        final Dados.Reino reino;
        final Inventory inventario;
        final Map<Integer, Runnable> acoes = new HashMap<>();

        Tela(Player jogador, Dados.Reino reino, String titulo, int linhas) {
            this.jogador = jogador;
            this.reino = reino;
            inventario = Bukkit.createInventory(this, linhas * 9, Component.text(titulo, NamedTextColor.DARK_GREEN));
        }

        @Override public Inventory getInventory() { return inventario; }

        void botao(int slot, Material material, String nome, Runnable acao, String... detalhes) {
            ItemStack item = new ItemStack(material);
            item.editMeta(meta -> {
                meta.displayName(Component.text(nome, NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false));
                meta.lore(Arrays.stream(detalhes).map(linha -> Component.text(linha, NamedTextColor.GRAY)
                    .decoration(TextDecoration.ITALIC, false)).toList());
            });
            inventario.setItem(slot, item);
            if (acao != null) acoes.put(slot, acao);
        }

        void abrir() { jogador.openInventory(inventario); }
    }

    @EventHandler public void arrastar(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Tela) e.setCancelled(true);
    }

    @EventHandler public void clicar(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Tela tela)) return;
        e.setCancelled(true);
        if (e.getWhoClicked() != tela.jogador || e.getClick() != ClickType.LEFT && e.getClick() != ClickType.RIGHT) return;
        Runnable acao = tela.acoes.get(e.getRawSlot());
        if (acao == null) return;
        Player p = tela.jogador;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!p.isOnline() || p.getOpenInventory().getTopInventory().getHolder() != tela) return;
            if (jogo.reino(p) != tela.reino) { p.closeInventory(); return; }
            try { acao.run(); }
            catch (IllegalArgumentException | IllegalStateException erro) { avisar(p, erro.getMessage()); }
        });
    }

    private void avisar(Player p, String texto) {
        p.sendMessage(Component.text(texto, NamedTextColor.YELLOW));
        BarraAcao.enviar(p, Component.text(texto, NamedTextColor.YELLOW));
    }

    @EventHandler public void sair(PlayerQuitEvent e) {
        previas.remove(e.getPlayer().getUniqueId());
        selecoes.remove(e.getPlayer().getUniqueId());
        jogo.sair(e.getPlayer());
    }

    @EventHandler public void trocarMundo(PlayerChangedWorldEvent e) {
        previas.remove(e.getPlayer().getUniqueId());
        selecoes.remove(e.getPlayer().getUniqueId());
        jogo.sair(e.getPlayer());
    }

    private void selecionar(Player p, Selecao s, String instrucao) {
        jogo.exigirDono(p, s.reino);
        previas.remove(p.getUniqueId());
        p.closeInventory();
        selecoes.put(p.getUniqueId(), s);
        avisar(p, instrucao);
        p.sendMessage("Use a mão vazia. Agache para cancelar.");
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (selecoes.get(p.getUniqueId()) == s) {
                selecoes.remove(p.getUniqueId());
                avisar(p, "Seleção expirada. Volte ao atril.");
            }
        }, 2400L);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void colocar(BlockPlaceEvent e) {
        Block b = e.getBlockPlaced();
        if (b.getType() != Material.LECTERN) return;
        Player p = e.getPlayer();
        Dados.Reino r = jogo.reino(p);
        if (r != null && p.getUniqueId().equals(r.dono)
            && plugin.reinos.reinoEm(b.getWorld().getName(), b.getX(), b.getZ()) == r)
            BarraAcao.enviar(p, Component.text("Clique com a mão vazia para abrir Construções", NamedTextColor.GOLD));
    }

    @EventHandler(ignoreCancelled = true)
    public void cancelar(PlayerToggleSneakEvent e) {
        if (!e.isSneaking()) return;
        UUID id = e.getPlayer().getUniqueId();
        Previa previa = previas.remove(id);
        if (selecoes.remove(id) != null || previa != null) avisar(e.getPlayer(), "Seleção cancelada.");
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void interagir(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND) return;
        Block b = e.getClickedBlock();
        Player p = e.getPlayer();
        if (b == null || p.getGameMode() == GameMode.SPECTATOR) return;
        Selecao s = selecoes.get(p.getUniqueId());
        if (s != null && !e.hasItem()) {
            e.setCancelled(true);
            selecoes.remove(p.getUniqueId());
            if (p.isSneaking()) { avisar(p, "Seleção cancelada."); return; }
            try {
                jogo.exigirDono(p, s.reino);
                if (s.etapa == Etapa.BAU_PRINCIPAL) {
                    plugin.estoqueBau.definir(p, s.reino, b);
                } else if (s.etapa == Etapa.ATRIL) {
                    if (b.getType() != Material.LECTERN) throw new IllegalArgumentException("Use um atril para identificar a sala.");
                    criarArmazem(p, s.reino, b);
                } else if (s.etapa == Etapa.DEPOSITO) {
                    Hut nova = jogo.vincular(p, s.reino, s.hut, b, s.categoria);
                    avisar(p, "Depósito vinculado.");
                    painel(p, s.reino, nova);
                } else if (s.canto == null) {
                    selecionar(p, new Selecao(s.reino, Etapa.CANTOS, s.atril, s.tipo, b, null, null), "Agora clique no canto oposto do chão.");
                } else {
                    Area area = Area.entre(s.canto.getX(), Math.min(b.getY(), s.canto.getY()), s.canto.getZ(),
                        b.getX(), Math.max(b.getY(), s.canto.getY()) + 15, b.getZ());
                    confirmar(p, s.reino, s.atril, s.tipo, area);
                }
            } catch (IllegalArgumentException | IllegalStateException erro) { avisar(p, erro.getMessage()); }
            return;
        }
        if (!(b.getBlockData() instanceof Lectern atril) || atril.hasBook()) return;
        Dados.Reino r = jogo.reino(p);
        if (r == null) return;
        Hut h = jogo.achar(b);
        Previa previa = previas.remove(p.getUniqueId());
        if (h != null && h.reinoId().equals(r.id)) {
            e.setCancelled(true);
            painel(p, r, h);
        } else if (h == null && !e.hasItem() && p.getUniqueId().equals(r.dono)
            && plugin.reinos.reinoEm(b.getWorld().getName(), b.getX(), b.getZ()) == r) {
            e.setCancelled(true);
            if (previa != null && previa.reino == r && previa.atril.equals(b))
                confirmar(p, r, b, previa.tipo, previa.area);
            else {
                Hut.Tipo marcado = MarcadoresHuts.tipo(b);
                if (marcado == null) tipos(p, r, b);
                else confirmar(p, r, b, marcado, areaInicial(b, marcado));
            }
        }
    }

    private static String nome(Hut.Tipo tipo) {
        return switch (tipo) {
            case SEDE -> "Sede";
            case RESIDENCIA -> "Residência";
            case LENHADOR -> "Lenhador";
            case ARMAZEM -> "Armazém";
            case CONSTRUTOR -> "Construtor";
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

    private static Area areaInicial(Block b, Hut.Tipo tipo) {
        int raio = tipo == Hut.Tipo.LENHADOR ? 10 : 4;
        return Area.entre(b.getX() - raio, b.getY() - 1, b.getZ() - raio,
            b.getX() + raio, b.getY() + 14, b.getZ() + raio);
    }

    private void tipos(Player p, Dados.Reino r, Block b) {
        Tela t = new Tela(p, r, "Registrar construção", 3);
        int slot = 11;
        for (Hut.Tipo tipo : Hut.Tipo.values()) {
            Area area = areaInicial(b, tipo);
            String dica = switch (tipo) {
                case LENHADOR -> "Inclua árvores naturais no terreno.";
                case ARMAZEM -> "Autorize baús e barris para o reino.";
                case SEDE -> "Registre o centro do reino.";
                case RESIDENCIA -> "Registre uma moradia existente.";
                case CONSTRUTOR -> "Registre a oficina de construção.";
            };
            if (tipo == Hut.Tipo.ARMAZEM)
                t.botao(slot++, Material.CHEST, "Estoque e armazém", () -> estoque(p, r, b), "Escolha um baú ou uma área.");
            else t.botao(slot++, icone(tipo), nome(tipo), () -> confirmar(p, r, b, tipo, area), dica, "Clique para conferir a área.");
        }
        t.botao(18, Material.WRITTEN_BOOK, "Crônicas do Reino", () -> jogo.cronicas(p));
        t.botao(22, Material.MAP, "Construções do reino", () -> lista(p, r, 0));
        t.botao(26, Material.BARRIER, "Cancelar", p::closeInventory);
        t.abrir();
    }

    public void estoque(Player p, Dados.Reino r, Block alvo) {
        boolean dono = p.getUniqueId().equals(r.dono);
        Tela t = new Tela(p, r, "Estoque do reino", 4);
        Map<String, Integer> fisico = plugin.estoqueBau.conteudoBau(r);
        int slot = 9;
        for (String cat : new TreeSet<>(Regras.ITEM_DA_CATEGORIA.keySet())) {
            int itens = fisico.getOrDefault(cat, 0), saldo = r.estoque.getOrDefault(cat, 0);
            t.botao(slot++, EstoqueBau.materialDaCategoria(cat), (itens + saldo) + " • " + cat, null,
                "Nos depósitos acessíveis: " + itens, "Pendente: " + saldo);
        }
        if (dono) {
            t.botao(20, Material.BARREL, "Usar um baú", () ->
                selecionar(p, new Selecao(r, Etapa.BAU_PRINCIPAL, null, null, null, null, null),
                    "Clique no baú ou barril principal do reino."), "Substitui o baú principal.", "Aceita baú duplo ou barril.");
            t.botao(24, Material.LECTERN, "Criar armazém", () -> criarArmazem(p, r, alvo),
                "Marque a área da sala pelo atril.", "Escolha quais baús e barris entram.");
        }
        t.botao(22, Material.MAP, "Construções do reino", () -> lista(p, r, 0),
            "Armazéns: " + jogo.armazens(r).size());
        t.botao(31, Material.BARRIER, "Fechar", p::closeInventory);
        t.abrir();
    }

    public void criarArmazem(Player p, Dados.Reino r, Block b) {
        if (!p.getUniqueId().equals(r.dono)) { avisar(p, "Só o soberano pode criar armazéns."); return; }
        if (b == null || !(b.getBlockData() instanceof Lectern atril) || atril.hasBook()) {
            selecionar(p, new Selecao(r, Etapa.ATRIL, null, null, null, null, null), "Clique no atril vazio da sala.");
            return;
        }
        Hut h = jogo.achar(b);
        if (h != null) {
            if (h.tipo() == Hut.Tipo.ARMAZEM && h.reinoId().equals(r.id)) painel(p, r, h);
            else avisar(p, "Esse atril já identifica outra construção.");
            return;
        }
        confirmar(p, r, b, Hut.Tipo.ARMAZEM, Area.entre(b.getX() - 4, b.getY() - 1, b.getZ() - 4,
            b.getX() + 4, b.getY() + 14, b.getZ() + 4));
    }

    private String dimensoes(Area a) {
        return (a.maxX() - a.minX() + 1) + " × " + (a.maxZ() - a.minZ() + 1) + " blocos de terreno";
    }

    /** Contorno privado e temporário, sem modificar blocos ou buscar chunks. */
    private void verArea(Player p, Dados.Reino r, Block b, Hut.Tipo tipo, Area area) {
        p.closeInventory();
        UUID id = p.getUniqueId();
        Previa previa = new Previa(r, b, tipo, area);
        previas.put(id, previa);
        avisar(p, "Clique no mesmo atril para voltar. Agache para cancelar.");
        for (int t = 0; t < 160; t += 10) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (previas.get(id) != previa || jogo.reino(p) != r || !p.getWorld().equals(b.getWorld())) return;
                int largura = area.maxX() - area.minX() + 1;
                int fundo = area.maxZ() - area.minZ() + 1;
                double y = b.getY() + 0.25;
                int passos = Math.min(32, Math.max(largura, fundo));
                for (int i = 0; i <= passos; i++) {
                    double x = area.minX() + (double)i * largura / passos;
                    double z = area.minZ() + (double)i * fundo / passos;
                    p.spawnParticle(Particle.END_ROD, x, y, area.minZ(), 1, 0, 0, 0, 0);
                    p.spawnParticle(Particle.END_ROD, x, y, area.maxZ() + 1, 1, 0, 0, 0, 0);
                    p.spawnParticle(Particle.END_ROD, area.minX(), y, z, 1, 0, 0, 0, 0);
                    p.spawnParticle(Particle.END_ROD, area.maxX() + 1, y, z, 1, 0, 0, 0, 0);
                }
            }, t);
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (previas.get(id) == previa) previas.remove(id);
        }, 1200L);
    }

    private void confirmar(Player p, Dados.Reino r, Block b, Hut.Tipo tipo, Area a) {
        Tela t = new Tela(p, r, nome(tipo) + " • Área", 3);
        t.botao(11, Material.LIME_CONCRETE, "Confirmar construção", () -> {
            Hut h = jogo.registrar(p, r, b, tipo, a);
            avisar(p, "Construção registrada no atril.");
            painel(p, r, h);
        }, dimensoes(a), "De " + a.minX() + ", " + a.minY() + ", " + a.minZ(),
            "Até " + a.maxX() + ", " + a.maxY() + ", " + a.maxZ(), "Preserva os blocos existentes.");
        t.botao(13, Material.SPYGLASS, "Ver limites no terreno", () -> verArea(p, r, b, tipo, a),
            "O contorno brilha por 8 segundos.", "Volte ao atril em até 1 minuto.");
        t.botao(15, Material.GOLDEN_SHOVEL, "Marcar dois cantos", () ->
            selecionar(p, new Selecao(r, Etapa.CANTOS, b, tipo, null, null, null), "Clique no primeiro canto do chão."),
            "Clique no chão com a mão vazia.", "Inclua o atril. Limite de 64 × 64.");
        t.botao(22, Material.ARROW, "Voltar", () -> tipos(p, r, b));
        t.abrir();
    }

    private void painel(Player p, Dados.Reino r, Hut h) {
        boolean dono = p.getUniqueId().equals(r.dono);
        Tela t = new Tela(p, r, nome(h.tipo()) + " • Nível " + h.nivel() + "/5", 4);
        int madeira = plugin.estoqueBau.totalDisponivel(r, "madeira");
        int producao = plugin.trabalho.feito.getOrDefault(r.id, Map.of()).getOrDefault("madeira", 0);
        t.botao(10, icone(h.tipo()), nome(h.tipo()), () -> {
            if (!p.getWorld().getName().equals(h.mundo()) || !p.getWorld().isChunkLoaded(h.x() >> 4, h.z() >> 4))
                throw new IllegalArgumentException("Aproxime-se da construção para ver o contorno.");
            verArea(p, r, p.getWorld().getBlockAt(h.x(), h.y(), h.z()), h.tipo(), h.area());
        }, "Clique para ver os limites.", dimensoes(h.area()),
            "Atril em " + h.x() + ", " + h.y() + ", " + h.z(), h.id());
        t.botao(12, Material.PLAYER_HEAD, "Equipe • " + h.trabalhadores().size(), () -> equipe(p, r, h, 0),
            dono ? "Escolha quem trabalha aqui." : "Consultar cidadãos vinculados.");
        t.botao(14, Material.OAK_LOG, "Madeira do reino", null, "Disponível no estoque: " + madeira,
            "Entregue no ciclo: " + producao);
        if (h.nivel() < 5) {
            t.botao(16, Material.ANVIL, "Melhorar para nível " + (h.nivel() + 1), dono ? () -> melhoria(p, r, h) : null,
                "Reino de nível " + (h.nivel() + 1) + " ou maior", "Custo: " + (16 * h.nivel()) + " madeiras",
                dono ? "Clique para revisar." : "Apenas o soberano pode melhorar.");
        } else t.botao(16, Material.NETHER_STAR, "Nível máximo", null);
        String aviso = "Sem pendências de cadastro";
        if (h.tipo() == Hut.Tipo.ARMAZEM) {
            var resumo = plugin.estoqueBau.resumo(r, h);
            if (resumo.depositos() == 0) aviso = "Nenhum depósito acessível";
            else if (resumo.livres() == 0) aviso = "Sem espaços vazios";
            t.botao(21, Material.CHEST, (dono ? "Vincular baú" : "Depósitos") + " • " + resumo.depositos(),
                dono ? () -> categorias(p, r, h) : null, "Espaços vazios: " + resumo.livres() + " de " + resumo.slots(),
                dono ? "Clique para vincular ou mudar a categoria." : "Só o soberano altera os vínculos.");
        } else if (h.tipo() == Hut.Tipo.LENHADOR) {
            if (plugin.vida.racaDo(r) == br.reinos.modelo.Raca.TRITAO) aviso = "Tritões mantêm os ofícios aquáticos";
            else if (h.trabalhadores().isEmpty()) aviso = "Escolha um cidadão na equipe";
            else if (!plugin.estoqueBau.temBau(r)) aviso = "Falta um depósito no reino";
        }
        t.botao(23, aviso.startsWith("Sem pendências") ? Material.LIME_DYE : Material.ORANGE_DYE, aviso,
            () -> painel(p, r, jogo.listar(r).stream().filter(atual -> atual.id().equals(h.id())).findFirst()
                .orElseThrow(() -> new IllegalStateException("Essa construção não existe mais."))),
            "Clique para atualizar.");
        if (dono) t.botao(25, Material.RED_DYE, "Apagar construção", () -> apagar(p, r, h),
            "Libera a área, a equipe e os baús.", "Os blocos e itens ficam no lugar.");
        t.botao(27, Material.WRITTEN_BOOK, "Crônicas do Reino", () -> jogo.cronicas(p));
        t.botao(31, Material.MAP, "Construções do reino", () -> lista(p, r, 0));
        t.botao(35, Material.BARRIER, "Fechar", p::closeInventory);
        t.abrir();
    }

    private void melhoria(Player p, Dados.Reino r, Hut h) {
        Tela t = new Tela(p, r, "Confirmar melhoria", 3);
        t.botao(11, Material.LIME_CONCRETE, "Pagar " + (16 * h.nivel()) + " madeiras",
            () -> painel(p, r, jogo.melhorar(p, r, h)), nome(h.tipo()) + " • Nível " + (h.nivel() + 1));
        t.botao(15, Material.RED_CONCRETE, "Cancelar", () -> painel(p, r, h));
        t.abrir();
    }

    private void apagar(Player p, Dados.Reino r, Hut h) {
        Tela t = new Tela(p, r, "Apagar " + nome(h.tipo()) + "?", 3);
        t.botao(11, Material.RED_CONCRETE, "Sim, apagar", () -> {
            jogo.apagar(p, r, h);
            avisar(p, "Construção apagada.");
            lista(p, r, 0);
        }, "Atril em " + h.x() + ", " + h.y() + ", " + h.z(), "Os blocos e itens ficam no lugar.",
            "O nível " + h.nivel() + " e a madeira paga não voltam.");
        t.botao(15, Material.ARROW, "Voltar", () -> painel(p, r, h));
        t.abrir();
    }

    private void categorias(Player p, Dados.Reino r, Hut h) {
        Tela t = new Tela(p, r, "Vincular depósito", 3);
        int slot = 9;
        List<String> categorias = new ArrayList<>(Regras.ITEM_DA_CATEGORIA.keySet());
        Collections.sort(categorias);
        categorias.addFirst("");
        for (String cat : categorias) {
            String nome = cat.isEmpty() ? "Qualquer material" : cat.substring(0, 1).toUpperCase(Locale.ROOT) + cat.substring(1);
            t.botao(slot++, cat.isEmpty() ? Material.CHEST : EstoqueBau.materialDaCategoria(cat), nome,
                () -> selecionar(p, new Selecao(r, Etapa.DEPOSITO, null, h.tipo(), null, h, cat), "Clique em um baú ou barril do armazém."),
                "Escolha a categoria do depósito.", "Depois clique no baú ou barril.");
        }
        t.botao(22, Material.ARROW, "Voltar", () -> painel(p, r, h));
        t.abrir();
    }

    private void equipe(Player p, Dados.Reino r, Hut h, int pagina) {
        Tela t = new Tela(p, r, "Equipe • " + nome(h.tipo()), 6);
        Map<Integer, Hut> postos = new HashMap<>();
        for (Hut outra : jogo.listar(r)) for (int i : outra.trabalhadores()) postos.put(i, outra);
        Map<Integer, String> profissoes = new HashMap<>();
        Map<Integer, String> nomes = new HashMap<>();
        for (var e : plugin.vida.entidades(r, "cidadao")) {
            int i = e.getPersistentDataContainer().getOrDefault(plugin.vida.kIndice, PersistentDataType.INTEGER, -1);
            if (e.customName() != null) nomes.put(i, PlainTextComponentSerializer.plainText().serialize(e.customName()).split(" · ", 2)[0]);
            if (plugin.vida.profissao(e) != null) profissoes.put(i, plugin.vida.profissao(e).toLowerCase(Locale.ROOT));
        }
        List<Integer> indices = new ArrayList<>(h.trabalhadores());
        for (int i = 0; i < r.cidadaos(); i++) if (!indices.contains(i) && profissoes.containsKey(i)) indices.add(i);
        if (indices.isEmpty()) t.botao(22, Material.PAPER, "Nenhum cidadão por perto", null,
            "Confira as moradias e aguarde os cidadãos.");
        for (int pos = pagina * 45; pos < Math.min(indices.size(), pagina * 45 + 45); pos++) {
            int i = indices.get(pos);
            boolean aqui = h.trabalhadores().contains(i);
            Hut posto = postos.get(i);
            boolean livre = posto == null;
            boolean editar = p.getUniqueId().equals(r.dono) && (aqui || livre);
            String estado = aqui ? "Nesta equipe" : livre ? "Disponível" : "Ocupado em " + nome(posto.tipo());
            t.botao(pos % 45, aqui ? Material.LIME_DYE : livre ? Material.PLAYER_HEAD : Material.GRAY_DYE,
                nomes.getOrDefault(i, "Cidadão") + " #" + i + " • " + estado,
                editar ? () -> equipe(p, r, jogo.trabalhador(p, r, h, i, !aqui), pagina) : null,
                "Ofício original: " + profissoes.getOrDefault(i, "ausente"),
                editar ? aqui ? "Clique para remover." : "Clique para atribuir." : estado);
        }
        if (pagina > 0) t.botao(45, Material.ARROW, "Anterior", () -> equipe(p, r, h, pagina - 1));
        if (indices.size() > (pagina + 1) * 45) t.botao(53, Material.ARROW, "Próxima", () -> equipe(p, r, h, pagina + 1));
        t.botao(49, Material.LECTERN, "Voltar", () -> painel(p, r, h));
        t.abrir();
    }

    private void lista(Player p, Dados.Reino r, int pagina) {
        Tela t = new Tela(p, r, "Construções do reino", 6);
        List<Hut> huts = jogo.listar(r);
        for (int i = pagina * 45; i < Math.min(huts.size(), pagina * 45 + 45); i++) {
            Hut h = huts.get(i);
            t.botao(i % 45, icone(h.tipo()), nome(h.tipo()) + " • Nível " + h.nivel(), () -> painel(p, r, h),
                "Atril em " + h.x() + ", " + h.y() + ", " + h.z(), "Equipe: " + h.trabalhadores().size());
        }
        if (huts.isEmpty()) t.botao(22, Material.PAPER, "Nenhuma construção registrada", null);
        if (pagina > 0) t.botao(45, Material.ARROW, "Anterior", () -> lista(p, r, pagina - 1));
        if (huts.size() > (pagina + 1) * 45) t.botao(53, Material.ARROW, "Próxima", () -> lista(p, r, pagina + 1));
        t.botao(49, Material.BARRIER, "Fechar", p::closeInventory);
        t.abrir();
    }
}
