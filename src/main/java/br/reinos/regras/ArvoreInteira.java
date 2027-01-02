package br.reinos.regras;

import br.reinos.regras.Moradias.Ponto;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/** Escolhe os troncos de uma árvore e onde replantar. A copa larga só vale quando encosta em folha natural. */
public final class ArvoreInteira {
    /** Troncos que cabem em um corte comum. Árvores maiores levam o tempo de mais cortes. */
    public static final int LOTE = 48;
    private static final int LIMITE_GIGANTE = 300;
    private static final int COPA = 6;
    private static final int[][] FACES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    private ArvoreInteira() {}

    public enum Bloco { OUTRO, TRONCO, FOLHA }

    public record Corte(List<Ponto> troncos, List<Ponto> mudas) {
        public Corte {
            troncos = List.copyOf(troncos);
            mudas = List.copyOf(mudas);
        }
        public int cortes() { return Math.max(1, (troncos.size() + LOTE - 1) / LOTE); }
    }

    public static Corte planejar(Ponto base, Function<Ponto, Bloco> mapa, Predicate<Ponto> solo) {
        List<Ponto> pe = pe(base, mapa);
        boolean gigante = pe.size() == 4;
        int limite = gigante ? LIMITE_GIGANTE : LOTE;
        List<Ponto> troncos = new ArrayList<>();
        Set<Ponto> vistos = new HashSet<>();
        var fila = new ArrayDeque<Ponto>();
        fila.add(base);
        vistos.add(base);
        while (!fila.isEmpty() && troncos.size() < limite) {
            Ponto atual = fila.removeFirst();
            if (mapa.apply(atual) != Bloco.TRONCO || !alcance(atual, base, pe, gigante, mapa)) continue;
            troncos.add(atual);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = 0; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        Ponto perto = atual.somar(dx, dy, dz);
                        if (vistos.add(perto)) fila.add(perto);
                    }
                }
            }
        }
        boolean quatro = gigante && pe.stream().allMatch(p -> solo.test(p.somar(0, -1, 0)));
        return new Corte(troncos, quatro ? pe : List.of(base));
    }

    /** As quatro colunas do tronco 2 × 2, ou só a base em uma árvore comum. */
    private static List<Ponto> pe(Ponto base, Function<Ponto, Bloco> mapa) {
        for (int ox = -1; ox <= 0; ox++) {
            for (int oz = -1; oz <= 0; oz++) {
                Ponto canto = base.somar(ox, 0, oz);
                List<Ponto> colunas = List.of(canto, canto.somar(1, 0, 0), canto.somar(0, 0, 1), canto.somar(1, 0, 1));
                if (colunas.stream().allMatch(p -> mapa.apply(p) == Bloco.TRONCO
                    && mapa.apply(p.somar(0, 1, 0)) == Bloco.TRONCO && mapa.apply(p.somar(0, 2, 0)) == Bloco.TRONCO)) {
                    return colunas;
                }
            }
        }
        return List.of(base);
    }

    private static boolean alcance(Ponto p, Ponto base, List<Ponto> pe, boolean gigante, Function<Ponto, Bloco> mapa) {
        if (Math.abs(p.x() - base.x()) <= 2 && Math.abs(p.z() - base.z()) <= 2) return true;
        if (!gigante || pe.stream().noneMatch(c -> Math.abs(p.x() - c.x()) <= COPA && Math.abs(p.z() - c.z()) <= COPA)) return false;
        for (int[] f : FACES) {
            if (mapa.apply(p.somar(f[0], f[1], f[2])) == Bloco.FOLHA) return true;
        }
        return false;
    }
}
