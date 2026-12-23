/*
 * Decompiled with CFR 0.152.
 */
package br.reinos.regras;

import java.util.Arrays;
import java.util.Map;

public final class Mundo {
    public static final Map<String, Double> PRECO_BASE = Map.of("madeira", 1.0, "pedra", 0.5, "comida", 1.0, "couro", 3.0, "ferro", 8.0, "ouro", 20.0, "diamante", 120.0, "esmeralda", 60.0);
    public static final int REP_ALIANCA = 60;
    public static final int REP_GUERRA = -20;
    public static final long TREGUA = 259200000L;

    private Mundo() {
    }

    public static double decairSaturacao(double sat, long ms) {
        return sat * Math.exp(-((double)ms) / 8.64E7);
    }

    public static double multReputacao(int rep) {
        int r = Math.max(-100, Math.min(100, rep));
        return r >= 0 ? 1.0 + 0.25 * (double)r / 100.0 : 1.0 + 0.3 * (double)r / 100.0;
    }

    public static double precoVenda(String cat, int rep, Personalidade p, double saturacao) {
        Double base = PRECO_BASE.get(cat);
        if (base == null || p == Personalidade.BARBARO) {
            return 0.0;
        }
        double pers = p == Personalidade.MERCADOR ? 1.15 : 1.0;
        return base * pers * Mundo.multReputacao(rep) / (1.0 + saturacao / 300.0);
    }

    public static double precoCompra(String cat, int rep, Personalidade p) {
        Double base = PRECO_BASE.get(cat);
        if (base == null || p == Personalidade.BARBARO) {
            return 0.0;
        }
        return base * 1.6 / Mundo.multReputacao(rep);
    }

    public static double valorVenda(String cat, int qtd, int rep, Personalidade p, double saturacao) {
        double total = 0.0;
        double s = saturacao;
        for (int i = 0; i < qtd; ++i) {
            total += Mundo.precoVenda(cat, rep, p, s);
            s += 1.0;
        }
        return total;
    }

    public static int repPorComercio(double coroas, Personalidade p) {
        int r = (int)(coroas / 40.0) * (p == Personalidade.MERCADOR ? 2 : 1);
        return Math.min(6, r);
    }

    public static double impostoPorHora(int cidadaos, int nivel) {
        return (double)cidadaos * 0.25 * (1.0 + 0.1 * (double)(nivel - 1));
    }

    public static int repInicial(String racaNpc, String racaRei, Personalidade p) {
        int r = p.tendencia;
        if (racaNpc != null && racaNpc.equals(racaRei)) {
            r += 20;
        }
        if (Mundo.inimigos(racaNpc, racaRei)) {
            r -= 20;
        }
        return Mundo.clamp(r);
    }

    static boolean inimigos(String a, String b) {
        if (a == null || b == null) {
            return false;
        }
        return Mundo.par(a, b, "ELFO", "ORC") || Mundo.par(a, b, "ELFO", "GOBLIN") || Mundo.par(a, b, "ANAO", "GOBLIN") || Mundo.par(a, b, "TRITAO", "DRACONIANO") || Mundo.par(a, b, "MORTO_VIVO", "FADA");
    }

    private static boolean par(String a, String b, String x, String y) {
        return a.equals(x) && b.equals(y) || a.equals(y) && b.equals(x);
    }

    public static int clamp(int r) {
        return Math.max(-100, Math.min(100, r));
    }

    public static int deriva(int rep, Personalidade p, double dias, boolean ehOMaisForteDisparado) {
        double r = rep;
        double passo = 2.0 * dias;
        if (r < (double)p.tendencia) {
            r = Math.min((double)p.tendencia, r + passo);
        } else if (r > (double)p.tendencia) {
            r = Math.max((double)p.tendencia, r - passo);
        }
        if (ehOMaisForteDisparado) {
            r -= 3.0 * dias;
        }
        return Mundo.clamp((int)Math.round(r));
    }

    public static boolean disparou(int nivel, int[] niveisJogadores) {
        if (niveisJogadores.length < 2) {
            return false;
        }
        int[] s = (int[])niveisJogadores.clone();
        Arrays.sort(s);
        double mediana = s.length % 2 == 1 ? (double)s[s.length / 2] : (double)(s[s.length / 2 - 1] + s[s.length / 2]) / 2.0;
        int max = s[s.length - 1];
        return nivel == max && (double)nivel - mediana >= 2.0;
    }

    public static boolean declaraGuerra(Personalidade p, int rep, int nivelNpc, int nivelJogador, Relacao atual, long tregaAte, long agora) {
        if (atual == Relacao.GUERRA || atual == Relacao.ALIANCA) {
            return false;
        }
        if (agora < tregaAte) {
            return false;
        }
        return switch (p) {
            case BARBARO -> true;
            case EXPANSIONISTA -> rep <= -20 && nivelNpc >= nivelJogador;
            case MERCADOR, MISTICO -> rep <= -70;
        };
    }

    public static boolean aceitaAlianca(Personalidade p, int rep, Relacao atual) {
        return p != Personalidade.BARBARO && atual != Relacao.GUERRA && rep >= 60;
    }

    public static int custoPaz(int nivelNpc, Personalidade p) {
        return (p == Personalidade.BARBARO ? 80 : 50) * Math.max(1, nivelNpc);
    }

    public static boolean aceitaPazGratis(Personalidade p, int rep) {
        return p != Personalidade.BARBARO && rep > -20;
    }

    public static int repPorPresente(int coroas) {
        return Math.min(20, coroas / 20);
    }

    public static int nivelNpc(long criadoEm, long agora, Personalidade p) {
        double dias = (double)(agora - criadoEm) / 8.64E7;
        double porNivel = switch (p) {
            case EXPANSIONISTA -> 3.0;
            case BARBARO -> 6.0;
            case MERCADOR, MISTICO -> 4.5;
        };
        return Math.min(6, 1 + (int)(dias / porNivel));
    }

    public static double raidsPorDia(Personalidade p) {
        return switch (p) {
            case BARBARO -> 1.0;
            case EXPANSIONISTA -> 0.5;
            case MERCADOR, MISTICO -> 0.15;
        };
    }

    public static int tamanhoRaid(int nivelNpc) {
        return 2 + nivelNpc;
    }

    public static enum Personalidade {
        MERCADOR("Mercador", 10),
        EXPANSIONISTA("Expansionista", -10),
        BARBARO("B\u00e1rbaro", -60),
        MISTICO("M\u00edstico", 0);

        public final String nome;
        public final int tendencia;

        private Personalidade(String n2, int t) {
            this.nome = n2;
            this.tendencia = t;
        }
    }

    public static enum Relacao {
        GUERRA,
        NEUTRO,
        TREGUA,
        ALIANCA;

    }
}

