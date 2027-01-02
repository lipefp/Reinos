package br.reinos.regras;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** Distingue o cômodo acessível e os leitos válidos. Trabalha em snapshots, sem carregar chunks. */
public final class Moradias {
    private static final int[][] LADOS = {{0, -1}, {-1, 0}, {0, 1}, {1, 0}};
    private static final int MAXIMO_CELULAS = 256;
    private static final Comparator<Ponto> ORDEM = Comparator.comparingInt(Ponto::y)
        .thenComparingInt(Ponto::x).thenComparingInt(Ponto::z);

    private Moradias() {}

    public enum Motivo { CAMA_INCOMPLETA, SEM_ESPACO, SEM_TETO, ABERTA, SEM_ACESSO, LIMITE, INCOMPLETA, FORA_DA_AREA }
    public record Ponto(int x, int y, int z) {
        public Ponto somar(int dx, int dy, int dz) { return new Ponto(x + dx, y + dy, z + dz); }
    }

    public record Cama(Ponto cabeceira, Ponto peseira) {}
    public record Celula(boolean livre, boolean agua, boolean apoio, boolean teto, boolean escada) {
        public Celula(boolean livre, boolean agua, boolean apoio, boolean teto) {
            this(livre, agua, apoio, teto, false);
        }
    }
    public record Leito(Ponto cama, Ponto acesso, Ponto porta, Ponto residencia) {}
    /** Os pontos dizem onde consertar. Sem ponto conhecido, fica a própria cama. */
    public record Exame(List<Leito> leitos, Map<Ponto, Motivo> recusadas, Map<Ponto, List<Ponto>> pontos) {
        public Exame {
            pontos = Map.copyOf(pontos);
            leitos = List.copyOf(leitos);
            recusadas = Map.copyOf(recusadas);
        }
        public long residencias() { return leitos.stream().map(Leito::residencia).distinct().count(); }
    }

    private record Comodo(Ponto ancora, Map<Ponto, Ponto> entradas, Motivo motivo, List<Ponto> pontos) {}

    public static Exame vistoriar(List<Cama> camas, Function<Ponto, Celula> mapa, Map<Ponto, Ponto> portas,
                                 int altura, boolean aquatico) {
        Map<Ponto, Comodo> cache = new HashMap<>();
        Map<Ponto, Motivo> recusadas = new LinkedHashMap<>();
        Map<Ponto, List<Ponto>> pontos = new HashMap<>();
        List<Leito> leitos = new ArrayList<>();
        Set<Ponto> vistas = new HashSet<>();
        for (Cama cama : camas.stream().sorted(Comparator.comparing(Cama::cabeceira, ORDEM)).toList()) {
            Ponto cabeca = cama.cabeceira();
            if (!vistas.add(cabeca)) continue;
            if (cama.peseira() == null) {
                recusadas.put(cabeca, Motivo.CAMA_INCOMPLETA);
                continue;
            }
            if (!teto(cabeca, mapa) || !teto(cama.peseira(), mapa)) {
                recusadas.put(cabeca, Motivo.SEM_TETO);
                continue;
            }
            Motivo falha = Motivo.SEM_ESPACO;
            List<Ponto> consertar = List.of();
            Leito aceito = null;
            for (Ponto parte : List.of(cabeca, cama.peseira())) {
                for (int[] lado : LADOS) {
                    Ponto acesso = parte.somar(lado[0], 0, lado[1]);
                    if (!podeAndar(acesso, mapa, portas, altura, aquatico)) continue;
                    Comodo comodo = cache.get(acesso);
                    if (comodo == null) comodo = percorrer(acesso, mapa, portas, altura, aquatico, cache);
                    if (comodo.motivo() != null) {
                        falha = comodo.motivo();
                        consertar = comodo.pontos();
                        continue;
                    }
                    Ponto porta = comodo.entradas().keySet().stream().min(ORDEM).orElseThrow();
                    aceito = new Leito(cabeca, acesso, porta, comodo.ancora());
                    break;
                }
                if (aceito != null) break;
            }
            if (aceito != null) {
                leitos.add(aceito);
            } else {
                recusadas.put(cabeca, falha);
                if (!consertar.isEmpty()) pontos.put(cabeca, consertar);
            }
        }
        return new Exame(leitos, recusadas, pontos);
    }

    private static Comodo percorrer(Ponto origem, Function<Ponto, Celula> mapa, Map<Ponto, Ponto> portas,
                                    int altura, boolean aquatico, Map<Ponto, Comodo> cache) {
        var fila = new ArrayDeque<Ponto>();
        Set<Ponto> vistos = new HashSet<>();
        Map<Ponto, Ponto> entradas = new HashMap<>();
        fila.add(origem);
        vistos.add(origem);
        Motivo falha = null;
        // Uma abertura não encerra a busca: vale listar todos os buracos de uma vez.
        List<Ponto> pontos = new ArrayList<>();
        Map<Ponto, Ponto> anterior = new HashMap<>();
        boolean parar = false;
        while (!fila.isEmpty() && !parar) {
            Ponto atual = fila.removeFirst();
            if (!teto(atual, mapa)) {
                if (falha == null) {
                    // O último ponto coberto é o vão por onde a busca saiu.
                    falha = Motivo.SEM_TETO;
                    pontos.add(anterior.getOrDefault(atual, atual));
                }
                break;
            }
            for (int dy : new int[]{-1, 1}) {
                Ponto vertical = atual.somar(0, dy, 0);
                if ((escada(atual, mapa) || escada(vertical, mapa))
                    && podeAndar(vertical, mapa, portas, altura, aquatico) && vistos.add(vertical)) {
                    fila.add(vertical);
                    anterior.put(vertical, atual);
                }
            }
            if (vistos.size() > MAXIMO_CELULAS) { if (falha == null) falha = Motivo.LIMITE; break; }
            for (int[] lado : LADOS) {
                Ponto perto = atual.somar(lado[0], 0, lado[1]);
                Ponto porta = portas.get(perto);
                if (porta != null) {
                    Ponto fora = perto.somar(lado[0], 0, lado[1]);
                    if (podeAndar(fora, mapa, portas, altura, aquatico)) entradas.putIfAbsent(porta, atual);
                    continue;
                }
                if (mapa.apply(perto) == null) { if (falha == null) falha = Motivo.INCOMPLETA; parar = true; break; }
                Ponto proximo = vizinho(atual, perto, mapa, portas, altura, aquatico);
                if (proximo == null && livre(perto, mapa, portas, aquatico)
                    && livre(perto.somar(0, altura - 1, 0), mapa, portas, aquatico) && semFundo(perto, mapa)) {
                    falha = Motivo.ABERTA;
                    Ponto vao = teto(perto, mapa) ? perto : atual;
                    if (!pontos.contains(vao)) pontos.add(vao);
                    continue;
                }
                if (proximo != null && vistos.add(proximo)) {
                    if (vistos.size() > MAXIMO_CELULAS) { if (falha == null) falha = Motivo.LIMITE; parar = true; break; }
                    fila.add(proximo);
                    anterior.put(proximo, atual);
                }
            }
        }
        if (falha == null && entradas.isEmpty()) falha = Motivo.SEM_ACESSO;
        // Uma porta interna ou um beco deixa de ser acesso se ambos os seus lados são o mesmo cômodo.
        if (falha == null) {
            entradas.entrySet().removeIf(entrada -> {
                Ponto dentro = entrada.getValue();
                for (int[] lado : LADOS) {
                    Ponto perto = dentro.somar(lado[0], 0, lado[1]);
                    if (entrada.getKey().equals(portas.get(perto))
                        && vistos.contains(perto.somar(lado[0], 0, lado[1]))) return true;
                }
                return false;
            });
            if (entradas.isEmpty()) falha = Motivo.SEM_ACESSO;
        }
        var resultado = new Comodo(vistos.stream().min(ORDEM).orElseThrow(), entradas, falha, List.copyOf(pontos));
        if (falha == null || fila.isEmpty() && !parar) vistos.forEach(p -> cache.put(p, resultado));
        else cache.put(origem, resultado);
        return resultado;
    }

    private static Ponto vizinho(Ponto atual, Ponto perto, Function<Ponto, Celula> mapa,
                                 Map<Ponto, Ponto> portas, int altura, boolean aquatico) {
        if (podeAndar(perto, mapa, portas, altura, aquatico)) return perto;
        Ponto acima = perto.somar(0, 1, 0);
        if (livre(atual.somar(0, altura, 0), mapa, portas, aquatico)
            && podeAndar(acima, mapa, portas, altura, aquatico)) return acima;
        Ponto abaixo = perto.somar(0, -1, 0);
        if (livre(perto.somar(0, altura - 1, 0), mapa, portas, aquatico)
            && podeAndar(abaixo, mapa, portas, altura, aquatico)) return abaixo;
        return null;
    }

    /** Em cima de um móvel, o vizinho pode ser o topo de uma cama ou cerca. Não se anda ali, mas também não é abertura. */
    private static boolean semFundo(Ponto p, Function<Ponto, Celula> mapa) {
        Celula baixo = mapa.apply(p.somar(0, -1, 0));
        return baixo == null || baixo.livre() || baixo.agua();
    }

    private static boolean podeAndar(Ponto p, Function<Ponto, Celula> mapa, Map<Ponto, Ponto> portas,
                                    int altura, boolean aquatico) {
        Celula chao = mapa.apply(p.somar(0, -1, 0));
        Celula pes = mapa.apply(p);
        if (pes == null || chao == null || !(chao.apoio() || pes.escada() || chao.escada() || aquatico && pes.agua())) return false;
        for (int y = 0; y < altura; y++) {
            if (!livre(p.somar(0, y, 0), mapa, portas, aquatico)) return false;
        }
        return true;
    }

    private static boolean escada(Ponto p, Function<Ponto, Celula> mapa) {
        Celula celula = mapa.apply(p);
        return celula != null && celula.escada();
    }

    private static boolean livre(Ponto p, Function<Ponto, Celula> mapa, Map<Ponto, Ponto> portas, boolean aquatico) {
        Celula c = mapa.apply(p);
        return c != null && !portas.containsKey(p) && (c.livre() || aquatico && c.agua());
    }

    private static boolean teto(Ponto p, Function<Ponto, Celula> mapa) {
        for (int y = 1; y <= 8; y++) {
            Celula c = mapa.apply(p.somar(0, y, 0));
            if (c == null) return false;
            if (c.teto()) return true;
        }
        return false;
    }
}
