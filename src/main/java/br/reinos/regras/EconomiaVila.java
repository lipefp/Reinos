package br.reinos.regras;

/**
 * Regras puras da economia interna da vila:
 *  - Divisão da produção dos cidadãos (fazendas, currais e coleta) entre o próprio cidadão e a vila.
 *  - Impacto da cota exigida pela vila (0..100%) na felicidade/lealdade e na produtividade.
 *  - Escala dos impostos (em coroas) conforme taxa e humor do povo.
 */
public final class EconomiaVila {
    public static final int COTA_PADRAO = 50;

    private EconomiaVila() {}

    public static int limitarCota(int cota) {
        return Math.max(0, Math.min(100, cota));
    }

    /** Resultado de dividir uma produção entre a vila e o próprio cidadão. */
    public record Divisao(double paraVila, double paraCidadao) {}

    public static Divisao dividir(double produzido, int cotaVila) {
        if (produzido <= 0.0) return new Divisao(0.0, 0.0);
        double frac = limitarCota(cotaVila) / 100.0;
        double vila = produzido * frac;
        return new Divisao(vila, produzido - vila);
    }

    /**
     * Ajuste no alvo de felicidade/lealdade do povo conforme a porcentagem que a vila toma (0..100%).
     *  - 0% (tudo fica com o cidadão): +25 felicidade
     *  - 25% (generoso): +13 felicidade
     *  - 50% (justo/meio a meio): 0
     *  - 75% (pesado): -22 felicidade
     *  - 100% (tudo vai para a vila): -45 felicidade
     */
    public static int ajusteFelicidadePorCota(int cotaVila) {
        int c = limitarCota(cotaVila);
        if (c <= 50) {
            return (int) Math.round((50 - c) * 0.5);
        }
        return -(int) Math.round((c - 50) * 0.9);
    }

    /** Novo alvo de lealdade/felicidade combinando comida, impostos (taxa), cota de recursos e eventos. */
    public static int alvoFelicidade(double comidaPorCidadao, double taxa, int cotaVila,
                                     boolean festa, boolean derrotaRecente, boolean vitoriaRecente, boolean emGuerra) {
        double a = 70.0;
        if (comidaPorCidadao < 1.0) a -= 35.0;
        else if (comidaPorCidadao < 3.0) a -= 10.0;
        a -= (taxa - 1.0) * 40.0;
        a += ajusteFelicidadePorCota(cotaVila);
        if (festa) a += 15.0;
        if (derrotaRecente) a -= 15.0;
        if (vitoriaRecente) a += 10.0;
        if (emGuerra) a -= 5.0;
        return Intriga.clamp((int) Math.round(a));
    }

    /** Multiplicador de produtividade baseado na felicidade/lealdade do povo. */
    public static double multiplicadorProdutividade(int lealdade) {
        if (lealdade >= 80) return 1.15;
        if (lealdade >= 55) return 1.0;
        if (lealdade >= 30) return 0.75;
        return 0.45;
    }

    /** Imposto efetivo em coroas/hora pago pelos cidadãos (única fonte de coroas vindas deles). */
    public static double impostoEfetivoPorHora(int cidadaos, int nivel, double taxa, int lealdade) {
        double base = Mundo.impostoPorHora(cidadaos, nivel);
        double t = Math.max(0.0, taxa);
        double humor = lealdade >= 40 ? 1.0 : (lealdade >= 20 ? 0.7 : 0.35);
        return base * t * humor;
    }

    /** Texto curto descrevendo a percepção dos cidadãos sobre a cota atual. */
    public static String rotuloCota(int cotaVila) {
        int c = limitarCota(cotaVila);
        if (c <= 20) return "muito generosa (+felicidade)";
        if (c <= 40) return "generosa (+felicidade)";
        if (c <= 55) return "justa (equilibrada)";
        if (c <= 75) return "pesada (-felicidade)";
        return "abusiva (felicidade despenca)";
    }
}
