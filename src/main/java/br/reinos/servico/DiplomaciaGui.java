package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.menu.Menus;
import br.reinos.modelo.Dados;
import br.reinos.modelo.Raca;
import br.reinos.regras.Mundo;
import br.reinos.regras.Regras;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/**
 * Painel visual intuitivo de Diplomacia (/diplomacia, /reino diplomacia, /reino guerra, /reino aliados):
 *  - Lista todos os reinos (jogadores e NPCs) com status colorido e propostas pendentes em destaque.
 *  - Clique em qualquer reino para propor/aceitar aliança, declarar guerra (com confirmação), pedir paz,
 *    romper aliança, enviar presente ou abrir o comércio do rei NPC.
 */
public final class DiplomaciaGui implements Listener {
    private static final TextColor OURO = TextColor.color(14725194);
    private static final int[] SLOTS_LISTA = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43
    };

    private final ReinosPlugin p;
    private final Map<UUID, String> confirmacao = new HashMap<>();

    private static final class HolderLista implements InventoryHolder {
        final Map<Integer, String> reinos = new HashMap<>();
        Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    private static final class HolderAcao implements InventoryHolder {
        final String alvoId;
        final Map<Integer, String> acoes = new HashMap<>();
        Inventory inv;
        HolderAcao(String alvoId) { this.alvoId = alvoId; }
        @Override public Inventory getInventory() { return inv; }
    }

    public DiplomaciaGui(ReinosPlugin p) {
        this.p = p;
    }

    private static ItemStack item(Material m, String nome, TextColor cor, List<String> lore) {
        ItemStack it = new ItemStack(m);
        it.setData(DataComponentTypes.ITEM_NAME, Component.text(nome, cor));
        List<Component> l = new ArrayList<>();
        for (String s : lore) {
            l.add(Component.text(s, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
        }
        it.setData(DataComponentTypes.LORE, ItemLore.lore(l));
        it.unsetData(DataComponentTypes.ATTRIBUTE_MODIFIERS);
        return it;
    }

    private static String rotuloRelacao(Mundo.Relacao rel) {
        return switch (rel) {
            case ALIANCA -> "Aliado";
            case GUERRA -> "Em Guerra";
            case TREGUA -> "Trégua";
            default -> "Neutro";
        };
    }

    private static TextColor corRelacao(Mundo.Relacao rel) {
        return switch (rel) {
            case ALIANCA -> NamedTextColor.GREEN;
            case GUERRA -> NamedTextColor.RED;
            case TREGUA -> NamedTextColor.AQUA;
            default -> NamedTextColor.YELLOW;
        };
    }

    private static Material iconeReino(Mundo.Relacao rel, boolean temProposta, boolean npc) {
        if (temProposta) return Material.NETHER_STAR;
        return switch (rel) {
            case ALIANCA -> Material.LIME_BANNER;
            case GUERRA -> Material.RED_BANNER;
            case TREGUA -> Material.LIGHT_BLUE_BANNER;
            default -> npc ? Material.ORANGE_BANNER : Material.WHITE_BANNER;
        };
    }

    /** Abre a lista visual de todos os reinos e suas relações diplomáticas. */
    public void abrirLista(Player pl) {
        confirmacao.remove(pl.getUniqueId());
        Dados.Reino meu = p.armazem.reinoDe(pl.getUniqueId());
        Diplomacia d = p.diplomacia;
        HolderLista h = new HolderLista();
        h.inv = Bukkit.createInventory(h, 54, Menus.titulo(2, meu == null ? "Diplomacia · Reinos" : "Diplomacia · " + meu.nome));

        int aliados = 0, guerras = 0, pend = 0;
        List<Dados.Reino> outros = new ArrayList<>();
        for (Dados.Reino o : p.armazem.reinos.values()) {
            if (o == meu) continue;
            outros.add(o);
            if (meu != null) {
                Mundo.Relacao rel = d.relacao(meu, o);
                if (rel == Mundo.Relacao.ALIANCA) aliados++;
                else if (rel == Mundo.Relacao.GUERRA) guerras++;
                if (d.propostaRecebida(meu, o) != null) pend++;
            }
        }
        // Ordena: propostas pendentes primeiro, depois reinos de jogadores, depois NPCs
        outros.sort((a, b) -> {
            int pa = meu != null && d.propostaRecebida(meu, a) != null ? 0 : 1;
            int pb = meu != null && d.propostaRecebida(meu, b) != null ? 0 : 1;
            if (pa != pb) return Integer.compare(pa, pb);
            if (a.npc != b.npc) return a.npc ? 1 : -1;
            return a.nome.compareToIgnoreCase(b.nome);
        });

        List<String> resumo = new ArrayList<>();
        if (meu == null) {
            resumo.add("Você ainda não pertence a um reino.");
            resumo.add("Use /reino fundar <nome> para fundar o seu.");
        } else {
            boolean sob = pl.getUniqueId().equals(meu.dono);
            resumo.add("Seu reino: " + meu.nome + " (" + Regras.nomeNivel(meu.nivel) + ")");
            resumo.add("Aliados: " + aliados + " · Guerras: " + guerras + (pend > 0 ? " · ✦ " + pend + " proposta(s)!" : ""));
            resumo.add("Tesouro: " + Diplomacia.fmt(meu.tesouro) + " coroas");
            resumo.add(sob ? "Você é o soberano: clique em um reino para negociar!" : "Apenas o soberano declara guerra ou fecha acordos.");
        }
        h.inv.setItem(4, item(Material.BOOK, "Central de Diplomacia", OURO, resumo));

        for (int i = 0; i < outros.size() && i < SLOTS_LISTA.length; i++) {
            Dados.Reino o = outros.get(i);
            Mundo.Relacao rel = meu == null ? Mundo.Relacao.NEUTRO : d.relacao(meu, o);
            String propRec = meu == null ? null : d.propostaRecebida(meu, o);
            String propEnv = meu == null ? null : d.propostaEnviada(meu, o);
            Raca racaO = p.vida.racaDo(o);
            List<String> lore = new ArrayList<>();
            lore.add((o.npc ? "Reino NPC (" + o.personalidade.nome + ")" : "Reino de Jogadores") + " · " + racaO.masculino);
            lore.add("Nível: " + Regras.nomeNivel(o.nivel) + " · Membros: " + (o.npc ? o.cidadaos() : o.membros.size()));
            lore.add("Relação: " + rotuloRelacao(rel));
            if (meu != null && o.npc) lore.add("Reputação: " + d.rep(o, meu) + " (aliança exige 60+)");
            if (propRec != null) lore.add("✦ PROPOSTA RECEBIDA: " + (propRec.equals("paz") ? "Paz" : "Aliança") + " — clique para aceitar!");
            if (propEnv != null) lore.add("⏳ Você enviou proposta de " + (propEnv.equals("paz") ? "paz" : "aliança") + ".");
            lore.add("▶ Clique para abrir ações diplomáticas");

            int slot = SLOTS_LISTA[i];
            h.inv.setItem(slot, item(iconeReino(rel, propRec != null, o.npc),
                    (propRec != null ? "✦ " : "") + o.nome,
                    propRec != null ? OURO : corRelacao(rel), lore));
            h.reinos.put(slot, o.id);
        }

        if (outros.isEmpty()) {
            h.inv.setItem(22, item(Material.BARRIER, "Nenhum outro reino no mundo ainda", NamedTextColor.GRAY,
                    List.of("Outros reinos de jogadores e NPCs aparecerão aqui.")));
        }
        pl.openInventory(h.inv);
    }

    /** Abre a tela de ações (Aliança, Guerra, Paz, Presente, Comércio) para um reino específico. */
    public void abrirAcoes(Player pl, Dados.Reino alvo) {
        Dados.Reino meu = p.armazem.reinoDe(pl.getUniqueId());
        Diplomacia d = p.diplomacia;
        HolderAcao h = new HolderAcao(alvo.id);
        h.inv = Bukkit.createInventory(h, 27, Component.text("Diplomacia · " + alvo.nome));

        ItemStack vidro = item(Material.GRAY_STAINED_GLASS_PANE, " ", NamedTextColor.DARK_GRAY, List.of());
        for (int i = 0; i < 27; i++) h.inv.setItem(i, vidro);

        Mundo.Relacao rel = meu == null ? Mundo.Relacao.NEUTRO : d.relacao(meu, alvo);
        String propRec = meu == null ? null : d.propostaRecebida(meu, alvo);
        String propEnv = meu == null ? null : d.propostaEnviada(meu, alvo);
        boolean soberano = meu != null && pl.getUniqueId().equals(meu.dono);
        Raca racaO = p.vida.racaDo(alvo);

        List<String> info = new ArrayList<>();
        info.add((alvo.npc ? "Reino NPC (" + alvo.personalidade.nome + ")" : "Reino de Jogadores") + " · " + racaO.masculino);
        info.add("Nível: " + Regras.nomeNivel(alvo.nivel));
        info.add("Relação atual: " + rotuloRelacao(rel));
        if (meu != null && alvo.npc) info.add("Reputação: " + d.rep(alvo, meu));
        if (meu != null) info.add("Seu tesouro: " + Diplomacia.fmt(meu.tesouro) + " coroas");
        h.inv.setItem(4, item(iconeReino(rel, propRec != null, alvo.npc), alvo.nome, corRelacao(rel), info));

        if (meu != null && soberano) {
            if (propRec != null) {
                String tipoNome = propRec.equals("paz") ? "Paz" : "Aliança";
                h.inv.setItem(11, item(Material.LIME_CONCRETE, "✔ Aceitar " + tipoNome, NamedTextColor.GREEN, List.of(
                        alvo.nome + " enviou uma proposta de " + tipoNome.toLowerCase(Locale.ROOT) + ".",
                        "▶ Clique para aceitar agora!")));
                h.acoes.put(11, "aceitar");
            } else if (rel == Mundo.Relacao.NEUTRO || rel == Mundo.Relacao.TREGUA) {
                h.inv.setItem(11, item(Material.EMERALD, alvo.npc ? "🤝 Pedir Aliança" : "🤝 Propor Aliança", NamedTextColor.GREEN,
                        alvo.npc
                                ? List.of("Exige reputação 60+ (atual: " + d.rep(alvo, meu) + ")", "Aliados protegem uns aos outros e usam /ac.")
                                : List.of(propEnv != null ? "⏳ Proposta já enviada (aguardando resposta)" : "Envia convite de aliança para " + alvo.nome,
                                        "Aliados compartilham acesso e chat /ac.")));
                h.acoes.put(11, "aliar");
            } else if (rel == Mundo.Relacao.ALIANCA) {
                boolean conf = ("romper:" + alvo.id).equals(confirmacao.get(pl.getUniqueId()));
                h.inv.setItem(11, item(conf ? Material.RED_CONCRETE : Material.BARRIER,
                        conf ? "⚠ Confirmar: Romper Aliança" : "💔 Romper Aliança",
                        NamedTextColor.RED,
                        List.of(conf ? "Clique novamente para encerrar a aliança!" : "Encerra a aliança com " + alvo.nome + " (pede confirmação)")));
                h.acoes.put(11, "romper");
            } else if (rel == Mundo.Relacao.GUERRA) {
                List<String> pazLore = new ArrayList<>();
                if (alvo.npc) {
                    int rep = d.rep(alvo, meu);
                    if (Mundo.aceitaPazGratis(alvo.personalidade, rep)) {
                        pazLore.add("Aceita paz gratuita (trégua de 3 dias).");
                    } else {
                        int custo = Mundo.custoPaz(alvo.nivel, alvo.personalidade);
                        pazLore.add("Exige tributo de " + custo + " coroas do tesouro.");
                        pazLore.add("Clique para pagar e selar trégua de 3 dias.");
                    }
                } else {
                    pazLore.add("Envia proposta de paz para " + alvo.nome + ".");
                    pazLore.add("Quando aceita, cria trégua de 3 dias.");
                }
                h.inv.setItem(11, item(Material.WHITE_BANNER, "🕊 Pedir / Propor Paz", NamedTextColor.AQUA, pazLore));
                h.acoes.put(11, "paz");
            }

            if (rel != Mundo.Relacao.GUERRA) {
                boolean conf = ("guerra:" + alvo.id).equals(confirmacao.get(pl.getUniqueId()));
                h.inv.setItem(15, item(conf ? Material.RED_CONCRETE : Material.DIAMOND_SWORD,
                        conf ? "⚠ CONFIRMAR: Declarar Guerra!" : "⚔ Declarar Guerra",
                        NamedTextColor.RED,
                        List.of(conf ? "Clique mais uma vez para declarar guerra a " + alvo.nome + "!"
                                : "Inicia guerra oficial contra " + alvo.nome + ".",
                                "Pede 2º clique para evitar cliques acidentais.")));
                h.acoes.put(15, "guerra");
            }

            if (alvo.npc) {
                h.inv.setItem(13, item(Material.GOLD_NUGGET, "💰 Enviar Presente (100 coroas)", OURO, List.of(
                        "Sai do tesouro do seu reino (atual: " + Diplomacia.fmt(meu.tesouro) + ").",
                        "Aumenta sua reputação com " + alvo.nome + " para facilitar alianças!")));
                h.acoes.put(13, "presente");
            }
        } else {
            h.inv.setItem(13, item(Material.PAPER, "Modo visualização", NamedTextColor.GRAY, List.of(
                    meu == null ? "Funde um reino com /reino fundar <nome>." : "Só o soberano do reino pode declarar guerra ou alianças.")));
        }

        if (alvo.npc) {
            h.inv.setItem(22, item(Material.EMERALD_BLOCK, "🏪 Comércio & Missão de " + alvo.nome, NamedTextColor.GREEN, List.of(
                    "Abre a loja e a missão oficial do rei NPC.")));
            h.acoes.put(22, "comercio");
        }

        h.inv.setItem(18, item(Material.ARROW, "← Voltar à lista", NamedTextColor.WHITE, List.of("Ver todos os reinos")));
        h.acoes.put(18, "voltar");
        pl.openInventory(h.inv);
    }

    /** Avisa o soberano do reino alvo no chat com botão clicável para abrir o painel. */
    public void notificarProposta(Dados.Reino origem, Dados.Reino destino, String tipo) {
        if (destino == null || destino.npc || destino.dono == null) return;
        Player sob = Bukkit.getPlayer(destino.dono);
        if (sob == null) return;
        String tNome = "paz".equals(tipo) ? "PAZ" : "ALIANÇA";
        Component btn = Component.text(" [✔ Abrir Diplomacia]", NamedTextColor.GREEN)
                .clickEvent(ClickEvent.runCommand("/diplomacia"));
        sob.sendMessage(Component.text("✦ " + origem.nome + " enviou uma proposta de " + tNome + " para " + destino.nome + "!", NamedTextColor.GOLD).append(btn));
        sob.playSound(sob.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 1.0f, 1.2f);
    }

    @EventHandler
    public void clicar(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player pl)) return;
        if (e.getInventory().getHolder() instanceof HolderLista h) {
            e.setCancelled(true);
            if (e.getClickedInventory() != e.getInventory()) return;
            String id = h.reinos.get(e.getRawSlot());
            if (id == null) return;
            Dados.Reino alvo = p.armazem.reinos.get(id);
            if (alvo != null) abrirAcoes(pl, alvo);
            return;
        }
        if (e.getInventory().getHolder() instanceof HolderAcao h) {
            e.setCancelled(true);
            if (e.getClickedInventory() != e.getInventory()) return;
            String acao = h.acoes.get(e.getRawSlot());
            if (acao == null) return;
            if (acao.equals("voltar")) { abrirLista(pl); return; }
            Dados.Reino alvo = p.armazem.reinos.get(h.alvoId);
            if (alvo == null) { pl.closeInventory(); return; }
            if (acao.equals("comercio")) { p.menus.abrirDiplomacia(pl, alvo); return; }

            Dados.Reino meu = p.armazem.reinoDe(pl.getUniqueId());
            if (meu == null || !pl.getUniqueId().equals(meu.dono)) { pl.closeInventory(); return; }

            if (acao.equals("guerra") || acao.equals("romper")) {
                String chave = acao + ":" + alvo.id;
                if (!chave.equals(confirmacao.get(pl.getUniqueId()))) {
                    confirmacao.put(pl.getUniqueId(), chave);
                    pl.playSound(pl.getLocation(), Sound.UI_BUTTON_CLICK, 0.9f, 0.8f);
                    abrirAcoes(pl, alvo);
                    return;
                }
                confirmacao.remove(pl.getUniqueId());
            }

            Diplomacia d = p.diplomacia;
            Reinos.R res = switch (acao) {
                case "aceitar" -> d.aceitar(meu, alvo);
                case "aliar" -> alvo.npc ? d.pedirAliancaNpc(meu, alvo) : d.propor(meu, alvo, "alianca");
                case "paz" -> alvo.npc ? d.pedirPazNpc(meu, alvo, true) : d.propor(meu, alvo, "paz");
                case "guerra" -> d.declararGuerra(meu, alvo);
                case "romper" -> d.romperAlianca(meu, alvo);
                case "presente" -> d.presente(meu, alvo, 100);
                default -> Reinos.R.erro("Ação inválida.");
            };
            pl.sendMessage(Component.text(res.msg(), res.ok() ? NamedTextColor.GREEN : NamedTextColor.RED));
            pl.playSound(pl.getLocation(), res.ok() ? Sound.ENTITY_VILLAGER_YES : Sound.ENTITY_VILLAGER_NO, 0.9f, 1.0f);
            if (res.ok()) {
                p.armazem.salvar();
                if (acao.equals("guerra") || acao.equals("aceitar") || acao.equals("romper")
                        || (alvo.npc && (acao.equals("aliar") || acao.equals("paz")))) {
                    Bukkit.broadcast(Component.text("» " + res.msg(), acao.equals("guerra") ? NamedTextColor.RED : NamedTextColor.GOLD));
                } else if (!alvo.npc && (acao.equals("aliar") || acao.equals("paz"))) {
                    notificarProposta(meu, alvo, acao.equals("paz") ? "paz" : "alianca");
                }
            }
            abrirAcoes(pl, alvo);
        }
    }

    @EventHandler
    public void arrastar(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof HolderLista || e.getInventory().getHolder() instanceof HolderAcao) {
            e.setCancelled(true);
        }
    }
}
