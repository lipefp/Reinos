package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * Mercado entre jogadores, pago em coroas.
 *  /mercado                 abre a vitrine (45 ofertas por página; clique compra)
 *  /mercado vender <preço>  põe à venda o que está na mão (a pilha inteira)
 *  /mercado minhas          suas ofertas; clique retira de volta
 * O vendedor recebe mesmo offline. Uma taxa (mercado.taxa-percentual) vai para o tesouro do reino do
 * vendedor; sem reino, some. Ofertas vencem em mercado.dias-validade e voltam ao dono quando ele entra.
 * Tudo fica em mercado.yml; a oferta sai do arquivo antes de o item ser entregue, então não duplica.
 */
public final class Mercado implements CommandExecutor, Listener {
    private static final int POR_PAGINA = 45;

    private static final class Oferta {
        final String id; final UUID dono; final String nomeDono; final ItemStack item; final double preco; final long criada;
        Oferta(String id, UUID dono, String nomeDono, ItemStack item, double preco, long criada) {
            this.id = id; this.dono = dono; this.nomeDono = nomeDono; this.item = item; this.preco = preco; this.criada = criada;
        }
    }

    private static final class Tela implements InventoryHolder {
        final boolean minhas; final int pagina; final List<String> ids = new ArrayList<>(); Inventory inv;
        Tela(boolean minhas, int pagina) { this.minhas = minhas; this.pagina = pagina; }
        @Override public Inventory getInventory() { return inv; }
    }

    private final ReinosPlugin p;
    private final File arquivo;
    private final Map<String, Oferta> ofertas = new LinkedHashMap<>();

    public Mercado(ReinosPlugin p) {
        this.p = p;
        this.arquivo = new File(p.getDataFolder(), "mercado.yml");
        carregar();
    }

    private double taxa() { return Math.max(0, Math.min(50, p.getConfig().getDouble("mercado.taxa-percentual", 5))) / 100.0; }
    private long validade() { return p.getConfig().getLong("mercado.dias-validade", 7) * 86_400_000L; }
    private boolean vencida(Oferta o) { return System.currentTimeMillis() - o.criada > validade(); }

    // ================================================================ comando

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (!(s instanceof Player pl)) { s.sendMessage("Só jogadores."); return true; }
        if (!p.getConfig().getBoolean("mercado.ativo", true)) { pl.sendMessage(Component.text("O mercado está fechado neste servidor.", NamedTextColor.GRAY)); return true; }
        String sub = a.length == 0 ? "" : a[0].toLowerCase();
        switch (sub) {
            case "vender" -> vender(pl, a);
            case "minhas" -> abrir(pl, true, 0);
            default -> abrir(pl, false, 0);
        }
        return true;
    }

    private void vender(Player pl, String[] a) {
        if (a.length < 2) { pl.sendMessage(Component.text("Use /mercado vender <preço>, com o item na mão.", NamedTextColor.RED)); return; }
        double preco;
        try { preco = Math.floor(Double.parseDouble(a[1].replace(',', '.'))); } catch (NumberFormatException ex) { preco = -1; }
        if (!(preco >= 1 && preco <= 1_000_000)) { pl.sendMessage(Component.text("Preço inválido: de 1 a 1.000.000 coroas.", NamedTextColor.RED)); return; }
        ItemStack mao = pl.getInventory().getItemInMainHand();
        if (mao.getType() == Material.AIR) { pl.sendMessage(Component.text("Segure na mão o que quer vender.", NamedTextColor.RED)); return; }
        long minhas = ofertas.values().stream().filter(o -> o.dono.equals(pl.getUniqueId())).count();
        int max = p.getConfig().getInt("mercado.max-ofertas", 10);
        if (minhas >= max) { pl.sendMessage(Component.text("Você já tem " + max + " ofertas. Retire alguma em /mercado minhas.", NamedTextColor.RED)); return; }
        Oferta o = new Oferta(UUID.randomUUID().toString().substring(0, 8), pl.getUniqueId(), pl.getName(), mao.clone(), preco, System.currentTimeMillis());
        pl.getInventory().setItemInMainHand(null);
        ofertas.put(o.id, o);
        salvar();
        pl.sendMessage(Component.text("À venda por " + Painel.formatar(preco) + " coroas: " + o.item.getAmount() + "x " + nome(o.item)
            + ". Taxa de " + Math.round(taxa() * 100) + "% na venda.", NamedTextColor.GOLD));
    }

    // ================================================================ telas

    private void abrir(Player pl, boolean minhas, int pagina) {
        List<Oferta> lista = new ArrayList<>();
        for (Oferta o : ofertas.values()) {
            if (minhas ? o.dono.equals(pl.getUniqueId()) : !vencida(o)) lista.add(o);
        }
        int paginas = Math.max(1, (lista.size() + POR_PAGINA - 1) / POR_PAGINA);
        pagina = Math.max(0, Math.min(pagina, paginas - 1));
        Tela t = new Tela(minhas, pagina);
        t.inv = Bukkit.createInventory(t, 54, br.reinos.menu.Menus.titulo(br.reinos.menu.Menus.MERCADO, minhas ? "Minhas ofertas" : "Mercado · página " + (pagina + 1) + "/" + paginas));
        for (int i = 0; i < POR_PAGINA && pagina * POR_PAGINA + i < lista.size(); i++) {
            Oferta o = lista.get(pagina * POR_PAGINA + i);
            t.inv.setItem(i, vitrine(o, minhas));
            t.ids.add(o.id);
        }
        if (pagina > 0) t.inv.setItem(45, botao(Material.ARROW, "Página anterior"));
        if (pagina < paginas - 1) t.inv.setItem(53, botao(Material.ARROW, "Próxima página"));
        Dados.Jogador j = p.armazem.jogadores.get(pl.getUniqueId());
        t.inv.setItem(49, botao(Material.GOLD_NUGGET, "Suas coroas: " + Painel.formatar(j == null ? 0 : j.coroas)));
        pl.openInventory(t.inv);
    }

    private ItemStack vitrine(Oferta o, boolean minhas) {
        ItemStack it = o.item.clone();
        ItemMeta m = it.getItemMeta();
        List<Component> lore = m.hasLore() && m.lore() != null ? new ArrayList<>(m.lore()) : new ArrayList<>();
        lore.add(Component.empty());
        lore.add(Component.text("Preço: " + Painel.formatar(o.preco) + " coroas", NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false));
        lore.add(Component.text("Vendedor: " + o.nomeDono, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
        if (minhas && vencida(o)) lore.add(Component.text("Vencida: clique para pegar de volta", NamedTextColor.RED).decoration(TextDecoration.ITALIC, false));
        else lore.add(Component.text(minhas ? "Clique para retirar" : "Clique para comprar", NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false));
        m.lore(lore);
        it.setItemMeta(m);
        return it;
    }

    private static ItemStack botao(Material mat, String texto) {
        ItemStack it = new ItemStack(mat);
        ItemMeta m = it.getItemMeta();
        m.displayName(Component.text(texto, NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false));
        it.setItemMeta(m);
        return it;
    }

    @EventHandler
    public void clicar(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Tela t)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player pl) || e.getClickedInventory() != t.inv) return;
        int slot = e.getRawSlot();
        if (slot == 45) { abrir(pl, t.minhas, t.pagina - 1); return; }
        if (slot == 53) { abrir(pl, t.minhas, t.pagina + 1); return; }
        if (slot < 0 || slot >= t.ids.size()) return;
        Oferta o = ofertas.get(t.ids.get(slot));
        if (o == null) { pl.sendMessage(Component.text("Essa oferta já saiu do mercado.", NamedTextColor.RED)); abrir(pl, t.minhas, t.pagina); return; }
        if (t.minhas) retirar(pl, o); else comprar(pl, o);
        abrir(pl, t.minhas, t.pagina);
    }

    @EventHandler
    public void arrastar(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof Tela) e.setCancelled(true);
    }

    private void retirar(Player pl, Oferta o) {
        if (!o.dono.equals(pl.getUniqueId())) return;
        if (pl.getInventory().firstEmpty() < 0) { pl.sendMessage(Component.text("Inventário cheio.", NamedTextColor.RED)); return; }
        ofertas.remove(o.id);
        salvar();
        pl.getInventory().addItem(o.item.clone());
        pl.sendMessage(Component.text("Oferta retirada.", NamedTextColor.GRAY));
    }

    private void comprar(Player pl, Oferta o) {
        if (o.dono.equals(pl.getUniqueId())) { pl.sendMessage(Component.text("Essa oferta é sua; retire em /mercado minhas.", NamedTextColor.RED)); return; }
        if (vencida(o)) { pl.sendMessage(Component.text("Essa oferta venceu.", NamedTextColor.RED)); return; }
        Dados.Jogador comprador = p.armazem.jogador(pl.getUniqueId(), pl.getName());
        if (comprador.coroas < o.preco) {
            pl.sendMessage(Component.text("Faltam " + Painel.formatar(o.preco - comprador.coroas) + " coroas.", NamedTextColor.RED));
            return;
        }
        if (pl.getInventory().firstEmpty() < 0) { pl.sendMessage(Component.text("Inventário cheio.", NamedTextColor.RED)); return; }
        ofertas.remove(o.id);
        comprador.coroas -= o.preco;
        double imposto = Math.floor(o.preco * taxa());
        Dados.Jogador vendedor = p.armazem.jogador(o.dono, o.nomeDono);
        vendedor.coroas += o.preco - imposto;
        Dados.Reino rv = p.armazem.reinoDe(o.dono);
        if (rv != null) rv.tesouro += imposto;
        if (p.perfil != null) p.perfil.somar(o.dono, Perfil.Stat.VENDAS, 1);
        salvar();
        p.armazem.salvar();
        pl.getInventory().addItem(o.item.clone());
        pl.sendMessage(Component.text("Comprado: " + o.item.getAmount() + "x " + nome(o.item) + " por " + Painel.formatar(o.preco) + " coroas.", NamedTextColor.GOLD));
        Player v = Bukkit.getPlayer(o.dono);
        if (v != null) v.sendMessage(Component.text(pl.getName() + " comprou seu " + nome(o.item) + "; você recebeu "
            + Painel.formatar(o.preco - imposto) + " coroas.", NamedTextColor.GOLD));
    }

    /** Quem entra recebe de volta as ofertas vencidas. */
    @EventHandler
    public void entrou(PlayerJoinEvent e) {
        Player pl = e.getPlayer();
        int devolvidas = 0;
        for (Oferta o : List.copyOf(ofertas.values())) {
            if (!o.dono.equals(pl.getUniqueId()) || !vencida(o)) continue;
            ofertas.remove(o.id);
            pl.getInventory().addItem(o.item.clone()).values().forEach(sobra -> pl.getWorld().dropItemNaturally(pl.getLocation(), sobra));
            devolvidas++;
        }
        if (devolvidas > 0) {
            salvar();
            pl.sendMessage(Component.text(devolvidas + " oferta(s) venceram no mercado e voltaram para você.", NamedTextColor.GOLD));
        }
    }

    private static String nome(ItemStack it) {
        ItemMeta m = it.getItemMeta();
        if (m != null && m.hasDisplayName() && m.displayName() != null)
            return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(m.displayName());
        return it.getType().name().toLowerCase().replace('_', ' ');
    }

    // ================================================================ arquivo

    private void carregar() {
        YamlConfiguration y = YamlConfiguration.loadConfiguration(arquivo);
        ConfigurationSection sec = y.getConfigurationSection("ofertas");
        if (sec == null) return;
        for (String id : sec.getKeys(false)) {
            ConfigurationSection o = sec.getConfigurationSection(id);
            ItemStack it = o == null ? null : o.getItemStack("item");
            if (it == null) continue;
            try {
                ofertas.put(id, new Oferta(id, UUID.fromString(o.getString("dono")), o.getString("nome", "?"), it, o.getDouble("preco"), o.getLong("criada")));
            } catch (IllegalArgumentException ex) { p.getLogger().warning("mercado.yml: oferta inválida " + id); }
        }
    }

    private void salvar() {
        YamlConfiguration y = new YamlConfiguration();
        for (Oferta o : ofertas.values()) {
            String k = "ofertas." + o.id;
            y.set(k + ".dono", o.dono.toString());
            y.set(k + ".nome", o.nomeDono);
            y.set(k + ".item", o.item);
            y.set(k + ".preco", o.preco);
            y.set(k + ".criada", o.criada);
        }
        try { y.save(arquivo); } catch (Exception ex) { p.getLogger().warning("Não salvou mercado.yml: " + ex.getMessage()); }
    }
}
