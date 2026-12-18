package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.menu.Menus;
import br.reinos.modelo.Dados;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.block.data.Ageable;
import org.bukkit.command.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;

/**
 * Sistema 4 — Senado dos Reis & Leis Globais (/senado):
 *  - Os soberanos de cada reino votam (1 voto por reino) numa Lei Global válida para TODO o servidor!
 *  - Apuração automática a cada 3 dias reais (ou /senado apurar por admin).
 */
public final class Senado implements Listener, CommandExecutor, TabCompleter {

    public enum LeiGlobal {
        COLHEITA("colheita", "Lei da Colheita Abundante", Material.WHEAT,
                "+25% de chance de drop extra em toda colheita do servidor!"),
        EXPANSAO("expansao", "Lei da Expansão Imperial", Material.FILLED_MAP,
                "-30% de custo em coroas ao expandir o território com /reino expandir!"),
        FRONTEIRA("fronteira", "Lei da Fronteira Rica", Material.GOLD_BLOCK,
                "+50% coroas geradas em todos os Postos Avançados (/posto)!"),
        ARCANA("arcana", "Lei da Era Arcana", Material.EXPERIENCE_BOTTLE,
                "+25% de XP de aventura em todo o servidor!");

        public final String chave;
        public final String nome;
        public final Material icone;
        public final String efeito;

        LeiGlobal(String chave, String nome, Material icone, String efeito) {
            this.chave = chave;
            this.nome = nome;
            this.icone = icone;
            this.efeito = efeito;
        }
    }

    private static final class HolderSenado implements InventoryHolder {
        Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    private static final long CICLO_MS = 3L * 24L * 3600_000L;
    private final ReinosPlugin p;
    private final File arquivo;
    public LeiGlobal leiAtiva = LeiGlobal.ARCANA;
    public long inicioCicloMs = System.currentTimeMillis();
    public final Map<String, LeiGlobal> votosPorReino = new HashMap<>();

    public Senado(ReinosPlugin p) {
        this.p = p;
        this.arquivo = new File(p.getDataFolder(), "senado.yml");
    }

    public void iniciar() {
        carregar();
        Bukkit.getPluginManager().registerEvents(this, p);
        Bukkit.getScheduler().runTaskTimer(p, this::tique, 200L, 600L);
    }

    public double multXpAventura() { return leiAtiva == LeiGlobal.ARCANA ? 1.25 : 1.0; }
    public double multCustoExpansao() { return leiAtiva == LeiGlobal.EXPANSAO ? 0.70 : 1.0; }
    public double multCoroasPostos() { return leiAtiva == LeiGlobal.FRONTEIRA ? 1.50 : 1.0; }

    private void tique() {
        if (System.currentTimeMillis() - inicioCicloMs >= CICLO_MS) {
            apurarVotacao();
        }
    }

    public void apurarVotacao() {
        EnumMap<LeiGlobal, Integer> contagem = new EnumMap<>(LeiGlobal.class);
        for (LeiGlobal l : LeiGlobal.values()) contagem.put(l, 0);
        for (LeiGlobal voto : votosPorReino.values()) contagem.merge(voto, 1, Integer::sum);

        LeiGlobal vencedora = contagem.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .filter(e -> e.getValue() > 0)
                .map(Map.Entry::getKey)
                .orElse(LeiGlobal.values()[(leiAtiva.ordinal() + 1) % LeiGlobal.values().length]);

        leiAtiva = vencedora;
        inicioCicloMs = System.currentTimeMillis();
        votosPorReino.clear();
        salvar();

        Bukkit.broadcast(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.GOLD));
        Bukkit.broadcast(Component.text(" 🏛 DECRETO DO SENADO DOS REIS: " + leiAtiva.nome + "!", NamedTextColor.GOLD));
        Bukkit.broadcast(Component.text(" Efeito global: " + leiAtiva.efeito + " (/senado para votar na próxima!)", NamedTextColor.YELLOW));
        Bukkit.broadcast(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.GOLD));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void bonusColheitaLei(BlockBreakEvent e) {
        if (leiAtiva != LeiGlobal.COLHEITA || e.getPlayer().getGameMode() != GameMode.SURVIVAL) return;
        if (!(e.getBlock().getBlockData() instanceof Ageable ag) || ag.getAge() < ag.getMaximumAge()) return;
        if (ThreadLocalRandom.current().nextDouble() < 0.25) {
            for (ItemStack d : e.getBlock().getDrops(e.getPlayer().getInventory().getItemInMainHand(), e.getPlayer())) {
                if (d != null && !d.getType().isAir()) {
                    e.getBlock().getWorld().dropItemNaturally(e.getBlock().getLocation().add(0.5, 0.3, 0.5), new ItemStack(d.getType(), 1));
                    break;
                }
            }
        }
    }

    // ------------------------------------------------------------------ GUI /senado

    public void abrir(Player pl) {
        HolderSenado h = new HolderSenado();
        Inventory inv = Bukkit.createInventory(h, 27, Menus.titulo(Menus.TALENTOS, "Senado dos Reis"));
        h.inv = inv;

        Dados.Reino meu = p.armazem.reinoDe(pl.getUniqueId());
        boolean podeVotar = meu != null && pl.getUniqueId().equals(meu.dono);
        LeiGlobal meuVoto = meu == null ? null : votosPorReino.get(meu.id);

        long faltaH = Math.max(0L, (CICLO_MS - (System.currentTimeMillis() - inicioCicloMs)) / 3600_000L);
        ItemStack atual = new ItemStack(leiAtiva.icone);
        atual.setData(DataComponentTypes.ITEM_NAME, Component.text("🏛 Lei Ativa: " + leiAtiva.nome, NamedTextColor.GREEN));
        atual.setData(DataComponentTypes.LORE, ItemLore.lore(List.of(
                Component.text(leiAtiva.efeito, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                Component.text("Próxima apuração em ~" + faltaH + "h · Total de votos: " + votosPorReino.size(), NamedTextColor.AQUA).decoration(TextDecoration.ITALIC, false)
        )));
        atual.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        inv.setItem(4, atual);

        int[] slots = {10, 12, 14, 16};
        LeiGlobal[] leis = LeiGlobal.values();
        for (int i = 0; i < leis.length; i++) {
            LeiGlobal l = leis[i];
            long votos = votosPorReino.values().stream().filter(v -> v == l).count();
            boolean votado = meuVoto == l;
            ItemStack it = new ItemStack(l.icone);
            it.setData(DataComponentTypes.ITEM_NAME, Component.text((votado ? "✔ " : "🏛 ") + l.nome, votado ? NamedTextColor.GREEN : NamedTextColor.GOLD));
            it.setData(DataComponentTypes.LORE, ItemLore.lore(List.of(
                    Component.text(l.efeito, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                    Component.text("Votos atuais: " + votos, NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false),
                    Component.text(podeVotar ? "▶ Clique para votar pelo seu reino!" : "Apenas soberanos de reinos votam.",
                            podeVotar ? NamedTextColor.GREEN : NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false)
            )));
            if (votado) it.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
            inv.setItem(slots[i], it);
        }
        pl.openInventory(inv);
    }

    @EventHandler
    public void clicar(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof HolderSenado)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player pl)) return;
        int idx = e.getRawSlot() == 10 ? 0 : (e.getRawSlot() == 12 ? 1 : (e.getRawSlot() == 14 ? 2 : (e.getRawSlot() == 16 ? 3 : -1)));
        if (idx < 0) return;
        Dados.Reino meu = p.armazem.reinoDe(pl.getUniqueId());
        if (meu == null || !pl.getUniqueId().equals(meu.dono)) {
            pl.sendMessage(Component.text("Apenas o soberano de um reino pode votar no Senado!", NamedTextColor.RED));
            return;
        }
        LeiGlobal escolhida = LeiGlobal.values()[idx];
        votosPorReino.put(meu.id, escolhida);
        salvar();
        pl.sendMessage(Component.text("🏛 " + meu.nome + " votou em: " + escolhida.nome + "!", NamedTextColor.GOLD));
        pl.playSound(pl.getLocation(), Sound.UI_BUTTON_CLICK, 0.8f, 1.2f);
        abrir(pl);
    }

    @EventHandler public void arrastar(InventoryDragEvent e) { if (e.getView().getTopInventory().getHolder() instanceof HolderSenado) e.setCancelled(true); }

    // ------------------------------------------------------------------ persistência

    private void carregar() {
        if (!arquivo.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(arquivo);
        try { leiAtiva = LeiGlobal.valueOf(y.getString("ativa", "ARCANA")); } catch (Exception ignored) {}
        inicioCicloMs = y.getLong("inicioMs", System.currentTimeMillis());
        votosPorReino.clear();
        ConfigurationSection sec = y.getConfigurationSection("votos");
        if (sec != null) {
            for (String k : sec.getKeys(false)) {
                try { votosPorReino.put(k, LeiGlobal.valueOf(sec.getString(k))); } catch (Exception ignored) {}
            }
        }
    }

    private void salvar() {
        YamlConfiguration y = new YamlConfiguration();
        y.set("ativa", leiAtiva.name());
        y.set("inicioMs", inicioCicloMs);
        for (var e : votosPorReino.entrySet()) y.set("votos." + e.getKey(), e.getValue().name());
        try { y.save(arquivo); } catch (IOException ignored) {}
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        if (args.length >= 1 && args[0].equalsIgnoreCase("apurar") && s.hasPermission("reinos.admin")) {
            apurarVotacao();
            return true;
        }
        if (s instanceof Player pl) abrir(pl);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String alias, String[] args) {
        return s.hasPermission("reinos.admin") && args.length == 1 ? List.of("apurar") : List.of();
    }
}
