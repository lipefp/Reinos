package br.reinos.regras;

import br.reinos.modelo.Classe;
import br.reinos.modelo.Progresso;
import br.reinos.modelo.Raca;
import java.util.*;

/**
 * Árvore de Habilidades completa do REINOS (4 grandes ramos navegáveis):
 *  - RACA: árvore exclusiva de 5 nós para CADA uma das 20 raças (1 raiz + 2 caminhos + 2 keystones exclusivas).
 *  - CLASSE: árvore exclusiva de 6 nós para CADA uma das 16 classes (2 arquétipos + 2 keystones exclusivas).
 *  - COMBATE: 9 nós em 3 trilhas (DPS, Tanque, Mobilidade/Precisão).
 *  - IMPERIO: 7 nós em 2 trilhas (Mineração/Construção e Economia/Exploração).
 */
public final class ArvoreHabilidades {
    public enum Ramo {
        RACA("Raça", "Buffs exclusivos da sua raça"),
        CLASSE("Classe", "Arquétipos e poderes da sua classe"),
        COMBATE("Combate", "DPS, Tanque ou Mobilidade"),
        IMPERIO("Império", "Mineração, Construção e Economia");

        public final String titulo;
        public final String subtitulo;
        Ramo(String titulo, String subtitulo) { this.titulo = titulo; this.subtitulo = subtitulo; }
    }

    /** Tipo de bônus aplicado por nível de um nó. */
    public enum TipoBonus {
        VIDA_EXTRA,         // +HP (2 = 1 coração)
        ARMADURA,           // +pontos de armadura
        DANO_CORPO,         // +fração de dano melee (0.04 = +4%)
        VEL_ATAQUE,         // +fração de velocidade de ataque
        VEL_MOVIMENTO,      // +fração de velocidade de movimento
        VEL_QUEBRA,         // +fração de velocidade de mineração/quebra
        ALCANCE_BLOCO,      // +blocos de alcance para construir/quebrar
        RESIST_EMPURRAO,    // +fração resistência a knockback
        RED_DANO_QUEDA,     // +fração redução de dano de queda
        ESQUIVA,            // +chance de esquiva (0.04 = 4%)
        RED_DANO_GERAL,     // +fração redução de dano recebido
        DANO_PROJETIL,      // +fração dano arco/besta/tridente
        DANO_COSTAS,        // +fração dano extra pelas costas
        DANO_NOITE,         // +fração dano extra à noite/eclipse
        DANO_AGUA,          // +fração dano extra na água/chuva
        DANO_BAIXA_VIDA,    // +fração dano contra alvo <40% HP
        ROUBO_VIDA,         // +HP curado ao acertar golpe (com recarga interna)
        RED_RECARGA,        // +fração redução de recarga de habilidades/poderes
        RED_SANGUE_VOO,     // +fração redução de gasto de sangue voando (Vampiro)
        DROP_MINERIO,       // +chance de drop extra ao minerar
        COROAS_ABATE,       // +fração de coroas bônus ao abater monstros
        BONUS_XP,           // +fração de XP de aventura extra
        KEYSTONE            // Efeito especial único (identificado pelo id do nó)
    }

    public record No(
            String id,
            Ramo ramo,
            String nome,
            String icone,
            int maxNivel,
            String reqId,
            int reqNivel,
            String exclusivoCom,
            int slot,
            String descricao,
            TipoBonus tipo,
            double porNivel,
            TipoBonus tipo2,
            double porNivel2
    ) {
        public boolean ehKeystone() { return maxNivel == 1 && exclusivoCom != null; }
    }

    /** Resumo agregado de todos os bônus ativos da árvore de um jogador. */
    public static final class Bonus {
        public double vidaExtra;
        public double armadura;
        public double danoCorpo;
        public double velAtaque;
        public double velMovimento;
        public double velQuebra;
        public double alcanceBloco;
        public double resistEmpurrao;
        public double redDanoQueda;
        public double esquiva;
        public double redDanoGeral;
        public double danoProjetil;
        public double danoCostas;
        public double danoNoite;
        public double danoAgua;
        public double danoBaixaVida;
        public double rouboVida;
        public double redRecarga;
        public double redSangueVoo;
        public double dropMinerio;
        public double coroasAbate;
        public double bonusXp;
        public final Set<String> keystones = new HashSet<>();

        void somar(TipoBonus t, double v) {
            if (t == null || v == 0) return;
            switch (t) {
                case VIDA_EXTRA -> vidaExtra += v;
                case ARMADURA -> armadura += v;
                case DANO_CORPO -> danoCorpo += v;
                case VEL_ATAQUE -> velAtaque += v;
                case VEL_MOVIMENTO -> velMovimento += v;
                case VEL_QUEBRA -> velQuebra += v;
                case ALCANCE_BLOCO -> alcanceBloco += v;
                case RESIST_EMPURRAO -> resistEmpurrao += v;
                case RED_DANO_QUEDA -> redDanoQueda += v;
                case ESQUIVA -> esquiva += v;
                case RED_DANO_GERAL -> redDanoGeral += v;
                case DANO_PROJETIL -> danoProjetil += v;
                case DANO_COSTAS -> danoCostas += v;
                case DANO_NOITE -> danoNoite += v;
                case DANO_AGUA -> danoAgua += v;
                case DANO_BAIXA_VIDA -> danoBaixaVida += v;
                case ROUBO_VIDA -> rouboVida += v;
                case RED_RECARGA -> redRecarga += v;
                case RED_SANGUE_VOO -> redSangueVoo += v;
                case DROP_MINERIO -> dropMinerio += v;
                case COROAS_ABATE -> coroasAbate += v;
                case BONUS_XP -> bonusXp += v;
                case KEYSTONE -> {}
            }
        }
    }

    private static final Map<Raca, List<No>> POR_RACA = new EnumMap<>(Raca.class);
    private static final Map<Classe, List<No>> POR_CLASSE = new EnumMap<>(Classe.class);
    private static final List<No> COMBATE = new ArrayList<>();
    private static final List<No> IMPERIO = new ArrayList<>();
    private static final Map<String, No> TODOS = new LinkedHashMap<>();

    static {
        registrarRacas();
        registrarClasses();
        registrarCombate();
        registrarImperio();
    }

    private ArvoreHabilidades() {}

    private static No no(String id, Ramo ramo, String nome, String icone, int max, String req, int reqN, String excl,
                         int slot, String desc, TipoBonus t1, double v1, TipoBonus t2, double v2) {
        No n = new No(id, ramo, nome, icone, max, req, reqN, excl, slot, desc, t1, v1, t2, v2);
        TODOS.put(id, n);
        return n;
    }

    private static void addRaca(Raca r,
                                String n1, String ic1, String d1, TipoBonus t1a, double v1a, TipoBonus t1b, double v1b,
                                String n2a, String ic2a, String d2a, TipoBonus t2a, double v2a, TipoBonus t2ab, double v2ab,
                                String n2b, String ic2b, String d2b, TipoBonus t2b, double v2b, TipoBonus t2bb, double v2bb,
                                String kA, String icKA, String dKA, TipoBonus tkA, double vkA,
                                String kB, String icKB, String dKB, TipoBonus tkB, double vkB) {
        String p = "r_" + r.chave() + "_";
        List<No> lista = List.of(
                no(p + "raiz", Ramo.RACA, n1, ic1, 3, null, 0, null, 13, d1, t1a, v1a, t1b, v1b),
                no(p + "a", Ramo.RACA, n2a, ic2a, 3, p + "raiz", 1, null, 20, d2a, t2a, v2a, t2ab, v2ab),
                no(p + "b", Ramo.RACA, n2b, ic2b, 3, p + "raiz", 1, null, 24, d2b, t2b, v2b, t2bb, v2bb),
                no(p + "ka", Ramo.RACA, "★ " + kA, icKA, 1, p + "a", 2, p + "kb", 38, dKA, TipoBonus.KEYSTONE, 1, tkA, vkA),
                no(p + "kb", Ramo.RACA, "★ " + kB, icKB, 1, p + "b", 2, p + "ka", 42, dKB, TipoBonus.KEYSTONE, 1, tkB, vkB)
        );
        POR_RACA.put(r, lista);
    }

    private static void registrarRacas() {
        addRaca(Raca.HUMANO,
                "Espírito Versátil", "GOLDEN_APPLE", "+1 coração e +5% XP de aventura por ponto.", TipoBonus.VIDA_EXTRA, 2.0, TipoBonus.BONUS_XP, 0.05,
                "Disciplina Real", "IRON_SWORD", "+4% dano corpo a corpo e -4% recarga por ponto.", TipoBonus.DANO_CORPO, 0.04, TipoBonus.RED_RECARGA, 0.04,
                "Engenho Humano", "EMERALD", "+8% velocidade de quebra e +12% coroas em abates.", TipoBonus.VEL_QUEBRA, 0.08, TipoBonus.COROAS_ABATE, 0.12,
                "Campeão do Legado", "DIAMOND_SWORD", "Keystone: +10% dano contra alvos abaixo de 40% HP e Força I ao abater inimigos.", TipoBonus.DANO_BAIXA_VIDA, 0.10,
                "Diplomata Nato", "GOLD_BLOCK", "Keystone: +25% XP de aventura, +25% coroas em abates e +1 alcance de bloco.", TipoBonus.ALCANCE_BLOCO, 1.0);

        addRaca(Raca.ANAO,
                "Vigor da Montanha", "IRON_CHESTPLATE", "+1,5 armadura e +1 coração por ponto.", TipoBonus.ARMADURA, 1.5, TipoBonus.VIDA_EXTRA, 2.0,
                "Martelo das Profundezas", "IRON_PICKAXE", "+12% vel. de mineração e +6% drop extra de minério.", TipoBonus.VEL_QUEBRA, 0.12, TipoBonus.DROP_MINERIO, 0.06,
                "Muralha de Pedra", "SHIELD", "+12% resist. a empurrão e -5% dano recebido.", TipoBonus.RESIST_EMPURRAO, 0.12, TipoBonus.RED_DANO_GERAL, 0.05,
                "Mestre da Forja", "NETHERITE_PICKAXE", "Keystone: +15% chance de minério extra e +12% dano corpo a corpo.", TipoBonus.DROP_MINERIO, 0.15,
                "Coração de Rocha", "OBSIDIAN", "Keystone: +3 corações de vida máxima e +30% resistência a empurrão.", TipoBonus.VIDA_EXTRA, 6.0);

        addRaca(Raca.GNOMO,
                "Corpo Ágil", "RABBIT_FOOT", "+5% esquiva e +4% velocidade por ponto.", TipoBonus.ESQUIVA, 0.05, TipoBonus.VEL_MOVIMENTO, 0.04,
                "Olho de Cristal", "AMETHYST_SHARD", "+8% drop extra de minério e +12% coroas em abates.", TipoBonus.DROP_MINERIO, 0.08, TipoBonus.COROAS_ABATE, 0.12,
                "Emboscada Telúrica", "SPYGLASS", "+10% dano pelas costas e -5% recarga.", TipoBonus.DANO_COSTAS, 0.10, TipoBonus.RED_RECARGA, 0.05,
                "Joalheiro Lendário", "DIAMOND", "Keystone: +20% chance de tesouro ao minerar e +1 alcance de construção.", TipoBonus.ALCANCE_BLOCO, 1.0,
                "Sombra das Colinas", "ENDER_PEARL", "Keystone: +12% esquiva e ao esquivar ganha Velocidade II (3s).", TipoBonus.ESQUIVA, 0.12);

        addRaca(Raca.ELFO,
                "Graça Silvestre", "FEATHER", "+5% velocidade e -20% dano de queda por ponto.", TipoBonus.VEL_MOVIMENTO, 0.05, TipoBonus.RED_DANO_QUEDA, 0.20,
                "Mira Infalível", "BOW", "+7% dano com arco/projéteis e +4% vel. de ataque.", TipoBonus.DANO_PROJETIL, 0.07, TipoBonus.VEL_ATAQUE, 0.04,
                "Harmonia Verde", "OAK_SAPLING", "-5% recarga e +1 coração por ponto.", TipoBonus.RED_RECARGA, 0.05, TipoBonus.VIDA_EXTRA, 2.0,
                "Atirador Astral", "SPECTRAL_ARROW", "Keystone: +18% dano com arco/projéteis e flechas marcam o alvo com Brilho.", TipoBonus.DANO_PROJETIL, 0.18,
                "Guardião das Árvores", "GOLDEN_CARROT", "Keystone: regenera vida ao abater inimigos e +10% esquiva.", TipoBonus.ESQUIVA, 0.10);

        addRaca(Raca.ELFO_SOMBRIO,
                "Filho da Penumbra", "ENDER_EYE", "+8% dano à noite/eclipse e +4% esquiva.", TipoBonus.DANO_NOITE, 0.08, TipoBonus.ESQUIVA, 0.04,
                "Lâmina Venenosa", "SPIDER_EYE", "+12% dano pelas costas e +5% vel. ataque.", TipoBonus.DANO_COSTAS, 0.12, TipoBonus.VEL_ATAQUE, 0.05,
                "Passos Umbrais", "COAL", "+5% velocidade e -6% recarga.", TipoBonus.VEL_MOVIMENTO, 0.05, TipoBonus.RED_RECARGA, 0.06,
                "Algoz das Sombras", "NETHERITE_SWORD", "Keystone: golpes à noite aplicam Veneno I (4s) e +15% dano pelas costas.", TipoBonus.DANO_COSTAS, 0.15,
                "Manto da Escuridão", "BLACK_DYE", "Keystone: ao cair abaixo de 35% HP, fica invisível 4s (recarga 45s).", TipoBonus.ESQUIVA, 0.10);

        addRaca(Raca.GOBLIN,
                "Esperteza Goblin", "GOLD_NUGGET", "+18% coroas em abates e +5% velocidade.", TipoBonus.COROAS_ABATE, 0.18, TipoBonus.VEL_MOVIMENTO, 0.05,
                "Golpe Sujo", "IRON_SWORD", "+8% vel. de ataque e +10% dano pelas costas.", TipoBonus.VEL_ATAQUE, 0.08, TipoBonus.DANO_COSTAS, 0.10,
                "Saqueador Nato", "CHEST", "+10% vel. mineração e +6% drop extra de minério.", TipoBonus.VEL_QUEBRA, 0.10, TipoBonus.DROP_MINERIO, 0.06,
                "Rei da Pilhagem", "EMERALD_BLOCK", "Keystone: +40% coroas em abates e chance de pepita de ouro ao matar monstros.", TipoBonus.COROAS_ABATE, 0.40,
                "Trapaceiro Escorregadio", "SLIME_BALL", "Keystone: +12% esquiva e golpes têm chance de aplicar Lentidão II.", TipoBonus.ESQUIVA, 0.12);

        addRaca(Raca.ORC,
                "Sangue de Guerra", "IRON_AXE", "+5% dano corpo a corpo e +1 coração por ponto.", TipoBonus.DANO_CORPO, 0.05, TipoBonus.VIDA_EXTRA, 2.0,
                "Fúria do Clã", "REDSTONE", "+10% dano contra alvos feridos (<40% HP) e +4% vel. ataque.", TipoBonus.DANO_BAIXA_VIDA, 0.10, TipoBonus.VEL_ATAQUE, 0.04,
                "Pele de Batalha", "LEATHER_CHESTPLATE", "+1,5 armadura e +12% resist. empurrão.", TipoBonus.ARMADURA, 1.5, TipoBonus.RESIST_EMPURRAO, 0.12,
                "Senhor da Guerra", "NETHERITE_AXE", "Keystone: abater um inimigo dá Força I + Regeneração I (5s) e +10% dano.", TipoBonus.DANO_CORPO, 0.10,
                "Berseker Imparável", "TOTEM_OF_UNDYING", "Keystone: +3 corações e -12% dano recebido em combate.", TipoBonus.RED_DANO_GERAL, 0.12);

        addRaca(Raca.MEIO_GIGANTE,
                "Corpo Titânico", "STONE_BRICKS", "+2 corações e +15% resist. a empurrão por ponto.", TipoBonus.VIDA_EXTRA, 4.0, TipoBonus.RESIST_EMPURRAO, 0.15,
                "Força Colossal", "ANVIL", "+6% dano corpo a corpo e +10% vel. de quebra.", TipoBonus.DANO_CORPO, 0.06, TipoBonus.VEL_QUEBRA, 0.10,
                "Fortaleza Ambulante", "IRON_BLOCK", "+2 armadura e -5% dano recebido.", TipoBonus.ARMADURA, 2.0, TipoBonus.RED_DANO_GERAL, 0.05,
                "Quebra-Muralhas", "MACE", "Keystone: +15% dano corpo a corpo e +1 bloco de alcance.", TipoBonus.ALCANCE_BLOCO, 1.0,
                "Colosso Inabalável", "NETHERITE_BLOCK", "Keystone: +4 corações de vida máxima e 40% resist. a empurrão.", TipoBonus.VIDA_EXTRA, 8.0);

        addRaca(Raca.DRACONIANO,
                "Escamas de Brasa", "BLAZE_POWDER", "+1,5 armadura e +4% dano corpo a corpo.", TipoBonus.ARMADURA, 1.5, TipoBonus.DANO_CORPO, 0.04,
                "Sopro Ardente", "FIRE_CHARGE", "+5% dano e -6% recarga do sopro/habilidades.", TipoBonus.DANO_CORPO, 0.05, TipoBonus.RED_RECARGA, 0.06,
                "Coração de Dragão", "MAGMA_CREAM", "+2 corações e -5% dano recebido.", TipoBonus.VIDA_EXTRA, 4.0, TipoBonus.RED_DANO_GERAL, 0.05,
                "Fúria Dracônica", "DRAGON_BREATH", "Keystone: golpes corpo a corpo incendeiam inimigos por 4s (+10% dano).", TipoBonus.DANO_CORPO, 0.10,
                "Couraça de Obsidiana", "CRYING_OBSIDIAN", "Keystone: +4 armadura e -10% de todo dano recebido.", TipoBonus.ARMADURA, 4.0);

        addRaca(Raca.MORTO_VIVO,
                "Carne Imortal", "BONE", "+1,5 coração e -4% dano recebido por ponto.", TipoBonus.VIDA_EXTRA, 3.0, TipoBonus.RED_DANO_GERAL, 0.04,
                "Toque da Cripta", "WITHER_SKELETON_SKULL", "+0,6 HP roubo de vida por golpe e +6% dano à noite.", TipoBonus.ROUBO_VIDA, 0.6, TipoBonus.DANO_NOITE, 0.06,
                "Ossos Reforçados", "BONE_BLOCK", "+1,5 armadura e +12% resist. empurrão.", TipoBonus.ARMADURA, 1.5, TipoBonus.RESIST_EMPURRAO, 0.12,
                "Lorde da Cripta", "SOUL_LANTERN", "Keystone: ataques têm chance de aplicar Murchar I (4s) e +1 HP roubo de vida.", TipoBonus.ROUBO_VIDA, 1.0,
                "Reanimado", "SOUL_SOIL", "Keystone: ao cair abaixo de 25% HP ganha Resistência II + Regeneração II (5s) (50s CD).", TipoBonus.VIDA_EXTRA, 4.0);

        addRaca(Raca.TRITAO,
                "Correnteza Viva", "PRISMARINE_SHARD", "+10% dano na água/chuva e +1 coração.", TipoBonus.DANO_AGUA, 0.10, TipoBonus.VIDA_EXTRA, 2.0,
                "Lança das Marés", "TRIDENT", "+8% dano com tridente/projéteis e +5% vel. ataque.", TipoBonus.DANO_PROJETIL, 0.08, TipoBonus.VEL_ATAQUE, 0.05,
                "Escamas Atlantes", "HEART_OF_THE_SEA", "+1,5 armadura e -5% dano recebido.", TipoBonus.ARMADURA, 1.5, TipoBonus.RED_DANO_GERAL, 0.05,
                "Senhor dos Mares", "CONDUIT", "Keystone: +20% dano na água/chuva e ataques aplicam Lentidão I (3s).", TipoBonus.DANO_AGUA, 0.20,
                "Guardião de Atlântida", "SEA_LANTERN", "Keystone: +3 corações e +1 alcance para construir embaixo d'água.", TipoBonus.ALCANCE_BLOCO, 1.0);

        addRaca(Raca.LICANTROPO,
                "Instinto Lupino", "BONE", "+8% dano à noite e +5% velocidade.", TipoBonus.DANO_NOITE, 0.08, TipoBonus.VEL_MOVIMENTO, 0.05,
                "Garras da Lua Cheia", "GHAST_TEAR", "+6% vel. ataque e +0,6 HP roubo de vida.", TipoBonus.VEL_ATAQUE, 0.06, TipoBonus.ROUBO_VIDA, 0.6,
                "Pele de Fera", "RABBIT_HIDE", "+1,5 coração e +1 armadura.", TipoBonus.VIDA_EXTRA, 3.0, TipoBonus.ARMADURA, 1.0,
                "Alfa da Alcateia", "WOLF_ARMOR", "Keystone: +18% dano à noite e abater inimigos dá Velocidade II + Força I (5s).", TipoBonus.DANO_NOITE, 0.18,
                "Predador Implacável", "RED_DYE", "Keystone: +20% dano contra alvos abaixo de 40% HP e +1 HP roubo de vida.", TipoBonus.DANO_BAIXA_VIDA, 0.20);

        addRaca(Raca.FADA,
                "Pólen Brilhante", "GLOWSTONE_DUST", "+1 coração e +5% velocidade por ponto.", TipoBonus.VIDA_EXTRA, 2.0, TipoBonus.VEL_MOVIMENTO, 0.05,
                "Asas Estelares", "AMETHYST_CLUSTER", "+8% dano projétil/mágico e +5% esquiva.", TipoBonus.DANO_PROJETIL, 0.08, TipoBonus.ESQUIVA, 0.05,
                "Bênção Feérica", "PINK_PETALS", "-6% recarga de habilidades e +8% XP de aventura.", TipoBonus.RED_RECARGA, 0.06, TipoBonus.BONUS_XP, 0.08,
                "Rainha Feérica", "NETHER_STAR", "Keystone: ataques aplicam Brilho e curam +1 coração em você ao abater inimigos.", TipoBonus.DANO_PROJETIL, 0.15,
                "Escudo de Pólen", "HONEYCOMB", "Keystone: +12% esquiva e -12% dano recebido no ar.", TipoBonus.RED_DANO_GERAL, 0.12);

        addRaca(Raca.VAMPIRO,
                "Sede Ancestral", "REDSTONE", "+0,6 HP roubo de vida e +7% dano à noite/eclipse.", TipoBonus.ROUBO_VIDA, 0.6, TipoBonus.DANO_NOITE, 0.07,
                "Asas da Noite", "PHANTOM_MEMBRANE", "-15% gasto de sangue voando e +5% velocidade.", TipoBonus.RED_SANGUE_VOO, 0.15, TipoBonus.VEL_MOVIMENTO, 0.05,
                "Sangue Nobre", "CRIMSON_FUNGUS", "+1,5 coração e -4% dano recebido.", TipoBonus.VIDA_EXTRA, 3.0, TipoBonus.RED_DANO_GERAL, 0.04,
                "Lorde Carmesim", "NETHER_WART", "Keystone: ao abater inimigo recupera +15% de sangue e ganha Força I (6s)!", TipoBonus.DANO_NOITE, 0.15,
                "Sombra Imortal", "WITHER_ROSE", "Keystone: ao cair abaixo de 30% HP ganha Invisibilidade + Vel. II + Reg. II (5s) (45s CD).", TipoBonus.ESQUIVA, 0.10);

        addRaca(Raca.MUMIA,
                "Faixas Antigas", "PAPER", "+1,5 armadura e +1,5 coração por ponto.", TipoBonus.ARMADURA, 1.5, TipoBonus.VIDA_EXTRA, 3.0,
                "Maldição do Faraó", "SANDSTONE", "+6% dano e -5% recarga de habilidades.", TipoBonus.DANO_CORPO, 0.06, TipoBonus.RED_RECARGA, 0.05,
                "Tesouro da Pirâmide", "GOLD_INGOT", "+15% coroas em abates e +8% drop de minério.", TipoBonus.COROAS_ABATE, 0.15, TipoBonus.DROP_MINERIO, 0.08,
                "Ira da Tumba", "CHISELED_SANDSTONE", "Keystone: golpes aplicam Fraqueza I (3s) e +12% dano corpo a corpo.", TipoBonus.DANO_CORPO, 0.12,
                "Faraó Eterno", "GOLDEN_HELMET", "Keystone: +3 corações e +3 armadura permanente.", TipoBonus.ARMADURA, 3.0);

        addRaca(Raca.SACI,
                "Redemoinho da Mata", "BAMBOO", "+6% velocidade e +5% esquiva por ponto.", TipoBonus.VEL_MOVIMENTO, 0.06, TipoBonus.ESQUIVA, 0.05,
                "Salto Travesso", "WIND_CHARGE", "-25% dano de queda e +6% vel. de ataque.", TipoBonus.RED_DANO_QUEDA, 0.25, TipoBonus.VEL_ATAQUE, 0.06,
                "Astúcia do Mato", "SWEET_BERRIES", "-6% recarga e +12% coroas em abates.", TipoBonus.RED_RECARGA, 0.06, TipoBonus.COROAS_ABATE, 0.12,
                "Mestre do Redemoinho", "FEATHER", "Keystone: +12% esquiva e ao esquivar ganha Velocidade II + Salto II (4s)!", TipoBonus.ESQUIVA, 0.12,
                "Travessura Lendária", "RED_WOOL", "Keystone: +15% dano pelas costas e golpes aplicam Lentidão I.", TipoBonus.DANO_COSTAS, 0.15);

        addRaca(Raca.ANANSI,
                "Teia da Astúcia", "STRING", "+5% esquiva e -5% recarga por ponto.", TipoBonus.ESQUIVA, 0.05, TipoBonus.RED_RECARGA, 0.05,
                "Presas do Tecelão", "FERMENTED_SPIDER_EYE", "+10% dano pelas costas e +5% vel. ataque.", TipoBonus.DANO_COSTAS, 0.10, TipoBonus.VEL_ATAQUE, 0.05,
                "Domínio das Sombras", "COBWEB", "+8% dano à noite e +5% velocidade.", TipoBonus.DANO_NOITE, 0.08, TipoBonus.VEL_MOVIMENTO, 0.05,
                "Tecelão do Destino", "SPIDER_EYE", "Keystone: golpes aplicam Veneno I + Lentidão I (3s) (recarga 6s).", TipoBonus.DANO_COSTAS, 0.15,
                "Embosca-Mundos", "ENDER_EYE", "Keystone: +12% esquiva e +15% dano à noite.", TipoBonus.DANO_NOITE, 0.15);

        addRaca(Raca.KITSUNE,
                "Chama de Raposa", "BLAZE_ROD", "+6% dano projétil/mágico e -5% recarga.", TipoBonus.DANO_PROJETIL, 0.06, TipoBonus.RED_RECARGA, 0.05,
                "Passos Ilusórios", "FOX_SPAWN_EGG", "+6% velocidade e +5% esquiva.", TipoBonus.VEL_MOVIMENTO, 0.06, TipoBonus.ESQUIVA, 0.05,
                "Sabedoria das Nove Caudas", "ENCHANTED_BOOK", "+10% XP de aventura e +1 coração.", TipoBonus.BONUS_XP, 0.10, TipoBonus.VIDA_EXTRA, 2.0,
                "Nove Caudas Ardentes", "FIRE_CHARGE", "Keystone: golpes e projéteis incendeiam inimigos e +15% dano mágico/projétil.", TipoBonus.DANO_PROJETIL, 0.15,
                "Miragem da Raposa", "AMETHYST_SHARD", "Keystone: ao cair abaixo de 35% HP fica invisível + Velocidade II (4s) (45s CD).", TipoBonus.ESQUIVA, 0.12);

        addRaca(Raca.VALHALLA,
                "Honra de Valhalla", "GOLD_INGOT", "+1,5 coração e +1,5 armadura por ponto.", TipoBonus.VIDA_EXTRA, 3.0, TipoBonus.ARMADURA, 1.5,
                "Lança Dourada", "GOLDEN_SWORD", "+5% dano corpo a corpo e +5% vel. ataque.", TipoBonus.DANO_CORPO, 0.05, TipoBonus.VEL_ATAQUE, 0.05,
                "Escudo dos Deuses", "SHIELD", "-5% dano recebido e +15% resist. empurrão.", TipoBonus.RED_DANO_GERAL, 0.05, TipoBonus.RESIST_EMPURRAO, 0.15,
                "Campeão de Odin", "GOLDEN_AXE", "Keystone: +15% dano contra inimigos feridos e +2 corações ao abater.", TipoBonus.DANO_BAIXA_VIDA, 0.15,
                "Bastião Dourado", "GOLD_BLOCK", "Keystone: -14% de todo dano recebido e +3 corações.", TipoBonus.RED_DANO_GERAL, 0.14);

        addRaca(Raca.ARBOREO,
                "Raízes Profundas", "OAK_LOG", "+2 corações e +15% resist. empurrão por ponto.", TipoBonus.VIDA_EXTRA, 4.0, TipoBonus.RESIST_EMPURRAO, 0.15,
                "Casca Ancestral", "MOSS_BLOCK", "+2 armadura e -4% dano recebido.", TipoBonus.ARMADURA, 2.0, TipoBonus.RED_DANO_GERAL, 0.04,
                "Seiva Restauradora", "GLOW_BERRIES", "+0,6 HP roubo de vida e +8% vel. quebra.", TipoBonus.ROUBO_VIDA, 0.6, TipoBonus.VEL_QUEBRA, 0.08,
                "Guardião Milenar", "SPORE_BLOSSOM", "Keystone: +4 corações de vida máxima e regeneração ao abater inimigos.", TipoBonus.VIDA_EXTRA, 8.0,
                "Fúria da Floresta", "IRON_AXE", "Keystone: golpes aplicam Lentidão II (3s) e +12% dano corpo a corpo.", TipoBonus.DANO_CORPO, 0.12);
    }

    private static void addClasse(Classe c,
                                  String a1, String icA1, String dA1, TipoBonus tA1, double vA1,
                                  String a2, String icA2, String dA2, TipoBonus tA2, double vA2,
                                  String kA, String icKA, String dKA, TipoBonus tkA, double vkA,
                                  String b1, String icB1, String dB1, TipoBonus tB1, double vB1,
                                  String b2, String icB2, String dB2, TipoBonus tB2, double vB2,
                                  String kB, String icKB, String dKB, TipoBonus tkB, double vkB) {
        String p = "c_" + c.name().toLowerCase(Locale.ROOT) + "_";
        List<No> lista = List.of(
                no(p + "a1", Ramo.CLASSE, a1, icA1, 3, null, 0, null, 11, dA1, tA1, vA1, null, 0),
                no(p + "a2", Ramo.CLASSE, a2, icA2, 3, p + "a1", 1, null, 20, dA2, tA2, vA2, null, 0),
                no(p + "ka", Ramo.CLASSE, "★ " + kA, icKA, 1, p + "a2", 2, p + "kb", 38, dKA, TipoBonus.KEYSTONE, 1, tkA, vkA),
                no(p + "b1", Ramo.CLASSE, b1, icB1, 3, null, 0, null, 15, dB1, tB1, vB1, null, 0),
                no(p + "b2", Ramo.CLASSE, b2, icB2, 3, p + "b1", 1, null, 24, dB2, tB2, vB2, null, 0),
                no(p + "kb", Ramo.CLASSE, "★ " + kB, icKB, 1, p + "b2", 2, p + "ka", 42, dKB, TipoBonus.KEYSTONE, 1, tkB, vkB)
        );
        POR_CLASSE.put(c, lista);
    }

    private static void registrarClasses() {
        addClasse(Classe.GUERREIRO,
                "Postura de Aço", "SHIELD", "+1,5 armadura por ponto.", TipoBonus.ARMADURA, 1.5,
                "Fôlego de Ferro", "IRON_CHESTPLATE", "+1,5 coração por ponto.", TipoBonus.VIDA_EXTRA, 3.0,
                "Guardião de Aço", "DIAMOND_CHESTPLATE", "Keystone: -14% dano recebido e +25% resist. empurrão.", TipoBonus.RED_DANO_GERAL, 0.14,
                "Golpe Preciso", "IRON_SWORD", "+5% dano corpo a corpo por ponto.", TipoBonus.DANO_CORPO, 0.05,
                "Ritmo de Espada", "CLOCK", "+5% velocidade de ataque por ponto.", TipoBonus.VEL_ATAQUE, 0.05,
                "Campeão de Arena", "DIAMOND_SWORD", "Keystone: +20% dano contra inimigos feridos (<40% HP).", TipoBonus.DANO_BAIXA_VIDA, 0.20);

        addClasse(Classe.BERSERKER,
                "Sede de Sangue", "REDSTONE", "+0,7 HP roubo de vida por ponto.", TipoBonus.ROUBO_VIDA, 0.7,
                "Ira Crescente", "IRON_AXE", "+6% dano corpo a corpo por ponto.", TipoBonus.DANO_CORPO, 0.06,
                "Fúria Sangrenta", "NETHERITE_AXE", "Keystone: abater dá Força I + Vel. I (6s) e +12% dano.", TipoBonus.DANO_CORPO, 0.12,
                "Pele Calejada", "LEATHER", "+1,5 coração por ponto.", TipoBonus.VIDA_EXTRA, 3.0,
                "Impetuoso", "SUGAR", "+5% velocidade de ataque por ponto.", TipoBonus.VEL_ATAQUE, 0.05,
                "Carrasco Imparável", "RED_CONCRETE", "Keystone: +25% dano contra alvos abaixo de 40% HP.", TipoBonus.DANO_BAIXA_VIDA, 0.25);

        addClasse(Classe.PALADINO,
                "Escudo da Fé", "GOLDEN_CHESTPLATE", "+1,5 armadura por ponto.", TipoBonus.ARMADURA, 1.5,
                "Voto Sagrado", "GOLDEN_APPLE", "+1,5 coração por ponto.", TipoBonus.VIDA_EXTRA, 3.0,
                "Baluarte da Luz", "BEACON", "Keystone: -15% dano recebido e regeneração ao abater.", TipoBonus.RED_DANO_GERAL, 0.15,
                "Martelo Divino", "GOLDEN_SWORD", "+5% dano corpo a corpo por ponto.", TipoBonus.DANO_CORPO, 0.05,
                "Fervor Justo", "GLOWSTONE_DUST", "-6% recarga de habilidades por ponto.", TipoBonus.RED_RECARGA, 0.06,
                "Cruzado Imortal", "NETHER_STAR", "Keystone: golpes marcam com Brilho e +12% dano corpo a corpo.", TipoBonus.DANO_CORPO, 0.12);

        addClasse(Classe.CAVALEIRO,
                "Armadura Real", "IRON_HORSE_ARMOR", "+1,5 armadura por ponto.", TipoBonus.ARMADURA, 1.5,
                "Investida Pesada", "SADDLE", "+5% dano corpo a corpo por ponto.", TipoBonus.DANO_CORPO, 0.05,
                "Lança Real", "DIAMOND_HORSE_ARMOR", "Keystone: +15% dano corpo a corpo e +20% resist. empurrão.", TipoBonus.DANO_CORPO, 0.15,
                "Galope Veloz", "FEATHER", "+5% velocidade de movimento por ponto.", TipoBonus.VEL_MOVIMENTO, 0.05,
                "Cadência de Carga", "CLOCK", "-6% recarga por ponto.", TipoBonus.RED_RECARGA, 0.06,
                "Cavaleiro Relâmpago", "GOLDEN_HORSE_ARMOR", "Keystone: +12% velocidade e +10% esquiva.", TipoBonus.VEL_MOVIMENTO, 0.12);

        addClasse(Classe.ARQUEIRO,
                "Tiro Firme", "BOW", "+7% dano com projéteis por ponto.", TipoBonus.DANO_PROJETIL, 0.07,
                "Flecha Rápida", "ARROW", "+5% velocidade de ataque por ponto.", TipoBonus.VEL_ATAQUE, 0.05,
                "Sniper Real", "SPECTRAL_ARROW", "Keystone: +22% dano com arco/besta/tridente.", TipoBonus.DANO_PROJETIL, 0.22,
                "Passos de Batedor", "LEATHER_BOOTS", "+5% velocidade por ponto.", TipoBonus.VEL_MOVIMENTO, 0.05,
                "Evasão Ágil", "RABBIT_FOOT", "+5% esquiva por ponto.", TipoBonus.ESQUIVA, 0.05,
                "Atirador Fantasma", "CROSSBOW", "Keystone: +12% esquiva e -12% recarga de habilidades.", TipoBonus.ESQUIVA, 0.12);

        addClasse(Classe.CACADOR,
                "Olho de Rastreio", "SPYGLASS", "+7% dano com projéteis por ponto.", TipoBonus.DANO_PROJETIL, 0.07,
                "Abate Limpo", "BONE", "+15% coroas em abates por ponto.", TipoBonus.COROAS_ABATE, 0.15,
                "Mestre Caçador", "DIAMOND_SWORD", "Keystone: +20% dano contra alvos abaixo de 40% HP.", TipoBonus.DANO_BAIXA_VIDA, 0.20,
                "Instinto Selvagem", "WOLF_ARMOR", "+5% velocidade por ponto.", TipoBonus.VEL_MOVIMENTO, 0.05,
                "Armadilha Rápida", "TRIPWIRE_HOOK", "-6% recarga por ponto.", TipoBonus.RED_RECARGA, 0.06,
                "Senhor das Feras", "LEAD", "Keystone: +2 corações e -15% recarga dos lobos/armadilhas.", TipoBonus.RED_RECARGA, 0.15);

        addClasse(Classe.LADINO,
                "Punhal Veloz", "IRON_SWORD", "+6% vel. de ataque por ponto.", TipoBonus.VEL_ATAQUE, 0.06,
                "Golpe Traiçoeiro", "FLINT", "+12% dano pelas costas por ponto.", TipoBonus.DANO_COSTAS, 0.12,
                "Mestre das Sombras", "NETHERITE_SWORD", "Keystone: +22% dano pelas costas e Velocidade II ao abater.", TipoBonus.DANO_COSTAS, 0.22,
                "Mãos Leves", "GOLD_NUGGET", "+18% coroas em abates por ponto.", TipoBonus.COROAS_ABATE, 0.18,
                "Esquiva Furtiva", "FEATHER", "+5% esquiva por ponto.", TipoBonus.ESQUIVA, 0.05,
                "Sombra Intocável", "ENDER_PEARL", "Keystone: +12% esquiva e Invisibilidade curta se cair abaixo de 30% HP.", TipoBonus.ESQUIVA, 0.12);

        addClasse(Classe.ASSASSINO,
                "Lâmina Letal", "IRON_SWORD", "+12% dano pelas costas por ponto.", TipoBonus.DANO_COSTAS, 0.12,
                "Execução Fria", "REDSTONE", "+10% dano contra feridos (<40% HP) por ponto.", TipoBonus.DANO_BAIXA_VIDA, 0.10,
                "Ceifador Silencioso", "NETHERITE_SWORD", "Keystone: +25% dano contra alvos feridos e +10% dano pelas costas.", TipoBonus.DANO_BAIXA_VIDA, 0.25,
                "Veneno Puro", "SPIDER_EYE", "+0,6 HP roubo de vida por ponto.", TipoBonus.ROUBO_VIDA, 0.6,
                "Agilidade Mortal", "SUGAR", "+5% velocidade por ponto.", TipoBonus.VEL_MOVIMENTO, 0.05,
                "Mestre dos Venenos", "FERMENTED_SPIDER_EYE", "Keystone: ataques aplicam Veneno I (4s) e -12% recarga.", TipoBonus.RED_RECARGA, 0.12);

        addClasse(Classe.MAGO,
                "Chama Arcana", "BLAZE_POWDER", "+7% dano projétil/mágico por ponto.", TipoBonus.DANO_PROJETIL, 0.07,
                "Poder Elemental", "FIRE_CHARGE", "+5% dano geral por ponto.", TipoBonus.DANO_CORPO, 0.05,
                "Piromante", "BLAZE_ROD", "Keystone: ataques incendeiam inimigos e +18% dano mágico/projétil.", TipoBonus.DANO_PROJETIL, 0.18,
                "Mente Rápida", "CLOCK", "-7% recarga de habilidades por ponto.", TipoBonus.RED_RECARGA, 0.07,
                "Fluxo Etéreo", "AMETHYST_SHARD", "+5% velocidade por ponto.", TipoBonus.VEL_MOVIMENTO, 0.05,
                "Arcanista do Tempo", "NETHER_STAR", "Keystone: -18% recarga total de habilidades e +10% esquiva.", TipoBonus.RED_RECARGA, 0.18);

        addClasse(Classe.NECROMANTE,
                "Sifão de Almas", "SOUL_SAND", "+0,7 HP roubo de vida por ponto.", TipoBonus.ROUBO_VIDA, 0.7,
                "Toque Sombrio", "WITHER_ROSE", "+8% dano à noite/eclipse por ponto.", TipoBonus.DANO_NOITE, 0.08,
                "Ceifador de Almas", "SOUL_LANTERN", "Keystone: ataques aplicam Murchar I (4s) e curam ao abater.", TipoBonus.ROUBO_VIDA, 1.0,
                "Ritual Acelerado", "BONE", "-7% recarga das invocações por ponto.", TipoBonus.RED_RECARGA, 0.07,
                "Casca Sombria", "OBSIDIAN", "+1,5 coração por ponto.", TipoBonus.VIDA_EXTRA, 3.0,
                "Senhor dos Mortos", "WITHER_SKELETON_SKULL", "Keystone: -18% recarga e +3 corações de vida máxima.", TipoBonus.RED_RECARGA, 0.18);

        addClasse(Classe.DRUIDA,
                "Força da Mata", "OAK_SAPLING", "+1,5 coração por ponto.", TipoBonus.VIDA_EXTRA, 3.0,
                "Pele de Casca", "MOSS_BLOCK", "+1,5 armadura por ponto.", TipoBonus.ARMADURA, 1.5,
                "Guardião da Floresta", "SPORE_BLOSSOM", "Keystone: -14% dano recebido e +1 HP roubo de vida.", TipoBonus.RED_DANO_GERAL, 0.14,
                "Ciclo Rápido", "WHEAT", "-7% recarga por ponto.", TipoBonus.RED_RECARGA, 0.07,
                "Caminhar Verde", "SWEET_BERRIES", "+5% velocidade por ponto.", TipoBonus.VEL_MOVIMENTO, 0.05,
                "Avatar Natural", "ENCHANTED_GOLDEN_APPLE", "Keystone: -16% recarga e +20% XP de aventura.", TipoBonus.RED_RECARGA, 0.16);

        addClasse(Classe.XAMA,
                "Totem de Fúria", "BLAZE_POWDER", "+5% dano corpo a corpo por ponto.", TipoBonus.DANO_CORPO, 0.05,
                "Espírito Ágil", "FEATHER", "+5% velocidade por ponto.", TipoBonus.VEL_MOVIMENTO, 0.05,
                "Xamã das Tempestades", "LIGHTNING_ROD", "Keystone: +15% dano e ataques aplicam Lentidão I.", TipoBonus.DANO_CORPO, 0.15,
                "Totem Ancestral", "TOTEM_OF_UNDYING", "-7% recarga de totens por ponto.", TipoBonus.RED_RECARGA, 0.07,
                "Proteção Espiritual", "AMETHYST_CLUSTER", "+1,5 coração por ponto.", TipoBonus.VIDA_EXTRA, 3.0,
                "Mestre dos Totens", "END_CRYSTAL", "Keystone: -18% recarga de habilidades e +2 corações.", TipoBonus.RED_RECARGA, 0.18);

        addClasse(Classe.CLERIGO,
                "Graça Serena", "GLISTERING_MELON_SLICE", "+1,5 coração por ponto.", TipoBonus.VIDA_EXTRA, 3.0,
                "Prece Rápida", "CLOCK", "-7% recarga de cura por ponto.", TipoBonus.RED_RECARGA, 0.07,
                "Sumo Sacerdote", "BEACON", "Keystone: -18% recarga e +3 corações de vida máxima.", TipoBonus.RED_RECARGA, 0.18,
                "Manto Sagrado", "WHITE_WOOL", "+1,5 armadura por ponto.", TipoBonus.ARMADURA, 1.5,
                "Escudo de Luz", "SHIELD", "-5% dano recebido por ponto.", TipoBonus.RED_DANO_GERAL, 0.05,
                "Mártir Inabalável", "TOTEM_OF_UNDYING", "Keystone: ao cair abaixo de 30% HP ganha Regeneração II + Resistência I (5s).", TipoBonus.RED_DANO_GERAL, 0.12);

        addClasse(Classe.BARDO,
                "Ritmo Vibrante", "NOTE_BLOCK", "+5% velocidade de movimento por ponto.", TipoBonus.VEL_MOVIMENTO, 0.05,
                "Acorde Veloz", "JUKEBOX", "-7% recarga de canções por ponto.", TipoBonus.RED_RECARGA, 0.07,
                "Maestro Lendário", "BELL", "Keystone: -18% recarga e +10% velocidade de movimento.", TipoBonus.RED_RECARGA, 0.18,
                "Fama nos Reinos", "GOLD_INGOT", "+15% coroas em abates por ponto.", TipoBonus.COROAS_ABATE, 0.15,
                "Passo de Dança", "RABBIT_FOOT", "+5% esquiva por ponto.", TipoBonus.ESQUIVA, 0.05,
                "Estrela dos Salões", "EMERALD", "Keystone: +30% XP de aventura e +12% esquiva.", TipoBonus.ESQUIVA, 0.12);

        addClasse(Classe.ALQUIMISTA,
                "Fórmula Corrosiva", "BREWING_STAND", "+7% dano projétil/poções por ponto.", TipoBonus.DANO_PROJETIL, 0.07,
                "Mistura Ágil", "GLASS_BOTTLE", "-7% recarga por ponto.", TipoBonus.RED_RECARGA, 0.07,
                "Mestre das Poções", "DRAGON_BREATH", "Keystone: ataques aplicam Veneno I (4s) e -15% recarga.", TipoBonus.RED_RECARGA, 0.15,
                "Elixir Vital", "HONEY_BOTTLE", "+1,5 coração por ponto.", TipoBonus.VIDA_EXTRA, 3.0,
                "Pele Alquímica", "MAGMA_CREAM", "-5% dano recebido por ponto.", TipoBonus.RED_DANO_GERAL, 0.05,
                "Pedra Filosofal", "GOLD_BLOCK", "Keystone: +25% coroas em abates e +3 corações.", TipoBonus.VIDA_EXTRA, 6.0);

        addClasse(Classe.ENGENHEIRO,
                "Mecanismo Preciso", "REDSTONE", "+7% dano projétil/torreta por ponto.", TipoBonus.DANO_PROJETIL, 0.07,
                "Recarga Mecânica", "REPEATER", "-7% recarga de engenhocas por ponto.", TipoBonus.RED_RECARGA, 0.07,
                "Mestre de Cerco", "TNT", "Keystone: +20% dano com projéteis e -15% recarga.", TipoBonus.DANO_PROJETIL, 0.20,
                "Ferramenta Turbinada", "IRON_PICKAXE", "+12% vel. de quebra por ponto.", TipoBonus.VEL_QUEBRA, 0.12,
                "Armadura de Placas", "IRON_CHESTPLATE", "+1,5 armadura por ponto.", TipoBonus.ARMADURA, 1.5,
                "Arquiteto Mecânico", "PISTON", "Keystone: +1 bloco de alcance para construir e +15% drop de minério.", TipoBonus.ALCANCE_BLOCO, 1.0);
    }

    private static void registrarCombate() {
        // Trilha A (DPS)
        COMBATE.add(no("cb_dps1", Ramo.COMBATE, "Golpe Certeiro", "IRON_SWORD", 3, null, 0, null, 11,
                "+4% dano corpo a corpo por ponto.", TipoBonus.DANO_CORPO, 0.04, null, 0));
        COMBATE.add(no("cb_dps2", Ramo.COMBATE, "Sede de Batalha", "DIAMOND_SWORD", 3, "cb_dps1", 1, null, 20,
                "+5% velocidade de ataque por ponto.", TipoBonus.VEL_ATAQUE, 0.05, null, 0));
        COMBATE.add(no("cb_kdps", Ramo.COMBATE, "★ Carrasco", "NETHERITE_SWORD", 1, "cb_dps2", 2, null, 38,
                "Keystone: +25% de dano contra alvos abaixo de 40% de vida!", TipoBonus.KEYSTONE, 1, TipoBonus.DANO_BAIXA_VIDA, 0.25));

        // Trilha B (Tanque)
        COMBATE.add(no("cb_tnk1", Ramo.COMBATE, "Vigor de Ferro", "APPLE", 3, null, 0, null, 13,
                "+1 coração (+2 HP) de vida máxima por ponto.", TipoBonus.VIDA_EXTRA, 2.0, null, 0));
        COMBATE.add(no("cb_tnk2", Ramo.COMBATE, "Couraça Viva", "IRON_CHESTPLATE", 3, "cb_tnk1", 1, null, 22,
                "+1,5 de armadura natural por ponto.", TipoBonus.ARMADURA, 1.5, null, 0));
        COMBATE.add(no("cb_ktnk", Ramo.COMBATE, "★ Indestrutível", "NETHERITE_CHESTPLATE", 1, "cb_tnk2", 2, null, 40,
                "Keystone: -15% de todo dano recebido e +35% resist. a empurrão!", TipoBonus.KEYSTONE, 1, TipoBonus.RED_DANO_GERAL, 0.15));

        // Trilha C (Mobilidade / Precisão)
        COMBATE.add(no("cb_mob1", Ramo.COMBATE, "Passos Leves", "LEATHER_BOOTS", 3, null, 0, null, 15,
                "+4% velocidade de movimento por ponto.", TipoBonus.VEL_MOVIMENTO, 0.04, null, 0));
        COMBATE.add(no("cb_mob2", Ramo.COMBATE, "Olho de Falcão", "BOW", 3, "cb_mob1", 1, null, 24,
                "+6% dano com arco/projéteis e +3% esquiva por ponto.", TipoBonus.DANO_PROJETIL, 0.06, TipoBonus.ESQUIVA, 0.03));
        COMBATE.add(no("cb_kmob", Ramo.COMBATE, "★ Reflexo Relâmpago", "FEATHER", 1, "cb_mob2", 2, null, 42,
                "Keystone: +10% esquiva extra e ao esquivar ganha Velocidade II (3s)!", TipoBonus.KEYSTONE, 1, TipoBonus.ESQUIVA, 0.10));
    }

    private static void registrarImperio() {
        // Trilha A (Mineração & Construção)
        IMPERIO.add(no("im_min1", Ramo.IMPERIO, "Braço Firme", "IRON_PICKAXE", 3, null, 0, null, 11,
                "+10% velocidade de mineração/quebra por ponto.", TipoBonus.VEL_QUEBRA, 0.10, null, 0));
        IMPERIO.add(no("im_min2", Ramo.IMPERIO, "Sorte do Garimpeiro", "DIAMOND_ORE", 3, "im_min1", 1, null, 20,
                "+6% chance de drop extra ao minerar minérios.", TipoBonus.DROP_MINERIO, 0.06, null, 0));
        IMPERIO.add(no("im_kmin", Ramo.IMPERIO, "★ Arquiteto Real", "SCAFFOLDING", 1, "im_min2", 2, null, 38,
                "Keystone: +1 bloco de alcance para colocar e quebrar blocos!", TipoBonus.KEYSTONE, 1, TipoBonus.ALCANCE_BLOCO, 1.0));

        // Trilha B (Economia & Exploração)
        IMPERIO.add(no("im_eco1", Ramo.IMPERIO, "Olhar de Mercador", "GOLD_INGOT", 3, null, 0, null, 15,
                "+10% XP de aventura e +15% coroas extras ao abater monstros.", TipoBonus.BONUS_XP, 0.10, TipoBonus.COROAS_ABATE, 0.15));
        IMPERIO.add(no("im_eco2", Ramo.IMPERIO, "Pés de Viajante", "COMPASS", 3, "im_eco1", 1, null, 24,
                "-25% dano de queda e +3% velocidade por ponto.", TipoBonus.RED_DANO_QUEDA, 0.25, TipoBonus.VEL_MOVIMENTO, 0.03));
        IMPERIO.add(no("im_keco", Ramo.IMPERIO, "★ Bênção do Soberano", "EMERALD_BLOCK", 1, "im_eco2", 2, null, 42,
                "Keystone: +2 corações, +20% XP e chance de pepita de ouro ao abater monstros!", TipoBonus.KEYSTONE, 1, TipoBonus.VIDA_EXTRA, 4.0));

        // Nó central independente (Sobrevivência)
        IMPERIO.add(no("im_sob", Ramo.IMPERIO, "Fôlego de Sobrevivente", "BREAD", 3, null, 0, null, 22,
                "+1 coração e -3% dano recebido por ponto.", TipoBonus.VIDA_EXTRA, 2.0, TipoBonus.RED_DANO_GERAL, 0.03));
    }

    public static List<No> nosDoRamo(Ramo ramo, Raca raca, Classe classe) {
        return switch (ramo) {
            case RACA -> raca == null ? List.of() : POR_RACA.getOrDefault(raca, List.of());
            case CLASSE -> classe == null ? List.of() : POR_CLASSE.getOrDefault(classe, List.of());
            case COMBATE -> COMBATE;
            case IMPERIO -> IMPERIO;
        };
    }

    public static No porId(String id) { return TODOS.get(id); }
    public static int totalNosDefinidos() { return TODOS.size(); }

    /** Verifica se o jogador pode investir +1 ponto no nó (respeitando pontos, máximo, pré-requisito e exclusividade). */
    public static String motivoBloqueio(Progresso a, No n) {
        if (a == null || n == null) return "Nó inválido.";
        int atual = a.nivelNo(n.id());
        if (atual >= n.maxNivel()) return "Já está no nível máximo (" + n.maxNivel() + "/" + n.maxNivel() + ").";
        if (a.pontosArvoreLivres() <= 0) return "Sem pontos disponíveis (suba de nível pessoal com /missoes ou combate!).";
        if (n.reqId() != null && a.nivelNo(n.reqId()) < n.reqNivel()) {
            No req = TODOS.get(n.reqId());
            return "Requer " + (req == null ? n.reqId() : req.nome()) + " nível " + n.reqNivel() + "+.";
        }
        if (n.exclusivoCom() != null && a.nivelNo(n.exclusivoCom()) > 0) {
            No ex = TODOS.get(n.exclusivoCom());
            return "Exclusivo com " + (ex == null ? n.exclusivoCom() : ex.nome()) + " (use Redistribuir para trocar de build).";
        }
        return null;
    }

    public static boolean investir(Progresso a, No n) {
        if (motivoBloqueio(a, n) != null) return false;
        a.nosArvore.merge(n.id(), 1, Integer::sum);
        return true;
    }

    /** Calcula todos os bônus ativos para a raça e classe atuais do jogador. */
    public static Bonus calcular(Progresso a, Raca raca, Classe classe) {
        Bonus b = new Bonus();
        if (a == null || a.nosArvore.isEmpty()) return b;
        Set<String> validos = new HashSet<>();
        for (No n : nosDoRamo(Ramo.RACA, raca, classe)) validos.add(n.id());
        for (No n : nosDoRamo(Ramo.CLASSE, raca, classe)) validos.add(n.id());
        for (No n : COMBATE) validos.add(n.id());
        for (No n : IMPERIO) validos.add(n.id());

        for (var e : a.nosArvore.entrySet()) {
            int nv = e.getValue();
            if (nv <= 0 || !validos.contains(e.getKey())) continue;
            No n = TODOS.get(e.getKey());
            if (n == null) continue;
            int eff = Math.min(nv, n.maxNivel());
            if (n.tipo() == TipoBonus.KEYSTONE) b.keystones.add(n.id());
            else b.somar(n.tipo(), n.porNivel() * eff);
            if (n.tipo2() != null) b.somar(n.tipo2(), n.porNivel2() * eff);
        }
        // Limites seguros para manter o PvP/Survival equilibrado
        b.esquiva = Math.min(0.40, b.esquiva);
        b.redDanoGeral = Math.min(0.35, b.redDanoGeral);
        b.redRecarga = Math.min(0.40, b.redRecarga);
        b.redSangueVoo = Math.min(0.50, b.redSangueVoo);
        b.redDanoQueda = Math.min(0.85, b.redDanoQueda);
        b.resistEmpurrao = Math.min(0.75, b.resistEmpurrao);
        return b;
    }
}
