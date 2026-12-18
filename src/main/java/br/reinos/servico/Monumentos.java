package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.menu.Menus;
import br.reinos.modelo.Dados;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerExpChangeEvent;
import org.bukkit.inventory.*;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Sistema 3 — Monumentos da Vila com Buffs Reais (Motivo para construir grande!).
 *  Detecta automaticamente estruturas reais dentro do território de cada reino:
 *   - QUARTEL:        >= 2 Rebolos ou Suportes de Armadura + >= 4 Grades de Ferro/Correntes + >= 1 Alvo/Sino
 *                     => +2 Guardas da Vila extras, +30% dano e equipamento de diamante!
 *   - BIBLIOTECA:     >= 15 Estantes de Livros + >= 1 Mesa de Encantamento + >= 1 Atril
 *                     => +20% XP de aventura e +25% XP vanilla para membros!
 *   - GRANDE_MERCADO: >= 2 Barris/Baús + >= 1 Sino + >= 4 Lanternas + >= 6 Lãs/Tapetes
 *                     => Mercador da Vila paga +15% a mais e traz 5 Ofertas do Dia!
 *   - SANTUARIO:      >= 1 Sinalizador (ou Obsidiana Chorona / Bloco de Ouro) + >= 4 Velas/Lanternas + >= 8 Quartzo/Prismarinho/Ardósia
 *                     => Regeneração I leve dentro do território e -40% prejuízo em raids!
 */
public final class Monumentos implements Listener, CommandExecutor {

    public enum TipoMonumento {
        QUARTEL("Quartel da Guarda", Material.IRON_SWORD,
                "Libera +2 Guardas da Vila com +30% de dano e armadura/espada de diamante.",
                "2 Rebolos ou Suportes de Armadura · 4 Grades de Ferro/Correntes · 1 Alvo ou Sino"),
        BIBLIOTECA("Grande Biblioteca", Material.BOOKSHELF,
                "+20% de XP de aventura e +25% de XP vanilla em mineração/combate.",
                "15 Estantes de Livros · 1 Mesa de Encantamento · 1 Atril"),
        GRANDE_MERCADO("Grande Mercado", Material.EMERALD,
                "Mercador da Vila paga +15% a mais e traz 5 Ofertas do Dia (em vez de 3).",
                "2 Barris/Baús · 1 Sino · 4 Lanternas · 6 Blocos de Lã ou Tapetes"),
        SANTUARIO("Santuário Sagrado", Material.BEACON,
                "Regeneração I para membros dentro do território e -40% de dano/saque em raids.",
                "1 Sinalizador (ou Obsidiana Chorona/Bloco de Ouro) · 4 Velas/Lanternas · 8 Quartzo/Prismarinho/Tijolos de Ardósia");

        public final String nome;
        public final Material icone;
        public final String beneficio;
        public final String requisitos;

        TipoMonumento(String nome, Material icone, String beneficio, String requisitos) {
            this.nome = nome;
            this.icone = icone;
            this.beneficio = beneficio;
            this.requisitos = requisitos;
        }
    }

    public static final class StatusReino {
        public final EnumSet<TipoMonumento> ativos = EnumSet.noneOf(TipoMonumento.class);
        public int estantes, mesasEnc, atris;
        public int rebolosOuSuportes, grades, alvosOuSinos;
        public int barrisOuBaus, sinos, lanternas, las;
        public int altares, velasOuLanternas, pedrasNobres;
        public long atualizadoEm;
    }

    private static final class HolderMon implements InventoryHolder {
        final String reinoId;
        Inventory inv;
        HolderMon(String reinoId) { this.reinoId = reinoId; }
        @Override public Inventory getInventory() { return inv; }
    }

    private final ReinosPlugin p;
    private final Map<String, StatusReino> cache = new HashMap<>();

    public Monumentos(ReinosPlugin p) {
        this.p = p;
    }

    public void iniciar() {
        Bukkit.getPluginManager().registerEvents(this, p);
        Bukkit.getScheduler().runTaskTimer(p, this::tique, 80L, 100L);
    }

    public boolean tem(Dados.Reino r, TipoMonumento tipo) {
        if (r == null) return false;
        StatusReino st = cache.get(r.id);
        return st != null && st.ativos.contains(tipo);
    }

    public boolean temJogador(Player pl, TipoMonumento tipo) {
        Dados.Reino r = p.armazem.reinoDe(pl.getUniqueId());
        return tem(r, tipo);
    }

    public int guardasExtras(Dados.Reino r) { return tem(r, TipoMonumento.QUARTEL) ? 2 : 0; }
    public double multDanoGuardas(Dados.Reino r) { return tem(r, TipoMonumento.QUARTEL) ? 1.30 : 1.0; }
    public double multXpAventura(Player pl) { return temJogador(pl, TipoMonumento.BIBLIOTECA) ? 1.20 : 1.0; }
    public double multVendaMercador(Dados.Reino r) { return tem(r, TipoMonumento.GRANDE_MERCADO) ? 1.15 : 1.0; }
    public int ofertasMercador(Dados.Reino r) { return tem(r, TipoMonumento.GRANDE_MERCADO) ? 5 : 3; }
    public double multPerdaRaid(Dados.Reino r) { return tem(r, TipoMonumento.SANTUARIO) ? 0.60 : 1.0; }

    /** Escaneia os blocos do território carregado do reino e atualiza os monumentos ativos. */
    public StatusReino escanear(Dados.Reino r) {
        StatusReino st = new StatusReino();
        st.atualizadoEm = System.currentTimeMillis();
        if (r == null) return st;
        Location centro = p.vida.centro(r);
        if (centro == null) {
            cache.put(r.id, st);
            return st;
        }
        World w = centro.getWorld();
        int raio = Math.min(48, Math.max(16, r.raio()));
        int minY = Math.max(w.getMinHeight(), centro.getBlockY() - 12);
        int maxY = Math.min(w.getMaxHeight() - 1, centro.getBlockY() + 24);
        int cx = centro.getBlockX(), cz = centro.getBlockZ();

        // Suportes de armadura no território contam para o Quartel
        for (org.bukkit.entity.Entity en : w.getNearbyEntities(centro, raio, 24, raio)) {
            if (en instanceof org.bukkit.entity.ArmorStand) st.rebolosOuSuportes++;
        }

        for (int x = cx - raio; x <= cx + raio; x++) {
            for (int z = cz - raio; z <= cz + raio; z++) {
                if ((x - cx) * (x - cx) + (z - cz) * (z - cz) > raio * raio) continue;
                if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
                for (int y = minY; y <= maxY; y++) {
                    Material m = w.getBlockAt(x, y, z).getType();
                    if (m.isAir() || m == Material.STONE || m == Material.DIRT || m == Material.GRASS_BLOCK
                            || m == Material.DEEPSLATE || m == Material.WATER || m == Material.SAND) continue;
                    String n = m.name();
                    if (m == Material.BOOKSHELF || m == Material.CHISELED_BOOKSHELF) st.estantes++;
                    else if (m == Material.ENCHANTING_TABLE) st.mesasEnc++;
                    else if (m == Material.LECTERN) st.atris++;
                    else if (m == Material.GRINDSTONE) st.rebolosOuSuportes++;
                    else if (m == Material.IRON_BARS || n.equals("CHAIN") || n.equals("IRON_CHAIN")) st.grades++;
                    else if (m == Material.TARGET) st.alvosOuSinos++;
                    else if (m == Material.BELL) { st.alvosOuSinos++; st.sinos++; }
                    else if (m == Material.BARREL || m == Material.CHEST || m == Material.TRAPPED_CHEST) st.barrisOuBaus++;
                    else if (m == Material.LANTERN || m == Material.SOUL_LANTERN || m == Material.SEA_LANTERN) {
                        st.lanternas++; st.velasOuLanternas++;
                    } else if (n.endsWith("_CANDLE") || m == Material.CANDLE) st.velasOuLanternas++;
                    else if (n.endsWith("_WOOL") || n.endsWith("_CARPET")) st.las++;
                    else if (m == Material.BEACON || m == Material.CRYING_OBSIDIAN || m == Material.GOLD_BLOCK) st.altares++;
                    else if (n.contains("QUARTZ") || n.contains("PRISMARINE") || m == Material.DEEPSLATE_BRICKS
                            || m == Material.POLISHED_BLACKSTONE_BRICKS) st.pedrasNobres++;
                }
            }
        }

        if (st.rebolosOuSuportes >= 2 && st.grades >= 4 && st.alvosOuSinos >= 1) st.ativos.add(TipoMonumento.QUARTEL);
        if (st.estantes >= 15 && st.mesasEnc >= 1 && st.atris >= 1) st.ativos.add(TipoMonumento.BIBLIOTECA);
        if (st.barrisOuBaus >= 2 && st.sinos >= 1 && st.lanternas >= 4 && st.las >= 6) st.ativos.add(TipoMonumento.GRANDE_MERCADO);
        if (st.altares >= 1 && st.velasOuLanternas >= 4 && st.pedrasNobres >= 8) st.ativos.add(TipoMonumento.SANTUARIO);

        StatusReino antigo = cache.put(r.id, st);
        if (antigo != null) {
            for (TipoMonumento t : st.ativos) {
                if (!antigo.ativos.contains(t)) {
                    for (UUID u : r.membros) {
                        Player pl = Bukkit.getPlayer(u);
                        if (pl != null) {
                            pl.sendMessage(Component.text("🏛 Monumento ativado em " + r.nome + ": "
                                    + t.nome + "! " + t.beneficio, NamedTextColor.GOLD));
                            pl.playSound(pl.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1.2f);
                        }
                    }
                }
            }
        }
        return st;
    }

    private void tique() {
        long agora = System.currentTimeMillis();
        // Re-escaneia reinos com membros online a cada 45s
        for (Dados.Reino r : p.armazem.reinos.values()) {
            if (r.npc) continue;
            boolean temOnline = r.membros.stream().anyMatch(u -> Bukkit.getPlayer(u) != null);
            if (!temOnline) continue;
            StatusReino st = cache.get(r.id);
            if (st == null || agora - st.atualizadoEm > 45_000L) {
                escanear(r);
            }
        }
        // Santuário: aplica Regeneração I leve aos membros dentro do próprio território
        for (Player pl : Bukkit.getOnlinePlayers()) {
            if (pl.getGameMode() != GameMode.SURVIVAL || pl.isDead()) continue;
            Dados.Reino r = p.armazem.reinoDe(pl.getUniqueId());
            if (r == null || !tem(r, TipoMonumento.SANTUARIO)) continue;
            Dados.Reino onde = p.reinos.reinoEm(pl.getWorld().getName(), pl.getLocation().getBlockX(), pl.getLocation().getBlockZ());
            if (onde != null && onde.id.equals(r.id)) {
                pl.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 140, 0, true, false, false));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void xpVanilla(PlayerExpChangeEvent e) {
        if (e.getAmount() > 0 && temJogador(e.getPlayer(), TipoMonumento.BIBLIOTECA)) {
            e.setAmount((int) Math.ceil(e.getAmount() * 1.25));
        }
    }

    // ------------------------------------------------------------------ GUI /monumentos

    private static ItemStack icone(Material m, String nome, TextColor cor, List<String> lore, boolean brilho) {
        ItemStack it = new ItemStack(m);
        it.setData(DataComponentTypes.ITEM_NAME, Component.text(nome, cor));
        List<Component> l = new ArrayList<>();
        for (String s : lore) l.add(Component.text(s, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
        it.setData(DataComponentTypes.LORE, ItemLore.lore(l));
        it.unsetData(DataComponentTypes.ATTRIBUTE_MODIFIERS);
        if (brilho) it.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        return it;
    }

    public void abrir(Player pl) {
        Dados.Reino r = p.armazem.reinoDe(pl.getUniqueId());
        if (r == null) {
            pl.sendMessage(Component.text("Você precisa fazer parte de um reino para construir Monumentos.", NamedTextColor.RED));
            return;
        }
        StatusReino st = escanear(r);
        HolderMon h = new HolderMon(r.id);
        Inventory inv = Bukkit.createInventory(h, 27, Menus.titulo(Menus.TALENTOS, "Monumentos · " + r.nome));
        h.inv = inv;

        int[] slots = {10, 12, 14, 16};
        TipoMonumento[] tipos = TipoMonumento.values();
        for (int i = 0; i < tipos.length; i++) {
            TipoMonumento t = tipos[i];
            boolean ativo = st.ativos.contains(t);
            List<String> lore = new ArrayList<>();
            lore.add(ativo ? "✔ ATIVO NO SEU REINO!" : "✖ Ainda não concluído");
            lore.add("");
            lore.add("Benefício:");
            lore.add(t.beneficio);
            lore.add("");
            lore.add("Progresso detectado na vila:");
            switch (t) {
                case QUARTEL -> {
                    lore.add("• Rebolos/Suportes: " + Math.min(2, st.rebolosOuSuportes) + "/2");
                    lore.add("• Grades/Correntes: " + Math.min(4, st.grades) + "/4");
                    lore.add("• Alvo ou Sino: " + Math.min(1, st.alvosOuSinos) + "/1");
                }
                case BIBLIOTECA -> {
                    lore.add("• Estantes: " + Math.min(15, st.estantes) + "/15");
                    lore.add("• Mesa de Encantamento: " + Math.min(1, st.mesasEnc) + "/1");
                    lore.add("• Atril: " + Math.min(1, st.atris) + "/1");
                }
                case GRANDE_MERCADO -> {
                    lore.add("• Barris/Baús: " + Math.min(2, st.barrisOuBaus) + "/2");
                    lore.add("• Sino: " + Math.min(1, st.sinos) + "/1");
                    lore.add("• Lanternas: " + Math.min(4, st.lanternas) + "/4");
                    lore.add("• Lãs/Tapetes: " + Math.min(6, st.las) + "/6");
                }
                case SANTUARIO -> {
                    lore.add("• Altar (Sinalizador/Obsidiana Chorona/Ouro): " + Math.min(1, st.altares) + "/1");
                    lore.add("• Velas/Lanternas: " + Math.min(4, st.velasOuLanternas) + "/4");
                    lore.add("• Pedras Nobres (Quartzo/Prismarinho/Ardósia): " + Math.min(8, st.pedrasNobres) + "/8");
                }
            }
            inv.setItem(slots[i], icone(t.icone, (ativo ? "✔ " : "✖ ") + t.nome,
                    ativo ? NamedTextColor.GREEN : NamedTextColor.GOLD, lore, ativo));
        }

        inv.setItem(22, icone(Material.COMPASS, "Re-escanear Território", NamedTextColor.AQUA,
                List.of("Ativos: " + st.ativos.size() + "/4", "Clique para atualizar após construir!"), false));
        pl.openInventory(inv);
    }

    @EventHandler
    public void clicar(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof HolderMon)) return;
        e.setCancelled(true);
        if (e.getWhoClicked() instanceof Player pl && e.getRawSlot() == 22) {
            pl.playSound(pl.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.2f);
            abrir(pl);
        }
    }

    @EventHandler
    public void arrastar(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof HolderMon) e.setCancelled(true);
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        if (!(s instanceof Player pl)) { s.sendMessage("Use dentro do jogo."); return true; }
        abrir(pl);
        return true;
    }
}
