/*
 * Decompiled with CFR 0.152.
 */
package br.reinos.modelo;

public enum Raca {
    HUMANO("Humano", "Humana", 1.0, 0, 0.0, 0, 0.0, 1, null, "Equilibrado; reino evolui mais barato; diplomacia mais f\u00e1cil.", "Nada extremo."),
    ANAO("An\u00e3o", "An\u00e3", 0.7, 2, -0.05, 0, 0.3, 1, "barba_anao", "Minera mais r\u00e1pido; resiste a fogo e lava.", "Mais lento."),
    GNOMO("Gnomo", "Gnoma", 0.75, -4, 0.05, 0, 0.0, 2, "touca_gnomo", "Corpo compacto: passa em v\u00e3os de 1,5 bloco, cai melhor e \u00e9 dif\u00edcil de acertar; Olho de Joalheiro: acha pepitas e gemas ao cavar.", "Pouca vida (8 cora\u00e7\u00f5es) e alcance corpo a corpo menor."),
    ELFO("Elfo", "Elfa", 1.05, -2, 0.08, 0, 0.0, 1, "orelhas_elfo", "R\u00e1pido, pula alto, enxerga no escuro.", "Menos vida."),
    ELFO_SOMBRIO("Elfo Sombrio", "Elfa Sombria", 1.0, 0, 0.0, 0, 0.0, 2, "orelhas_elfo_sombrio", "Invis\u00edvel no escuro; mais forte \u00e0 noite.", "Ofuscado pelo sol (fica fraco, lento e sem vista)."),
    GOBLIN("Goblin", "Goblin", 0.55, -6, 0.05, 0, 0.0, 1, "orelhas_goblin", "Passa em buracos de 1 bloco; rouba mais em invas\u00f5es.", "Muito pouca vida."),
    ORC("Orc", "Orc", 1.2, 6, -0.06, 1, 0.0, 1, "presas_orc", "Muita for\u00e7a e vida.", "Lento."),
    MEIO_GIGANTE("Meio-gigante", "Meio-gigante", 1.5, 10, -0.08, 2, 0.0, 2, "faixa_meio_gigante", "Derruba muralhas, muita vida.", "Alvo f\u00e1cil; n\u00e3o cabe em porta comum."),
    DRACONIANO("Draconiano", "Draconiana", 1.15, 2, 0.0, 0, 0.0, 2, "chifres_draconiano", "Imune a fogo.", "Sofre na \u00e1gua."),
    MORTO_VIVO("Morto-vivo", "Morta-viva", 1.0, 0, 0.0, 0, 0.0, 2, "flecha_morto_vivo", "N\u00e3o se afoga; n\u00e3o passa fome.", "Queima no sol; capacete s\u00f3 atrasa."),
    TRITAO("Trit\u00e3o", "Trit\u00e3", 1.0, 0, 0.0, 0, 0.0, 2, "barbatanas_tritao", "Respira e nada r\u00e1pido na \u00e1gua; embaixo d'\u00e1gua quebra e coloca blocos como em terra.", "Seca longe da \u00e1gua (barra de hidrata\u00e7\u00e3o); fora d'\u00e1gua \u00e9 lento com blocos."),
    LICANTROPO("Licantropo", "Licantropa", 1.0, 0, 0.0, 0, 0.0, 2, "orelhas_licantropo", "\u00c0 noite vira fera: maior, r\u00e1pido e forte.", "Forma de fera s\u00f3 \u00e0 noite."),
    FADA("Fada", "Fada", 0.4, -10, 0.1, 0, 0.0, 2, "halo_fada", "Voa livremente (pular 2x) e cai devagar.", "Vida mínima."),
    MUMIA("Múmia", "Múmia",1.0,0,0,0,0,2,"faixas_mumia","Corpo preservado; faixas prendem um inimigo.","Vulnerável ao fogo."),
    VAMPIRO("Vampiro", "Vampira",1.0,0,0,0,0,2,"gola_vampiro","Visão noturna; morcego à noite (pular 2x); mordida vampírica.","Queima no sol; capacete s\u00f3 atrasa."),
    SACI("Saci", "Saci", 0.85, -2, 0.12, 0, 0.0, 2, null, "Escaramuçador veloz: mobilidade alta, pulo ágil e perturbação em combate.", "Menos vida base."),
    ANANSI("Aracnídeo de Anansi", "Aracnídea de Anansi", 0.95, 0, 0.06, 0, 0.0, 2, null, "Controlador: emboscadas, visão noturna e domínio de terrenos fechados.", "Menos resistência em combate aberto."),
    KITSUNE("Kitsune", "Kitsune", 0.95, -2, 0.08, 0, 0.0, 2, null, "Mago de ilusões: ágil, furtivo e especialista em reposicionamento.", "Menos vida base."),
    VALHALLA("Escolhido de Valhalla", "Escolhida de Valhalla", 1.1, 4, 0.0, 1, 0.0, 2, null, "Tanque de suporte: alta resistência e presença de linha de frente.", "Alvo maior em combate."),
    ARBOREO("Arbóreo", "Arbórea", 1.25, 6, -0.05, 0, 0.0, 2, null, "Tanque de controle: muita vida, regeneração natural e firmeza.", "Mais lento e vulnerável ao fogo.");

    public final String masculino;
    public final String feminino;
    public final double escala;
    public final double velocidade;
    public final double quebra;
    public final int vidaExtra;
    public final int danoExtra;
    public final int fase;
    public final String acessorio;
    public final String vantagem;
    public final String desvantagem;

    private Raca(String m, String f, double escala, int vidaExtra, double velocidade, int danoExtra, double quebra, int fase, String acessorio, String vantagem, String desvantagem) {
        this.masculino = m;
        this.feminino = f;
        this.escala = escala;
        this.vidaExtra = vidaExtra;
        this.velocidade = velocidade;
        this.danoExtra = danoExtra;
        this.quebra = quebra;
        this.fase = fase;
        this.acessorio = acessorio;
        this.vantagem = vantagem;
        this.desvantagem = desvantagem;
    }

    public String nome(char sexo) {
        return sexo == 'F' ? this.feminino : this.masculino;
    }

    public boolean queimaNoSol() { return this == VAMPIRO || this == MORTO_VIVO; }
    public boolean sofreComSol() { return queimaNoSol() || this == ELFO_SOMBRIO; }

    public String chave() {
        return this.name().toLowerCase();
    }
}

