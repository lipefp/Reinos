package br.reinos.servico;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import br.reinos.regras.Regras;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import org.bukkit.Bukkit;
import org.bukkit.World;

/**
 * Desenha o território de cada reino no BlueMap (mapa web), como um círculo com o nome e o nível.
 * Só liga se o plugin BlueMap estiver instalado; sem ele, não faz nada. Usa a API do BlueMap por reflexão
 * para o REINOS continuar compilando sem ela. Atualiza a cada minuto (mapa.intervalo-segundos).
 */
public final class MapaBlueMap {
    private static final String CONJUNTO = "reinos";
    private final ReinosPlugin p;
    private volatile Object api;

    public MapaBlueMap(ReinosPlugin p) {
        this.p = p;
        if (!p.getConfig().getBoolean("mapa.ativo", true) || Bukkit.getPluginManager().getPlugin("BlueMap") == null) return;
        try {
            Class<?> c = Class.forName("de.bluecolored.bluemap.api.BlueMapAPI");
            Consumer<Object> ligou = a -> { this.api = a; Bukkit.getScheduler().runTask(p, this::atualizar); };
            Consumer<Object> desligou = a -> this.api = null;
            c.getMethod("onEnable", Consumer.class).invoke(null, ligou);
            c.getMethod("onDisable", Consumer.class).invoke(null, desligou);
            long t = Math.max(15, p.getConfig().getLong("mapa.intervalo-segundos", 60)) * 20L;
            Bukkit.getScheduler().runTaskTimer(p, this::atualizar, t, t);
            p.getLogger().info("BlueMap encontrado: territórios dos reinos aparecem no mapa web.");
        } catch (Throwable ex) {
            p.getLogger().warning("BlueMap instalado, mas a API não respondeu como esperado: " + ex);
        }
    }

    private void atualizar() {
        Object a = api;
        if (a == null) return;
        try {
            for (World w : Bukkit.getWorlds()) {
                Optional<?> mw = (Optional<?>) api("BlueMapAPI").getMethod("getWorld", Object.class).invoke(a, w);
                if (mw.isEmpty()) continue;
                Collection<?> mapas = (Collection<?>) chamar("BlueMapWorld", mw.get(), "getMaps");
                for (Object mapa : mapas) desenhar(w, mapa);
            }
        } catch (Throwable ex) {
            p.getLogger().warning("Falhou ao atualizar o BlueMap: " + ex);
            api = null;   // para de tentar até o BlueMap recarregar
        }
    }

    @SuppressWarnings("unchecked")
    private void desenhar(World w, Object mapa) throws Exception {
        Map<String, Object> conjuntos = (Map<String, Object>) chamar("BlueMapMap", mapa, "getMarkerSets");
        Object conj = conjuntos.get(CONJUNTO);
        if (conj == null) {
            conj = Class.forName("de.bluecolored.bluemap.api.markers.MarkerSet").getConstructor(String.class).newInstance("Reinos");
            conjuntos.put(CONJUNTO, conj);
        }
        Map<String, Object> marcas = (Map<String, Object>) chamar("markers.MarkerSet", conj, "getMarkers");
        marcas.clear();
        Class<?> cShape = Class.forName("de.bluecolored.bluemap.api.math.Shape");
        Class<?> cMarker = Class.forName("de.bluecolored.bluemap.api.markers.ShapeMarker");
        Class<?> cCor = Class.forName("de.bluecolored.bluemap.api.math.Color");
        Method circulo = cShape.getMethod("createCircle", double.class, double.class, double.class, int.class);
        Constructor<?> novo = cMarker.getConstructor(String.class, cShape, float.class);
        Constructor<?> cor = cCor.getConstructor(int.class, int.class, int.class, float.class);
        for (Dados.Reino r : p.armazem.reinos.values()) {
            if (r.mundo == null || !r.mundo.equals(w.getName())) continue;
            int[] rgb = corDe(r);
            String rotulo = r.nome + " · nível " + r.nivel + " (" + Regras.nomeNivel(r.nivel) + ")";
            Object forma = circulo.invoke(null, (double) r.x, (double) r.z, (double) Regras.raioTerritorio(r.nivel), 48);
            Object m = novo.newInstance(rotulo, forma, (float) r.y);
            cMarker.getMethod("setLineColor", cCor).invoke(m, cor.newInstance(rgb[0], rgb[1], rgb[2], 1f));
            cMarker.getMethod("setFillColor", cCor).invoke(m, cor.newInstance(rgb[0], rgb[1], rgb[2], 0.18f));
            try {
                cMarker.getMethod("setDetail", String.class).invoke(m, detalhe(r));
            } catch (NoSuchMethodException semDetalhe) { /* versões antigas da API */ }
            marcas.put("reino-" + r.id, m);
        }
    }

    private static String detalhe(Dados.Reino r) {
        String rei = r.nomeRei != null ? r.nomeRei : r.npc ? "aldeia" : "";
        return "<b>" + escapar(r.nome) + "</b><br>Nível " + r.nivel + " · " + escapar(Regras.nomeNivel(r.nivel))
            + (rei.isEmpty() ? "" : "<br>" + escapar(rei))
            + "<br>Habitantes: " + (r.membros.size() + r.cidadaos());
    }

    private static String escapar(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** Reinos de jogadores em dourado, aldeias em cores fixas por id (a mesma cor a cada atualização). */
    private static int[] corDe(Dados.Reino r) {
        if (!r.npc) return new int[]{214, 170, 66};
        int h = Math.floorMod(r.id.hashCode(), 6);
        int[][] cores = {{90, 150, 220}, {110, 180, 110}, {200, 110, 90}, {160, 120, 200}, {90, 180, 180}, {190, 160, 110}};
        return cores[h];
    }

    /** Métodos pegos da interface pública da API: as classes de implementação podem não ser públicas. */
    private static Object chamar(String tipo, Object o, String metodo) throws Exception {
        return api(tipo).getMethod(metodo).invoke(o);
    }

    private static Class<?> api(String tipo) throws ClassNotFoundException {
        return Class.forName("de.bluecolored.bluemap.api." + tipo);
    }
}
