/*
 * Decompiled with CFR 0.152.
 */
package br.reinos.regras;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Regras {
    public static final long HORA = 3600000L;
    public static final long DIA = 86400000L;
    public static final String[] NOMES = new String[]{"", "Acampamento", "Vila", "Cidade", "Fortaleza", "Reino", "Imp\u00e9rio"};
    public static final long TETO_PRODUCAO = 172800000L;
    public static final long VALIDADE_PEDIDO = 120000L;
    public static final long ESPERA_APOS_DIVORCIO = 259200000L;
    public static final long CASADOS_PARA_HERDEIRO = 172800000L;
    public static final long INTERVALO_HERDEIROS = 604800000L;
    public static final long IDADE_ADULTA = 1209600000L;
    public static final long INATIVO_PARA_REGENCIA = 864000000L;
    public static final Map<String, String> ITEM_DA_CATEGORIA = Map.of("madeira", "OAK_LOG", "pedra", "COBBLESTONE", "ferro", "IRON_INGOT", "ouro", "GOLD_INGOT", "diamante", "DIAMOND", "esmeralda", "EMERALD", "couro", "LEATHER", "comida", "BREAD");
    private static final EnumMap<Bloqueio, String> UNUSED = new EnumMap(Bloqueio.class);

    private Regras() {
    }

    public static String nomeNivel(int nivel) {
        if (nivel <= 0) {
            return "?";
        }
        if (nivel < NOMES.length) {
            return NOMES[nivel];
        }
        return "Imp\u00e9rio " + Regras.toRoman(nivel - 5);
    }

    public static int diasParaNivel(int alvo) {
        return 0; // compatibilidade: evolução não tem mais espera por dias reais
    }

    public static Map<String, Integer> recursosParaNivel(int alvo) {
        LinkedHashMap<String, Integer> m = new LinkedHashMap<String, Integer>();
        switch (alvo) {
            case 2: {
                m.put("comida", 64);
                m.put("madeira", 128);
                break;
            }
            case 3: {
                m.put("pedra", 256);
                m.put("ferro", 32);
                break;
            }
            case 4: {
                m.put("pedra", 512);
                m.put("ferro", 64);
                break;
            }
            case 5: {
                m.put("ouro", 32);
                m.put("diamante", 4);
                break;
            }
            default: {
                if (alvo <= 5) break;
                m.put("ouro", 64);
                m.put("diamante", 8);
                m.put("esmeralda", 16);
            }
        }
        return m;
    }

    public static long esperaNecessaria(int alvo, int maiorNivelServidor) {
        return 0L;
    }

    public static Avaliacao avaliarEvolucao(int nivelAtual, long nivelDesde, long agora, int maiorNivelServidor, Map<String, Integer> estoque) {
        int alvo = nivelAtual + 1;
        LinkedHashMap<String, Integer> falta = new LinkedHashMap<String, Integer>();
        Regras.recursosParaNivel(alvo).forEach((k, v) -> {
            int tem = estoque.getOrDefault(k, 0);
            if (tem < v) {
                falta.put((String)k, v - tem);
            }
        });
        if (!falta.isEmpty()) {
            return new Avaliacao(Bloqueio.RECURSOS, 0L, falta);
        }
        return new Avaliacao(Bloqueio.OK, 0L, falta);
    }

    public static int cidadaosPorNivel(int nivel) {
        int[] t = new int[]{0, 3, 6, 12, 20, 30};
        if (nivel < t.length) {
            return t[Math.max(0, nivel)];
        }
        return 30 + (nivel - 5) * 5;
    }

    public static int raioTerritorio(int nivel) {
        int[] t = new int[]{0, 16, 24, 32, 48, 64};
        if (nivel < t.length) {
            return t[Math.max(0, nivel)];
        }
        return 64 + (nivel - 5) * 16;
    }

    public static Profissao profissaoDoCidadao(int indice, int nivel) {
        List<Profissao> liberadas = Arrays.stream(Profissao.values()).filter(p -> p.nivelMinimo <= nivel).toList();
        return liberadas.get(indice % liberadas.size());
    }

    public static Map<String, Double> producao(int nivel, int cidadaos, long desde, long agora) {
        long dt = Math.max(0L, Math.min(agora - desde, 172800000L));
        double horas = (double)dt / 3600000.0;
        LinkedHashMap<String, Double> r = new LinkedHashMap<String, Double>();
        for (int i = 0; i < cidadaos; ++i) {
            Profissao p = Regras.profissaoDoCidadao(i, nivel);
            double bonus = 1.0 + 0.1 * (double)(nivel - 1);
            p.porHora.forEach((k, v) -> r.merge((String)k, v * horas * bonus, Double::sum));
        }
        return r;
    }

    /** Nível pessoal (aventura) que também libera cada habilidade de classe, para quem ainda está num reino pequeno. */
    public static final int[] NIVEL_PESSOAL_HABILIDADE = {4, 9, 15};

    /** Libera pelo reino (Vila/Cidade/Reino) ou pelo nível pessoal, o que vier primeiro. */
    public static boolean habilidadeLiberada(int habilidade, int nivelReino, int nivelPessoal) {
        if (habilidadeLiberada(habilidade, nivelReino)) return true;
        return habilidade >= 1 && habilidade <= 3 && nivelPessoal >= NIVEL_PESSOAL_HABILIDADE[habilidade - 1];
    }

    public static String requisitoHabilidade(int habilidade) {
        int reino = habilidade == 1 ? 2 : habilidade == 2 ? 3 : 5;
        return "reino " + nomeNivel(reino) + " ou nível pessoal " + NIVEL_PESSOAL_HABILIDADE[Math.max(0, Math.min(2, habilidade - 1))];
    }

    public static boolean habilidadeLiberada(int habilidade, int nivelReino) {
        return ProgressaoHabilidades.liberada(habilidade);
    }

    public static FaseVida faseVida(long nascido, long agora) {
        long idade = agora - nascido;
        if (idade >= 1209600000L) {
            return FaseVida.ADULTO;
        }
        if (idade >= 604800000L) {
            return FaseVida.JOVEM;
        }
        return FaseVida.CRIANCA;
    }

    public static boolean podeTerHerdeiro(long casadosDesde, long ultimoHerdeiro, long agora) {
        return agora - casadosDesde >= 172800000L && (ultimoHerdeiro <= 0L || agora - ultimoHerdeiro >= 604800000L);
    }

    public static boolean podeCasarDeNovo(long divorciadoEm, long agora) {
        return divorciadoEm <= 0L || agora - divorciadoEm >= 259200000L;
    }

    public static String duracao(long ms) {
        long d = ms / 86400000L;
        long h = ms % 86400000L / 3600000L;
        long m = ms % 3600000L / 60000L;
        if (d > 0L) {
            return d + "d " + h + "h";
        }
        if (h > 0L) {
            return h + "h " + m + "min";
        }
        return Math.max(1L, m) + "min";
    }

    private static String toRoman(int n) {
        String[] r = new String[]{"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return n >= 0 && n < r.length ? r[n] : String.valueOf(n);
    }

    public static String categoria(String material) {
        String m = material.toUpperCase();
        if (m.endsWith("_LOG") || m.endsWith("_PLANKS") || m.endsWith("_WOOD") || m.endsWith("_STEM")) {
            return "madeira";
        }
        if (m.equals("COBBLESTONE") || m.equals("STONE") || m.equals("DEEPSLATE") || m.equals("COBBLED_DEEPSLATE") || m.equals("STONE_BRICKS")) {
            return "pedra";
        }
        if (m.equals("IRON_INGOT")) {
            return "ferro";
        }
        if (m.equals("GOLD_INGOT")) {
            return "ouro";
        }
        if (m.equals("DIAMOND")) {
            return "diamante";
        }
        if (m.equals("EMERALD")) {
            return "esmeralda";
        }
        if (m.equals("LEATHER")) {
            return "couro";
        }
        if (m.equals("BREAD") || m.equals("WHEAT") || m.equals("APPLE") || m.equals("CARROT") || m.equals("POTATO") || m.equals("BAKED_POTATO") || m.startsWith("COOKED_") || m.equals("BEEF") || m.equals("PORKCHOP") || m.equals("CHICKEN") || m.equals("MUTTON") || m.equals("SWEET_BERRIES") || m.equals("BEETROOT") || m.equals("MELON_SLICE") || m.equals("COD") || m.equals("SALMON")) {
            return "comida";
        }
        return null;
    }

    public record Avaliacao(Bloqueio bloqueio, long faltaMs, Map<String, Integer> faltaRecursos) {
    }

    public static enum Bloqueio {
        OK,
        TEMPO,
        RECURSOS;

    }

    public static enum Profissao {
        LENHADOR(1, Map.of("madeira", 6.0)),
        COLETOR(1, Map.of("comida", 4.0)),
        FAZENDEIRO(2, Map.of("comida", 8.0)),
        CACADOR(2, Map.of("comida", 4.0, "couro", 2.0)),
        MINERADOR(3, Map.of("pedra", 16.0, "ferro", 1.0)),
        FERREIRO(3, Map.of("ferro", 1.5)),
        GUARDA(2, Map.of());

        public final int nivelMinimo;
        public final Map<String, Double> porHora;

        private Profissao(int nivelMinimo, Map<String, Double> porHora) {
            this.nivelMinimo = nivelMinimo;
            this.porHora = porHora;
        }

        public String nome() {
            return switch (this.ordinal()) {
                default -> throw new MatchException(null, null);
                case 0 -> "Lenhador";
                case 1 -> "Coletor";
                case 2 -> "Fazendeiro";
                case 3 -> "Ca\u00e7ador";
                case 4 -> "Minerador";
                case 5 -> "Ferreiro";
                case 6 -> "Guarda";
            };
        }
    }

    public static enum FaseVida {
        CRIANCA,
        JOVEM,
        ADULTO;

    }
}

