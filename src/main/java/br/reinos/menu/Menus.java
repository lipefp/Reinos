/*
 * Decompiled with CFR 0.152.
 */
package br.reinos.menu;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Classe;
import br.reinos.modelo.Dados;
import br.reinos.modelo.Raca;
import br.reinos.modelo.PerfilRacial;
import br.reinos.regras.ProgressaoHabilidades;
import br.reinos.regras.Mundo;
import br.reinos.regras.Regras;
import br.reinos.servico.Diplomacia;
import br.reinos.servico.Reinos;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.StyleSetter;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

public final class Menus
implements Listener {
    private static final TextColor OURO = TextColor.color(14725194);
    private static final int[] SLOTS_RACAS = new int[]{10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};
    private static final int[] SLOTS_RACAS_F1 = new int[]{11, 12, 13, 14, 15};
    private static final int[] SLOTS_CLASSES = new int[]{10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29};
    private static final int VOLTAR = 45;
    /** Fundos desenhados em scripts/fundos_menus.py, na mesma ordem: raça, classe, diplomacia, aparência, perfil, mercado, talentos, caravana. */
    public static final int MERCADO = 5, TALENTOS = 6, CARAVANA = 7;
    private static final String[] GLIFO = new String[]{"\ue000", "\ue001", "\ue002", "\ue003", "\ue004", "\ue005", "\ue006", "\ue007"};
    public static final String RECUO = "\uf808";
    public static final String VOLTA = "\uf880\uf820\uf808\uf801";
    private final ReinosPlugin p;
    private final Map<UUID, Raca> racaEscolhida = new HashMap<UUID, Raca>();
    private final Set<UUID> fechandoPorTroca = new HashSet<UUID>();
    private static final String[] VENDE = new String[]{"madeira", "pedra", "comida", "couro", "ferro", "ouro", "diamante"};
    private static final Material[] VENDE_ICONE = new Material[]{Material.OAK_LOG, Material.COBBLESTONE, Material.BREAD, Material.LEATHER, Material.IRON_INGOT, Material.GOLD_INGOT, Material.DIAMOND};
    private static final String[] VENDE_NOME = new String[]{"Tora de Carvalho", "Pedregulho", "Pão", "Couro", "Lingote de Ferro", "Lingote de Ouro", "Diamante"};

    private static Material materialEspecifico(String cat) {
        for (int i = 0; i < VENDE.length; i++) if (VENDE[i].equals(cat)) return VENDE_ICONE[i];
        String m = Regras.ITEM_DA_CATEGORIA.get(cat);
        return m == null ? Material.PAPER : Material.valueOf(m);
    }

    private static String nomeEspecifico(String cat) {
        for (int i = 0; i < VENDE.length; i++) if (VENDE[i].equals(cat)) return VENDE_NOME[i];
        return cat == null ? "" : cat;
    }

    private static int contarItem(Player pl, Material m) {
        int q = 0;
        for (ItemStack it : pl.getInventory().getStorageContents()) {
            if (it != null && it.getType() == m) q += it.getAmount();
        }
        return q;
    }

    private static void removerItem(Player pl, Material m, int qtd) {
        int falta = qtd;
        for (ItemStack it : pl.getInventory().getStorageContents()) {
            if (it == null || falta <= 0 || it.getType() != m) continue;
            int tirar = Math.min(falta, it.getAmount());
            it.setAmount(it.getAmount() - tirar);
            falta -= tirar;
        }
    }

    public Menus(ReinosPlugin p) {
        this.p = p;
    }

    /** Título que desenha o fundo próprio do menu por trás do baú (vale para 54 e 27 espaços). */
    public static Component titulo(int glifo, String texto) {
        Component fundo = ((TextComponent)Component.text(RECUO + GLIFO[glifo] + VOLTA).font(Key.key("reinos", "gui"))).color(NamedTextColor.WHITE);
        return fundo.append((Component)Component.text(texto, OURO).font(Key.key("minecraft", "default")));
    }

    private Inventory criar(Holder h, int glifo, String texto) {
        Inventory inv;
        h.inv = inv = Bukkit.createInventory((InventoryHolder)h, 54, this.titulo(glifo, texto));
        return inv;
    }

    private static ItemStack item(Material m, String nome, TextColor cor, List<String> lore) {
        ItemStack it = new ItemStack(m);
        it.setData(DataComponentTypes.ITEM_NAME, Component.text(nome, cor));
        ArrayList<Component> l = new ArrayList<Component>();
        for (String s : lore) {
            l.add(Component.text(s, (TextColor)NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
        }
        it.setData(DataComponentTypes.LORE, ItemLore.lore(l));
        it.unsetData(DataComponentTypes.ATTRIBUTE_MODIFIERS);
        return it;
    }

    private static ItemStack emblema(Raca r, String nome, List<String> lore) {
        ItemStack it = Menus.item(Material.PAPER, nome, OURO, lore);
        it.setData(DataComponentTypes.ITEM_MODEL, Key.key("reinos", "racas/" + r.chave()));
        return it;
    }

    private Set<Integer> fasesLiberadas() {
        return new HashSet<Integer>(this.p.getConfig().getIntegerList("origem.fases-liberadas").isEmpty() ? List.of(Integer.valueOf(1)) : this.p.getConfig().getIntegerList("origem.fases-liberadas"));
    }

    public void abrirRacas(Player pl) {
        this.abrirRacas(pl, null);
    }

    private void abrirRacas(Player pl, PerfilRacial.Papel filtro) {
        this.p.provador.fechar(pl);
        Holder h = new Holder(Tela.RACA);
        h.filtro = filtro;
        Inventory inv = this.criar(h, 0, "Escolha sua ra\u00e7a");
        Set<Integer> fases = this.fasesLiberadas();
        List<Raca> disponiveis = Arrays.stream(Raca.values()).filter(r -> fases.contains(r.fase))
                .filter(r -> filtro == null || PerfilRacial.de(r.name()).papel == filtro).toList();
        int[] slots = disponiveis.size() <= 5 ? SLOTS_RACAS_F1 : SLOTS_RACAS;
        for (int i = 0; i < disponiveis.size() && i < slots.length; ++i) {
            Raca r2 = disponiveis.get(i);
            Dados.Reino dono = this.p.reinos.umaRacaPorReino ? this.p.reinos.reinoDaRaca(r2) : null;
            PerfilRacial perfil = PerfilRacial.de(r2.name());
            ArrayList<String> lore = new ArrayList<>(List.of("Perfil: " + perfil.estilo, perfil.destaque,
                    "Tamanho: " + Math.round(r2.escala * 100.0) + "%", ""));
            lore.addAll(PerfilRacial.quebrar("+ " + r2.vantagem, 42));
            lore.addAll(PerfilRacial.quebrar("− " + r2.desvantagem, 42));
            lore.add("");
            if (dono != null) {
                lore.add("\u2691 J\u00e1 existe o reino desta ra\u00e7a: " + dono.nome);
                lore.add("Com ela voc\u00ea s\u00f3 pode entrar nele (pe\u00e7a convite).");
                lore.add("");
            }
            lore.add("Clique para conhecer forças e fraquezas");
            inv.setItem(slots[i], Menus.emblema(r2, perfil.nome, lore));
            h.acoes.put(slots[i], (Object)r2);
        }
        inv.setItem(49, Menus.item(Material.HOPPER, "Perfil: " + (filtro == null ? "Todos" : filtro.nome),
                OURO, List.of("Clique para alternar os perfis", "O perfil não limita sua classe ou arma.")));
        h.acoes.put(49, "filtrar_perfil");
        if (disponiveis.isEmpty()) inv.setItem(22, Menus.item(Material.BARRIER,
                "Nenhuma raça disponível neste perfil", NamedTextColor.GRAY, List.of("Alterne o filtro para ver outras raças.")));
        pl.openInventory(inv);
    }

    public void abrirResumoRaca(Player pl, Raca r) {
        if (!this.fasesLiberadas().contains(r.fase)) { this.abrirRacas(pl); return; }
        this.p.provador.fechar(pl);
        this.racaEscolhida.put(pl.getUniqueId(), r);
        PerfilRacial perfil = PerfilRacial.de(r.name());
        Holder h = new Holder(Tela.RESUMO_RACA);
        h.raca = r;
        Inventory inv = this.criar(h, 3, perfil.nome + ": conheça a raça");
        inv.setItem(4, Menus.emblema(r, perfil.nome, List.of("Perfil: " + perfil.estilo,
                perfil.destaque, "Vida base: " + ((20.0 + r.vidaExtra) / 2.0) + " corações")));
        inv.setItem(20, Menus.item(Material.LIME_DYE, "Pontos fortes", NamedTextColor.GREEN,
                PerfilRacial.quebrar(r.vantagem, 42)));
        inv.setItem(24, Menus.item(Material.RED_DYE, "Pontos fracos", NamedTextColor.RED,
                PerfilRacial.quebrar(r.desvantagem, 42)));
        inv.setItem(31, Menus.item(Material.BOOK, perfil.estilo, OURO,
                List.of(perfil.destaque, "Você pode escolher qualquer classe.", "O perfil não obriga a usar uma arma.")));
        ArrayList<String> progressao = new ArrayList<>(List.of("Raça e classe disponíveis desde o início.",
                "Sua vila melhora potência, duração e recarga."));
        progressao.addAll(ProgressaoHabilidades.resumo());
        inv.setItem(40, Menus.item(Material.CLOCK, "Habilidades desde o início", NamedTextColor.AQUA, progressao));
        inv.setItem(45, Menus.item(Material.ARROW, "Voltar às raças", NamedTextColor.WHITE, List.of()));
        h.acoes.put(45, "voltar");
        inv.setItem(49, Menus.item(Material.LIME_CONCRETE, "Continuar: escolher aparência", NamedTextColor.GREEN,
                List.of("Veja as skins antes de concluir a escolha.", "Esta tela ainda não confirma sua origem.")));
        h.acoes.put(49, "ver_skins");
        pl.openInventory(inv);
    }

    public void abrirAparencia(Player pl, Raca r) {
        Holder h = new Holder(Tela.APARENCIA);
        Inventory inv = this.criar(h, 3, r.masculino + ": apar\u00eancia");
        for (int v = 1; v <= 4; ++v) {
            inv.setItem(10 + v, Menus.emblema(r, r.masculino + " \u00b7 varia\u00e7\u00e3o " + v, List.of("Corpo masculino (bra\u00e7o largo)", "Skin: " + r.chave() + "_m_v0" + v)));
            h.acoes.put(10 + v, "M" + v);
            inv.setItem(19 + v, Menus.emblema(r, r.feminino + " \u00b7 varia\u00e7\u00e3o " + v, List.of("Corpo feminino (bra\u00e7o fino)", "Skin: " + r.chave() + "_f_v0" + v)));
            h.acoes.put(19 + v, "F" + v);
        }
        inv.setItem(40, Menus.item(Material.BOOK, "For\u00e7a e habilidades s\u00e3o iguais", NamedTextColor.WHITE, List.of("O sexo muda s\u00f3 a apar\u00eancia e os t\u00edtulos", "(Rei ou Rainha, An\u00e3o ou An\u00e3).")));
        inv.setItem(45, Menus.item(Material.ARROW, "Voltar", NamedTextColor.WHITE, List.of()));
        h.acoes.put(45, "voltar");
        pl.openInventory(inv);
    }

    public void abrirClasses(Player pl) {
        Holder h = new Holder(Tela.CLASSE);
        Inventory inv = this.criar(h, 1, "Escolha sua classe");
        Classe[] cs = Classe.values();
        for (int i = 0; i < cs.length; ++i) {
            Classe c = cs[i];
            ArrayList<String> lore = new ArrayList<String>(List.of(c.papel, ""));
            for (int k = 0; k < 3; ++k) {
                lore.add(k + 1 + ". " + c.habilidades[k] + " \u2014 " + Classe.COMANDOS[k]);
            }
            lore.add("");
            lore.add("As três habilidades estão disponíveis desde o início.");
            lore.add("Sua vila melhora potência, duração e recargas.");
            inv.setItem(SLOTS_CLASSES[i], Menus.item(c.icone, c.nome, OURO, lore));
            h.acoes.put(SLOTS_CLASSES[i], (Object)c);
        }
        Dados.Jogador j = this.p.armazem.jogadores.get(pl.getUniqueId());
        if (j == null || j.raca == null) {
            inv.setItem(45, Menus.item(Material.ARROW, "Voltar", NamedTextColor.WHITE, List.of()));
            h.acoes.put(45, "voltar");
        }
        pl.openInventory(inv);
    }

    public void abrirDiplomacia(Player pl, Dados.Reino npc) {
        int i;
        Diplomacia d = this.p.diplomacia;
        Holder h = new Holder(Tela.DIPLOMACIA);
        h.reino = npc.id;
        Inventory inv = this.criar(h, 2, "Diplomacia: " + npc.nome);
        Dados.Reino meu = this.p.armazem.reinoDe(pl.getUniqueId());
        Dados.Jogador j = this.p.armazem.jogador(pl.getUniqueId(), pl.getName());
        String rel = meu == null ? "\u2014" : d.relacao(meu, npc).name().toLowerCase(Locale.ROOT);
        String rep = meu == null ? "sem reino" : String.valueOf(d.rep(npc, meu));
        inv.setItem(4, Menus.item(Material.BOOK, d.titulo(npc) + " de " + npc.nome, OURO, List.of(npc.racaNpc.masculino + " \u00b7 " + npc.personalidade.nome + " \u00b7 " + Regras.nomeNivel(npc.nivel), "Rela\u00e7\u00e3o com seu reino: " + rel, "Reputa\u00e7\u00e3o: " + rep, "Suas coroas: " + Diplomacia.fmt(j.coroas), meu == null ? "" : "Tesouro do seu reino: " + Diplomacia.fmt(meu.tesouro))));
        for (i = 0; i < VENDE.length; ++i) {
            double pr = d.cotacaoVenda(npc, meu, VENDE[i]);
            int tem = Menus.contarItem(pl, VENDE_ICONE[i]);
            inv.setItem(10 + i, Menus.item(VENDE_ICONE[i], "Vender " + VENDE_NOME[i], NamedTextColor.GREEN, List.of(
                    pr <= 0.0 ? "N\u00e3o compra de voc\u00ea agora" : "Paga " + Diplomacia.fmt(pr) + " coroas por unidade",
                    "Você tem no inventário: " + tem + "x " + VENDE_NOME[i],
                    "\u25b6 Clique esquerdo: vende 1 unidade",
                    "\u25b6 Clique direito: vende 16 unidades",
                    "\u25b6 Shift + clique: vende tudo")));
            h.acoes.put(10 + i, "vender:" + VENDE[i]);
        }
        for (i = 0; i < VENDE.length; ++i) {
            String cat = VENDE[i];
            double custo1 = d.custoCompra(npc, meu, cat, 1);
            double custo16 = d.custoCompra(npc, meu, cat, 16);
            inv.setItem(19 + i, Menus.item(VENDE_ICONE[i], "Comprar " + VENDE_NOME[i], NamedTextColor.AQUA, List.of(
                    custo1 <= 0.0 ? "N\u00e3o vende para voc\u00ea agora" : "1 unidade: " + Diplomacia.fmt(custo1) + " coroas",
                    custo16 <= 0.0 ? "" : "16 unidades: " + Diplomacia.fmt(custo16) + " coroas",
                    "\u25b6 Clique esquerdo: compra 1 unidade",
                    "\u25b6 Clique direito: compra 16 unidades")));
            h.acoes.put(19 + i, "comprar:" + cat);
        }
        inv.setItem(28, Menus.item(Material.GOLD_NUGGET, "Dar presente (100 coroas)", OURO, List.of("Das suas coroas. Reputa\u00e7\u00e3o +5")));
        h.acoes.put(28, "presente");
        String nomeMissao = Menus.nomeEspecifico(npc.missaoCat);
        inv.setItem(30, Menus.item(Material.WRITABLE_BOOK, "Miss\u00e3o", OURO, List.of(npc.missaoCat == null ? "Nenhuma" : "Entregar " + npc.missaoQtd + "x " + nomeMissao, "Recompensa: " + npc.missaoRecompensa + " coroas ao tesouro, +15 reputa\u00e7\u00e3o", "\u25b6 Entrega do seu invent\u00e1rio")));
        h.acoes.put(30, "missao");
        inv.setItem(32, Menus.item(Material.WHITE_BANNER, "Pedir paz", NamedTextColor.WHITE, List.of("Se ele exigir tributo, sai do tesouro", "(s\u00f3 o soberano)")));
        h.acoes.put(32, "paz");
        inv.setItem(34, Menus.item(Material.EMERALD, "Propor alian\u00e7a", NamedTextColor.GREEN, List.of("Exige reputa\u00e7\u00e3o 60+", "(s\u00f3 o soberano)")));
        h.acoes.put(34, "alianca");
        inv.setItem(40, Menus.item(Material.IRON_SWORD, "Declarar guerra", NamedTextColor.RED, List.of("Reputa\u00e7\u00e3o \u221230 (s\u00f3 o soberano)")));
        h.acoes.put(40, "guerra");
        pl.openInventory(inv);
    }

    private void acaoDiplomacia(Player pl, Holder h, String a, org.bukkit.event.inventory.ClickType click) {
        boolean ok;
        Object msg;
        boolean soberano;
        Diplomacia d = this.p.diplomacia;
        Dados.Reino npc = this.p.armazem.reinos.get(h.reino);
        if (npc == null) {
            return;
        }
        Dados.Reino meu = this.p.armazem.reinoDe(pl.getUniqueId());
        Dados.Jogador j = this.p.armazem.jogador(pl.getUniqueId(), pl.getName());
        boolean bl = soberano = meu != null && pl.getUniqueId().equals(meu.dono);
        if (a.startsWith("vender:")) {
            String cat = a.substring(7);
            Material mat = Menus.materialEspecifico(cat);
            String nomeItem = Menus.nomeEspecifico(cat);
            int tem = Menus.contarItem(pl, mat);
            if (tem == 0) {
                msg = "Voc\u00ea n\u00e3o tem " + nomeItem + " no invent\u00e1rio.";
                ok = false;
            } else {
                int qtd = click.isShiftClick() ? tem : (click.isRightClick() ? Math.min(16, tem) : 1);
                double v = d.vender(npc, meu, cat, qtd);
                if (v <= 0.0) {
                    msg = npc.nome + " n\u00e3o compra de voc\u00ea agora.";
                    ok = false;
                } else {
                    Menus.removerItem(pl, mat, qtd);
                    j.coroas += v;
                    msg = "Vendeu " + qtd + "x " + nomeItem + " por " + Diplomacia.fmt(v) + " coroas.";
                    ok = true;
                }
            }
        } else if (a.startsWith("comprar:")) {
            String[] x = a.split(":");
            String cat = x[1];
            int q = x.length >= 3 ? Integer.parseInt(x[2]) : (click.isRightClick() || click.isShiftClick() ? 16 : 1);
            Material mat = Menus.materialEspecifico(cat);
            String nomeItem = Menus.nomeEspecifico(cat);
            double custo = d.custoCompra(npc, meu, cat, q);
            if (custo <= 0.0) {
                msg = npc.nome + " n\u00e3o vende para voc\u00ea agora.";
                ok = false;
            } else if (j.coroas < custo) {
                msg = "Voc\u00ea tem " + Diplomacia.fmt(j.coroas) + " coroas; " + q + "x " + nomeItem + " custa " + Diplomacia.fmt(custo) + ".";
                ok = false;
            } else {
                j.coroas -= custo;
                npc.tesouro += custo;
                if (meu != null) {
                    d.mudarRep(npc, meu, Mundo.repPorComercio(custo, npc.personalidade));
                }
                pl.getInventory().addItem(new ItemStack(mat, q)).values().forEach(r -> pl.getWorld().dropItem(pl.getLocation(), (ItemStack)r));
                msg = "Comprou " + q + "x " + nomeItem + " por " + Diplomacia.fmt(custo) + " coroas.";
                ok = true;
            }
        } else if (a.equals("presente")) {
            if (meu == null) {
                msg = "Presentes contam para a reputa\u00e7\u00e3o do seu reino. Funde ou entre num reino.";
                ok = false;
            } else if (j.coroas < 100.0) {
                msg = "Voc\u00ea precisa de 100 coroas.";
                ok = false;
            } else {
                j.coroas -= 100.0;
                npc.tesouro += 100.0;
                d.mudarRep(npc, meu, Mundo.repPorPresente(100));
                msg = d.titulo(npc) + " agradece. Reputa\u00e7\u00e3o agora " + d.rep(npc, meu) + ".";
                ok = true;
            }
        } else if (a.equals("missao")) {
            if (meu == null || npc.missaoCat == null) {
                msg = "Voc\u00ea precisa de um reino para fazer miss\u00f5es.";
                ok = false;
            } else {
                Material matMissao = Menus.materialEspecifico(npc.missaoCat);
                String nomeMissao = Menus.nomeEspecifico(npc.missaoCat);
                int tem = Menus.contarItem(pl, matMissao);
                if (tem < npc.missaoQtd) {
                    msg = "Voc\u00ea tem " + tem + "x " + nomeMissao + "; a miss\u00e3o pede " + npc.missaoQtd + "x " + nomeMissao + ".";
                    ok = false;
                } else {
                    Menus.removerItem(pl, matMissao, npc.missaoQtd);
                    meu.estoque.merge(npc.missaoCat, npc.missaoQtd, Integer::sum);
                    Reinos.R r2 = d.cumprirMissao(meu, npc);
                    msg = r2.msg();
                    ok = r2.ok();
                }
            }
        } else if (!soberano) {
            msg = "S\u00f3 o soberano do seu reino decide paz, alian\u00e7a e guerra.";
            ok = false;
        } else {
            Reinos.R r3 = switch (a) {
                case "paz" -> d.pedirPazNpc(meu, npc, true);
                case "alianca" -> d.pedirAliancaNpc(meu, npc);
                default -> d.declararGuerra(meu, npc);
            };
            msg = r3.msg();
            ok = r3.ok();
            if (ok && !a.equals("paz")) {
                Bukkit.broadcast(Component.text("\u00bb " + r3.msg(), (TextColor)(a.equals("guerra") ? NamedTextColor.RED : NamedTextColor.GREEN)));
            }
        }
        if(ok&&p.aventura!=null){if(a.equals("comprar")||a.equals("vender"))p.aventura.evento(pl,"mercado");else if(a.equals("missao"))p.aventura.evento(pl,"encomenda");}
        pl.sendMessage(Component.text((String)msg, (TextColor)(ok ? NamedTextColor.GREEN : NamedTextColor.RED)));
        this.p.armazem.salvar();
        this.abrirDiplomacia(pl, npc);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     * Enabled aggressive block sorting
     * Enabled unnecessary exception pruning
     * Enabled aggressive exception aggregation
     */
    @EventHandler
    public void clique(InventoryClickEvent e) {
        InventoryHolder inventoryHolder = e.getInventory().getHolder();
        if (!(inventoryHolder instanceof Holder)) return;
        Holder h = (Holder)inventoryHolder;
        e.setCancelled(true);
        HumanEntity humanEntity = e.getWhoClicked();
        if (!(humanEntity instanceof Player)) return;
        Player pl = (Player)humanEntity;
        if (e.getClickedInventory() != e.getInventory()) {
            return;
        }
        Object a = h.acoes.get(e.getRawSlot());
        if (a == null) {
            return;
        }
        Dados.Jogador j = this.p.armazem.jogador(pl.getUniqueId(), pl.getName());
        if (h.tela == Tela.DIPLOMACIA) {
            if (!(a instanceof String)) return;
            String s = (String)a;
            this.acaoDiplomacia(pl, h, s, e.getClick());
            return;
        }
        this.fechandoPorTroca.add(pl.getUniqueId());
        try {
            long espera;
            long falta;
            boolean primeiraVez;
            if ("filtrar_perfil".equals(a)) {
                PerfilRacial.Papel[] perfis = PerfilRacial.Papel.values();
                int proximo = h.filtro == null ? 0 : h.filtro.ordinal() + 1;
                this.abrirRacas(pl, proximo < perfis.length ? perfis[proximo] : null);
                return;
            }
            if ("ver_skins".equals(a) && h.tela == Tela.RESUMO_RACA && h.raca != null) {
                if (!this.fasesLiberadas().contains(h.raca.fase)) { this.abrirRacas(pl); return; }
                if (this.p.getConfig().getBoolean("origem.provador", true)) this.p.provador.abrir(pl, h.raca);
                else this.abrirAparencia(pl, h.raca);
                return;
            }
            if ("voltar".equals(a)) {
                if (h.tela == Tela.RESUMO_RACA) {
                    this.racaEscolhida.remove(pl.getUniqueId());
                    this.abrirRacas(pl);
                    return;
                }
                if (h.tela == Tela.APARENCIA) {
                    Raca selecionada = this.racaEscolhida.get(pl.getUniqueId());
                    if (selecionada == null) this.abrirRacas(pl);
                    else this.abrirResumoRaca(pl, selecionada);
                    return;
                }
                if (this.racaEscolhida.containsKey(pl.getUniqueId())) {
                    this.p.provador.abrir(pl, this.racaEscolhida.get(pl.getUniqueId()));
                    return;
                }
                this.abrirRacas(pl);
                return;
            }
            if (a instanceof Raca) {
                Raca r = (Raca)((Object)a);
                this.abrirResumoRaca(pl, r);
                return;
            }
            if (a instanceof String) {
                String s = (String)a;
                if (h.tela == Tela.APARENCIA) {
                    Raca r;
                    j.raca = r = this.racaEscolhida.get(pl.getUniqueId());
                    j.sexo = s.charAt(0);
                    j.variacao = s.charAt(1) - 48;
                    this.abrirClasses(pl);
                    return;
                }
            }
            if (!(a instanceof Classe)) return;
            Classe c = (Classe)((Object)a);
            boolean bl = primeiraVez = j.classe == null;
            if (!primeiraVez && this.p.aventura != null && this.p.aventura.emCombate(pl)) {
                // cada classe tem recargas próprias: trocar no meio da luta daria habilidades "novas" na hora
                pl.sendMessage(Component.text("Espere sair de combate para trocar de classe.", (TextColor)NamedTextColor.RED));
                pl.closeInventory();
                return;
            }
            if (!primeiraVez && !pl.hasPermission("reinos.admin") && (falta = (espera = this.p.getConfig().getLong("origem.dias-para-trocar-classe", 3L) * 86400000L) - (this.p.armazem.agora() - j.classeTrocadaEm)) > 0L) {
                pl.sendMessage(Component.text("Voc\u00ea s\u00f3 pode trocar de classe daqui a " + Regras.duracao(falta) + ".", (TextColor)NamedTextColor.RED));
                pl.closeInventory();
                return;
            }
            j.classe = c;
            j.classeTrocadaEm = this.p.armazem.agora();
            this.racaEscolhida.remove(pl.getUniqueId());
            this.fechandoPorTroca.remove(pl.getUniqueId());
            pl.closeInventory();
            this.p.concluirOrigem(pl, primeiraVez);
            if (this.p.arvore != null) {
                this.p.arvore.aplicarAtributos(pl);
            }
            return;
        }
        finally {
            Bukkit.getScheduler().runTask((Plugin)this.p, () -> this.fechandoPorTroca.remove(pl.getUniqueId()));
        }
    }

    @EventHandler
    public void arrastar(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof Holder) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void fechar(InventoryCloseEvent e) {
        InventoryHolder inventoryHolder;
        block6: {
            block5: {
                inventoryHolder = e.getInventory().getHolder();
                if (!(inventoryHolder instanceof Holder)) break block5;
                Holder hh = (Holder)inventoryHolder;
                if (hh.tela != Tela.DIPLOMACIA && (inventoryHolder = e.getPlayer()) instanceof Player) break block6;
            }
            return;
        }
        Player pl = (Player)inventoryHolder;
        if (this.fechandoPorTroca.contains(pl.getUniqueId())) {
            return;
        }
        Dados.Jogador j = this.p.armazem.jogadores.get(pl.getUniqueId());
        if (j != null && j.escolheuOrigem()) {
            return;
        }
        Bukkit.getScheduler().runTaskLater((Plugin)this.p, () -> {
            if (!(!pl.isOnline() || j != null && j.escolheuOrigem() || this.p.aguardandoPack.contains(pl.getUniqueId()) || this.p.provador.aberto(pl) || pl.getOpenInventory().getTopInventory().getHolder() instanceof Holder)) {
                pl.sendMessage(Component.text("Escolha sua origem para atravessar o portal.", (TextColor)NamedTextColor.GOLD));
                this.abrirRacas(pl);
            }
        }, 20L);
    }

    public static final class Holder
    implements InventoryHolder {
        public final Tela tela;
        public final Map<Integer, Object> acoes = new HashMap<Integer, Object>();
        public String reino;
        public Raca raca;
        public PerfilRacial.Papel filtro;
        Inventory inv;

        Holder(Tela t) {
            this.tela = t;
        }

        @Override
        public Inventory getInventory() {
            return this.inv;
        }
    }

    public static enum Tela {
        RACA,
        RESUMO_RACA,
        APARENCIA,
        CLASSE,
        DIPLOMACIA;

    }
}

