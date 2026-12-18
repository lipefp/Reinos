package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import br.reinos.regras.Regras;
import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/**
 * Baú de Estoque Físico da Vila:
 *  - O soberano mira em um Baú, Baú Duplo ou Barril no território e usa /reino estoque.
 *  - A partir daí, a parte da vila produzida pelos trabalhadores (hortas, currais, madeira, pedra,
 *    mineração, caça e produção periódica) é depositada como itens reais dentro desse baú!
 *  - O que não couber (baú cheio ou chunk descarregado) fica aguardando em r.estoque e entra
 *    automaticamente no baú assim que houver espaço.
 */
public final class EstoqueBau implements Listener {
    private final ReinosPlugin p;
    private final Map<String, Long> ultimoAvisoSemBau = new HashMap<>();

    public EstoqueBau(ReinosPlugin p) {
        this.p = p;
    }

    public void iniciar() {
        Bukkit.getPluginManager().registerEvents(this, p);
        Bukkit.getScheduler().runTaskTimer(p, this::tique, 200L, 200L);
    }

    public static Material materialDaCategoria(String cat) {
        if (cat == null) return null;
        String nome = Regras.ITEM_DA_CATEGORIA.get(cat.toLowerCase(Locale.ROOT));
        return nome == null ? null : Material.matchMaterial(nome);
    }

    /** Retorna o bloco do Baú de Estoque se definido, carregado e ainda for um Container (Baú/Barril). */
    public Block blocoBau(Dados.Reino r) {
        if (r == null || r.npc || r.bauEstoque == null || r.bauEstoque.isBlank() || r.mundo == null) return null;
        World w = Bukkit.getWorld(r.mundo);
        if (w == null) return null;
        String[] pts = r.bauEstoque.split(",");
        if (pts.length < 3) return null;
        try {
            int x = Integer.parseInt(pts[0].trim());
            int y = Integer.parseInt(pts[1].trim());
            int z = Integer.parseInt(pts[2].trim());
            if (!w.isChunkLoaded(x >> 4, z >> 4)) return null;
            Block b = w.getBlockAt(x, y, z);
            return b.getState() instanceof Container ? b : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public Inventory inventarioBau(Dados.Reino r) {
        Block b = blocoBau(r);
        if (b == null || !(b.getState() instanceof Container c)) return null;
        return c.getInventory(); // suporta Baú Duplo automaticamente!
    }

    /** Deposita itens reais no Baú de Estoque; o que não couber fica salvo em r.estoque até abrir espaço. */
    public int depositar(Dados.Reino r, String categoria, int qtd) {
        if (r == null || qtd <= 0) return 0;
        if (r.npc) {
            r.estoque.merge(categoria, qtd, Integer::sum);
            return qtd;
        }
        Material mat = materialDaCategoria(categoria);
        Inventory inv = mat == null ? null : inventarioBau(r);
        if (inv == null) {
            r.estoque.merge(categoria, qtd, Integer::sum);
            if (r.bauEstoque == null) avisarSemBau(r);
            return 0;
        }
        int restante = adicionarAoInventario(inv, mat, qtd);
        int entrou = qtd - restante;
        if (entrou > 0) {
            Block b = blocoBau(r);
            if (b != null) {
                b.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, b.getLocation().add(0.5, 1.05, 0.5), 4, 0.25, 0.15, 0.25);
                b.getWorld().playSound(b.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.35f, 1.15f);
            }
        }
        if (restante > 0) {
            r.estoque.merge(categoria, restante, Integer::sum);
        }
        return entrou;
    }

    /** Adiciona qtd unidades de mat num inventário (respeitando maxStackSize) e retorna quanto sobrou sem caber. */
    public static int adicionarAoInventario(Inventory inv, Material mat, int qtd) {
        int falta = qtd;
        int max = Math.max(1, mat.getMaxStackSize());
        while (falta > 0) {
            int lote = Math.min(falta, max);
            Map<Integer, ItemStack> sobra = inv.addItem(new ItemStack(mat, lote));
            int naoCoube = 0;
            for (ItemStack it : sobra.values()) naoCoube += it.getAmount();
            falta -= (lote - naoCoube);
            if (naoCoube > 0) break; // baú cheio
        }
        return falta;
    }

    /** Transfere itens pendentes de r.estoque para dentro do baú físico sempre que houver espaço. */
    public int despejarPendentes(Dados.Reino r) {
        Inventory inv = inventarioBau(r);
        if (inv == null) return 0;
        int totalEntrou = 0;
        for (String cat : new ArrayList<>(r.estoque.keySet())) {
            int pend = r.estoque.getOrDefault(cat, 0);
            if (pend <= 0) continue;
            Material mat = materialDaCategoria(cat);
            if (mat == null) continue;
            int sobra = adicionarAoInventario(inv, mat, pend);
            int entrou = pend - sobra;
            if (entrou > 0) {
                if (sobra <= 0) r.estoque.remove(cat);
                else r.estoque.put(cat, sobra);
                totalEntrou += entrou;
            }
        }
        if (totalEntrou > 0) p.armazem.salvar();
        return totalEntrou;
    }

    /** Conta todos os itens reais dentro do Baú de Estoque agrupados por categoria. */
    public Map<String, Integer> conteudoBau(Dados.Reino r) {
        Map<String, Integer> map = new LinkedHashMap<>();
        Inventory inv = inventarioBau(r);
        if (inv == null) return map;
        for (ItemStack it : inv.getContents()) {
            if (it == null || it.getType().isAir()) continue;
            String cat = Regras.categoria(it.getType().name());
            if (cat != null) map.merge(cat, it.getAmount(), Integer::sum);
        }
        return map;
    }

    /** Quantidade total disponível de uma categoria (dentro do baú físico + pendente em r.estoque). */
    public int totalDisponivel(Dados.Reino r, String categoria) {
        int pend = r.estoque.getOrDefault(categoria, 0);
        if (r.npc) return pend;
        return pend + conteudoBau(r).getOrDefault(categoria, 0);
    }

    /** Deposita um ItemStack específico (ex.: loot de Posto Avançado ou Pedra Rúnica) direto no Baú de Estoque. */
    public boolean depositarItem(Dados.Reino r, ItemStack it) {
        if (r == null || it == null || it.getType().isAir()) return false;
        Inventory inv = inventarioBau(r);
        if (inv == null) return false;
        Map<Integer, ItemStack> sobra = inv.addItem(it.clone());
        return sobra.isEmpty();
    }

    public boolean temBau(Dados.Reino r) {
        return inventarioBau(r) != null;
    }

    /** Retira itens reais do Baú de Estoque primeiro e depois do saldo pendente em r.estoque. */
    public int retirar(Dados.Reino r, String categoria, int qtd) {
        if (r == null || qtd <= 0) return 0;
        int falta = qtd;
        Inventory inv = inventarioBau(r);
        if (inv != null) {
            for (int i = 0; i < inv.getSize() && falta > 0; i++) {
                ItemStack it = inv.getItem(i);
                if (it == null || it.getType().isAir()) continue;
                if (!categoria.equals(Regras.categoria(it.getType().name()))) continue;
                int tirar = Math.min(falta, it.getAmount());
                if (tirar >= it.getAmount()) inv.setItem(i, null);
                else it.setAmount(it.getAmount() - tirar);
                falta -= tirar;
            }
        }
        if (falta > 0) {
            int pend = r.estoque.getOrDefault(categoria, 0);
            int tirar = Math.min(falta, pend);
            if (tirar > 0) {
                int resto = pend - tirar;
                if (resto <= 0) r.estoque.remove(categoria);
                else r.estoque.put(categoria, resto);
                falta -= tirar;
            }
        }
        return qtd - falta;
    }

    private void avisarSemBau(Dados.Reino r) {
        long agora = System.currentTimeMillis();
        if (agora - ultimoAvisoSemBau.getOrDefault(r.id, 0L) < 600_000L) return;
        ultimoAvisoSemBau.put(r.id, agora);
        if (r.dono == null) return;
        Player sob = Bukkit.getPlayer(r.dono);
        if (sob != null) {
            sob.sendMessage(Component.text("📦 Dica: mire em um baú ou barril da sua vila e use /reino estoque para os trabalhadores guardarem os recursos lá dentro!", NamedTextColor.YELLOW));
        }
    }

    private void tique() {
        for (Dados.Reino r : p.armazem.reinos.values()) {
            if (r.npc || r.bauEstoque == null) continue;
            // Transfere produção pronta (offline/periódica) + qualquer item pendente para o baú real
            p.reinos.recolherParaEstoque(r);
            despejarPendentes(r);
        }
    }

    // ------------------------------------------------------------------ comando /reino estoque

    public void comando(Player pl, Dados.Reino r, String[] a) {
        if (r == null) {
            pl.sendMessage(Component.text("Você não tem reino.", NamedTextColor.RED));
            return;
        }
        if (a.length > 1 && a[1].equalsIgnoreCase("remover")) {
            if (!pl.getUniqueId().equals(r.dono)) {
                pl.sendMessage(Component.text("Só o soberano pode desvincular o Baú de Estoque.", NamedTextColor.RED));
                return;
            }
            r.bauEstoque = null;
            p.armazem.salvar();
            pl.sendMessage(Component.text("Baú de Estoque desvinculado. Mire em outro baú/barril e use /reino estoque para definir um novo.", NamedTextColor.YELLOW));
            return;
        }
        Block mirado = pl.getTargetBlockExact(6);
        if (mirado != null && mirado.getState() instanceof Container && (a.length == 1 || a[1].equalsIgnoreCase("definir"))) {
            if (!pl.getUniqueId().equals(r.dono)) {
                pl.sendMessage(Component.text("Só o soberano pode definir o Baú de Estoque da vila.", NamedTextColor.RED));
                return;
            }
            if (p.reinos.reinoEm(mirado.getWorld().getName(), mirado.getX(), mirado.getZ()) != r) {
                pl.sendMessage(Component.text("O Baú de Estoque precisa estar dentro do território de " + r.nome + ".", NamedTextColor.RED));
                return;
            }
            r.bauEstoque = mirado.getX() + "," + mirado.getY() + "," + mirado.getZ();
            p.armazem.salvar();
            p.reinos.recolherParaEstoque(r);
            int entrou = despejarPendentes(r);
            mirado.getWorld().playSound(mirado.getLocation(), Sound.BLOCK_CHEST_CLOSE, 1.0f, 1.1f);
            mirado.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, mirado.getLocation().add(0.5, 1.1, 0.5), 14, 0.4, 0.3, 0.4);
            pl.sendMessage(Component.text("✔ Baú de Estoque de " + r.nome + " definido em " + r.bauEstoque + "!"
                    + (entrou > 0 ? " (" + entrou + " itens que já estavam pendentes foram colocados dentro dele!)" : " Os trabalhadores vão guardar a parte da vila aqui dentro."), NamedTextColor.GREEN));
            return;
        }

        // Sem mirar num baú: mostra o status do Baú de Estoque atual
        if (r.bauEstoque == null) {
            pl.sendMessage(Component.text("📦 " + r.nome + " ainda não tem um Baú de Estoque definido.", NamedTextColor.YELLOW));
            pl.sendMessage(Component.text("Mire em um Baú, Baú Duplo ou Barril dentro da vila e use /reino estoque para definir!", NamedTextColor.GRAY));
            if (!r.estoque.isEmpty()) {
                pl.sendMessage(Component.text("Aguardando baú (pendente): " + r.estoque, NamedTextColor.GRAY));
            }
            return;
        }
        Block b = blocoBau(r);
        Map<String, Integer> noBau = conteudoBau(r);
        pl.sendMessage(Component.text("— Baú de Estoque de " + r.nome + " (" + r.bauEstoque + ") —", NamedTextColor.GOLD));
        pl.sendMessage(Component.text("Itens no baú: " + (noBau.isEmpty() ? "vazio (ou chunk longe)" : noBau.toString()), NamedTextColor.YELLOW));
        if (!r.estoque.isEmpty()) {
            pl.sendMessage(Component.text("Pendente para entrar no baú (se estiver cheio): " + r.estoque, NamedTextColor.GRAY));
        }
        if (b != null && pl.getWorld().equals(b.getWorld()) && pl.getLocation().distanceSquared(b.getLocation()) < 64 * 64) {
            pl.spawnParticle(Particle.END_ROD, b.getLocation().add(0.5, 1.2, 0.5), 12, 0.25, 0.35, 0.25, 0.02);
        }
        pl.sendMessage(Component.text("Para trocar de baú, mire em outro baú/barril e use /reino estoque.", NamedTextColor.DARK_GRAY));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void quebrarBau(BlockBreakEvent e) {
        Block b = e.getBlock();
        if (!(b.getState() instanceof Container)) return;
        Dados.Reino r = p.reinos.reinoEm(b.getWorld().getName(), b.getX(), b.getZ());
        if (r == null || r.bauEstoque == null) return;
        String coords = b.getX() + "," + b.getY() + "," + b.getZ();
        if (!coords.equals(r.bauEstoque)) return;
        Player pl = e.getPlayer();
        if (!pl.getUniqueId().equals(r.dono) && !pl.hasPermission("reinos.admin")) {
            e.setCancelled(true);
            pl.sendMessage(Component.text("Só o soberano pode quebrar o Baú de Estoque de " + r.nome + ".", NamedTextColor.RED));
            return;
        }
        r.bauEstoque = null;
        p.armazem.salvar();
        pl.sendMessage(Component.text("Baú de Estoque removido. Mire em outro baú e use /reino estoque para definir um novo.", NamedTextColor.YELLOW));
    }
}
