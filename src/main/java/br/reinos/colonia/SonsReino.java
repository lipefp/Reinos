package br.reinos.colonia;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import br.reinos.regras.LimiteSons;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Player;

/**
 * Sons da Renaissance A07: trabalho, construção, alerta e menu.
 * Desligado, nada muda. Ligado, troca o som repetido do jogo por um próprio, com volume e intervalo do config.yml.
 * Cada tipo usa um controle de volume que o jogador já tem no Minecraft.
 */
public final class SonsReino {
    public static final String CHAVE = "interface.sons.";
    /** Profissões com som no pack. As que ainda não têm tarefa no jogo ficam prontas para uso. */
    public static final List<String> OFICIOS = List.of("lenhador", "fazendeiro", "coletor", "minerador", "ferreiro", "cacador", "pescador", "construtor", "mercador", "guarda");
    private static final double ALCANCE = 16 * 16;

    public enum Tipo {
        TRABALHO(SoundCategory.NEUTRAL, 0.45), CONSTRUCAO(SoundCategory.BLOCKS, 0.8), ALERTA(SoundCategory.HOSTILE, 0.6), MENU(SoundCategory.MASTER, 0.4);

        final SoundCategory controle;
        final double volume;

        Tipo(SoundCategory controle, double volume) { this.controle = controle; this.volume = volume; }
    }

    private final ReinosPlugin plugin;
    private final HutsJogo jogo;
    private final LimiteSons limite = new LimiteSons();
    private Map<String, Integer> niveis;

    public SonsReino(ReinosPlugin plugin, HutsJogo jogo) {
        this.plugin = plugin;
        this.jogo = jogo;
    }

    public boolean ligado() { return plugin.getConfig().getBoolean(CHAVE + "ativo", false); }

    private float volume(Tipo tipo) {
        double v = plugin.getConfig().getDouble(CHAVE + "volume." + tipo.name().toLowerCase(java.util.Locale.ROOT), tipo.volume);
        return Double.isFinite(v) ? (float)Math.clamp(v, 0.0, 1.0) : 0;
    }

    private long intervalo(String nome, long padrao) { return Math.max(0L, plugin.getConfig().getLong(CHAVE + "intervalo-ms." + nome, padrao)); }

    /** Som próprio para quem tem o pack deste JAR; som do jogo, no mesmo volume, para os demais. */
    private void tocar(Player p, Location onde, String som, Sound doJogo, Tipo tipo, float tom) {
        float v = volume(tipo);
        if (v <= 0) return;
        if (plugin.servidorPack != null && plugin.servidorPack.renaissance() && p.hasResourcePack()) p.playSound(onde, "reinos_sons:" + som, tipo.controle, v, tom);
        else if (doJogo != null) p.playSound(onde, doJogo, tipo.controle, v, tom);
    }

    /** Devolve false quando os sons estão desligados: quem chama toca o som de sempre. */
    public boolean trabalho(UUID cidadao, String oficio, Location onde, Sound doJogo) {
        return ligado() && trabalho(cidadao, oficio, onde, doJogo, onde.getWorld().getPlayers(), System.currentTimeMillis());
    }

    /** Limita por cidadão e por ouvinte: uma vila cheia não vira uma fila de batidas. */
    public boolean trabalho(UUID cidadao, String oficio, Location onde, Sound doJogo, Iterable<? extends Player> ouvintes, long agora) {
        if (!ligado()) return false;
        if (!limite.livre("c" + cidadao, agora, intervalo("cidadao", 3000))) return true;
        long porJogador = intervalo("jogador", 900);
        boolean tocou = false;
        for (Player p : ouvintes) {
            if (!p.getWorld().equals(onde.getWorld()) || p.getLocation().distanceSquared(onde) > ALCANCE || !limite.passar("t" + p.getUniqueId(), agora, porJogador)) continue;
            tocar(p, onde, "trabalho." + oficio, doJogo, Tipo.TRABALHO, 1);
            tocou = true;
        }
        if (tocou) limite.passar("c" + cidadao, agora, 0);
        return true;
    }

    /** Perigo perto do reino. Devolve false quando os sons estão desligados. */
    public boolean alerta(Player p) { return alerta(p, System.currentTimeMillis()); }

    public boolean alerta(Player p, long agora) {
        if (!ligado()) return false;
        if (limite.passar("a" + p.getUniqueId(), agora, intervalo("alerta", 45000))) tocar(p, p.getLocation(), "alerta", Sound.BLOCK_BELL_USE, Tipo.ALERTA, 1);
        return true;
    }

    public void clique(Player p) {
        if (ligado()) tocar(p, p.getLocation(), "clique", Sound.UI_BUTTON_CLICK, Tipo.MENU, 1);
    }

    /** Compara com a leitura anterior para achar construção nova ou melhorada. A primeira leitura não toca nada. */
    public void tique() {
        if (!ligado()) {
            niveis = null;
            return;
        }
        Map<String, Integer> agora = new HashMap<>();
        for (Dados.Reino r : plugin.armazem.reinos.values())
            for (Hut h : jogo.listar(r)) {
                agora.put(h.id(), h.nivel());
                if (niveis == null) continue;
                Integer antes = niveis.get(h.id());
                if (antes == null) construcao(h, "registro", Sound.BLOCK_WOOD_PLACE);
                else if (h.nivel() > antes) construcao(h, "melhoria", Sound.BLOCK_ANVIL_USE);
            }
        niveis = agora;
    }

    private void construcao(Hut h, String som, Sound doJogo) {
        World w = Bukkit.getWorld(h.mundo());
        if (w == null) return;
        Location onde = new Location(w, h.x() + .5, h.y() + .5, h.z() + .5);
        ultimaConstrucao = som + " " + h.id();
        for (Player p : w.getPlayers()) if (p.getLocation().distanceSquared(onde) <= ALCANCE) tocar(p, onde, som, doJogo, Tipo.CONSTRUCAO, 1);
    }

    private String ultimaConstrucao = "";

    /** Último aviso de construção, para diagnóstico e homologação. */
    public String ultimaConstrucao() { return ultimaConstrucao; }
}
