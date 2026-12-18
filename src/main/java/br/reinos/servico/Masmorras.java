package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.menu.Menus;
import br.reinos.modelo.Dados;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.inventory.*;

/**
 * Masmorras Co-op Instanciadas (/masmorra):
 *  - 3 masmorras temáticas (Catacumba Sombria, Ruína Atlante, Forja Infernal) em modo Normal ou Difícil.
 *  - 1 a 5 jogadores entram juntos via /masmorra -> 30s para aliados entrarem com /masmorra entrar.
 *  - 4 ondas progressivas + Chefe de Masmorra em arena dedicada no mundo vazio "reinos_masmorra" (sem estragar o mapa!).
 *  - Ninguém perde itens se cair; ao vencer, todos recebem coroas, XP, diamantes e Pedras Rúnicas!
 */
public final class Masmorras implements Listener, CommandExecutor, TabCompleter {

    public enum TipoMasmorra {
        CATACUMBA("catacumba", "Catacumba Sombria", Material.SKELETON_SKULL, Material.DEEPSLATE_BRICKS, Material.CRACKED_DEEPSLATE_BRICKS,
                Material.SOUL_LANTERN, 120, 4, EntityType.ZOMBIE, EntityType.SKELETON, EntityType.WITHER_SKELETON, "Guardião da Cripta"),
        ATLANTE("atlante", "Ruína Atlante", Material.PRISMARINE_SHARD, Material.PRISMARINE_BRICKS, Material.DARK_PRISMARINE,
                Material.SEA_LANTERN, 180, 6, EntityType.DROWNED, EntityType.GUARDIAN, EntityType.DROWNED, "Sentinela das Marés"),
        FORJA("forja", "Forja Infernal", Material.BLAZE_POWDER, Material.POLISHED_BLACKSTONE_BRICKS, Material.MAGMA_BLOCK,
                Material.LANTERN, 240, 8, EntityType.PIGLIN_BRUTE, EntityType.BLAZE, EntityType.WITHER_SKELETON, "Senhor das Cinzas");

        public final String chave;
        public final String nome;
        public final Material icone;
        public final Material piso;
        public final Material detalhe;
        public final Material luz;
        public final int coroasBase;
        public final int diamantesBase;
        public final EntityType mobA, mobB, chefe;
        public final String nomeChefe;

        TipoMasmorra(String chave, String nome, Material icone, Material piso, Material detalhe, Material luz,
                     int coroasBase, int diamantesBase, EntityType mobA, EntityType mobB, EntityType chefe, String nomeChefe) {
            this.chave = chave;
            this.nome = nome;
            this.icone = icone;
            this.piso = piso;
            this.detalhe = detalhe;
            this.luz = luz;
            this.coroasBase = coroasBase;
            this.diamantesBase = diamantesBase;
            this.mobA = mobA;
            this.mobB = mobB;
            this.chefe = chefe;
            this.nomeChefe = nomeChefe;
        }
    }

    private static final class HolderMenu implements InventoryHolder {
        Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    private static final class Sessao {
        final TipoMasmorra tipo;
        final boolean dificil;
        final Set<UUID> grupo = new LinkedHashSet<>();
        final Set<UUID> caidos = new HashSet<>();
        final Map<UUID, Location> retorno = new HashMap<>();
        final Set<UUID> monstros = new HashSet<>();
        final BossBar barra;
        boolean recrutando = true;
        boolean ativa = false;
        int onda = 0; // 1..5 (5 = Chefe)
        long inicioMs = System.currentTimeMillis();

        Sessao(TipoMasmorra tipo, boolean dificil) {
            this.tipo = tipo;
            this.dificil = dificil;
            this.barra = BossBar.bossBar(Component.text("🏰 " + tipo.nome, NamedTextColor.GOLD),
                    1.0f, dificil ? BossBar.Color.RED : BossBar.Color.PURPLE, BossBar.Overlay.NOTCHED_10);
        }
    }

    public static final String MUNDO_MASMORRA = "reinos_masmorra";
    private final ReinosPlugin p;
    private Sessao sessaoAtual = null;

    public Masmorras(ReinosPlugin p) {
        this.p = p;
    }

    public void iniciar() {
        Bukkit.getPluginManager().registerEvents(this, p);
        Bukkit.getScheduler().runTaskTimer(p, this::tique, 20L, 20L);
    }

    public boolean emMasmorra(Player pl) {
        return sessaoAtual != null && sessaoAtual.ativa && sessaoAtual.grupo.contains(pl.getUniqueId());
    }

    private World obterMundoArena() {
        World w = Bukkit.getWorld(MUNDO_MASMORRA);
        if (w != null) return w;
        WorldCreator wc = new WorldCreator(MUNDO_MASMORRA);
        wc.environment(World.Environment.NORMAL);
        wc.generator(new ChunkGenerator() {});
        w = Bukkit.createWorld(wc);
        if (w != null) {
            w.setGameRule(GameRule.DO_MOB_SPAWNING, false);
            w.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
            w.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
            w.setGameRule(GameRule.KEEP_INVENTORY, true);
            w.setTime(18000L);
        }
        return w;
    }

    private void construirArena(World w, TipoMasmorra tipo) {
        int cy = 80;
        for (int x = -13; x <= 13; x++) {
            for (int z = -13; z <= 13; z++) {
                boolean borda = Math.abs(x) == 13 || Math.abs(z) == 13;
                for (int y = cy; y <= cy + 7; y++) {
                    if (y == cy) {
                        Material m = ((x + z) % 4 == 0) ? tipo.detalhe : tipo.piso;
                        w.getBlockAt(x, y, z).setType(m, false);
                    } else if (borda && y <= cy + 5) {
                        w.getBlockAt(x, y, z).setType(y == cy + 5 ? Material.STONE_BRICK_SLAB : tipo.piso, false);
                    } else {
                        w.getBlockAt(x, y, z).setType(Material.AIR, false);
                    }
                }
            }
        }
        // 4 pilares iluminados
        int[][] pil = {{-7, -7}, {7, -7}, {-7, 7}, {7, 7}};
        for (int[] c : pil) {
            for (int y = cy + 1; y <= cy + 4; y++) w.getBlockAt(c[0], y, c[1]).setType(tipo.piso, false);
            w.getBlockAt(c[0], cy + 5, c[1]).setType(tipo.luz, false);
        }
    }

    private void abrirRecrutamento(Player lider, TipoMasmorra tipo, boolean dificil) {
        if (sessaoAtual != null) {
            lider.sendMessage(Component.text("Já há uma expedição em andamento ou recrutando! Use /masmorra entrar.", NamedTextColor.RED));
            return;
        }
        if (p.aventura != null && p.aventura.emCombate(lider)) {
            lider.sendMessage(Component.text("Saia de combate antes de iniciar uma Masmorra.", NamedTextColor.RED));
            return;
        }
        Sessao s = new Sessao(tipo, dificil);
        s.grupo.add(lider.getUniqueId());
        sessaoAtual = s;

        Bukkit.broadcast(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.DARK_PURPLE));
        Bukkit.broadcast(Component.text(" 🏰 MASMORRA CO-OP: " + lider.getName() + " abriu " + tipo.nome
                + (dificil ? " [DIFÍCIL 2×]" : " [Normal]") + "!", NamedTextColor.LIGHT_PURPLE));
        Bukkit.broadcast(Component.text(" Digite /masmorra entrar em até 30s para participar (até 5 jogadores, sem perder itens)!", NamedTextColor.GOLD));
        Bukkit.broadcast(Component.text("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━", NamedTextColor.DARK_PURPLE));

        Bukkit.getScheduler().runTaskLater(p, () -> iniciarCorrida(s), 30L * 20L);
    }

    private void iniciarCorrida(Sessao s) {
        if (sessaoAtual != s || !s.recrutando) return;
        s.recrutando = false;
        s.grupo.removeIf(u -> Bukkit.getPlayer(u) == null);
        if (s.grupo.isEmpty()) {
            sessaoAtual = null;
            return;
        }
        World w = obterMundoArena();
        if (w == null) {
            sessaoAtual = null;
            return;
        }
        // Limpa mobs antigos
        for (Entity e : w.getEntities()) if (e instanceof Monster) e.remove();
        construirArena(w, s.tipo);
        s.ativa = true;
        s.inicioMs = System.currentTimeMillis();

        Location spawn = new Location(w, 0.5, 81.2, 8.5, 180f, 0f);
        for (UUID u : s.grupo) {
            Player pl = Bukkit.getPlayer(u);
            if (pl == null) continue;
            s.retorno.put(u, pl.getLocation().clone());
            pl.teleport(spawn);
            pl.showBossBar(s.barra);
            pl.sendMessage(Component.text("🏰 A Masmorra " + s.tipo.nome + " começou! Sobrevivam às 4 ondas e ao Chefe!", NamedTextColor.GOLD));
        }
        lancarOnda(s, 1);
    }

    private void lancarOnda(Sessao s, int onda) {
        World w = Bukkit.getWorld(MUNDO_MASMORRA);
        if (w == null || !s.ativa) return;
        s.onda = onda;
        s.monstros.clear();

        int jogadores = Math.max(1, s.grupo.size());
        double multVida = (s.dificil ? 1.55 : 1.0) * (1.0 + (jogadores - 1) * 0.25);

        if (onda <= 4) {
            int qtd = (3 + onda * 2) + (jogadores - 1) * 2;
            for (int i = 0; i < qtd; i++) {
                double ang = (Math.PI * 2 * i) / qtd;
                Location loc = new Location(w, Math.cos(ang) * 9.0, 81.2, Math.sin(ang) * 9.0 - 2.0);
                EntityType et = (i % 2 == 0) ? s.tipo.mobA : s.tipo.mobB;
                LivingEntity m = (LivingEntity) w.spawnEntity(loc, et);
                var hp = m.getAttribute(Attribute.MAX_HEALTH);
                if (hp != null) { hp.setBaseValue(hp.getBaseValue() * multVida); m.setHealth(hp.getBaseValue()); }
                m.setRemoveWhenFarAway(false);
                s.monstros.add(m.getUniqueId());
            }
            avisoGrupo(s, "⚔ Onda " + onda + "/4 — " + qtd + " inimigos surgiram!", NamedTextColor.YELLOW);
        } else {
            Location loc = new Location(w, 0.5, 81.2, -6.5);
            LivingEntity boss = (LivingEntity) w.spawnEntity(loc, s.tipo.chefe);
            boss.customName(Component.text("☠ " + s.tipo.nomeChefe, NamedTextColor.RED, TextDecoration.BOLD));
            boss.setCustomNameVisible(true);
            var hp = boss.getAttribute(Attribute.MAX_HEALTH);
            double vidaChefe = (140.0 + jogadores * 40.0) * (s.dificil ? 1.5 : 1.0);
            if (hp != null) { hp.setBaseValue(vidaChefe); boss.setHealth(vidaChefe); }
            var scale = boss.getAttribute(Attribute.SCALE);
            if (scale != null) scale.setBaseValue(1.3);
            boss.setRemoveWhenFarAway(false);
            s.monstros.add(boss.getUniqueId());
            avisoGrupo(s, "☠ CHEFE DA MASMORRA: " + s.tipo.nomeChefe + " surgiu!", NamedTextColor.DARK_RED);
        }
    }

    private void tique() {
        Sessao s = sessaoAtual;
        if (s == null || !s.ativa) return;

        // Tempo limite: 15 minutos
        if (System.currentTimeMillis() - s.inicioMs > 15 * 60_000L) {
            encerrar(s, false, "O tempo da masmorra acabou!");
            return;
        }

        // Remove monstros mortos/inválidos
        s.monstros.removeIf(id -> {
            Entity e = Bukkit.getEntity(id);
            return e == null || !e.isValid() || e.isDead();
        });

        // Verifica se todos os jogadores vivos caíram ou saíram
        boolean alguemVivo = false;
        for (UUID u : s.grupo) {
            Player pl = Bukkit.getPlayer(u);
            if (pl != null && !s.caidos.contains(u) && pl.getWorld().getName().equals(MUNDO_MASMORRA)) {
                alguemVivo = true;
            }
        }
        if (!alguemVivo) {
            encerrar(s, false, "Todos os aventureiros caíram na masmorra!");
            return;
        }

        String rotulo = s.onda <= 4 ? ("Onda " + s.onda + "/4 · Inimigos: " + s.monstros.size()) : ("CHEFE: " + s.tipo.nomeChefe);
        s.barra.name(Component.text("🏰 " + s.tipo.nome + " — " + rotulo, NamedTextColor.GOLD));
        s.barra.progress(s.onda <= 4 ? Math.min(1f, s.onda / 5f) : 1f);

        if (s.monstros.isEmpty()) {
            if (s.onda < 5) {
                lancarOnda(s, s.onda + 1);
            } else {
                encerrar(s, true, "Vitória épica na " + s.tipo.nome + "!");
            }
        }
    }

    private void encerrar(Sessao s, boolean vitoria, String motivo) {
        if (sessaoAtual != s) return;
        s.ativa = false;
        sessaoAtual = null;

        World w = Bukkit.getWorld(MUNDO_MASMORRA);
        if (w != null) for (Entity e : w.getEntities()) if (e instanceof Monster) e.remove();

        double mult = s.dificil ? 2.0 : 1.0;
        int coroas = (int) Math.round(s.tipo.coroasBase * mult);
        int diamantes = (int) Math.round(s.tipo.diamantesBase * mult);

        for (UUID u : s.grupo) {
            Player pl = Bukkit.getPlayer(u);
            if (pl == null) continue;
            pl.hideBossBar(s.barra);
            if (pl.getGameMode() == GameMode.SPECTATOR) pl.setGameMode(GameMode.SURVIVAL);
            Location ret = s.retorno.get(u);
            if (ret != null) pl.teleport(ret);
            var max = pl.getAttribute(Attribute.MAX_HEALTH);
            if (max != null) pl.setHealth(max.getValue());
            pl.setFireTicks(0);

            if (vitoria) {
                Dados.Jogador j = p.armazem.jogador(pl.getUniqueId(), pl.getName());
                j.coroas += coroas;
                pl.getInventory().addItem(new ItemStack(Material.DIAMOND, diamantes));
                if (p.runas != null && (s.dificil || s.tipo != TipoMasmorra.CATACUMBA || ThreadLocalRandom.current().nextDouble() < 0.5)) {
                    pl.getInventory().addItem(p.runas.criarPedraAleatoria());
                }
                if (p.aventura != null) p.aventura.atividade(pl, "masmorra_" + s.tipo.chave);
                pl.sendMessage(Component.text("🏆 " + motivo + " Recompensa: +" + coroas + " coroas, +" + diamantes + " diamantes"
                        + (p.runas != null ? " e Pedra Rúnica!" : "!"), NamedTextColor.GOLD));
                pl.playSound(pl.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1.1f);
            } else {
                pl.sendMessage(Component.text("✖ " + motivo + " Seus itens foram preservados.", NamedTextColor.RED));
            }
        }
        p.armazem.salvar();
        if (vitoria) {
            Bukkit.broadcast(Component.text("🏰 Um grupo de " + s.grupo.size() + " aventureiro(s) conquistou a Masmorra "
                    + s.tipo.nome + (s.dificil ? " [DIFÍCIL]" : "") + "!", NamedTextColor.LIGHT_PURPLE));
        }
    }

    private void avisoGrupo(Sessao s, String txt, TextColor cor) {
        for (UUID u : s.grupo) {
            Player pl = Bukkit.getPlayer(u);
            if (pl != null) {
                pl.sendMessage(Component.text(txt, cor));
                pl.playSound(pl.getLocation(), Sound.EVENT_RAID_HORN, 0.7f, 1.1f);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void danoFatalMasmorra(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player pl) || !emMasmorra(pl)) return;
        if (e.getFinalDamage() >= pl.getHealth()) {
            e.setCancelled(true);
            pl.setHealth(pl.getAttribute(Attribute.MAX_HEALTH).getValue());
            sessaoAtual.caidos.add(pl.getUniqueId());
            pl.setGameMode(GameMode.SPECTATOR);
            pl.sendMessage(Component.text("☠ Você caiu! Ficará assistindo até o grupo vencer ou cair (seus itens estão salvos).", NamedTextColor.RED));
        }
    }

    @EventHandler
    public void saiu(PlayerQuitEvent e) {
        Sessao s = sessaoAtual;
        if (s == null) return;
        UUID u = e.getPlayer().getUniqueId();
        if (s.grupo.remove(u)) {
            e.getPlayer().hideBossBar(s.barra);
            Location ret = s.retorno.remove(u);
            if (ret != null && e.getPlayer().getWorld().getName().equals(MUNDO_MASMORRA)) {
                e.getPlayer().teleport(ret);
            }
        }
    }

    // ------------------------------------------------------------------ GUI /masmorra

    private static ItemStack icone(Material m, String nome, TextColor cor, List<String> lore) {
        ItemStack it = new ItemStack(m);
        it.setData(DataComponentTypes.ITEM_NAME, Component.text(nome, cor));
        it.setData(DataComponentTypes.LORE, ItemLore.lore(lore.stream()
                .map(s -> Component.text(s, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)).toList()));
        it.unsetData(DataComponentTypes.ATTRIBUTE_MODIFIERS);
        return it;
    }

    public void abrirMenu(Player pl) {
        HolderMenu h = new HolderMenu();
        Inventory inv = Bukkit.createInventory(h, 27, Menus.titulo(Menus.TALENTOS, "Masmorras Co-op"));
        h.inv = inv;
        int[] slots = {11, 13, 15};
        TipoMasmorra[] tipos = TipoMasmorra.values();
        for (int i = 0; i < tipos.length; i++) {
            TipoMasmorra t = tipos[i];
            inv.setItem(slots[i], icone(t.icone, "🏰 " + t.nome, NamedTextColor.GOLD, List.of(
                    "4 Ondas + Chefe: " + t.nomeChefe,
                    "Normal: +" + t.coroasBase + " coroas, +" + t.diamantesBase + " diamantes",
                    "Difícil: RECOMPENSA 2× + Pedra Rúnica garantida!",
                    "",
                    "▶ Clique esquerdo: abrir [Normal]",
                    "▶ Clique direito: abrir [Difícil 2×]")));
        }
        pl.openInventory(inv);
    }

    @EventHandler
    public void clicar(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof HolderMenu)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player pl)) return;
        int idx = e.getRawSlot() == 11 ? 0 : (e.getRawSlot() == 13 ? 1 : (e.getRawSlot() == 15 ? 2 : -1));
        if (idx < 0) return;
        pl.closeInventory();
        abrirRecrutamento(pl, TipoMasmorra.values()[idx], e.isRightClick());
    }

    @EventHandler public void arrastar(InventoryDragEvent e) { if (e.getView().getTopInventory().getHolder() instanceof HolderMenu) e.setCancelled(true); }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        if (!(s instanceof Player pl)) { s.sendMessage("Use dentro do jogo."); return true; }
        if (args.length >= 1 && args[0].equalsIgnoreCase("entrar")) {
            if (sessaoAtual == null || !sessaoAtual.recrutando) {
                pl.sendMessage(Component.text("Nenhuma masmorra recrutando agora. Abra uma com /masmorra!", NamedTextColor.RED));
                return true;
            }
            if (sessaoAtual.grupo.size() >= 5) {
                pl.sendMessage(Component.text("O grupo já está cheio (5/5 jogadores)!", NamedTextColor.RED));
                return true;
            }
            if (sessaoAtual.grupo.add(pl.getUniqueId())) {
                Bukkit.broadcast(Component.text("🏰 " + pl.getName() + " entrou na expedição " + sessaoAtual.tipo.nome
                        + " (" + sessaoAtual.grupo.size() + "/5)!", NamedTextColor.GREEN));
            }
            return true;
        }
        if (args.length >= 1 && args[0].equalsIgnoreCase("sair")) {
            if (sessaoAtual != null && sessaoAtual.grupo.remove(pl.getUniqueId())) {
                pl.hideBossBar(sessaoAtual.barra);
                if (pl.getGameMode() == GameMode.SPECTATOR) pl.setGameMode(GameMode.SURVIVAL);
                Location ret = sessaoAtual.retorno.remove(pl.getUniqueId());
                if (ret != null) pl.teleport(ret);
                pl.sendMessage(Component.text("Você saiu da masmorra.", NamedTextColor.YELLOW));
            }
            return true;
        }
        abrirMenu(pl);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String alias, String[] args) {
        return args.length == 1 ? List.of("entrar", "sair") : List.of();
    }
}
