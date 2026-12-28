package br.reinos.menu;

import br.reinos.ReinosPlugin;
import io.papermc.paper.datacomponent.DataComponentTypes;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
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

/**
 * Pergunta antes de uma ação sem volta. Mostra o que muda e o que fica, e só age no botão com o nome da ação.
 * Fechar a tela desiste. A tela não guarda nada: quem pede diz como conferir a situação de novo na hora do clique.
 */
public final class Confirmacao implements Listener {
    public static final int VOLTAR = 20, CONFIRMAR = 24;
    /** O botão nasce travado para o segundo clique de um clique duplo não confirmar. */
    static final int ESPERA = 20;
    private static final TextColor OURO = TextColor.color(0xE0B04A);

    /**
     * @param situacao retrato do que a pessoa leu; se mudar até o clique, a ação não acontece
     * @param impedimento motivo para não poder agir, ou null
     */
    public record Pedido(String titulo, String botao, List<String> muda, List<String> fica, Supplier<String> situacao,
                         Supplier<String> impedimento, Runnable confirmar, Runnable voltar) {}

    private final ReinosPlugin plugin;

    public Confirmacao(ReinosPlugin plugin) { this.plugin = plugin; }

    private static final class Tela implements InventoryHolder {
        final Player jogador;
        final Pedido pedido;
        final String situacao;
        final Inventory inventario;
        boolean armada, usada;

        Tela(Player jogador, Pedido pedido) {
            this.jogador = jogador;
            this.pedido = pedido;
            situacao = pedido.situacao().get();
            inventario = Bukkit.createInventory(this, 27, Component.text(pedido.titulo()));
        }

        @Override public Inventory getInventory() { return inventario; }
    }

    public void abrir(Player p, Pedido pedido) {
        String motivo = pedido.impedimento().get();
        if (motivo != null) {
            recusar(p, motivo);
            return;
        }
        Tela t = new Tela(p, pedido);
        t.inventario.setItem(4, item("alerta", Material.BELL, pedido.titulo(), NamedTextColor.RED, List.of("Leia antes de confirmar.")));
        t.inventario.setItem(11, item("perg", Material.PAPER, "O que muda", OURO, pedido.muda()));
        t.inventario.setItem(15, item("escudo", Material.SHIELD, "O que continua igual", OURO, pedido.fica()));
        t.inventario.setItem(VOLTAR, item("voltar", Material.ARROW, "Voltar sem fazer nada", NamedTextColor.WHITE, List.of("Fechar a tela também desiste.")));
        t.inventario.setItem(CONFIRMAR, item("cadeado", Material.GRAY_CONCRETE, "Aguarde um instante", NamedTextColor.GRAY, List.of("O botão libera em 1 segundo.")));
        p.openInventory(t.inventario);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!aberta(t)) return;
            t.armada = true;
            t.inventario.setItem(CONFIRMAR, item("ok", Material.RED_CONCRETE, pedido.botao(), NamedTextColor.RED, List.of("Clique para confirmar.", "Não dá para desfazer.")));
        }, ESPERA);
    }

    private static boolean aberta(Tela t) {
        return t.jogador.isOnline() && t.jogador.getOpenInventory().getTopInventory().getHolder() == t;
    }

    private static void recusar(Player p, String motivo) {
        p.sendMessage(Component.text(motivo, NamedTextColor.RED));
        p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7F, 1.0F);
    }

    /** A arte só aparece para quem recebe o pack deste JAR. Sem ele, os itens do jogo dizem o mesmo. */
    private ItemStack item(String icone, Material material, String nome, TextColor cor, List<String> linhas) {
        ItemStack i = new ItemStack(material);
        i.editMeta(meta -> {
            meta.displayName(Component.text(nome, cor).decoration(TextDecoration.ITALIC, false));
            List<Component> lore = new ArrayList<>();
            for (String linha : linhas) lore.add(Component.text(linha, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
            meta.lore(lore);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        });
        if (plugin.servidorPack != null && plugin.servidorPack.renaissance()) i.setData(DataComponentTypes.ITEM_MODEL, Key.key("reinos", "interface/" + icone));
        return i;
    }

    @EventHandler public void arrastar(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Tela) e.setCancelled(true);
    }

    @EventHandler public void clicar(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Tela t)) return;
        e.setCancelled(true);
        // Só o clique esquerdo simples: shift, tecla numérica, clique duplo e descarte não confirmam.
        if (e.getWhoClicked() != t.jogador || e.getClick() != ClickType.LEFT || t.usada) return;
        boolean confirma = e.getRawSlot() == CONFIRMAR && t.armada;
        if (!confirma && e.getRawSlot() != VOLTAR) return;
        t.usada = true;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!aberta(t)) return;
            if (!confirma) {
                t.pedido.voltar().run();
                return;
            }
            String motivo = t.pedido.impedimento().get();
            if (motivo == null && !t.situacao.equals(t.pedido.situacao().get())) motivo = "Algo mudou enquanto você lia. Nada foi feito; abra de novo e confira.";
            t.jogador.closeInventory();
            if (motivo != null) recusar(t.jogador, motivo);
            else t.pedido.confirmar().run();
        });
    }

    /** Sem o plugin os cliques deixam de ser cancelados. Fecha antes para nenhum ícone virar item. */
    @EventHandler public void desligar(PluginDisableEvent e) {
        if (e.getPlugin() != plugin) return;
        for (Player p : Bukkit.getOnlinePlayers())
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof Tela) p.closeInventory();
    }
}
