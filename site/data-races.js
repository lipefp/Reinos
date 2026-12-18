// ============================================================================
// REINOS — Dados completos das 20 Raças (Compêndio de Design + v0.5.0 Atual)
// 1 coração = 2 pontos de vida · I / II / III = estágios da arma
// ============================================================================

window.REINOS_RACES = [
  {
    id: "humano",
    num: "01",
    nome: "Humano",
    nomeAlt: "Humano / Humana",
    statusServidor: "ativo",
    cor: "#3b82f6",
    icone: "⚔️",
    svg: `<svg viewBox="0 0 32 32" width="38" height="38"><path d="M16 3L26 7v8c0 6.5-4.3 11.4-10 14-5.7-2.6-10-7.5-10-14V7l10-4z" fill="#1d4ed8" stroke="#e0b354" stroke-width="2"/><path d="M16 7v17M10 13h12" stroke="#eef1f8" stroke-width="2.2" stroke-linecap="square"/></svg>`,
    resumo: "Versatilidade, liderança e capacidade de se reerguer. Cultura medieval com enxaimel e telhados azuis.",
    estilos: ["Versátil", "Reino", "Combate"],
    tagsFraqueza: [],
    coracoes: 12,
    passivas: [
      { nome: "Segundo Fôlego", desc: "Ao sobreviver a um golpe que deixe a vida em 30% ou menos, recebe Resistência I e Regeneração II por 6 s. Recarga de 90 s. Não salva de um golpe fatal." },
      { nome: "Liderança", desc: "Reduz em 15% os recursos e as coroas exigidos para evoluir o reino, quando houver cobrança. Os requisitos de tempo continuam valendo; esta proposta não cria uma taxa de coroas." }
    ],
    ativas: [],
    fraquezas: [
      "Não tem imunidade racial nem defesa constante. O Segundo Fôlego tem recarga longa (90 s) e depende de sobreviver ao golpe.",
      "Sem penalidade numérica racial direta; parte de sua força está na evolução do reino."
    ],
    arma: {
      nome: "Espada Longa do Legado",
      estado: "aprovada",
      dano: [7.5, 9, 11],
      tipoDano: "físico",
      ritmo: "1,6 / 1,7 / 1,8 ataques/s",
      alcance: "Corpo a corpo normal",
      mecanica: "Golpe de Decisão: três ataques totalmente carregados que causem dano no mesmo inimigo em até 6 s — o terceiro recebe dano bônus (recarga de 6 s após ativar).",
      estagios: [
        "3º golpe da sequência: +25% de dano.",
        "3º golpe: +35% de dano e Resistência I por 2 s ao ativar.",
        "3º golpe: +50% de dano e Resistência I por 3 s ao ativar."
      ],
      limites: "Trocar de alvo ou exceder o intervalo de 6 s perde a sequência. Golpes bloqueados ou sem dano não contam. Sem cura, área ou alcance extra."
    },
    arquitetura: {
      estado: "definida",
      resumo: "Enxaimel, telhados azuis, casas de proporções variadas, praça, oficina aberta, taverna, moinho e castelo separado da vila."
    },
    atual050: {
      escala: "100%",
      vida: "10 corações (20 HP)",
      passivas: "Equilibrado; Tenacidade (efeitos negativos duram 25% menos).",
      fraquezas: "Nenhuma penalidade extrema.",
      poder: "Tenacidade (passiva, 0 s).",
      armas: [
        { nome: "Espada Longa de Milícia", dano: "7,5", vel: "1,6", efeito: "+15% de XP ao abater." },
        { nome: "Espada Real de Aço", dano: "10", vel: "1,7", efeito: "+25% de XP e +20% de dano contra monstros." },
        { nome: "Lâmina Soberana dos Reinos", dano: "14", vel: "1,8", efeito: "+25% de XP e dano contra monstros; Força I e Resistência I ao abater." }
      ]
    }
  },
  {
    id: "anao",
    num: "02",
    nome: "Anão",
    nomeAlt: "Anão / Anã",
    statusServidor: "ativo",
    cor: "#d97706",
    icone: "⛏️",
    svg: `<svg viewBox="0 0 32 32" width="38" height="38"><rect x="14" y="12" width="4" height="17" fill="#92400e"/><path d="M5 7h22v7H5z" fill="#b45309" stroke="#fbbf24" stroke-width="1.6"/><path d="M11 7v7M21 7v7" stroke="#fbbf24" stroke-width="1.4"/></svg>`,
    resumo: "Povo resistente das forjas e da pedra; salões subterrâneos, arcos e terraços.",
    estilos: ["Tanque", "Mineração", "Combate"],
    tagsFraqueza: ["Lento"],
    coracoes: 14,
    passivas: [
      { nome: "Corpo da montanha", desc: "40% de resistência a empurrões e imunidade a fogo e lava." },
      { nome: "Mestre da mineração", desc: "Velocidade de mineração +50%. Corpo pequeno." }
    ],
    ativas: [],
    fraquezas: [
      "Velocidade de movimento −3%.",
      "Não possui cura racial própria."
    ],
    arma: {
      nome: "Picareta-Martelo da Forja",
      estado: "aprovada",
      dano: [9, 11, 14],
      tipoDano: "físico",
      ritmo: "1,1 / 1,15 / 1,2 ataques/s",
      alcance: "Corpo a corpo normal",
      mecanica: "Mineração (ferro / diamante / netherita) + Impacto Rúnico em golpe totalmente carregado (recarga de 6 s).",
      estagios: [
        "Ferramenta de ferro. Impacto Rúnico: empurrão e Lentidão I por 2 s.",
        "Ferramenta de diamante. Acrescenta desativação de escudo por 2 s.",
        "Ferramenta de netherita + modo 3×3 opcional (respeitando proteções). Lentidão II por 2 s, desativa escudo por 3 s e onda de choque raio 2 (40% do dano em outros inimigos)."
      ],
      limites: "Arma lenta; a onda de combate não quebra terreno. O modo de mineração 3×3 precisa respeitar permissões e construções."
    },
    arquitetura: {
      estado: "definida",
      resumo: "Salões subterrâneos, arcos profundos, terraços em níveis e pontes. Aproveitar cavernas em vez de instalar toda a cidade numa laje."
    },
    atual050: {
      escala: "70%",
      vida: "11 corações (22 HP)",
      passivas: "+30% velocidade de mineração, Resistência ao Fogo constante, acessório Barba Anã.",
      fraquezas: "−5% velocidade de movimento.",
      poder: "Pele de Pedra (60 s): Resistência I por 8 s.",
      armas: [
        { nome: "Picareta-Martelo de Forja", dano: "8,5", vel: "1,15", efeito: "Minera como diamante." },
        { nome: "Martelo de Guerra Rúnico", dano: "11,5", vel: "1,2", efeito: "Minera como netherite; golpe carregado com repulsão." },
        { nome: "Quebra-Montanhas de Oricalco", dano: "15,5", vel: "1,25", efeito: "Minera 3×3 (agache para 1 bloco); atordoa escudos." }
      ]
    }
  },
  {
    id: "gnomo",
    num: "03",
    nome: "Gnomo",
    nomeAlt: "Gnomo / Gnoma",
    statusServidor: "ativo",
    cor: "#65a30d",
    icone: "💎",
    svg: `<svg viewBox="0 0 32 32" width="38" height="38"><polygon points="16,3 27,13 21,29 11,29 5,13" fill="#15803d" stroke="#84cc16" stroke-width="1.8"/><polygon points="16,8 22,15 16,24 10,15" fill="#38bdf8" opacity="0.85"/></svg>`,
    resumo: "Ser ligado à terra, às rochas e ao mundo oculto sob as colinas. Não é uma repetição do minerador anão.",
    estilos: ["Furtivo", "Magia & Distância", "Emboscada"],
    tagsFraqueza: ["Vida baixa"],
    coracoes: 10,
    passivas: [
      { nome: "Corpo compacto", desc: "Corpo pequeno e velocidade de movimento +10%." },
      { nome: "Manto da Terra", desc: "Agachar por 2 s perto de terra ou rocha natural camufla corpo, equipamento e nome. Pode se mover agachado. Atacar, correr ou sofrer dano revela; recarga de 10 s após romper." },
      { nome: "Sentido telúrico", desc: "Percebe direção e distância de inimigos em movimento e apoiados no chão a até 12 blocos, inclusive através de paredes. Não detecta inimigos parados nem voando." },
      { nome: "Emboscada da terra", desc: "Primeiro golpe em até 5 s após sair da camuflagem: +40% de dano e Lentidão II por 3 s. Recarga de 20 s. Vale para corpo a corpo, projéteis e magias ofensivas." }
    ],
    ativas: [],
    fraquezas: [
      "Pouca vida (10 corações), sem cura ou defesa permanente.",
      "Depende de terreno adequado (terra/rocha natural) e preparação; alvos imóveis ou aéreos escapam de seu sentido."
    ],
    arma: {
      nome: "Cetro Telúrico",
      estado: "aprovada",
      dano: [6.5, 8.5, 11],
      tipoDano: "mágico",
      ritmo: "Um disparo a cada 1,1 / 1 / 0,9 s",
      alcance: "14 / 17 / 20 blocos",
      mecanica: "Projétil mineral sem munição (visível, para em paredes). Carga telúrica: segurar o cetro por 3 s sem disparar carrega o próximo tiro (pode se mover; guardar desfaz e errar consome).",
      estagios: [
        "Alcance 14 blocos. Carga: +25% de dano e pequeno empurrão.",
        "Alcance 17 blocos. Carga: +35% de dano e Lentidão I por 2 s.",
        "Alcance 20 blocos. Carga: +50% de dano, Lentidão I por 2 s e fragmentos em raio 2 (40% do dano em alvos secundários)."
      ],
      limites: "A carga exige 3 s de preparação. Não atravessa obstáculos e não oferece cura ou escudo."
    },
    arquitetura: {
      estado: "definida",
      resumo: "Moradas nas colinas, entradas baixas, coberturas vegetadas, caminhos curvos e oficinas integradas às encostas."
    },
    atual050: {
      escala: "75% (passa em 1,5 bloco)",
      vida: "8 corações (16 HP)",
      passivas: "+5% velocidade, −40% dano de queda, 12% esquiva (Corpo Compacto), Olho de Joalheiro (2% pepita/gema cavando; 4% com arma racial).",
      fraquezas: "−4 HP (8 corações) e −0,5 bloco de alcance corpo a corpo.",
      poder: "Disparada (35 s): Velocidade II por 5 s.",
      armas: [
        { nome: "Picareta-Adaga de Garimpo", dano: "6,5", vel: "2,1", efeito: "Dobra a chance do Olho de Joalheiro (4%)." },
        { nome: "Pico de Cristal Polido", dano: "8,5", vel: "2,2", efeito: "Olho de Joalheiro dobrado; Fortuna II natural." },
        { nome: "Sonda Estelar de Ametista", dano: "11,5", vel: "2,3", efeito: "Brilha perto de minérios; golpes lançam estilhaços de ametista (3 dano, raio 3)." }
      ]
    }
  },
  {
    id: "elfo",
    num: "04",
    nome: "Elfo",
    nomeAlt: "Elfo / Elfa",
    statusServidor: "ativo",
    cor: "#10b981",
    icone: "🏹",
    svg: `<svg viewBox="0 0 32 32" width="38" height="38"><path d="M9 5c10 2 14 7 14 11s-4 9-14 11" fill="none" stroke="#10b981" stroke-width="2.4"/><line x1="9" y1="5" x2="9" y2="27" stroke="#e0b354" stroke-width="1.4"/><line x1="6" y1="16" x2="27" y2="16" stroke="#38bdf8" stroke-width="2"/><polygon points="28,16 23,13 23,19" fill="#38bdf8"/></svg>`,
    resumo: "Agilidade, visão e vínculo com a vegetação. Arqueiro natural, sem restringir a escolha de classe.",
    estilos: ["Magia & Distância", "Mobilidade"],
    tagsFraqueza: ["Vida baixa"],
    coracoes: 10,
    passivas: [
      { nome: "Graça élfica", desc: "Velocidade +15%, salto mais alto e margem de queda segura aumentada em 4 blocos." },
      { nome: "Olhos e reflexos", desc: "Visão noturna permanente e dano recebido de projéteis −20%." },
      { nome: "Afinidade com o arco", desc: "Dano causado com arco +20%." },
      { nome: "Renovação da floresta", desc: "Após 8 s sem sofrer dano, perto de vegetação natural, regenera 1 coração a cada 4 s. Sofrer dano interrompe." }
    ],
    ativas: [],
    fraquezas: [
      "Recebe 20% mais empurrão. Pouca vida e nenhuma defesa racial especial contra corpo a corpo ou magia.",
      "A regeneração depende da vegetação natural e de 8 s sem sofrer dano."
    ],
    arma: {
      nome: "Arco da Madeira Viva",
      estado: "aprovada",
      dano: [8, 10, 12],
      tipoDano: "flecha totalmente carregada",
      ritmo: "Carregamento normal de arco",
      alcance: "Trajetória de arco (sem alcance extra numérico definido)",
      mecanica: "Efeitos acumulam entre os estágios. O bônus racial de arco (+20%) entra uma única vez.",
      estagios: [
        "Flechas seguem em linha reta, sem gravidade. Começa com 32 flechas comuns.",
        "Mantém o estágio I e atravessa 1 inimigo para poder atingir outro.",
        "Mantém anteriores; flechas comuns infinitas (especiais continuam consumidas). Flecha carregada produz empurrão de vento em raio 2 (recarga 8 s, sem dano extra em área)."
      ],
      limites: "O bônus racial de arco entra uma única vez. A interação da perfuração com escudos ainda precisa de decisão e validação."
    },
    arquitetura: {
      estado: "definida",
      resumo: "Construções entre árvores, telhados vegetados, passarelas e varandas em alturas diferentes; preservar árvores existentes."
    },
    atual050: {
      escala: "105%",
      vida: "9 corações (18 HP)",
      passivas: "+8% velocidade, +0,1 pulo, +2 queda segura, Visão Noturna.",
      fraquezas: "−2 HP (9 corações).",
      poder: "Flecha Élfica (45 s): próxima flecha em 10 s dá +25% dano/vel., sem gravidade inicial e Brilho 4 s.",
      armas: [
        { nome: "Arco Curto de Madeira Viva", dano: "8", vel: "Arco", efeito: "Flecha sem queda; Velocidade I segurando o arco." },
        { nome: "Arco Longo de Mithril", dano: "11,5", vel: "Arco", efeito: "Linha reta; perfura 1 alvo." },
        { nome: "Arco Astral da Floresta Antiga", dano: "15,5", vel: "Arco", efeito: "Flechas infinitas; rajada de vento no impacto." }
      ]
    }
  },
  {
    id: "elfo_sombrio",
    num: "05",
    nome: "Elfo Sombrio",
    nomeAlt: "Elfo Sombrio / Elfa Sombria",
    statusServidor: "ativo",
    cor: "#9333ea",
    icone: "🗡️",
    svg: `<svg viewBox="0 0 32 32" width="38" height="38"><path d="M24 5L11 18l-2 7 7-2L29 10 24 5z" fill="#7e22ce" stroke="#d8b4fe" stroke-width="1.6"/><path d="M8 24l-3 3" stroke="#e0b354" stroke-width="2.2"/></svg>`,
    resumo: "Predador das sombras, venenos e emboscadas; cultura subterrânea de pedra escura e cristais.",
    estilos: ["Furtivo", "Emboscada", "Noturno"],
    tagsFraqueza: ["Sol"],
    coracoes: 12,
    passivas: [
      { nome: "Olhos subterrâneos", desc: "Visão noturna e duração de venenos recebidos −50%." },
      { nome: "Domínio da penumbra", desc: "Com pouca luz: dano ofensivo +20% e dano de combate recebido −15%." },
      { nome: "Peçonha Sombria", desc: "Próximo golpe ofensivo válido aplica Veneno I por 5 s. Recarga de 15 s. Funciona com corpo a corpo, flechas e magias." }
    ],
    ativas: [],
    fraquezas: [
      "Sob sol direto, dano ofensivo −10%. Lugares iluminados removem os bônus da sombra mesmo durante a noite.",
      "Alvos imunes a veneno anulam essa parte do kit."
    ],
    arma: {
      nome: "Adaga do Crepúsculo",
      estado: "aprovada",
      dano: [5.5, 7.5, 9.5],
      tipoDano: "físico",
      ritmo: "1,8 / 1,9 / 2 ataques/s",
      alcance: "2,5 blocos",
      mecanica: "Golpe Crepuscular em ataque totalmente carregado (recarga de 6 s).",
      estagios: [
        "Pelas costas: +40% de dano.",
        "Pelas costas OU com pouca luz: +50% de dano e Cegueira por 1 s.",
        "Pelas costas OU pouca luz: +60% de dano e Cegueira por 1,5 s. Abater um inimigo deixa a Peçonha Sombria racial pronta novamente (exige a passiva)."
      ],
      limites: "Costas e escuridão não duplicam o bônus. Alcance curto (2,5 blocos); sem cura e sem dano em área."
    },
    arquitetura: {
      estado: "definida",
      resumo: "Cavernas, pedra escura, cristais e acentos roxos, pontes e terraços junto de águas subterrâneas."
    },
    atual050: {
      escala: "100%",
      vida: "10 corações (20 HP)",
      passivas: "Visão Noturna; Força I à noite; Invisibilidade agachado no escuro (luz ≤ 4).",
      fraquezas: "Ofuscado pelo sol (Fraqueza → Lentidão → Escuridão → Cegueira; capacete triplica limiares).",
      poder: "Manto Sombrio (50 s): Invisibilidade 6 s (atacar cancela).",
      armas: [
        { nome: "Adaga de Obsidiana Lascada", dano: "6", vel: "2,4", efeito: "Crítico 1,6× pelas costas." },
        { nome: "Lâmina Crepuscular", dano: "8", vel: "2,5", efeito: "Crítico 1,8× pelas costas ou no escuro + Cegueira." },
        { nome: "Presa do Abismo Subterrâneo", dano: "11", vel: "2,6", efeito: "Crítico 2,2×; abater reseta o Manto Sombrio." }
      ]
    }
  },
  {
    id: "goblin",
    num: "06",
    nome: "Goblin",
    nomeAlt: "Goblin",
    statusServidor: "ativo",
    cor: "#84cc16",
    icone: "🧪",
    svg: `<svg viewBox="0 0 32 32" width="38" height="38"><path d="M4 13l7-2 5-3 5 3 7 2-5 5-2 7H11l-2-7-5-5z" fill="#4d7c0f" stroke="#a3e635" stroke-width="1.7"/><circle cx="13" cy="16" r="1.8" fill="#fef08a"/><circle cx="19" cy="16" r="1.8" fill="#fef08a"/></svg>`,
    resumo: "O Trapaceiro: pequeno, veloz e oportunista. Assentamentos de palafitas e passarelas.",
    estilos: ["Furtivo", "Mobilidade", "Emboscada"],
    tagsFraqueza: ["Vida baixa"],
    coracoes: 10,
    passivas: [
      { nome: "Pequeno e ligeiro", desc: "Escala corporal de 55% e velocidade +20%." },
      { nome: "Golpe pelas costas", desc: "Dano +30% ao atacar pelas costas, compatível com diferentes classes." },
      { nome: "Fuga desesperada", desc: "Ao sobreviver com menos de 35% da vida, recebe Velocidade II por 5 s. Recarga de 40 s." }
    ],
    ativas: [],
    fraquezas: [
      "Pouca vida (10 corações), sem cura ou defesa racial. De frente não recebe o bônus de emboscada.",
      "Imobilizações dificultam a fuga. A passiva não salva de dano fatal."
    ],
    arma: {
      nome: "Faca do Trapaceiro",
      estado: "aprovada",
      dano: [5.5, 7.5, 9.5],
      tipoDano: "físico",
      ritmo: "1,9 / 2 / 2 ataques/s",
      alcance: "2,5 blocos",
      mecanica: "Golpe Sujo em próximo golpe totalmente carregado que cause dano (recarga de 8 s).",
      estagios: [
        "Aplica Veneno I por 3 s.",
        "Aplica Veneno I por 4 s; ativar pelas costas concede Velocidade I por 2 s.",
        "Aplica Veneno II por 4 s; ativar pelas costas concede Velocidade I por 3 s (não soma com Velocidade II racial)."
      ],
      limites: "Veneno não finaliza sozinho, pode ser removido com leite e não afeta imunes. Sem cura ou defesa."
    },
    arquitetura: {
      estado: "definida",
      resumo: "Palafitas de madeira, passarelas, cais, anexos e coberturas irregulares integrados a água, mangue e relevo."
    },
    atual050: {
      escala: "55% (passa em vãos de 1 bloco)",
      vida: "7 corações (14 HP)",
      passivas: "+5% velocidade, corpo minúsculo.",
      fraquezas: "−6 HP (7 corações).",
      poder: "Truque Sujo (45 s): fumaça + Cegueira 3 s em inimigos a 4 blocos.",
      armas: [
        { nome: "Faca Dentada de Sucata", dano: "6", vel: "2,3", efeito: "25% de chance de Veneno I." },
        { nome: "Cutelo Enferrujado dos Pântanos", dano: "8", vel: "2,4", efeito: "40% de Veneno I; Saque I natural." },
        { nome: "Estripadora da Ganância", dano: "11", vel: "2,5", efeito: "Rouba pepitas/esmeraldas ao bater; 40% de Veneno II." }
      ]
    }
  },
  {
    id: "orc",
    num: "07",
    nome: "Orc",
    nomeAlt: "Orc",
    statusServidor: "ativo",
    cor: "#ef4444",
    icone: "🪓",
    svg: `<svg viewBox="0 0 32 32" width="38" height="38"><rect x="14.5" y="5" width="3" height="23" fill="#7c2d12"/><path d="M5 9c3-3 7-2 10 1v8c-3 3-7 4-10 1V9zM27 9c-3-3-7-2-10 1v8c3 3 7 4 10 1V9z" fill="#991b1b" stroke="#fca5a5" stroke-width="1.4"/></svg>`,
    resumo: "Força de clã e fúria que cresce quando o combate fica perigoso.",
    estilos: ["Combate", "Tanque"],
    tagsFraqueza: ["Lento"],
    coracoes: 14,
    passivas: [
      { nome: "Força orc", desc: "+2 pontos de dano corpo a corpo." },
      { nome: "Fúria de sobrevivência", desc: "Abaixo de 40% da vida: dano ofensivo +25% e dano de combate recebido −15%." },
      { nome: "Sangue de conquista", desc: "Ao abater um inimigo, cura 2 corações e recebe +20% de velocidade por 4 s. Recarga de 10 s." }
    ],
    ativas: [],
    fraquezas: [
      "Velocidade básica −5% e corpo grande.",
      "A recuperação exige um abate; entrar na faixa de fúria significa lutar com pouca vida."
    ],
    arma: {
      nome: "Machado de Guerra do Clã",
      estado: "aprovada",
      dano: [9.5, 12.5, 15.5],
      tipoDano: "físico",
      ritmo: "1 / 1,05 / 1,1 ataques/s",
      alcance: "Corpo a corpo normal",
      mecanica: "Golpe do Clã em ataque totalmente carregado (recarga compartilhada de 8 s).",
      estagios: [
        "Interrompe e desativa o escudo por 5 s, mesmo quando bloqueado.",
        "Mantém quebra de escudo; se houver dano à vida, aplica ferimento de 1 ponto/s durante 3 s.",
        "Ferimento por 4 s e cone frontal de 3 blocos contra alvos secundários (40% do dano do golpe). Ferimentos não acumulam."
      ],
      limites: "Um golpe sem dano à vida não aplica ferimento. Ataques lentos deixam aberturas; a arma não cura."
    },
    arquitetura: {
      estado: "definida",
      resumo: "Madeira robusta, pedra, coberturas quentes, estandartes, pátios de clã e defesas de caráter tribal."
    },
    atual050: {
      escala: "120%",
      vida: "13 corações (26 HP)",
      passivas: "+6 HP, +1 dano base.",
      fraquezas: "−6% velocidade.",
      poder: "Fúria Orc (60 s): +20% dano corpo a corpo e +20% dano recebido por 8 s.",
      armas: [
        { nome: "Machado de Guerra Serrilhado", dano: "9,5", vel: "1,05", efeito: "Quebra escudos." },
        { nome: "Machado Duplo de Ferro Negro", dano: "12,5", vel: "1,1", efeito: "Quebra escudos; dano em cone + sangramento." },
        { nome: "Devastador de Clãs", dano: "16,5", vel: "1,15", efeito: "Cone + sangramento; cada abate estende a Fúria Orc." }
      ]
    }
  },
  {
    id: "gigante",
    num: "08",
    nome: "Gigante",
    nomeAlt: "Gigante (ex Meio-gigante)",
    statusServidor: "ativo",
    cor: "#64748b",
    icone: "🗿",
    svg: `<svg viewBox="0 0 32 32" width="38" height="38"><path d="M12 27l2-11-5-2 3-9h8l3 9-5 2 2 11h-8z" fill="#475569" stroke="#cbd5e1" stroke-width="1.8"/><path d="M12 10h8M14 14h4" stroke="#e0b354" stroke-width="1.4"/></svg>`,
    resumo: "Força monumental e presença física. Nome de exibição aprovado em substituição a Meio-Gigante (preservando IDs antigos na migração).",
    estilos: ["Tanque", "Combate"],
    tagsFraqueza: ["Lento", "Fome"],
    coracoes: 18,
    passivas: [
      { nome: "Corpo colossal", desc: "Escala corporal de 150%, +3 pontos de dano corpo a corpo e +1 bloco de alcance corpo a corpo." },
      { nome: "Inabalável", desc: "Resistência a empurrões de 60% e dano de explosões recebido −30%." }
    ],
    ativas: [],
    fraquezas: [
      "Velocidade −8%, precisa de passagens com 3 blocos de altura e consome fome 30% mais depressa.",
      "Corpo grande e ausência de cura racial."
    ],
    arma: {
      nome: "Clava dos Antigos",
      estado: "aprovada",
      dano: [11, 14, 17],
      tipoDano: "físico",
      ritmo: "0,85 / 0,9 / 0,95 ataques/s",
      alcance: "+0,5 bloco da arma (além do +1 bloco racial)",
      mecanica: "Impacto Titânico em golpe totalmente carregado (recarga de 8 s).",
      estagios: [
        "Lentidão I por 2 s.",
        "Acrescenta onda em raio 2 causando 30% do dano do golpe em alvos secundários.",
        "Lentidão II por 2 s, onda em raio 3 com 40% do dano e empurrão."
      ],
      limites: "Muito lenta; não destrói terreno e não oferece cura ou defesa. Na migração futura, manter compatibilidade com IDs antigos de Meio-Gigante."
    },
    arquitetura: {
      estado: "definida",
      resumo: "Volumes monumentais, grandes pilares, entradas amplas e terraços de montanha com escadarias proporcionais."
    },
    atual050: {
      escala: "150% (Meio-gigante)",
      vida: "15 corações (30 HP)",
      passivas: "+10 HP, +2 dano base.",
      fraquezas: "−8% velocidade; alvo grande (não cabe em porta comum de 2 blocos).",
      poder: "Pisada Sísmica (45 s): empurra inimigos a 4 blocos sem quebrar blocos.",
      armas: [
        { nome: "Clava de Tronco Reforçado", dano: "10,5", vel: "0,85", efeito: "+0,5 alcance; Lentidão I no alvo." },
        { nome: "Malho de Granito Maciço", dano: "13,5", vel: "0,9", efeito: "Onda de choque em área (raio 3)." },
        { nome: "Pilar dos Titãs", dano: "17,5", vel: "0,95", efeito: "Onda de choque que arremessa inimigos para o alto." }
      ]
    }
  },
  {
    id: "draconiano",
    num: "09",
    nome: "Draconiano",
    nomeAlt: "Draconiano / Draconiana",
    statusServidor: "ativo",
    cor: "#f97316",
    icone: "🐉",
    svg: `<svg viewBox="0 0 32 32" width="38" height="38"><path d="M16 4c5 5 9 9 9 15a9 9 0 0 1-18 0c0-4 2-7 4-9 0 3 2 4 3 4-1-4 0-7 2-10z" fill="#ea580c" stroke="#fde047" stroke-width="1.6"/></svg>`,
    resumo: "Herança dracônica de escamas e brasa; pedra vulcânica, terraços e silhuetas marcantes.",
    estilos: ["Combate", "Tanque"],
    tagsFraqueza: ["Água"],
    coracoes: 13,
    passivas: [
      { nome: "Sangue de dragão", desc: "Imunidade a fogo e lava." },
      { nome: "Escamas", desc: "Dano recebido de ataques corpo a corpo e projéteis −15%." },
      { nome: "Brasa ancestral", desc: "Golpes ofensivos incendeiam o alvo por 3 s (recarga de 4 s). Vale para diferentes classes e não incendeia construções." }
    ],
    ativas: [],
    fraquezas: [
      "Na água, recebe Lentidão I. Corpo maior e nenhuma cura racial.",
      "Água e imunidade a fogo reduzem a utilidade das chamas. Escamas não protegem especialmente contra veneno ou magia."
    ],
    arma: {
      nome: "Cimitarra da Brasa Ancestral",
      estado: "aprovada",
      dano: [7.5, 10, 13],
      tipoDano: "físico",
      ritmo: "1,6 / 1,65 / 1,7 ataques/s",
      alcance: "Corpo a corpo normal",
      mecanica: "Predador das chamas aumenta dano contra inimigos em chamas.",
      estagios: [
        "+10% de dano contra inimigos em chamas.",
        "+15% de dano contra inimigos em chamas.",
        "+20% de dano contra inimigos em chamas. Após 10 s fora de combate segurando a arma perto de lava ou fogueira acesa, cura 1 coração a cada 5 s."
      ],
      limites: "O bônus depende de o alvo estar queimando. Cura apenas fora de combate e perto de calor; sem defesa extra em combate."
    },
    arquitetura: {
      estado: "definida",
      resumo: "Pedra vulcânica, terraços, torres e coberturas marcantes em tons de brasa, acompanhando o terreno rochoso."
    },
    atual050: {
      escala: "115%",
      vida: "11 corações (22 HP)",
      passivas: "+2 HP, Resistência ao Fogo constante.",
      fraquezas: "Lentidão I na água.",
      poder: "Sopro de Fogo (50 s): cone de 6 blocos causa 4 de dano sem incendiar terreno.",
      armas: [
        { nome: "Cimitarra de Escama Quente", dano: "7,5", vel: "1,6", efeito: "Incendeia por 3 s." },
        { nome: "Alabarda de Magma", dano: "10,5", vel: "1,55", efeito: "+1,5 de alcance; incendeia por 5 s." },
        { nome: "Lâmina do Sopro Ancestral", dano: "14,5", vel: "1,65", efeito: "+1,5 de alcance; ondas de fogo; regenera no calor." }
      ]
    }
  },
  {
    id: "morto_vivo",
    num: "10",
    nome: "Morto-vivo",
    nomeAlt: "Morto-vivo / Morta-viva",
    statusServidor: "ativo",
    cor: "#14b8a6",
    icone: "💀",
    svg: `<svg viewBox="0 0 32 32" width="38" height="38"><path d="M8 14a8 8 0 1 1 16 0c0 3-1.5 5-3 6v4h-10v-4c-1.5-1-3-3-3-6z" fill="#0f766e" stroke="#5eead4" stroke-width="1.6"/><rect x="11" y="13" width="3" height="3" fill="#07090f"/><rect x="18" y="13" width="3" height="3" fill="#07090f"/><path d="M13 24v-3M16 24v-3M19 24v-3" stroke="#5eead4" stroke-width="1.4"/></svg>`,
    resumo: "Persistência além da morte. O início sob o sol deve continuar difícil.",
    estilos: ["Resistência", "Noturno", "Combate"],
    tagsFraqueza: ["Sol", "Fogo"],
    coracoes: 12,
    passivas: [
      { nome: "Corpo sem vida", desc: "Imune a veneno e afogamento; não sente fome." },
      { nome: "Recomposição", desc: "Depois de 10 s sem sofrer dano, regenera 1 coração a cada 3 s. Novo dano interrompe." },
      { nome: "Recusa da morte", desc: "Um golpe fatal deixa 1 ponto de vida (meio coração) e concede Resistência II por 3 s. Recarga de 180 s. Não protege do vazio." },
      { nome: "Proteção solar conquistada", desc: "Capacete comum apenas atrasa a ignição e reduz o dano solar pela metade. Capuz Funerário fabricável a partir da Vila protege totalmente do sol (não vem no kit inicial)." }
    ],
    ativas: [],
    fraquezas: [
      "Queima sob sol direto sem proteção total. Dano de fogo recebido +30%.",
      "O capuz não concede imunidade a fogo ou lava; a recomposição exige 10 s sem sofrer dano."
    ],
    arma: {
      nome: "Foice das Criptas",
      estado: "aprovada",
      dano: [7.5, 10, 13],
      tipoDano: "físico",
      ritmo: "1,5 / 1,55 / 1,6 ataques/s",
      alcance: "+0,5 bloco",
      mecanica: "Colheita: abater inimigo cura vida (recarga de 6 s).",
      estagios: [
        "Abate cura 1 coração.",
        "Abate cura 1,5 coração. Golpe carregado faz varredura em raio 2 com 30% do dano em alvos secundários (recarga 8 s).",
        "Abate cura 2 corações + varredura do II + ergue 1 esqueleto aliado por 15 s (recarga 30 s, máx. 1, sem itens ou XP; apenas inimigos legítimos)."
      ],
      limites: "Depende de abates para curar ou invocar. Não usar aliados, mascotes ou invocações para farmar. Não adiciona segunda proteção contra morte."
    },
    arquitetura: {
      estado: "definida",
      resumo: "Criptas, pedra envelhecida, construções sob escarpas e camadas de terraços, com identidade funerária própria."
    },
    atual050: {
      escala: "100%",
      vida: "10 corações (20 HP)",
      passivas: "Respiração Aquática, não passa fome.",
      fraquezas: "Queima no sol (capacete só atrasa e reduz dano pela metade).",
      poder: "Drenar Vida (55 s): próximo golpe em 8 s cura 35% do dano (máx. 3 HP).",
      armas: [
        { nome: "Foice Enferrujada das Criptas", dano: "7,5", vel: "1,55", efeito: "+0,2 alcance; cura 1 coração por abate." },
        { nome: "Foice de Osso Negro", dano: "10", vel: "1,6", efeito: "Varredura ampla (50%); cura 1,5 coração por abate." },
        { nome: "Ceifadora das Almas Perdidas", dano: "13,5", vel: "1,7", efeito: "Varredura; Wither II ao bater; abates podem erguer 1 esqueleto aliado." }
      ]
    }
  },
  {
    id: "tritao",
    num: "11",
    nome: "Tritão",
    nomeAlt: "Tritão / Tritã",
    statusServidor: "ativo",
    cor: "#06b6d4",
    icone: "🔱",
    svg: `<svg viewBox="0 0 32 32" width="38" height="38"><path d="M16 4v24M9 7v8c0 3 3 5 7 5s7-2 7-5V7" fill="none" stroke="#22d3ee" stroke-width="2.2" stroke-linecap="square"/><polygon points="16,2 13,7 19,7" fill="#e0b354"/></svg>`,
    resumo: "Povo atlante do fundo do mar. O assentamento deve ficar totalmente submerso.",
    estilos: ["Aquático", "Combate", "Mobilidade"],
    tagsFraqueza: ["Hidratação"],
    coracoes: 12,
    passivas: [
      { nome: "Filho do oceano", desc: "Respira debaixo d'água, tem visão noturna subaquática e Graça dos Golfinhos." },
      { nome: "Domínio submerso", desc: "Submerso: dano ofensivo +20% e dano de combate recebido −20%. Minera e coloca blocos normalmente na água." },
      { nome: "Maestria do tridente", desc: "Dano com tridente +20%, tanto corpo a corpo quanto arremessado." },
      { nome: "Afinidade Aquática adaptada", desc: "Capacete com Afinidade Aquática remove a penalidade racial de mineração em terra (não remove hidratação nem limite de colocação)." }
    ],
    ativas: [],
    fraquezas: [
      "Fora da água: mineração 5× mais lenta e colocação limitada a 2 blocos/s.",
      "Precisa manter a hidratação (sistema de cantil). Chuva hidrata, mas não dá bônus de combate submerso. Sem cura racial."
    ],
    arma: {
      nome: "Tridente das Marés",
      estado: "aprovada",
      dano: [7.5, 10, 13],
      tipoDano: "físico / arremesso",
      ritmo: "1,5 / 1,55 / 1,6 ataques corpo a corpo/s",
      alcance: "+0,5 bloco no corpo a corpo",
      mecanica: "Marés: dano bônus contra alvo molhado (na água ou sob chuva). Modelo de três pontas em todos os estágios.",
      estagios: [
        "+10% de dano contra alvo molhado; precisa recuperar o tridente lançado.",
        "+15% contra alvo molhado; Lealdade III nativa (retorna após o arremesso).",
        "+20% contra alvo molhado; Lealdade III; raio contra alvo molhado acrescenta +4 pontos de dano (recarga 10 s, efeito visual sem incendiar o mundo)."
      ],
      limites: "No estágio I precisa recuperar o tridente lançado. Em alvo seco perde os efeitos dependentes de água."
    },
    arquitetura: {
      estado: "definida",
      resumo: "Arquitetura atlante totalmente submersa: prismarina, colunatas claras, pavilhões, corais e caminhos no fundo do mar."
    },
    atual050: {
      escala: "100%",
      vida: "10 corações (20 HP)",
      passivas: "Graça do Golfinho + Respiração Aquática + vel. na água; blocos invertidos (minera/coloca normal submerso).",
      fraquezas: "Barra de hidratação; fora d'água minera 5× mais devagar (0,2×) e coloca no máximo 1 bloco/500ms.",
      poder: "Prisão das Marés (45 s): Lentidão III por 4 s num inimigo a até 12 blocos.",
      armas: [
        { nome: "Arpão de Coral e Sílex", dano: "7,5", vel: "1,5", efeito: "+1,5 alcance; +2,5 de dano na água." },
        { nome: "Lança de Prismarinho", dano: "10", vel: "1,6", efeito: "Arremessável com retorno imediato (Lealdade III)." },
        { nome: "Tridente do Abismo Oceânico", dano: "14", vel: "1,7", efeito: "Raios na água/chuva (+4 dano, 30%); impulso aquático." }
      ]
    }
  },
  {
    id: "licantropo",
    num: "12",
    nome: "Licantropo",
    nomeAlt: "Licantropo / Licantropa",
    statusServidor: "ativo",
    cor: "#6366f1",
    icone: "🐺",
    svg: `<svg viewBox="0 0 32 32" width="38" height="38"><path d="M7 22l2-15 5 5h4l5-5 2 15-9 6-9-6z" fill="#312e81" stroke="#a5b4fc" stroke-width="1.7"/><circle cx="12.5" cy="17" r="1.6" fill="#fbbf24"/><circle cx="19.5" cy="17" r="1.6" fill="#fbbf24"/></svg>`,
    resumo: "Caçador que se transforma à noite, guiado pelo cheiro de sangue.",
    estilos: ["Combate", "Noturno", "Mobilidade"],
    tagsFraqueza: ["Ferro"],
    coracoes: 13,
    passivas: [
      { nome: "Duas formas", desc: "Durante o dia: velocidade +5%. À noite: escala corporal de 130%, bônus total de velocidade de +20% e +3 pontos de dano corpo a corpo." },
      { nome: "Faro de sangue", desc: "Percebe a direção de inimigos com menos de 50% da vida a até 12 blocos, mesmo atrás de cobertura (dia e noite)." },
      { nome: "Regeneração", desc: "Após 10 s sem sofrer dano, cura 1 coração a cada 6 s de dia ou a cada 3 s à noite. Sofrer dano interrompe." }
    ],
    ativas: [],
    fraquezas: [
      "Recebe +30% de dano de armas de ferro (ferro substitui a ideia de prata; não criar material prata).",
      "De dia perde a forma e os bônus noturnos; à noite fica maior. A regeneração para ao sofrer dano."
    ],
    arma: {
      nome: "Garra da Lua",
      estado: "aprovada",
      dano: [6, 8, 10],
      tipoDano: "físico",
      ritmo: "1,8 / 1,9 / 2 ataques/s",
      alcance: "2,5 blocos",
      mecanica: "Arma de punho (deixa a outra mão disponível). Ganha dano extra à noite.",
      estagios: [
        "À noite: +1 ponto de dano.",
        "À noite: +1,5 ponto de dano. Golpe carregado causa ferimento de 1 ponto/s por 3 s (recarga 8 s, sem acúmulo).",
        "À noite: +2 pontos de dano. Ferimento dura 4 s. Alvo atingido fica rastreável pelo Faro por 6 s, mesmo acima de 50% de vida."
      ],
      limites: "Alcance curto (2,5 blocos), menor força de dia e nenhuma cura própria da arma. Armas inimigas de ferro continuam perigosas."
    },
    arquitetura: {
      estado: "definida",
      resumo: "Povoado de floresta, madeira escura, telhados inclinados, salão de caça e caminhos entre árvores."
    },
    atual050: {
      escala: "100% (130% à noite)",
      vida: "10 corações (20 HP)",
      passivas: "À noite vira Fera: escala 130%, +15% velocidade e +2 dano.",
      fraquezas: "Forma de fera só à noite.",
      poder: "Caçada Selvagem (65 s): marca alvo (24 blocos) por 12 s; reusar dá bote (8 dia / 11 noite), 5 dano + sangramento.",
      armas: [
        { nome: "Garras de Ferro Bruto", dano: "6,5", vel: "2,2", efeito: "+2 de dano à noite." },
        { nome: "Garras de Aço Lunar", dano: "8,5", vel: "2,3", efeito: "+3 de dano à noite; sangramento." },
        { nome: "Presas da Lua Cheia", dano: "11,5", vel: "2,4", efeito: "+3 à noite, +5 na forma de fera; rouba 15% como vida." }
      ]
    }
  },
  {
    id: "fada",
    num: "13",
    nome: "Fada",
    nomeAlt: "Fada",
    statusServidor: "ativo",
    cor: "#ec4899",
    icone: "🧚",
    svg: `<svg viewBox="0 0 32 32" width="38" height="38"><path d="M16 15C10 6 3 7 4 14c1 5 7 5 12 2 5 3 11 3 12-2 1-7-6-8-12 1z" fill="#db2777" stroke="#fbcfe8" stroke-width="1.5"/><polygon points="16,4 18,10 24,11 19,15 20,21 16,18 12,21 13,15 8,11 14,10" fill="#fef08a"/></svg>`,
    resumo: "Pequena protetora feérica: voo baixo, evasão e apoio de cura.",
    estilos: ["Suporte", "Magia & Distância", "Mobilidade"],
    tagsFraqueza: ["Vida baixa", "Ferro"],
    coracoes: 8,
    passivas: [
      { nome: "Corpo feérico", desc: "Escala de 40% e velocidade +10%." },
      { nome: "Asas", desc: "Voo livre ativado com pulo duplo (Espaço 2×), podendo atacar normalmente no ar, com Queda Lenta ao descer. Não funciona debaixo d'água." },
      { nome: "Véu feérico", desc: "Após 15 s sem causar nem receber dano, o próximo golpe de combate recebido tem o dano reduzido em 50%." },
      { nome: "Aura restauradora", desc: "Cura recebida por si e aliados a até 6 blocos +25%. Auras iguais não acumulam; o efeito não cria fonte de cura sozinho." }
    ],
    ativas: [],
    fraquezas: [
      "Muito pouca vida (8 corações). Armas de ferro causam +25% de dano recebido (o Véu ainda pode reduzir o golpe).",
      "Depois de consumir o Véu fica exposta até nova pausa de 15 s. Sem voo debaixo d'água."
    ],
    arma: {
      nome: "Varinha do Pólen Estelar",
      estado: "proposta",
      dano: [7, 9.5, 12],
      tipoDano: "mágico",
      ritmo: "Um disparo a cada 1,2 / 1,1 / 1 s",
      alcance: "Alcance numérico ainda não definido",
      mecanica: "Pólen restaurador: acertar um inimigo válido cura o aliado com menor % de vida a até 6 blocos da conjuradora (incluindo a própria Fada). Recarga de 8 s. Sem munição.",
      estagios: [
        "Cura 0,5 coração no aliado mais ferido a até 6 blocos.",
        "Cura 0,75 coração + leve correção de trajetória do projétil (sem atravessar paredes).",
        "Cura 1 coração em até dois aliados + leve correção de trajetória. O bônus racial de cura é aplicado separadamente."
      ],
      limites: "Sem acerto em inimigo válido, não há cura gratuita. Continua frágil e depende de posicionamento. Estado: proposta apresentada sem confirmação individual registrada."
    },
    arquitetura: {
      estado: "definida",
      resumo: "Construções pequenas entre árvores e flores, pontes delicadas, jardins e pavilhões; composição integrada à vegetação."
    },
    atual050: {
      escala: "40% (hitbox minúscula)",
      vida: "5 corações (10 HP)",
      passivas: "+10% velocidade, +10 queda segura, Voo Livre (pulo duplo, ataque liberado no ar), Queda Lenta constante; variação de skin Fada Negra (v04) disponível; única que fabrica Pó de Fada.",
      fraquezas: "−10 HP (5 corações — vida mínima).",
      poder: "Encanto Feérico (50 s): inimigo (12 blocos) levita 2 s e desce devagar.",
      armas: [
        { nome: "Varinha de Pólen Estelar", dano: "7", vel: "Mágico 1,2s", efeito: "Botão direito: disparo mágico." },
        { nome: "Cetro das Flores Silvestres", dano: "10", vel: "Mágico", efeito: "Disparo teleguiado; cura aliados do reino por perto." },
        { nome: "Cajado da Rainha Feérica", dano: "14", vel: "Mágico", efeito: "3 esferas de luz; acertar adianta recarga do poder." }
      ]
    }
  },
  {
    id: "vampiro",
    num: "14",
    nome: "Vampiro",
    nomeAlt: "Vampiro / Vampira",
    statusServidor: "ativo",
    cor: "#be123c",
    icone: "🦇",
    svg: `<svg viewBox="0 0 32 32" width="38" height="38"><path d="M2 14c4-5 9-5 14 0 5-5 10-5 14 0-4 2-6 5-7 8-3-3-5-3-7 0-2-3-4-3-7 0-1-3-3-6-7-8z" fill="#9f1239" stroke="#fda4af" stroke-width="1.5"/><path d="M13 15l1 4M19 15l-1 4" stroke="#ffffff" stroke-width="1.8"/></svg>`,
    resumo: "Predador noturno que se alimenta de seres vivos. Arma natural aprovada: Presas Sanguinárias (substituiu o Florete Carmesim).",
    estilos: ["Combate", "Noturno", "Mobilidade"],
    tagsFraqueza: ["Sol"],
    coracoes: 12,
    passivas: [
      { nome: "Senhor da noite", desc: "À noite, velocidade +15% e dano ofensivo +20%." },
      { nome: "Sede de sangue", desc: "Rouba vida equivalente a 20% do dano real causado a inimigos vivos, limitado a 1 coração/s. Não funciona em aliados nem mortos-vivos." },
      { nome: "Forma de morcego", desc: "Voa de dia e de noite, inclusive em combate; pode atacar e colocar blocos. A forma reduz a vida para 4 corações. Voar consome sangue, com gasto adicional quatro vezes maior de dia; sem proteção ainda queima no sol." },
      { nome: "Proteção solar conquistada", desc: "Capacete comum apenas atrasa a ignição e reduz o dano solar pela metade. Capuz Sombrio fabricável a partir da Vila dá proteção solar total (não vem no kit inicial)." }
    ],
    ativas: [],
    fraquezas: [
      "Queima sob sol direto sem proteção total, inclusive como morcego. Voar de dia gasta mais sangue.",
      "Não regenera vida naturalmente pela comida (pode usar poções e cura de aliados). Mortos-vivos impedem a alimentação."
    ],
    arma: {
      nome: "Presas Sanguinárias",
      estado: "aprovada",
      dano: [7, 9.5, 12],
      tipoDano: "mordida natural",
      ritmo: "1,1 / 1,2 / 1,3 ataques/s",
      alcance: "2 blocos",
      mecanica: "Arma natural permanente: mordida selecionável representada pelas presas no rosto (não impede usar outras armas/classes). Ao morder, substitui o roubo racial de 20% (não soma).",
      estagios: [
        "Roubo de vida: 30% do dano real, limite de 1 coração/s.",
        "Roubo de 40% (limite 1,5 coração/s). Marca de Sangue: mordida carregada marca por 5 s e revela direção a até 8 blocos através de obstáculos (recarga 8 s).",
        "Roubo de 50% (limite 2 corações/s). Marca de Sangue também concede +15% de dano contra a vítima marcada."
      ],
      limites: "Roubo e marca não funcionam em mortos-vivos, aliados ou ilusões (mordida física ainda fere mortos-vivos). Cura usa dano após defesas e sofre redução de cura. Exige extrema proximidade (2 blocos). Substituiu o Florete Carmesim (rejeitado)."
    },
    arquitetura: {
      estado: "definida",
      resumo: "Vila gótica de madeira e pedra escura, coberturas vermelhas, vitrais, salões e torres; progressão para um domínio noturno."
    },
    atual050: {
      escala: "100%",
      vida: "10 corações (20 HP)",
      passivas: "Visão Noturna; Forma de Morcego de dia/noite, ataques e construção durante o voo. Reserva de sangue: agache ao atacar para alimentar-se; use frascos/baldes na mão secundária para coletar.",
      fraquezas: "Queima no sol (morrer queimado dropa 1–2 Cinzas de Vampiro).",
      poder: "Mordida Vampírica (55 s): próximo golpe em 8 s dá +2 dano e cura 35% (máx. 3 HP).",
      armas: [
        { nome: "Florete Carmesim", dano: "6,5", vel: "2,1", efeito: "Sangramento contínuo (será substituído pelas Presas Sanguinárias)." },
        { nome: "Sabre de Sangue", dano: "9", vel: "2,2", efeito: "Sangramento; rouba 15% do dano como vida." },
        { nome: "Lâmina de Nosferatu", dano: "12,5", vel: "2,3", efeito: "Rouba 25% como vida; Velocidade II à noite segurando." }
      ]
    }
  },
  {
    id: "mumia",
    num: "15",
    nome: "Múmia",
    nomeAlt: "Múmia",
    statusServidor: "ativo",
    cor: "#eab308",
    icone: "🏺",
    svg: `<svg viewBox="0 0 32 32" width="38" height="38"><path d="M9 6h14l3 8-2 12H8L6 14l3-8z" fill="#a16207" stroke="#fde047" stroke-width="1.6"/><path d="M8 12h16M8 17h16M9 22h14" stroke="#1e293b" stroke-width="1.8"/><rect x="11" y="13.5" width="3" height="2" fill="#38bdf8"/><rect x="18" y="13.5" width="3" height="2" fill="#38bdf8"/></svg>`,
    resumo: "Maldição funerária, resistência do corpo preservado e ataduras que alcançam o inimigo.",
    estilos: ["Tanque", "Controle", "Combate"],
    tagsFraqueza: ["Fogo", "Lento"],
    coracoes: 14,
    passivas: [
      { nome: "Corpo preservado", desc: "Imune a veneno e afogamento; não sente fome." },
      { nome: "Ataduras protetoras", desc: "Dano físico recebido de ataques corpo a corpo e projéteis −20%." },
      { nome: "Maldição do Faraó", desc: "Próximo golpe ofensivo válido aplica Wither I e reduz em 30% a cura recebida pelo alvo por 6 s. Recarga de 12 s." }
    ],
    ativas: [
      { nome: "Atadura do Sepulcro", desc: "Disparo de atadura em linha reta, alcance de 12 blocos. Acerta o primeiro inimigo, puxa a própria Múmia até ele e o enraíza por 1,5 s. Recarga de 15 s (errar consome). Paredes bloqueiam. A raiz impede movimento/salto, mas permite atacar e defender." }
    ],
    fraquezas: [
      "Velocidade −5%, dano de fogo recebido +50% e nenhuma cura ou segunda chance racial.",
      "Não foi definida queima solar inerente para a Múmia."
    ],
    arma: {
      nome: "Khopesh dos Selos Antigos",
      estado: "proposta",
      dano: [7.5, 10, 13.5],
      tipoDano: "físico",
      ritmo: "1,4 / 1,45 / 1,5 ataques/s",
      alcance: "Corpo a corpo normal",
      mecanica: "Selo de Profanação em golpe totalmente carregado que cause dano (recarga de 8 s; afeta ataques e magias; selos iguais não acumulam).",
      estagios: [
        "Dano causado pelo alvo −10% por 3 s.",
        "Dano causado pelo alvo −15% por 3 s e Cegueira por 1 s.",
        "Dano causado pelo alvo −20% por 4 s e Cegueira por 1,5 s."
      ],
      limites: "Precisa acertar antes de reduzir a ameaça. Sem cura, área ou alcance extra. (Invocação de dois guardiões foi descartada em favor da Atadura.) Estado: proposta sem confirmação individual."
    },
    arquitetura: {
      estado: "definida",
      resumo: "Pedra arenosa, colunatas, coberturas planas, tecidos azuis e dourados, jardins de oásis e conjunto funerário monumental."
    },
    atual050: {
      escala: "100%",
      vida: "10 corações (20 HP)",
      passivas: "Respiração Aquática, não passa fome; única que fabrica Ataduras de Múmia (proteção solar 20 min).",
      fraquezas: "+25% dano de fogo e lava.",
      poder: "Faixas da Tumba (45 s): prende inimigo (12 blocos) por 2 s.",
      armas: [
        { nome: "Khopesh de Areia Antiga", dano: "7,5", vel: "1,5", efeito: "Fome I e Cegueira breve." },
        { nome: "Khopesh de Ouro Real", dano: "10", vel: "1,55", efeito: "Fraqueza I e Fome II em área." },
        { nome: "Cetro-Lâmina do Faraó Eterno", dano: "14", vel: "1,6", efeito: "Área + tempestade de areia que cega e drena." }
      ]
    }
  },
  {
    id: "saci",
    num: "16",
    nome: "Saci",
    nomeAlt: "Saci",
    statusServidor: "nova",
    cor: "#dc2626",
    icone: "🌪️",
    svg: `<svg viewBox="0 0 32 32" width="38" height="38"><path d="M7 18c2-9 8-14 16-13-4 4-3 8 1 13H7z" fill="#dc2626" stroke="#fca5a5" stroke-width="1.6"/><path d="M6 23c6-2 14-2 20 0M9 27c4-1 10-1 14 0" stroke="#22d3ee" stroke-width="2" fill="none"/></svg>`,
    resumo: "Folclore brasileiro: uma perna, gorro, vento e travessura. A perna única é requisito visual obrigatório.",
    estilos: ["Mobilidade", "Controle", "Folclore"],
    tagsFraqueza: ["Vida baixa"],
    coracoes: 10,
    passivas: [
      { nome: "Corpo e movimento", desc: "Corpo pequeno, velocidade +15%, salto duplo e dano de queda −50%." },
      { nome: "Escapulir", desc: "Duração de Lentidão e enraizamentos recebidos −30%." },
      { nome: "Uma perna de verdade", desc: "Modelo deve mostrar uma única perna, com deslocamento em saltos e câmera estável. Não basta pintar uma skin humanoide." }
    ],
    ativas: [
      { nome: "Redemoinho", desc: "Avanço de 8 blocos que empurra inimigos próximos ao percurso. Paredes bloqueiam. Recarga de 12 s; não pode ser usado enquanto enraizado." },
      { nome: "Fumaça Travessa", desc: "Área de raio 4 por 4 s: reduz a visão e em 15% o dano ofensivo dos inimigos; não afeta aliados. Recarga de 25 s. Animação com cachimbo sem exigir ocupar a mão." }
    ],
    fraquezas: [
      "Sem cura ou defesa permanente. Tetos baixos limitam os saltos.",
      "Contrajogo folclórico: golpe de peneira a curta distância bloqueia poderes de vento por 3 s (intervalo de 20 s por Saci; representação exata da peneira a definir)."
    ],
    arma: {
      nome: "Bastão de Taquara",
      estado: "proposta",
      dano: [6, 8, 10],
      tipoDano: "físico",
      ritmo: "1,6 / 1,7 / 1,8 ataques/s",
      alcance: "+0,5 bloco",
      mecanica: "Golpe Pererê: golpe totalmente carregado durante um salto real (o saltitar cosmético da caminhada não conta). Recarga de 6 s.",
      estagios: [
        "No salto real: +25% de dano e empurrão.",
        "No salto real: +35% de dano e empurrão maior.",
        "No salto real: +45% de dano e empurrão crescente; ativar o Golpe Pererê adianta a recarga do Redemoinho em 2 s."
      ],
      limites: "Mais fraco no chão; tetos baixos e enraizamentos atrapalham a preparação. Modelo de uma perna e animações exigem protótipo (hitbox vanilla não muda automaticamente). Estado: proposta sem confirmação individual."
    },
    arquitetura: {
      estado: "pendente",
      resumo: "Arquitetura ainda não detalhada e aprovada. As referências das 15 culturas anteriores não autorizam inventar projetos definitivos."
    },
    atual050: null
  },
  {
    id: "anansi",
    num: "17",
    nome: "Aracnídeo de Anansi",
    nomeAlt: "Aracnídeo de Anansi",
    statusServidor: "nova",
    cor: "#f59e0b",
    icone: "🕸️",
    svg: `<svg viewBox="0 0 32 32" width="38" height="38"><circle cx="16" cy="16" r="11" fill="none" stroke="#f59e0b" stroke-width="1.4" stroke-dasharray="3 2"/><path d="M16 5v22M5 16h22M8 8l16 16M24 8L8 24" stroke="#f59e0b" stroke-width="1.2" opacity="0.7"/><circle cx="16" cy="16" r="4" fill="#1e1b18" stroke="#fbbf24" stroke-width="1.6"/></svg>`,
    resumo: "Linhagem original inspirada em Anansi e na tradição akan da África Ocidental: teias, percepção e astúcia.",
    estilos: ["Controle", "Emboscada", "Mobilidade"],
    tagsFraqueza: ["Fogo"],
    coracoes: 12,
    passivas: [
      { nome: "Escalador", desc: "Escala paredes e é imune às próprias teias." },
      { nome: "Sentido dos Fios", desc: "Percebe inimigos tocando suas próprias teias a até 16 blocos, inclusive através de paredes." },
      { nome: "Presa enredada", desc: "+20% de dano contra inimigos afetados pelas suas teias. O bônus pertence ao dono da rede." }
    ],
    ativas: [
      { nome: "Rede de Emboscada", desc: "Coloca rede de raio 2 a até 10 blocos; dura 30 s, máximo de duas redes. Inimigos sofrem Lentidão II e não saltam. Recarga de 15 s; aliados não são afetados. Âncora visível e destrutível; fogo destrói a rede." },
      { nome: "Fio de Fuga", desc: "Gancho em uma superfície a até 12 blocos, recarga de 12 s. Não pode ser usado enquanto enraizado." }
    ],
    fraquezas: [
      "Sem cura ou redução racial de dano.",
      "Alvos aéreos evitam redes de chão e o fogo destrói seu preparo."
    ],
    arma: {
      nome: "Agulha do Tecelão",
      estado: "proposta",
      dano: [5.5, 7.5, 9.5],
      tipoDano: "físico",
      ritmo: "1,9 / 2 / 2 ataques/s",
      alcance: "2,5 blocos",
      mecanica: "Caça na teia + Fio de rastreio (golpes carregados deixam fio de 4 s detectável pelo Sentido dos Fios; fio não conta como rede).",
      estagios: [
        "+10% de dano contra inimigos nas próprias redes.",
        "+15% de dano na rede; acertar presa na rede concede Velocidade I por 2 s (recarga 8 s).",
        "+20% de dano na rede; Velocidade I por 2 s e adianta a recarga da Rede de Emboscada em 2 s (recarga 8 s)."
      ],
      limites: "Curta distância (2,5 blocos), sem cura ou defesa. Destruir a rede remove a vantagem de dano vinculada a ela. Não apresenta Anansi literalmente como espécie biológica nem personagem divino jogável. Estado: proposta sem confirmação individual."
    },
    arquitetura: {
      estado: "pendente",
      resumo: "Arquitetura ainda não detalhada e aprovada. Aguarda direção artística própria."
    },
    atual050: null
  },
  {
    id: "kitsune",
    num: "18",
    nome: "Kitsune",
    nomeAlt: "Kitsune",
    statusServidor: "nova",
    cor: "#fb7185",
    icone: "🦊",
    svg: `<svg viewBox="0 0 32 32" width="38" height="38"><path d="M6 7l7 5h6l7-5-2 13-8 7-8-7L6 7z" fill="#ea580c" stroke="#fef08a" stroke-width="1.5"/><path d="M12 18l4 4 4-4" stroke="#ffffff" stroke-width="2" fill="none"/><circle cx="12" cy="15" r="1.4" fill="#38bdf8"/><circle cx="20" cy="15" r="1.4" fill="#38bdf8"/></svg>`,
    resumo: "Raposa sobrenatural do imaginário japonês: ilusões, fogo de raposa e troca de posição.",
    estilos: ["Magia & Distância", "Furtivo", "Mobilidade"],
    tagsFraqueza: ["Vida baixa"],
    coracoes: 10,
    passivas: [
      { nome: "Agilidade da raposa", desc: "Velocidade +15%." },
      { nome: "Punir a ilusão", desc: "Quem destrói uma cópia fica marcado por 5 s e recebe +20% de dano da Kitsune verdadeira. Marcas iguais não acumulam." },
      { nome: "Mente ilusória", desc: "Duração de Cegueira, Escuridão e Náusea recebidas −50%." }
    ],
    ativas: [
      { nome: "Reflexos das Caudas", desc: "Cria duas cópias por 6 s, com aparência e equipamento semelhantes e movimentos distintos. Não causam dano. Recarga de 22 s." },
      { nome: "Troca Astuta", desc: "Troca de lugar com uma cópia visível a até 12 blocos. Não atravessa paredes fechadas. Recarga de 15 s." }
    ],
    fraquezas: [
      "Pouca vida (10 corações), sem cura ou mitigação constante. Troca exige cópia viva e visível.",
      "Identificar a verdadeira evita a punição por destruir cópias. Resistência mental não protege de veneno, raízes ou dano direto."
    ],
    arma: {
      nome: "Leque das Chamas de Raposa",
      estado: "proposta",
      dano: [6.5, 8.5, 11],
      tipoDano: "mágico",
      ritmo: "Um disparo a cada 1,2 / 1,1 / 1 s",
      alcance: "18 / 21 / 24 blocos",
      mecanica: "Eco Ilusório: após Troca Astuta, o próximo disparo em até 5 s recebe dano extra (um Eco por troca; errar consome). Sem munição.",
      estagios: [
        "Alcance 18 blocos. Eco Ilusório: +25% de dano.",
        "Alcance 21 blocos. Eco Ilusório: +35% de dano e aplica marca por 3 s (função exata além de sinalização a detalhar).",
        "Alcance 24 blocos. Eco Ilusório: +50% de dano; Eco que acerta também adianta a recarga de Reflexos das Caudas em 2 s."
      ],
      limites: "Disparos não atravessam paredes; melhores efeitos dependem de preparar cópias e trocar de posição. Cópias com Mannequins + pack ainda precisam de validação no cliente. Estado: proposta sem confirmação individual."
    },
    arquitetura: {
      estado: "pendente",
      resumo: "Arquitetura ainda não detalhada e aprovada. Aguarda definição própria."
    },
    atual050: null
  },
  {
    id: "valhalla",
    num: "19",
    nome: "Escolhidos de Valhalla",
    nomeAlt: "Escolhidos de Valhalla",
    statusServidor: "nova",
    cor: "#eab308",
    icone: "🛡️",
    svg: `<svg viewBox="0 0 32 32" width="38" height="38"><polygon points="16,4 26,23 6,23" fill="none" stroke="#eab308" stroke-width="2"/><polygon points="16,10 23,26 9,26" fill="none" stroke="#60a5fa" stroke-width="1.6"/></svg>`,
    resumo: "Linhagem fictícia inspirada nos einherjar e no imaginário nórdico, com aparências masculinas e femininas.",
    estilos: ["Suporte", "Tanque", "Combate"],
    tagsFraqueza: [],
    coracoes: 14,
    passivas: [
      { nome: "Espírito guerreiro", desc: "Duração de Lentidão e Fraqueza recebidas −30% (não reduz enraizamentos)." },
      { nome: "Glória compartilhada", desc: "Participar de um abate concede 2 corações de absorção por 8 s a si e aliados a até 6 blocos. Recarga de 10 s; não acumula." }
    ],
    ativas: [
      { nome: "Estandarte", desc: "Bandeira fixa por 8 s, raio 5: si e aliados recebem −20% de dano de combate e +10% de velocidade. Recarga de 30 s. Destrutível; efeitos iguais não acumulam." },
      { nome: "Investida Espiritual", desc: "Salto dirigido de 8 blocos, empurra inimigos próximos e concede 2 corações de absorção a si por 4 s. Recarga de 18 s. Não é voo livre." }
    ],
    fraquezas: [
      "Sem cura nem redução permanente de dano. Escudos são temporários; parte da proteção depende de abates ou da posição da bandeira.",
      "Inimigos podem destruir o estandarte."
    ],
    arma: {
      nome: "Lança do Salão Dourado",
      estado: "proposta",
      dano: [7.5, 10, 13],
      tipoDano: "físico",
      ritmo: "1,3 / 1,4 / 1,5 ataques/s",
      alcance: "+1 bloco (corpo a corpo, não arremessada)",
      mecanica: "Proteção do salão: golpe totalmente carregado protege o aliado com menor % de vida a até 6 blocos (incluindo o portador) por 5 s. Recarga de 8 s; não acumula.",
      estagios: [
        "Escudo de 1 coração por 5 s.",
        "Escudo de 1,5 coração por 5 s.",
        "Escudo de 2 corações por 5 s + estende o próprio estandarte ativo em 2 s (máximo 1 vez por estandarte)."
      ],
      limites: "Não cura, é relativamente lenta e a proteção pode ir para um aliado em vez do portador. Nome escolhido para acomodar ambos os sexos. Estado: proposta sem confirmação individual."
    },
    arquitetura: {
      estado: "pendente",
      resumo: "Arquitetura ainda não detalhada e aprovada. Aguarda definição própria."
    },
    atual050: null
  },
  {
    id: "arboreo",
    num: "20",
    nome: "Arbóreo",
    nomeAlt: "Arbóreo",
    statusServidor: "nova",
    cor: "#22c55e",
    icone: "🌳",
    svg: `<svg viewBox="0 0 32 32" width="38" height="38"><rect x="13" y="16" width="6" height="12" fill="#78350f"/><circle cx="16" cy="11" r="8" fill="#15803d" stroke="#86efac" stroke-width="1.6"/><circle cx="13" cy="11" r="1.4" fill="#fef08a"/><circle cx="19" cy="11" r="1.4" fill="#fef08a"/></svg>`,
    resumo: "Ser de madeira, galhos e folhagem. Inspiração em Groot e Ivern, com identidade própria para REINOS.",
    estilos: ["Tanque", "Suporte", "Controle"],
    tagsFraqueza: ["Fogo", "Lento"],
    coracoes: 16,
    passivas: [
      { nome: "Corpo de madeira viva", desc: "Dano recebido de projéteis −20%." },
      { nome: "Enraizar para regenerar", desc: "Parado em terra ou grama, após 8 s sem sofrer dano, regenera 1 coração a cada 4 s. Mover ou sofrer dano interrompe." }
    ],
    ativas: [
      { nome: "Abraço das Raízes", desc: "Área no chão a até 10 blocos, raio 3. Após aviso de 0,75 s, enraíza por 1,5 s. Recarga de 22 s. Não prende alvos voando." },
      { nome: "Casca Protetora", desc: "Escudo de 4 corações por 5 s para si ou aliado a até 10 blocos. Ao expirar ou quebrar, solta esporos que causam Lentidão I por 2 s em inimigos próximos. Recarga de 18 s." }
    ],
    fraquezas: [
      "Dano de fogo recebido +50%, dano recebido de machados +25% e velocidade −8%.",
      "Não possui redução racial contra ataques corpo a corpo. Regeneração exige imobilidade e pausa sem dano."
    ],
    arma: {
      nome: "Bastão de Seiva Viva",
      estado: "proposta",
      dano: [7, 9.5, 12],
      tipoDano: "físico",
      ritmo: "1,3 / 1,4 / 1,5 ataques/s",
      alcance: "+0,5 / +0,5 / +1 bloco",
      mecanica: "Semente de seiva: golpe totalmente carregado planta uma semente no inimigo (recarga 10 s). Floresce após 3 s (ou na morte do alvo), curando o aliado com menor % de vida a até 6 blocos do alvo.",
      estagios: [
        "Cura de 1 coração no aliado mais ferido (+0,5 bloco de alcance).",
        "Cura de 1,5 coração (+0,5 bloco de alcance).",
        "Cura de 2 corações no aliado mais ferido e metade (1 coração) num segundo aliado (+1 bloco de alcance)."
      ],
      limites: "Ataques lentos, cura atrasada (3 s) e dependente de posicionamento. Não impede que um golpe fatal mate antes da cura. Estado: proposta sem confirmação individual."
    },
    arquitetura: {
      estado: "pendente",
      resumo: "Arquitetura ainda não detalhada e aprovada. Aguarda definição própria."
    },
    atual050: null
  }
];

window.REINOS_COMMON_RULES = [
  { titulo: "Objetivo de força", texto: "Todas as raças devem ser fortes e ter identidade própria. A exclusividade de escolha (raça única por reino) não deve condenar quem escolhe por último a uma opção fraca." },
  { titulo: "Raça e classe independentes", texto: "As fichas são de raças. Classes continuam independentes e não impõem aparência ou arma. A arma racial é tradicional e opcional; não impede usar outras armas." },
  { titulo: "Uma arma para a jornada", texto: "Cada personagem mantém sua arma de assinatura: inquebrável e permanente, com evolução I → II → III preservando identidade, progresso e encantamentos. Para o Vampiro, o equivalente são as Presas Sanguinárias naturais." },
  { titulo: "Unidades e medidas", texto: "1 coração = 2 pontos de vida. Danos de arma são pontos por acerto antes de armadura e bônus raciais (não DPS). I / II / III indicam a arma, não os níveis da base." },
  { titulo: "Regras dos efeitos", texto: "Respeitar aliados, proteções e acertos cancelados. Cura por dano usa dano real após defesas e não pode ser farmada em aliados, cópias ou invocações." },
  { titulo: "Bônus combinados", texto: "Não inventar uma regra global de soma/multiplicação. A composição entre bônus raciais, armas, classes e encantamentos será fechada e testada na integração (exceções já decididas estão nas fichas)." },
  { titulo: "Início difícil sob o sol", texto: "Morto-vivo e Vampiro não começam com proteção solar total. Capacete comum apenas atrasa a queima e reduz o dano solar pela metade. Capuzes especiais são conquistados a partir da Vila." },
  { titulo: "Pendências abertas", texto: "Atalhos de ativação, custos finais de evolução das novas armas, receitas pendentes, limites de projéteis e acumulação entre efeitos ainda serão fechados antes do JAR final." }
];

window.REINOS_ARCH_PRINCIPLES = [
  { titulo: "Cinco estágios visíveis", texto: "Acampamento → Vila → Cidade → Fortaleza → Reino. O crescimento acrescenta escala, funções e complexidade sem apagar o que já foi construído." },
  { titulo: "Preservação total", texto: "Ampliar respeitando construções, dados e alterações dos jogadores. No servidor atual, os próprios jogadores constroem seus reinos e o plugin valida requisitos reais (/reino requisitos)." },
  { titulo: "Variedade real", texto: "Aldeias da mesma raça devem variar distribuição, proporções, edifícios, caminhos e detalhes — trocar só cores ou telhados não basta." },
  { titulo: "Funções reconhecíveis", texto: "Moradias, oficina, taverna, salão principal, defesas e santuário devem ter formas e usos distintos, com hierarquia urbana." },
  { titulo: "Terreno como parte do projeto", texto: "Respeitar relevo, cavernas, árvores e água. Evitar aplainar tudo numa laje artificial; usar apoios e terraços locais. Nunca cortar árvores decorativas nem troncos de construções." },
  { titulo: "Prévia antes de escolher", texto: "Em projetos de base, visualizar antes sem alterar blocos do mundo, alternar opções e só construir após confirmação." }
];

window.REINOS_INTEGRATION_STATUS = [
  { area: "Armas aprovadas (13)", status: "aprovada", detalhe: "Humano, Anão, Gnomo, Elfo, Elfo Sombrio, Goblin, Orc, Gigante, Draconiano, Morto-vivo, Tritão, Licantropo e Presas Sanguinárias (Vampiro, substituindo o Florete Carmesim)." },
  { area: "Armas em proposta (7)", status: "proposta", detalhe: "Fada (Varinha do Pólen Estelar), Múmia (Khopesh dos Selos Antigos), Saci (Bastão de Taquara), Aracnídeo de Anansi (Agulha do Tecelão), Kitsune (Leque das Chamas de Raposa), Escolhidos de Valhalla (Lança do Salão Dourado) e Arbóreo (Bastão de Seiva Viva)." },
  { area: "Raças ativas vs Compêndio", status: "info", detalhe: "O servidor v0.5.0 opera hoje com 15 raças (Humano a Múmia). As 5 novas (Saci, Anansi, Kitsune, Valhalla, Arbóreo), o renome de Meio-Gigante → Gigante e o novo balanceamento estão no Compêndio de Design (docs/racas-20)." },
  { area: "Equilíbrio já observado", status: "warn", detalhe: "Na revisão prévia, Orc, Gigante, Múmia e Draconiano tendem a ficar acima da média, enquanto Fada e Goblin estão abaixo — valores sujeitos a ajuste em testes reais." },
  { area: "Modelos & Aparência", status: "warn", detalhe: "Saci exige modelo real de 1 perna + câmera estável (skin comum não altera geometria). Kitsune exige cópias convincentes (Mannequins + pack). Vampiro e Múmia têm arte própria no pack mas aguardam assinatura final das 16 skins de jogador." },
  { area: "Política de distribuição", status: "danger", detalhe: "Não gerar nem instalar JAR final enquanto a integração 0.4.2/0.5.0/20-raças estiver pendente. Testes destrutivos (autoteste, testevida, testerotina) somente em servidor descartável." }
];

