package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import br.reinos.regras.Mundo;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

/**
 * Cerco: dá um objetivo à guerra sem liberar a quebra de blocos.
 *
 * Um membro de reino em guerra compra o estandarte de cerco com o tesouro (/reino cerco) e o finca dentro do
 * território inimigo. Começa a contagem (cerco.duracao-segundos), com barra para os dois reinos e anúncio
 * para todos (vai também para a crônica e o Discord). O atacante precisa manter alguém do reino a até
 * cerco.raio blocos do estandarte; se ficar cerco.abandono-segundos sem ninguém, perde. O defensor vence
 * quebrando o estandarte. Se a contagem acaba com o estandarte de pé, o atacante leva cerco.saque-percentual
 * do tesouro do defensor. Um reino só pode ser sitiado de novo depois de cerco.recarga-horas.
 * Cerco em andamento não sobrevive a um reinício: o estandarte some e o custo não volta.
 */
public final class Cerco implements Listener {
    private static final class Ativo {
        final String atacante, defensor;
        final Location local;
        final long fim;
        long ultimoPresente;
        final BossBar barra = BossBar.bossBar(Component.empty(), 1f, BossBar.Color.RED, BossBar.Overlay.NOTCHED_10);
        final Set<UUID> vendo = new HashSet<>();
        Ativo(String atacante, String defensor, Location local, long fim) {
            this.atacante = atacante; this.defensor = defensor; this.local = local; this.fim = fim; this.ultimoPresente = System.currentTimeMillis();
        }
    }

    private final ReinosPlugin p;
    private final NamespacedKey kItem;
    private final Map<String, Ativo> ativos = new HashMap<>();          // chave: reino defensor
    private final Map<String, Long> recarga = new HashMap<>();          // reino defensor -> pode ser sitiado de novo a partir de

    public Cerco(ReinosPlugin p) {
        this.p = p;
        this.kItem = new NamespacedKey(p, "estandarte_cerco");
        Bukkit.getScheduler().runTaskTimer(p, this::tique, 20L, 20L);
    }

    private boolean ligado() { return p.getConfig().getBoolean("cerco.ativo", true); }
    private long seg(String k, long padrao) { return p.getConfig().getLong("cerco." + k, padrao) * 1000L; }

    // ================================================================ compra

    public void comprar(Player pl) {
        if (!ligado()) { pl.sendMessage(Component.text("Cercos estão desligados neste servidor.", NamedTextColor.GRAY)); return; }
        Dados.Reino r = p.armazem.reinoDe(pl.getUniqueId());
        if (r == null) { pl.sendMessage(Component.text("Você não tem reino.", NamedTextColor.RED)); return; }
        boolean emGuerra = p.armazem.reinos.values().stream().anyMatch(o -> o != r && p.armazem.relacao(r.id, o.id) == Mundo.Relacao.GUERRA);
        if (!emGuerra) { pl.sendMessage(Component.text("O estandarte de cerco só serve para reinos em guerra.", NamedTextColor.RED)); return; }
        double custo = p.getConfig().getDouble("cerco.custo", 300);
        if (r.tesouro < custo) {
            pl.sendMessage(Component.text("O estandarte custa " + Painel.formatar(custo) + " coroas do tesouro; há " + Painel.formatar(r.tesouro) + ".", NamedTextColor.RED));
            return;
        }
        r.tesouro -= custo;
        ItemStack it = new ItemStack(Material.RED_BANNER);
        ItemMeta m = it.getItemMeta();
        m.displayName(Component.text("Estandarte de cerco", NamedTextColor.RED));
        m.lore(List.of(Component.text("Finque no território de um reino em guerra com o seu.", NamedTextColor.GRAY),
            Component.text("Segure a posição até o fim da contagem para saquear o tesouro.", NamedTextColor.GRAY)));
        m.getPersistentDataContainer().set(kItem, PersistentDataType.STRING, r.id);
        it.setItemMeta(m);
        pl.getInventory().addItem(it).values().forEach(sobra -> pl.getWorld().dropItemNaturally(pl.getLocation(), sobra));
        pl.sendMessage(Component.text("Estandarte comprado por " + Painel.formatar(custo) + " coroas.", NamedTextColor.GOLD));
    }

    // ================================================================ fincar

    /** Roda depois da proteção do território (que cancela) e libera só o estandarte válido. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void fincar(BlockPlaceEvent e) {
        ItemMeta m = e.getItemInHand().getItemMeta();
        if (m == null || !m.getPersistentDataContainer().has(kItem, PersistentDataType.STRING)) return;
        Player pl = e.getPlayer();
        Dados.Reino meu = p.armazem.reinoDe(pl.getUniqueId());
        Block b = e.getBlockPlaced();
        Dados.Reino alvo = p.reinos.reinoEm(b.getWorld().getName(), b.getX(), b.getZ());
        String erro = null;
        if (!ligado()) erro = "Cercos estão desligados.";
        else if (meu == null) erro = "Você não tem reino.";
        else if (alvo == null || alvo == meu) erro = "Finque o estandarte dentro do território inimigo.";
        else if (p.armazem.relacao(meu.id, alvo.id) != Mundo.Relacao.GUERRA) erro = alvo.nome + " não está em guerra com " + meu.nome + ".";
        else if (ativos.containsKey(alvo.id)) erro = alvo.nome + " já está sob cerco.";
        else if (recarga.getOrDefault(alvo.id, 0L) > System.currentTimeMillis())
            erro = alvo.nome + " foi sitiado há pouco; tente daqui a " + ((recarga.get(alvo.id) - System.currentTimeMillis()) / 60000 + 1) + " min.";
        if (erro != null) {
            e.setCancelled(true);
            pl.sendActionBar(Component.text(erro, NamedTextColor.RED));
            return;
        }
        e.setCancelled(false);
        long fim = System.currentTimeMillis() + seg("duracao-segundos", 300);
        ativos.put(alvo.id, new Ativo(meu.id, alvo.id, b.getLocation(), fim));
        Bukkit.broadcast(Component.text("⚔ " + meu.nome + " fincou um estandarte de cerco em " + alvo.nome + "! "
            + (seg("duracao-segundos", 300) / 60000) + " minutos para defender.", NamedTextColor.RED));
        b.getWorld().playSound(b.getLocation(), Sound.EVENT_RAID_HORN, 4f, 1f);
    }

    // ================================================================ derrubar

    @EventHandler(priority = EventPriority.HIGHEST)
    public void derrubar(BlockBreakEvent e) {
        Ativo a = em(e.getBlock());
        if (a == null) return;
        e.setCancelled(false);   // qualquer um pode derrubar o estandarte, inclusive o defensor no território dele
        e.setDropItems(false);
        Dados.Reino atk = p.armazem.reinos.get(a.atacante), def = p.armazem.reinos.get(a.defensor);
        Dados.Reino quem = p.armazem.reinoDe(e.getPlayer().getUniqueId());
        if (quem != null && quem.id.equals(a.atacante)) terminar(a, false, nome(atk) + " recolheu o estandarte; o cerco a " + nome(def) + " acabou.");
        else terminar(a, false, "⛨ " + nome(def) + " derrubou o estandarte de " + nome(atk) + "! O cerco falhou.");
    }

    private Ativo em(Block b) {
        for (Ativo a : ativos.values()) if (a.local.getBlock().equals(b)) return a;
        return null;
    }

    // ================================================================ contagem

    private void tique() {
        if (ativos.isEmpty()) return;
        long agora = System.currentTimeMillis();
        double raio = p.getConfig().getDouble("cerco.raio", 12);
        for (Ativo a : List.copyOf(ativos.values())) {
            Dados.Reino atk = p.armazem.reinos.get(a.atacante), def = p.armazem.reinos.get(a.defensor);
            if (atk == null || def == null || p.armazem.relacao(a.atacante, a.defensor) != Mundo.Relacao.GUERRA) {
                terminar(a, false, "O cerco de " + nome(atk) + " a " + nome(def) + " acabou: não há mais guerra.");
                continue;
            }
            if (!a.local.getBlock().getType().name().endsWith("BANNER")) {
                terminar(a, false, "⛨ O estandarte de " + nome(atk) + " caiu. O cerco a " + nome(def) + " falhou.");
                continue;
            }
            boolean presente = false;
            for (Player pl : a.local.getWorld().getPlayers()) {
                Dados.Reino r = p.armazem.reinoDe(pl.getUniqueId());
                if (r == atk && !pl.isDead() && pl.getLocation().distanceSquared(a.local) <= raio * raio) { presente = true; break; }
            }
            if (presente) a.ultimoPresente = agora;
            long ausente = agora - a.ultimoPresente;
            if (ausente > seg("abandono-segundos", 30)) {
                terminar(a, false, "⛨ " + nome(atk) + " abandonou o cerco a " + nome(def) + ".");
                continue;
            }
            if (agora >= a.fim) {
                vencer(a, atk, def);
                continue;
            }
            float prog = Math.max(0f, Math.min(1f, (a.fim - agora) / (float) seg("duracao-segundos", 300)));
            long resta = (a.fim - agora) / 1000;
            a.barra.progress(prog);
            a.barra.name(Component.text("Cerco de " + atk.nome + " a " + def.nome + " · " + resta / 60 + ":" + String.format("%02d", resta % 60)
                + (presente ? "" : " · ninguém do atacante perto do estandarte!"), NamedTextColor.RED));
            for (Player pl : Bukkit.getOnlinePlayers()) {
                Dados.Reino r = p.armazem.reinoDe(pl.getUniqueId());
                if (r == atk || r == def) { pl.showBossBar(a.barra); a.vendo.add(pl.getUniqueId()); }
            }
        }
    }

    private void vencer(Ativo a, Dados.Reino atk, Dados.Reino def) {
        double pct = Math.max(0, Math.min(100, p.getConfig().getDouble("cerco.saque-percentual", 20))) / 100.0;
        double saque = Math.floor(def.tesouro * pct);
        def.tesouro -= saque;
        atk.tesouro += saque;
        terminar(a, true, "⚔ " + atk.nome + " venceu o cerco a " + def.nome + " e saqueou " + Painel.formatar(saque) + " coroas do tesouro!");
    }

    private void terminar(Ativo a, boolean venceu, String msg) {
        ativos.remove(a.defensor);
        recarga.put(a.defensor, System.currentTimeMillis() + seg("recarga-horas", 12) * 3600L);
        Block b = a.local.getBlock();
        if (b.getType().name().endsWith("BANNER")) b.setType(Material.AIR);
        for (UUID u : a.vendo) {
            Player pl = Bukkit.getPlayer(u);
            if (pl != null) pl.hideBossBar(a.barra);
        }
        Bukkit.broadcast(Component.text(msg, venceu ? NamedTextColor.GOLD : NamedTextColor.YELLOW));
        p.armazem.salvar();
    }

    /** Ao desligar o servidor: cercos em andamento acabam sem vencedor. */
    public void encerrarTodos() {
        for (Ativo a : List.copyOf(ativos.values())) {
            Block b = a.local.getBlock();
            if (b.getType().name().endsWith("BANNER")) b.setType(Material.AIR);
            ativos.remove(a.defensor);
        }
    }

    private static String nome(Dados.Reino r) { return r == null ? "um reino que caiu" : r.nome; }
}
