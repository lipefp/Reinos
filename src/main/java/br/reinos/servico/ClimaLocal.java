package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import br.reinos.regras.PosicaoBloco;
import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityCombustByBlockEvent;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/**
 * Obelisco do Eclipse: dispositivo colocável que cria uma área localizada de
 * NOITE, CHUVA ou AMBOS (tempestade noturna), protegendo jogadores, cidadãos
 * e criaturas que queimam no sol dentro do raio sem alterar o resto do servidor.
 */
public final class ClimaLocal implements Listener {
    public enum Modo {
        NOITE("Noite Local (Eclipse)"),
        CHUVA("Chuva Local (Nuvem)"),
        AMBOS("Noite + Chuva Local");

        public final String rotulo;
        Modo(String rotulo) { this.rotulo = rotulo; }
        public Modo proximo() {
            return switch (this) {
                case NOITE -> CHUVA;
                case CHUVA -> AMBOS;
                case AMBOS -> NOITE;
            };
        }
    }

    public static final class Dispositivo {
        public final PosicaoBloco pos;
        public final UUID dono;
        public final String reino;
        public Modo modo;
        public int raio;

        Dispositivo(PosicaoBloco pos, UUID dono, String reino, Modo modo, int raio) {
            this.pos = pos;
            this.dono = dono;
            this.reino = reino;
            this.modo = modo;
            this.raio = raio;
        }

        public boolean cobre(Location l) {
            if (l == null || l.getWorld() == null || !l.getWorld().getUID().equals(pos.mundo())) return false;
            double dx = l.getX() - (pos.x() + 0.5);
            double dz = l.getZ() - (pos.z() + 0.5);
            return dx * dx + dz * dz <= (double) raio * raio;
        }
    }

    private final ReinosPlugin p;
    private final File arquivo;
    private final Map<PosicaoBloco, Dispositivo> dispositivos = new LinkedHashMap<>();
    private final Set<UUID> tempoForcado = new HashSet<>();
    private final Set<UUID> climaForcado = new HashSet<>();
    private boolean sujo;

    public ClimaLocal(ReinosPlugin p) {
        this.p = p;
        this.arquivo = new File(p.getDataFolder(), "eclipses.yml");
        carregar();
    }

    public void iniciar() {
        Bukkit.getPluginManager().registerEvents(this, p);
        Bukkit.getScheduler().runTaskTimer(p, this::tique, 20L, 20L);
    }

    public void desligar() {
        salvar();
        for (UUID u : new ArrayList<>(tempoForcado)) {
            Player pl = Bukkit.getPlayer(u);
            if (pl != null) pl.resetPlayerTime();
        }
        for (UUID u : new ArrayList<>(climaForcado)) {
            Player pl = Bukkit.getPlayer(u);
            if (pl != null) pl.resetPlayerWeather();
        }
        tempoForcado.clear();
        climaForcado.clear();
    }

    private int raioPadrao() {
        return Math.max(10, Math.min(64, p.getConfig().getInt("eclipse.raio-padrao", 36)));
    }

    private static PosicaoBloco pos(Block b) {
        return new PosicaoBloco(b.getWorld().getUID(), b.getX(), b.getY(), b.getZ());
    }

    private void carregar() {
        dispositivos.clear();
        if (!arquivo.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(arquivo);
        for (String k : y.getKeys(false)) {
            try {
                ConfigurationSection s = y.getConfigurationSection(k);
                if (s == null) continue;
                PosicaoBloco pb = PosicaoBloco.ler(k);
                UUID dono = s.getString("dono") == null ? null : UUID.fromString(s.getString("dono"));
                String reino = s.getString("reino");
                Modo modo;
                try { modo = Modo.valueOf(s.getString("modo", "NOITE")); }
                catch (IllegalArgumentException e) { modo = Modo.NOITE; }
                int raio = Math.max(10, Math.min(64, s.getInt("raio", raioPadrao())));
                dispositivos.put(pb, new Dispositivo(pb, dono, reino, modo, raio));
            } catch (RuntimeException ex) {
                p.getLogger().warning("Eclipse inválido ignorado: " + k);
            }
        }
    }

    public void salvar() {
        if (!sujo && arquivo.exists()) return;
        YamlConfiguration y = new YamlConfiguration();
        for (Dispositivo d : dispositivos.values()) {
            String k = d.pos.chave() + ".";
            if (d.dono != null) y.set(k + "dono", d.dono.toString());
            if (d.reino != null) y.set(k + "reino", d.reino);
            y.set(k + "modo", d.modo.name());
            y.set(k + "raio", d.raio);
        }
        try {
            br.reinos.dados.ArquivoAtomico.salvar(y, arquivo);
            sujo = false;
        } catch (IOException e) {
            p.getLogger().log(Level.SEVERE, "Falha ao salvar eclipses.yml", e);
        }
    }

    // ------------------------------------------------------------------ consultas

    /** Qualquer modo do Obelisco (NOITE, CHUVA ou AMBOS) protege contra queimadura solar. */
    public boolean protegidoDoSol(Location l) {
        if (l == null || dispositivos.isEmpty()) return false;
        for (Dispositivo d : dispositivos.values()) {
            if (d.cobre(l)) return true;
        }
        return false;
    }

    public boolean emNoiteLocal(Location l) {
        if (l == null || dispositivos.isEmpty()) return false;
        for (Dispositivo d : dispositivos.values()) {
            if ((d.modo == Modo.NOITE || d.modo == Modo.AMBOS) && d.cobre(l)) return true;
        }
        return false;
    }

    public boolean emChuvaLocal(Location l) {
        if (l == null || dispositivos.isEmpty()) return false;
        for (Dispositivo d : dispositivos.values()) {
            if ((d.modo == Modo.CHUVA || d.modo == Modo.AMBOS) && d.cobre(l)) return true;
        }
        return false;
    }

    private Dispositivo maisProximo(Location l, double maxDist) {
        Dispositivo melhor = null;
        double md2 = maxDist * maxDist;
        for (Dispositivo d : dispositivos.values()) {
            if (!l.getWorld().getUID().equals(d.pos.mundo())) continue;
            double dx = l.getX() - (d.pos.x() + 0.5);
            double dy = l.getY() - (d.pos.y() + 0.5);
            double dz = l.getZ() - (d.pos.z() + 0.5);
            double dist2 = dx * dx + dy * dy + dz * dz;
            if (dist2 <= md2) { md2 = dist2; melhor = d; }
        }
        return melhor;
    }

    // ------------------------------------------------------------------ ciclo 1s

    private void tique() {
        // Verifica integridade dos blocos carregados e emite partículas sutis
        for (Dispositivo d : new ArrayList<>(dispositivos.values())) {
            World w = Bukkit.getWorld(d.pos.mundo());
            if (w == null || !w.isChunkLoaded(d.pos.x() >> 4, d.pos.z() >> 4)) continue;
            Block b = w.getBlockAt(d.pos.x(), d.pos.y(), d.pos.z());
            if (b.getType() != Material.CRYING_OBSIDIAN) {
                dispositivos.remove(d.pos);
                sujo = true;
                continue;
            }
            Location topo = b.getLocation().add(0.5, 1.15, 0.5);
            if (d.modo == Modo.NOITE || d.modo == Modo.AMBOS) {
                w.spawnParticle(Particle.PORTAL, topo, 4, 0.25, 0.2, 0.25, 0.02);
            }
            if (d.modo == Modo.CHUVA || d.modo == Modo.AMBOS) {
                w.spawnParticle(Particle.FALLING_WATER, topo.clone().add(0, 0.4, 0), 4, 0.35, 0.1, 0.35, 0.0);
            }
        }

        // Atualiza tempo e clima visual localizado de cada jogador online
        for (Player pl : Bukkit.getOnlinePlayers()) {
            boolean noite = emNoiteLocal(pl.getLocation());
            boolean chuva = emChuvaLocal(pl.getLocation());
            UUID u = pl.getUniqueId();

            if (noite) {
                pl.setPlayerTime(18000L, false);
                tempoForcado.add(u);
            } else if (tempoForcado.remove(u)) {
                pl.resetPlayerTime();
            }

            if (chuva) {
                pl.setPlayerWeather(WeatherType.DOWNFALL);
                climaForcado.add(u);
            } else if (climaForcado.remove(u)) {
                pl.resetPlayerWeather();
            }
        }

        if (sujo) salvar();
    }

    // ------------------------------------------------------------------ eventos

    /** Impede que zumbis, esqueletos, phantoms e outros mobs queimem no sol dentro da área do Obelisco. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void combustaoSolar(EntityCombustEvent e) {
        if (e instanceof EntityCombustByBlockEvent || e instanceof EntityCombustByEntityEvent) return;
        if (protegidoDoSol(e.getEntity().getLocation())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void interagir(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null) return;
        Player pl = e.getPlayer();
        Block clicado = e.getClickedBlock();
        PosicaoBloco chaveClicado = pos(clicado);

        // 1. Clicou num Obelisco já colocado -> alterna modo (NOITE -> CHUVA -> AMBOS)
        Dispositivo existente = dispositivos.get(chaveClicado);
        if (existente != null) {
            e.setCancelled(true);
            if (!podeGerenciar(pl, existente)) {
                pl.sendMessage(Component.text("Este Obelisco do Eclipse pertence a outro jogador/reino.", NamedTextColor.RED));
                return;
            }
            existente.modo = existente.modo.proximo();
            sujo = true;
            salvar();
            pl.playSound(clicado.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.0f, 1.1f);
            pl.sendMessage(Component.text("✦ Obelisco do Eclipse alternado para: " + existente.modo.rotulo
                    + " (raio " + existente.raio + " blocos). Protege do sol dentro da área!", NamedTextColor.LIGHT_PURPLE));
            return;
        }

        // 2. Segurando Obelisco do Eclipse -> coloca no bloco adjacente
        ItemStack mao = e.getItem();
        if (p.itensSistemas == null || !"obelisco_eclipse".equals(p.itensSistemas.id(mao))) return;
        e.setCancelled(true);

        Block alvo = clicado.getRelative(e.getBlockFace());
        if (!alvo.isPassable() || alvo.isLiquid()) {
            pl.sendMessage(Component.text("Sem espaço livre para colocar o Obelisco do Eclipse aqui.", NamedTextColor.RED));
            return;
        }
        if (p.noSpawnProtegido(alvo.getLocation()) && !pl.hasPermission("reinos.admin.territorio")) {
            pl.sendMessage(Component.text("Não é possível instalar o Obelisco no Spawn protegido.", NamedTextColor.RED));
            return;
        }
        Dados.Reino donoTerr = p.reinos.reinoEm(alvo.getWorld().getName(), alvo.getX(), alvo.getZ());
        if (donoTerr != null && !p.reinos.temAcesso(pl.getUniqueId(), donoTerr)) {
            pl.sendMessage(Component.text("Você não pode colocar o Obelisco no território de " + donoTerr.nome + ".", NamedTextColor.RED));
            return;
        }
        int lim = Math.max(1, p.getConfig().getInt("eclipse.maximo-por-jogador", 4));
        long atuais = dispositivos.values().stream().filter(d -> pl.getUniqueId().equals(d.dono)).count();
        if (atuais >= lim && !pl.hasPermission("reinos.admin")) {
            pl.sendMessage(Component.text("Limite de " + lim + " Obeliscos do Eclipse por jogador atingido.", NamedTextColor.RED));
            return;
        }

        alvo.setType(Material.CRYING_OBSIDIAN, true);
        int raio = raioPadrao();
        PosicaoBloco pb = pos(alvo);
        dispositivos.put(pb, new Dispositivo(pb, pl.getUniqueId(), donoTerr == null ? null : donoTerr.id, Modo.NOITE, raio));
        mao.subtract(1);
        pl.getInventory().setItemInMainHand(mao);
        sujo = true;
        salvar();
        alvo.getWorld().playSound(alvo.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_SET_SPAWN, 0.9f, 1.1f);
        pl.sendMessage(Component.text("✦ Obelisco do Eclipse ativado em " + Modo.NOITE.rotulo + " (raio " + raio
                + " blocos)! Clique direito nele para alternar entre Noite, Chuva ou Ambos. Ajuste o raio com /reino eclipse raio <10-64>.", NamedTextColor.LIGHT_PURPLE));
    }

    private boolean podeGerenciar(Player pl, Dispositivo d) {
        if (pl.hasPermission("reinos.admin")) return true;
        if (pl.getUniqueId().equals(d.dono)) return true;
        if (d.reino != null) {
            Dados.Reino r = p.armazem.reinos.get(d.reino);
            if (r != null && (pl.getUniqueId().equals(r.dono) || r.membros.contains(pl.getUniqueId()))) return true;
        }
        return false;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void quebrar(BlockBreakEvent e) {
        PosicaoBloco pb = pos(e.getBlock());
        Dispositivo d = dispositivos.get(pb);
        if (d == null) return;
        if (!podeGerenciar(e.getPlayer(), d)) {
            e.setCancelled(true);
            e.getPlayer().sendMessage(Component.text("Só o dono ou membro do reino pode remover este Obelisco.", NamedTextColor.RED));
            return;
        }
        dispositivos.remove(pb);
        sujo = true;
        salvar();
        e.setDropItems(false);
        e.getBlock().getWorld().dropItemNaturally(e.getBlock().getLocation().add(0.5, 0.5, 0.5),
                p.itensSistemas.criar("obelisco_eclipse"));
        e.getPlayer().sendMessage(Component.text("Obelisco do Eclipse recolhido.", NamedTextColor.YELLOW));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void explosaoEnt(EntityExplodeEvent e) { e.blockList().removeIf(b -> dispositivos.containsKey(pos(b))); }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void explosaoBl(BlockExplodeEvent e) { e.blockList().removeIf(b -> dispositivos.containsKey(pos(b))); }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void pistao1(BlockPistonExtendEvent e) { if (e.getBlocks().stream().anyMatch(b -> dispositivos.containsKey(pos(b)))) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void pistao2(BlockPistonRetractEvent e) { if (e.getBlocks().stream().anyMatch(b -> dispositivos.containsKey(pos(b)))) e.setCancelled(true); }

    @EventHandler
    public void saiu(PlayerQuitEvent e) {
        UUID u = e.getPlayer().getUniqueId();
        tempoForcado.remove(u);
        climaForcado.remove(u);
    }

    // ------------------------------------------------------------------ comando /reino eclipse

    public void comando(Player pl, String[] a) {
        String sub = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "listar";
        switch (sub) {
            case "raio" -> {
                if (a.length < 3) {
                    pl.sendMessage(Component.text("Use /reino eclipse raio <10 a 64> perto do Obelisco.", NamedTextColor.YELLOW));
                    return;
                }
                Dispositivo d = maisProximo(pl.getLocation(), 16);
                if (d == null || !podeGerenciar(pl, d)) {
                    pl.sendMessage(Component.text("Fique a até 16 blocos de um Obelisco seu para mudar o raio.", NamedTextColor.RED));
                    return;
                }
                try {
                    int nr = Math.max(10, Math.min(64, Integer.parseInt(a[2])));
                    d.raio = nr;
                    sujo = true;
                    salvar();
                    pl.sendMessage(Component.text("✔ Raio do Obelisco ajustado para " + nr + " blocos (" + d.modo.rotulo + ").", NamedTextColor.GREEN));
                } catch (NumberFormatException ex) {
                    pl.sendMessage(Component.text("Informe um número entre 10 e 64.", NamedTextColor.RED));
                }
            }
            case "modo" -> {
                Dispositivo d = maisProximo(pl.getLocation(), 16);
                if (d == null || !podeGerenciar(pl, d)) {
                    pl.sendMessage(Component.text("Fique a até 16 blocos de um Obelisco seu.", NamedTextColor.RED));
                    return;
                }
                String m = a.length > 2 ? a[2].toLowerCase(Locale.ROOT) : "";
                d.modo = switch (m) {
                    case "noite" -> Modo.NOITE;
                    case "chuva" -> Modo.CHUVA;
                    case "ambos" -> Modo.AMBOS;
                    default -> d.modo.proximo();
                };
                sujo = true;
                salvar();
                pl.sendMessage(Component.text("✦ Modo do Obelisco: " + d.modo.rotulo + " (raio " + d.raio + " blocos).", NamedTextColor.LIGHT_PURPLE));
            }
            default -> {
                Dados.Reino meu = p.armazem.reinoDe(pl.getUniqueId());
                List<Dispositivo> meus = dispositivos.values().stream()
                        .filter(d -> pl.getUniqueId().equals(d.dono) || (meu != null && meu.id.equals(d.reino))).toList();
                pl.sendMessage(Component.text("— Obeliscos do Eclipse (" + meus.size() + ") —", NamedTextColor.LIGHT_PURPLE));
                if (meus.isEmpty()) {
                    pl.sendMessage(Component.text("Nenhum colocado ainda. Fabrique o Obelisco do Eclipse na bancada (4 Obsidiana + 4 Ametista + 1 Relógio) e coloque no chão!", NamedTextColor.GRAY));
                } else {
                    for (Dispositivo d : meus) {
                        pl.sendMessage(Component.text("• " + d.pos.x() + "," + d.pos.y() + "," + d.pos.z()
                                + " — " + d.modo.rotulo + " · raio " + d.raio + " blocos", NamedTextColor.YELLOW));
                    }
                    pl.sendMessage(Component.text("Clique direito no Obelisco para trocar Noite/Chuva/Ambos · /reino eclipse raio <10-64>", NamedTextColor.GRAY));
                }
            }
        }
    }
}
