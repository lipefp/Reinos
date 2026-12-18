package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.menu.Menus;
import br.reinos.modelo.Dados;
import br.reinos.regras.EconomiaVila;
import br.reinos.regras.Intriga;
import br.reinos.regras.Mundo;
import br.reinos.regras.TrocaDiaria;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/**
 * Mercador próprio de cada vila de jogadores + Painel visual de Cota & Impostos.
 *  - Os cidadãos comuns fazem apenas escambo (sem coroas);
 *  - As coroas vindas dos cidadãos entram exclusivamente pelos impostos;
 *  - O Mercador da Vila compra/vende itens específicos em coroas (1, 16 ou tudo) e traz 3 ofertas diárias.
 */
public final class MercadorVila implements Listener {
    private static final TextColor OURO = TextColor.color(14725194);
    private final ReinosPlugin p;

    private record ItemLoja(Material mat, String nome, double precoBase) {}

    private static final List<ItemLoja> VENDA = List.of(
            new ItemLoja(Material.OAK_LOG, "Tora de Carvalho", 1.0),
            new ItemLoja(Material.COBBLESTONE, "Pedregulho", 0.5),
            new ItemLoja(Material.BREAD, "Pão", 1.2),
            new ItemLoja(Material.LEATHER, "Couro", 3.0),
            new ItemLoja(Material.IRON_INGOT, "Lingote de Ferro", 8.0),
            new ItemLoja(Material.GOLD_INGOT, "Lingote de Ouro", 18.0),
            new ItemLoja(Material.DIAMOND, "Diamante", 110.0));

    private static final List<ItemLoja> COMPRA = List.of(
            new ItemLoja(Material.BREAD, "Pão", 2.0),
            new ItemLoja(Material.TORCH, "Tocha", 1.0),
            new ItemLoja(Material.COAL, "Carvão", 2.0),
            new ItemLoja(Material.OAK_LOG, "Tora de Carvalho", 2.0),
            new ItemLoja(Material.GLASS, "Vidro", 2.5),
            new ItemLoja(Material.IRON_INGOT, "Lingote de Ferro", 13.0),
            new ItemLoja(Material.ARROW, "Flecha", 2.0));

    private static final List<ItemLoja> ESPECIAIS = List.of(
            new ItemLoja(Material.EMERALD, "Esmeralda", 55.0),
            new ItemLoja(Material.GOLDEN_APPLE, "Maçã Dourada", 65.0),
            new ItemLoja(Material.NAME_TAG, "Etiqueta", 45.0),
            new ItemLoja(Material.SADDLE, "Sela", 50.0),
            new ItemLoja(Material.ENDER_PEARL, "Pérola do Ender", 28.0),
            new ItemLoja(Material.LANTERN, "Lanterna", 12.0),
            new ItemLoja(Material.HONEY_BOTTLE, "Frasco de Mel", 14.0),
            new ItemLoja(Material.BOOK, "Livro", 10.0),
            new ItemLoja(Material.EXPERIENCE_BOTTLE, "Frasco de XP", 18.0),
            new ItemLoja(Material.CAKE, "Bolo", 16.0),
            new ItemLoja(Material.SLIME_BALL, "Bola de Slime", 15.0),
            new ItemLoja(Material.LEAD, "Laço", 12.0));

    private static final class HolderLoja implements InventoryHolder {
        final String reinoId;
        final List<ItemLoja> ofertasDia;
        Inventory inv;
        HolderLoja(String reinoId, List<ItemLoja> ofertasDia) {
            this.reinoId = reinoId;
            this.ofertasDia = ofertasDia;
        }
        @Override public Inventory getInventory() { return inv; }
    }

    private static final class HolderGestao implements InventoryHolder {
        final String reinoId;
        Inventory inv;
        HolderGestao(String reinoId) { this.reinoId = reinoId; }
        @Override public Inventory getInventory() { return inv; }
    }

    public MercadorVila(ReinosPlugin p) {
        this.p = p;
    }

    private static ItemStack icone(Material m, String nome, TextColor cor, List<String> lore) {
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

    private static int contar(Player pl, Material m) {
        int q = 0;
        for (ItemStack it : pl.getInventory().getStorageContents()) {
            if (it != null && it.getType() == m) q += it.getAmount();
        }
        return q;
    }

    private static void remover(Player pl, Material m, int qtd) {
        int falta = qtd;
        for (ItemStack it : pl.getInventory().getStorageContents()) {
            if (it == null || falta <= 0 || it.getType() != m) continue;
            int t = Math.min(falta, it.getAmount());
            it.setAmount(it.getAmount() - t);
            falta -= t;
        }
    }

    private double multHumorVenda(Dados.Reino r) {
        double base = r.lealdade >= 80 ? 1.10 : (r.lealdade >= 50 ? 1.00 : (r.lealdade >= 30 ? 0.90 : 0.80));
        if (p.estacoes != null) base *= p.estacoes.multComercio();
        if (p.monumentos != null) base *= p.monumentos.multVendaMercador(r);
        return base;
    }

    private List<ItemLoja> ofertasDoDia(Dados.Reino r, World w) {
        long dia = TrocaDiaria.dia(w == null ? 0L : w.getFullTime());
        List<ItemLoja> copia = new ArrayList<>(ESPECIAIS);
        Collections.shuffle(copia, new Random((long) r.id.hashCode() * 997L + dia * 31L));
        int qtd = p.monumentos != null ? p.monumentos.ofertasMercador(r) : 3;
        return copia.subList(0, Math.min(qtd, copia.size()));
    }

    /** Abre a loja do Mercador da Vila para o jogador. */
    public void abrirLoja(Player pl, Dados.Reino r) {
        Dados.Reino meu = p.armazem.reinoDe(pl.getUniqueId());
        if (meu != null && meu != r && p.diplomacia.relacao(meu, r) == Mundo.Relacao.GUERRA) {
            pl.sendMessage(Component.text("O Mercador de " + r.nome + " não negocia com inimigos em guerra.", NamedTextColor.RED));
            return;
        }
        p.reinos.produzir(r);
        p.intrigas.povo(r);
        Dados.Jogador j = p.armazem.jogador(pl.getUniqueId(), pl.getName());
        List<ItemLoja> dia = ofertasDoDia(r, pl.getWorld());
        HolderLoja h = new HolderLoja(r.id, dia);
        h.inv = Bukkit.createInventory(h, 54, Menus.titulo(Menus.MERCADO, "Mercador de " + r.nome));

        double impHora = EconomiaVila.impostoEfetivoPorHora(r.cidadaos(), r.nivel, r.taxa, r.lealdade);
        int alvo = p.intrigas.alvoLealdade(r);
        h.inv.setItem(4, icone(Material.EMERALD, "Mercador de " + r.nome, OURO, List.of(
                "Suas coroas: " + Diplomacia.fmt(j.coroas),
                "Tesouro da vila: " + Diplomacia.fmt(r.tesouro) + " coroas",
                "Impostos dos cidadãos: " + r.taxa + "x (" + Diplomacia.fmt(impHora) + " coroas/h)",
                "Cota da produção: " + r.cotaVila + "% vila · " + (100 - r.cotaVila) + "% cidadãos",
                "Felicidade: " + r.lealdade + "% (" + Intriga.humor(r.lealdade) + ", tende a " + alvo + "%)",
                "15% das compras vão para o tesouro da vila.")));

        double mv = multHumorVenda(r);
        for (int i = 0; i < VENDA.size(); i++) {
            ItemLoja it = VENDA.get(i);
            double preco = Math.max(0.25, Math.round(it.precoBase() * mv * 100.0) / 100.0);
            int tem = contar(pl, it.mat());
            h.inv.setItem(10 + i, icone(it.mat(), "Vender " + it.nome(), NamedTextColor.GREEN, List.of(
                    "Paga " + Diplomacia.fmt(preco) + " coroas por unidade",
                    "Você tem: " + tem + "x " + it.nome(),
                    "▶ Clique esquerdo: vende 1",
                    "▶ Clique direito: vende 16",
                    "▶ Shift + clique: vende tudo")));
        }

        for (int i = 0; i < COMPRA.size(); i++) {
            ItemLoja it = COMPRA.get(i);
            double p1 = it.precoBase();
            h.inv.setItem(19 + i, icone(it.mat(), "Comprar " + it.nome(), NamedTextColor.AQUA, List.of(
                    "1 unidade: " + Diplomacia.fmt(p1) + " coroas",
                    "16 unidades: " + Diplomacia.fmt(p1 * 16) + " coroas",
                    "▶ Clique esquerdo: compra 1",
                    "▶ Clique direito: compra 16")));
        }

        int[] slotsEsp = dia.size() >= 5 ? new int[]{28, 29, 31, 33, 34} : new int[]{29, 31, 33};
        for (int i = 0; i < dia.size() && i < slotsEsp.length; i++) {
            ItemLoja it = dia.get(i);
            h.inv.setItem(slotsEsp[i], icone(it.mat(), "★ Oferta do Dia: " + it.nome(), OURO, List.of(
                    "1 unidade: " + Diplomacia.fmt(it.precoBase()) + " coroas",
                    "Renova todo amanhecer no jogo",
                    "▶ Clique para comprar 1 unidade")));
        }

        if (pl.getUniqueId().equals(r.dono)) {
            h.inv.setItem(49, icone(Material.COMPARATOR, "⚖ Cota & Impostos da Vila", OURO, List.of(
                    "Cota atual: " + r.cotaVila + "% para a vila (" + (100 - r.cotaVila) + "% cidadãos)",
                    "Imposto atual: " + r.taxa + "x (" + Diplomacia.fmt(impHora) + " coroas/h)",
                    "Felicidade: " + r.lealdade + "% → tende a " + alvo + "%",
                    "▶ Clique para ajustar cota e impostos")));
        }
        pl.openInventory(h.inv);
    }

    /** Abre o painel visual para o soberano editar a cota de recursos (0..100%) e impostos (0,5x..2,0x). */
    public void abrirGestao(Player pl, Dados.Reino r) {
        if (!pl.getUniqueId().equals(r.dono)) {
            pl.sendMessage(Component.text("Só o soberano pode ajustar a cota e os impostos da vila.", NamedTextColor.RED));
            return;
        }
        p.reinos.produzir(r);
        p.intrigas.povo(r);
        HolderGestao h = new HolderGestao(r.id);
        h.inv = Bukkit.createInventory(h, 27, Component.text("Cota & Impostos · " + r.nome));

        ItemStack vidro = icone(Material.GRAY_STAINED_GLASS_PANE, " ", NamedTextColor.DARK_GRAY, List.of());
        for (int i = 0; i < 27; i++) h.inv.setItem(i, vidro);

        int alvo = p.intrigas.alvoLealdade(r);
        double impHora = EconomiaVila.impostoEfetivoPorHora(r.cidadaos(), r.nivel, r.taxa, r.lealdade);
        int ajusteCota = EconomiaVila.ajusteFelicidadePorCota(r.cotaVila);
        double prod = EconomiaVila.multiplicadorProdutividade(r.lealdade);
        h.inv.setItem(4, icone(Material.BOOK, "Economia de " + r.nome, OURO, List.of(
                "Cota da vila: " + r.cotaVila + "% (cidadãos ficam com " + (100 - r.cotaVila) + "%)",
                "Percepção: " + EconomiaVila.rotuloCota(r.cotaVila) + " (" + (ajusteCota >= 0 ? "+" : "") + ajusteCota + " felicidade)",
                "Imposto em coroas: " + r.taxa + "x (" + Diplomacia.fmt(impHora) + " coroas/h)",
                "Felicidade: " + r.lealdade + "% (" + Intriga.humor(r.lealdade) + ") → tende a " + alvo + "%",
                "Produtividade dos cidadãos: " + Math.round(prod * 100) + "%",
                "Reserva pessoal dos cidadãos: " + (r.reservaCidadaos.isEmpty() ? "começando" : r.reservaCidadaos.toString()))));

        h.inv.setItem(9, icone(Material.RED_DYE, "-5% na cota da vila", NamedTextColor.GREEN, List.of(
                "Diminui a parte da vila em 5%",
                "Cidadãos ficam com mais recursos (+felicidade)")));
        int[] cotas = {0, 20, 35, 50, 65, 80, 100};
        for (int i = 0; i < cotas.length; i++) {
            int c = cotas[i];
            int aj = EconomiaVila.ajusteFelicidadePorCota(c);
            Material mat = c == r.cotaVila ? Material.NETHER_STAR
                    : (c <= 35 ? Material.LIME_CONCRETE : (c <= 55 ? Material.YELLOW_CONCRETE : (c <= 80 ? Material.ORANGE_CONCRETE : Material.RED_CONCRETE)));
            TextColor cor = c <= 35 ? NamedTextColor.GREEN : (c <= 55 ? NamedTextColor.YELLOW : NamedTextColor.RED);
            h.inv.setItem(10 + i, icone(mat, "Cota: " + c + "% vila / " + (100 - c) + "% cidadão", cor, List.of(
                    c == r.cotaVila ? "✔ Cota atual selecionada" : "Clique para definir " + c + "%",
                    "Efeito na felicidade: " + (aj >= 0 ? "+" : "") + aj,
                    EconomiaVila.rotuloCota(c))));
        }
        h.inv.setItem(17, icone(Material.LIME_DYE, "+5% na cota da vila", NamedTextColor.RED, List.of(
                "Aumenta a parte da vila em 5%",
                "Mais recursos para o estoque (-felicidade se passar de 50%)")));

        h.inv.setItem(18, icone(Material.ARROW, "← Voltar ao Mercador", NamedTextColor.WHITE, List.of("Volta para a loja da vila")));

        double[] taxas = {0.5, 0.8, 1.0, 1.5, 2.0};
        String[] rotTaxas = {"Leve (0,5x)", "Baixo (0,8x)", "Normal (1,0x)", "Alto (1,5x)", "Pesado (2,0x)"};
        for (int i = 0; i < taxas.length; i++) {
            double tx = taxas[i];
            boolean atual = Math.abs(r.taxa - tx) < 0.05;
            double ch = EconomiaVila.impostoEfetivoPorHora(r.cidadaos(), r.nivel, tx, r.lealdade);
            Material mat = atual ? Material.GOLD_BLOCK : Material.GOLD_INGOT;
            h.inv.setItem(20 + i, icone(mat, "Imposto " + rotTaxas[i], atual ? OURO : NamedTextColor.YELLOW, List.of(
                    atual ? "✔ Imposto atual" : "Clique para ajustar impostos",
                    "Rende aprox. " + Diplomacia.fmt(ch) + " coroas/hora",
                    tx > 1.0 ? "Impostos altos derrubam a felicidade" : (tx < 1.0 ? "Impostos leves aumentam a felicidade" : "Equilibrado"))));
        }
        pl.openInventory(h.inv);
    }

    @EventHandler
    public void clicarLoja(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player pl)) return;
        if (e.getInventory().getHolder() instanceof HolderLoja h) {
            e.setCancelled(true);
            if (e.getClickedInventory() != e.getInventory()) return;
            Dados.Reino r = p.armazem.reinos.get(h.reinoId);
            if (r == null) { pl.closeInventory(); return; }
            Dados.Jogador j = p.armazem.jogador(pl.getUniqueId(), pl.getName());
            int slot = e.getRawSlot();
            ClickType click = e.getClick();

            if (slot == 49 && pl.getUniqueId().equals(r.dono)) {
                abrirGestao(pl, r);
                return;
            }
            if (slot >= 10 && slot < 10 + VENDA.size()) {
                ItemLoja it = VENDA.get(slot - 10);
                int tem = contar(pl, it.mat());
                if (tem <= 0) {
                    pl.sendMessage(Component.text("Você não tem " + it.nome() + " no inventário.", NamedTextColor.RED));
                    pl.playSound(pl.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1f);
                    return;
                }
                int qtd = click.isShiftClick() ? tem : (click.isRightClick() ? Math.min(16, tem) : 1);
                double unit = Math.max(0.25, Math.round(it.precoBase() * multHumorVenda(r) * 100.0) / 100.0);
                double total = Math.round(unit * qtd * 100.0) / 100.0;
                remover(pl, it.mat(), qtd);
                j.coroas += total;
                p.armazem.salvar();
                pl.sendMessage(Component.text("✔ Vendeu " + qtd + "x " + it.nome() + " ao Mercador de " + r.nome + " por +" + Diplomacia.fmt(total) + " coroas.", NamedTextColor.GREEN));
                pl.playSound(pl.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.2f);
                if (p.eventos != null) p.eventos.somar(pl.getUniqueId(), "negocios");
                abrirLoja(pl, r);
                return;
            }
            if (slot >= 19 && slot < 19 + COMPRA.size()) {
                ItemLoja it = COMPRA.get(slot - 19);
                int qtd = (click.isRightClick() || click.isShiftClick()) ? 16 : 1;
                double custo = Math.round(it.precoBase() * qtd * 100.0) / 100.0;
                if (j.coroas + 1e-6 < custo) {
                    pl.sendMessage(Component.text("Faltam coroas: precisa de " + Diplomacia.fmt(custo) + " (você tem " + Diplomacia.fmt(j.coroas) + ").", NamedTextColor.RED));
                    pl.playSound(pl.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1f);
                    return;
                }
                j.coroas -= custo;
                r.tesouro += Math.round(custo * 0.15 * 100.0) / 100.0;
                pl.getInventory().addItem(new ItemStack(it.mat(), qtd))
                        .values().forEach(sobra -> pl.getWorld().dropItem(pl.getLocation(), sobra));
                p.armazem.salvar();
                pl.sendMessage(Component.text("✔ Comprou " + qtd + "x " + it.nome() + " por " + Diplomacia.fmt(custo) + " coroas.", NamedTextColor.GREEN));
                pl.playSound(pl.getLocation(), Sound.ENTITY_VILLAGER_YES, 0.9f, 1.1f);
                if (p.eventos != null) p.eventos.somar(pl.getUniqueId(), "negocios");
                abrirLoja(pl, r);
                return;
            }
            int[] slotsEspClick = h.ofertasDia.size() >= 5 ? new int[]{28, 29, 31, 33, 34} : new int[]{29, 31, 33};
            int espIdx = -1;
            for (int k = 0; k < slotsEspClick.length; k++) if (slotsEspClick[k] == slot) { espIdx = k; break; }
            if (espIdx >= 0 && espIdx < h.ofertasDia.size()) {
                ItemLoja it = h.ofertasDia.get(espIdx);
                double custo = it.precoBase();
                if (j.coroas + 1e-6 < custo) {
                    pl.sendMessage(Component.text("Faltam coroas: precisa de " + Diplomacia.fmt(custo) + " (você tem " + Diplomacia.fmt(j.coroas) + ").", NamedTextColor.RED));
                    pl.playSound(pl.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1f);
                    return;
                }
                j.coroas -= custo;
                r.tesouro += Math.round(custo * 0.15 * 100.0) / 100.0;
                pl.getInventory().addItem(new ItemStack(it.mat(), 1))
                        .values().forEach(sobra -> pl.getWorld().dropItem(pl.getLocation(), sobra));
                p.armazem.salvar();
                pl.sendMessage(Component.text("✔ Comprou oferta do dia: 1x " + it.nome() + " por " + Diplomacia.fmt(custo) + " coroas.", NamedTextColor.GREEN));
                pl.playSound(pl.getLocation(), Sound.ENTITY_VILLAGER_YES, 0.9f, 1.2f);
                if (p.eventos != null) p.eventos.somar(pl.getUniqueId(), "negocios");
                abrirLoja(pl, r);
            }
            return;
        }
        if (e.getInventory().getHolder() instanceof HolderGestao h) {
            e.setCancelled(true);
            if (e.getClickedInventory() != e.getInventory()) return;
            Dados.Reino r = p.armazem.reinos.get(h.reinoId);
            if (r == null || !pl.getUniqueId().equals(r.dono)) { pl.closeInventory(); return; }
            int slot = e.getRawSlot();
            if (slot == 18) { abrirLoja(pl, r); return; }

            int[] cotas = {0, 20, 35, 50, 65, 80, 100};
            if (slot == 9) {
                Reinos.R res = p.intrigas.cota(r, EconomiaVila.limitarCota(r.cotaVila - 5));
                p.armazem.salvar();
                pl.sendMessage(Component.text(res.msg(), res.ok() ? NamedTextColor.GREEN : NamedTextColor.RED));
                pl.playSound(pl.getLocation(), Sound.UI_BUTTON_CLICK, 0.8f, 1.1f);
                abrirGestao(pl, r);
                return;
            }
            if (slot == 17) {
                Reinos.R res = p.intrigas.cota(r, EconomiaVila.limitarCota(r.cotaVila + 5));
                p.armazem.salvar();
                pl.sendMessage(Component.text(res.msg(), res.ok() ? NamedTextColor.YELLOW : NamedTextColor.RED));
                pl.playSound(pl.getLocation(), Sound.UI_BUTTON_CLICK, 0.8f, 0.9f);
                abrirGestao(pl, r);
                return;
            }
            if (slot >= 10 && slot < 10 + cotas.length) {
                Reinos.R res = p.intrigas.cota(r, cotas[slot - 10]);
                p.armazem.salvar();
                pl.sendMessage(Component.text(res.msg(), res.ok() ? NamedTextColor.GREEN : NamedTextColor.RED));
                pl.playSound(pl.getLocation(), Sound.UI_BUTTON_CLICK, 0.8f, 1f);
                abrirGestao(pl, r);
                return;
            }
            double[] taxas = {0.5, 0.8, 1.0, 1.5, 2.0};
            if (slot >= 20 && slot < 20 + taxas.length) {
                Reinos.R res = p.intrigas.taxa(r, taxas[slot - 20]);
                p.armazem.salvar();
                pl.sendMessage(Component.text(res.msg(), res.ok() ? NamedTextColor.GREEN : NamedTextColor.RED));
                pl.playSound(pl.getLocation(), Sound.UI_BUTTON_CLICK, 0.8f, 1f);
                abrirGestao(pl, r);
            }
        }
    }

    @EventHandler
    public void arrastar(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof HolderLoja || e.getInventory().getHolder() instanceof HolderGestao) {
            e.setCancelled(true);
        }
    }
}
