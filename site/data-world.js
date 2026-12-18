// ============================================================================
// REINOS & REINOS Mundo — Classes, Reinos, Biomas, Bestiário, Receitas e Comandos
// Atualização: comandos da main 9b700c5; progressão/territórios de jogadores da integração 5d67472.
// ============================================================================

window.REINOS_SERVER = {
  ip: "enx-ext-11.enx.host:10300",
  plataforma: "Paper 26.3 (build 273) · Java 25",
  seed: "-1059138344533102145",
  spawnRaioProtecao: 80,
  distanciaFundarMin: 400,
  distanciaFundarMax: 1500,
  bauBoasVindas: [
    "12 Pães", "6 Maçãs", "4 Carnes Assadas", "16 Tochas", "16 Troncos de Carvalho",
    "Espada, Picareta, Machado e Pá de Pedra", "Capacete e Peitoral de Couro",
    "1 Cama Branca", "1 Bússola", "Livro: Guia do REINOS (/mundo livro)"
  ]
};

window.REINOS_CLASSES = [
  {
    id: "guerreiro", nome: "Guerreiro", papel: "Linha de frente", grupo: "Combate", icone: "⚔️",
    h1: { nome: "Investida", cd: 15, desc: "Avança para frente e causa 6 de dano em inimigos a 2,5 blocos." },
    h2: { nome: "Grito provocador", cd: 25, desc: "Atrai mobs e aplica Brilho (8 s) em inimigos a 10 blocos." },
    h3: { nome: "Escudo de ferro", cd: 45, desc: "Concede Resistência II por 6 s." },
    talentos: ["Disciplina de batalha", "Presença na linha de frente", "Fôlego de aço"]
  },
  {
    id: "berserker", nome: "Berserker", papel: "Dano bruto", grupo: "Combate", icone: "🪓",
    h1: { nome: "Fúria", cd: 15, desc: "Força I / II / III por 10 s (II abaixo de 70% de vida; III abaixo de 35%)." },
    h2: { nome: "Giro com machado", cd: 25, desc: "Causa 7 de dano e empurrão em inimigos a 3,5 blocos." },
    h3: { nome: "Salto esmagador", cd: 45, desc: "Salta e desaba causando 9 de dano em 4 blocos." },
    talentos: ["Ritmo da fúria", "Área de devastação", "Ímpeto duradouro"]
  },
  {
    id: "paladino", nome: "Paladino", papel: "Tanque e cura", grupo: "Tanque / Suporte", icone: "🛡️",
    h1: { nome: "Escudo sagrado", cd: 15, desc: "Concede Absorção II por 10 s." },
    h2: { nome: "Aura protetora", cd: 25, desc: "Resistência I por 12 s para aliados a até 8 blocos." },
    h3: { nome: "Golpe contra mortos-vivos", cd: 45, desc: "14 de dano em Zumbis, Esqueletos, Phantoms e Withers a até 8 blocos." },
    talentos: ["Disciplina sagrada", "Aura abrangente", "Proteção duradoura"],
    extra: "+15% de chance ao investigar espiões (/reino investigar)."
  },
  {
    id: "cavaleiro", nome: "Cavaleiro", papel: "Combate montado", grupo: "Combate", icone: "🐎",
    h1: { nome: "Carga", cd: 15, desc: "Montado em cavalo, dispara para frente causando 8 de dano a 3 blocos." },
    h2: { nome: "Chamar o cavalo", cd: 25, desc: "Invoca cavalo domado com sela e monta automaticamente." },
    h3: { nome: "Pisoteio", cd: 45, desc: "5 de dano e forte empurrão em inimigos a 4 blocos." },
    talentos: ["Cadência da cavalaria", "Domínio de campo", "Fôlego de campanha"]
  },
  {
    id: "arqueiro", nome: "Arqueiro", papel: "Dano à distância", grupo: "Distância", icone: "🏹",
    h1: { nome: "Chuva de flechas", cd: 15, desc: "16 flechas caem no ponto mirado (alcance até 30 blocos)." },
    h2: { nome: "Flecha perfurante", cd: 25, desc: "Disparo rápido com Perfuração IV e 6 de dano base." },
    h3: { nome: "Salto para trás", cd: 45, desc: "Recuo ágil para trás para reposicionamento." },
    talentos: ["Ritmo de disparo", "Campo de tiro", "Controle do campo"]
  },
  {
    id: "cacador", nome: "Caçador", papel: "Pets e rastreio", grupo: "Distância", icone: "🐺",
    h1: { nome: "Lobos de companhia", cd: 15, desc: "Invoca 2 lobos aliados por 60 s." },
    h2: { nome: "Armadilha", cd: 25, desc: "Armadilha no chão (1,8 blocos) que aplica Lentidão IV (5 s) e 4 de dano." },
    h3: { nome: "Marcar o inimigo", cd: 45, desc: "Aplica Brilho por 15 s no alvo mirado (até 30 blocos)." },
    talentos: ["Instinto ágil", "Território de caça", "Laço persistente"]
  },
  {
    id: "ladino", nome: "Ladino", papel: "Furtivo", grupo: "Furtividade", icone: "🕶️",
    h1: { nome: "Invisibilidade curta", cd: 15, desc: "Invisibilidade por 6 s com nuvem de fumaça." },
    h2: { nome: "Golpe nas costas", cd: 25, desc: "Por 6 s, o próximo ataque pelas costas causa 2,5× de dano." },
    h3: { nome: "Arrombar", cd: 45, desc: "Por 10 s permite abrir baús mesmo em territórios inimigos." },
    talentos: ["Reflexos furtivos", "Oportunidade distante", "Furtividade prolongada"],
    extra: "Espião custa metade (50 coroas); +25% ao investigar e 60% de detectar espião clicando no suspeito."
  },
  {
    id: "assassino", nome: "Assassino", papel: "Eliminação", grupo: "Furtividade", icone: "🗡️",
    h1: { nome: "Veneno na arma", cd: 15, desc: "Por 10 s, golpes aplicam Veneno II por 4 s." },
    h2: { nome: "Teleporte atrás do alvo", cd: 25, desc: "Teleporta atrás do alvo mirado (alcance até 12 blocos)." },
    h3: { nome: "Execução", cd: 45, desc: "Até 4 blocos: causa 40 de dano se o alvo estiver abaixo de 30% da vida (senão 6)." },
    talentos: ["Execução ágil", "Alcance da emboscada", "Veneno persistente"],
    extra: "Espião custa metade (50 coroas); +25% ao investigar e 60% de detectar espião clicando no suspeito."
  },
  {
    id: "mago", nome: "Mago", papel: "Controle de área", grupo: "Magia", icone: "🔥",
    h1: { nome: "Bola de fogo", cd: 15, desc: "Lança bola de fogo pequena (não incendeia blocos)." },
    h2: { nome: "Raízes", cd: 25, desc: "Aplica Lentidão VI por 4 s em inimigos a até 6 blocos." },
    h3: { nome: "Teleporte curto", cd: 45, desc: "Avança instantaneamente até 8 blocos livres à frente." },
    talentos: ["Fluxo arcano", "Expansão arcana", "Encantos prolongados"]
  },
  {
    id: "necromante", nome: "Necromante", papel: "Invocação", grupo: "Magia", icone: "💀",
    h1: { nome: "Erguer esqueletos", cd: 15, desc: "Invoca 2 esqueletos aliados por 60 s." },
    h2: { nome: "Roubar vida", cd: 25, desc: "Até 15 blocos: causa 5 de dano e cura 5 de vida." },
    h3: { nome: "Servo dos caídos", cd: 45, desc: "Invoca 1 zumbi aliado por 60 s." },
    talentos: ["Ritual ágil", "Influência sombria", "Servidão prolongada"]
  },
  {
    id: "druida", nome: "Druida", papel: "Natureza", grupo: "Magia", icone: "🌿",
    h1: { nome: "Abelhas e lobo aliados", cd: 15, desc: "Invoca 2 abelhas e 1 lobo aliados por 45 s." },
    h2: { nome: "Cura em área", cd: 25, desc: "Cura 6 de vida em aliados a até 6 blocos." },
    h3: { nome: "Crescimento das plantas", cd: 45, desc: "Amadurece plantações num raio de 5 blocos onde tiver acesso." },
    talentos: ["Ciclo da natureza", "Círculo verde", "Vínculo duradouro"]
  },
  {
    id: "xama", nome: "Xamã", papel: "Totens", grupo: "Magia", icone: "🗿",
    h1: { nome: "Totem de cura", cd: 15, desc: "Totem por 16 s que cura 2 de vida/pulso em aliados a 6 blocos." },
    h2: { nome: "Totem de dano", cd: 25, desc: "Totem por 12 s que causa 3 de dano/pulso em inimigos a 5 blocos." },
    h3: { nome: "Totem de velocidade", cd: 45, desc: "Totem por 16 s que concede Velocidade II (3 s) a aliados a 6 blocos." },
    talentos: ["Cadência ritual", "Círculo dos totens", "Totens duradouros"]
  },
  {
    id: "clerigo", nome: "Clérigo", papel: "Suporte", grupo: "Tanque / Suporte", icone: "✨",
    h1: { nome: "Cura", cd: 15, desc: "Cura 8 de vida no aliado mirado (até 10 blocos) ou em si mesmo." },
    h2: { nome: "Bênção de resistência", cd: 25, desc: "Resistência I (15 s) + Regeneração I (8 s) em aliados a até 8 blocos." },
    h3: { nome: "Sopro de vida", cd: 45, desc: "Cura 100% da vida do aliado mais ferido a até 10 blocos." },
    talentos: ["Prece serena", "Alcance da bênção", "Bênção prolongada"],
    extra: "+15% de chance ao investigar espiões (/reino investigar)."
  },
  {
    id: "bardo", nome: "Bardo", papel: "Buffs do grupo", grupo: "Tanque / Suporte", icone: "🎵",
    h1: { nome: "Canção da pressa", cd: 15, desc: "Velocidade I (15 s) para aliados a até 10 blocos." },
    h2: { nome: "Canção da força", cd: 25, desc: "Força I (15 s) para aliados a até 10 blocos." },
    h3: { nome: "Canção da regeneração", cd: 45, desc: "Regeneração I (10 s) para aliados a até 10 blocos." },
    talentos: ["Compasso vivo", "Música abrangente", "Última nota"]
  },
  {
    id: "alquimista", nome: "Alquimista", papel: "Poções", grupo: "Utilidade", icone: "⚗️",
    h1: { nome: "Poção explosiva", cd: 15, desc: "Arremessa frasco explosivo causando 8 de dano em 3 blocos." },
    h2: { nome: "Névoa de cura", cd: 25, desc: "Cria nuvem de cura em raio 3,5 por 8 s." },
    h3: { nome: "Poção exclusiva", cd: 45, desc: "Buff aleatório nível II por 30 s (Força, Velocidade, Resistência, Res. ao Fogo ou Regeneração)." },
    talentos: ["Preparo eficiente", "Mistura expansiva", "Fórmula persistente"]
  },
  {
    id: "engenheiro", nome: "Engenheiro", papel: "Cerco e defesa", grupo: "Utilidade", icone: "⚙️",
    h1: { nome: "Torreta", cd: 15, desc: "Invoca um Golem de Neve aliado por 60 s." },
    h2: { nome: "Armadilha", cd: 25, desc: "Armadilha no chão (Lentidão IV 5 s + 4 de dano)." },
    h3: { nome: "Catapulta", cd: 45, desc: "Explosão sem quebrar blocos no ponto mirado (até 25 blocos), 10 de dano em raio 3,5." },
    talentos: ["Mecanismo eficiente", "Área de operação", "Construção duradoura"]
  }
];

window.REINOS_KINGDOM_LEVELS = [
  {
    nivel: 1, nome: "Acampamento", raio: 35, cidadaos: 3, dias: 0,
    estoque: [],
    construcoes: ["Fundar o reino entre 400 e 1.500 blocos do spawn (/reino fundar <nome>)"],
    missao: "Nenhuma — estágio inicial",
    desbloqueios: ["Território de jogadores: raio 35 (70 blocos de diâmetro)", "Profissões: Lenhador e Coletor", "Arma Racial Tier I (via Salão das Origens)"]
  },
  {
    nivel: 2, nome: "Vila", raio: 45, cidadaos: 6, dias: 0,
    estoque: [{ item: "Comida", qtd: 64 }, { item: "Madeira", qtd: 128 }],
    construcoes: [
      "4 casas (cama com teto + porta a até 7 blocos)",
      "2 oficinas",
      "16 blocos de plantação"
    ],
    missao: "Atender 3 pedidos dos cidadãos (/reino pedidos)",
    desbloqueios: [
      "Habilidades já disponíveis: potência +10%, duração +5%, recarga −5%",
      "Profissões: Fazendeiro, Caçador e Guarda",
      "Capuzes de proteção solar total (Compêndio)"
    ]
  },
  {
    nivel: 3, nome: "Cidade", raio: 55, cidadaos: 12, dias: 0,
    estoque: [{ item: "Pedra", qtd: 256 }, { item: "Ferro", qtd: 32 }],
    construcoes: [
      "6 casas",
      "5 tipos diferentes de oficina",
      "1 trono (bloco de ouro + estandarte próximo)",
      "20 pontos de luz"
    ],
    missao: "Negociar na etapa atual ou manter acordo/aliança",
    desbloqueios: [
      "Habilidades já disponíveis: potência +20%, duração +10%, recarga −10%",
      "Arma Racial Tier II (/arma melhorar: 1 netherite + 8 diamantes)",
      "Profissões: Minerador (/reino pedreira) e Ferreiro",
      "Casamento com Nobre NPC (/casar nobre) e Capitão da Guarda (+20% contrainformação)"
    ]
  },
  {
    nivel: 4, nome: "Fortaleza", raio: 70, cidadaos: 20, dias: 0,
    estoque: [{ item: "Pedra", qtd: 512 }, { item: "Ferro", qtd: 64 }],
    construcoes: [
      "8 casas",
      "60% de muralha na borda do território",
      "2 torres com 12+ blocos de altura",
      "1 portão na muralha"
    ],
    missao: "Defesa: 5 patrulhas dos guardas, vencer uma invasão nesta etapa ou derrotar 5 salteadores",
    desbloqueios: ["Título: Senhor da Fortaleza", "Território de jogadores expandido para raio 70", "Até 20 cidadãos produzindo"]
  },
  {
    nivel: 5, nome: "Reino", raio: 85, cidadaos: 30, dias: 0,
    estoque: [{ item: "Ouro", qtd: 32 }, { item: "Diamante", qtd: 4 }],
    construcoes: [
      "10 casas",
      "95% de muralha de pedra na borda",
      "4 torres (12+ blocos de altura)",
      "4 estandartes perto do trono"
    ],
    missao: "Ter 2 aliados ao mesmo tempo OU escoltar 3 caravanas",
    desbloqueios: [
      "Habilidades já disponíveis: potência +40%, duração +20%, recarga −20%",
      "Arma Racial Tier III (/arma melhorar: 2 netherites + 1 troféu de chefe)",
      "Título: Grande Monarca"
    ]
  },
  {
    nivel: 6, nome: "Império (6+)", raio: 100, cidadaos: 35, dias: 0,
    estoque: [{ item: "Ouro", qtd: 64 }, { item: "Diamante", qtd: 8 }, { item: "Esmeralda", qtd: 16 }],
    construcoes: [
      "12+ casas (10 + 2 × (nv − 5))",
      "95% de muralha de pedra na borda",
      "5+ torres (4 + (nv − 5))"
    ],
    missao: "Ter 2 aliados ao mesmo tempo",
    desbloqueios: ["Raio de jogadores +15 blocos por nível acima de 5", "+5 cidadãos por nível acima de 5", "Evolução contínua: Império I, II, III..."]
  }
];

window.REINOS_PROFESSIONS = [
  { nome: "Lenhador", nivel: 1, prod: "6 madeira / hora", nota: "Nunca corta troncos colocados por jogadores." },
  { nome: "Coletor", nivel: 1, prod: "4 comida / hora", nota: "Garante sustento inicial (cidadãos consomem 1 comida/dia)." },
  { nome: "Fazendeiro", nivel: 2, prod: "8 comida / hora", nota: "Colhe nas áreas próprias de cultivo do reino." },
  { nome: "Caçador", nivel: 2, prod: "4 comida + 2 couro / hora", nota: "Fornece couro para armaduras de proteção solar." },
  { nome: "Guarda", nivel: 2, prod: "Defesa ativa", nota: "Iron Golem (0,65×) que patrulha e defende o território." },
  { nome: "Minerador", nivel: 3, prod: "16 pedra + 1 ferro / hora", nota: "Escava somente na pedreira 7×7×12 marcada com /reino pedreira." },
  { nome: "Ferreiro", nivel: 3, prod: "1,5 ferro / hora", nota: "Acelera o acúmulo de ferro para cidades e fortalezas." }
];

window.REINOS_BIOMES = [
  {
    id: "bosque_prateado", nome: "Bosque Prateado", raca: "Elfo", cor: "#10b981", icone: "🌿",
    substitui: "Florestas e Bétulas (forest, birch_forest, old_growth_birch_forest)",
    visual: "Folhas prateadas, céu luminoso e partículas flutuantes de end_rod.",
    criaturas: ["Cervo Astral", "Vaga-lume Arcano", "Ent Guardião", "Raposa Espiritual"]
  },
  {
    id: "pantano_goblin", nome: "Pântano Goblin", raca: "Goblin", cor: "#84cc16", icone: "🐸",
    substitui: "Pântanos e Mangues (swamp, mangrove_swamp)",
    visual: "Água verde-musgo, neblina densa, lama (35%), musgo (25%) e esporos no ar.",
    criaturas: ["Caracol Gigante de Musgo", "Vaga-lume Arcano", "Duende Ladrão", "Sapo-Boi"]
  },
  {
    id: "picos_anoes", nome: "Picos Anões", raca: "Anão", cor: "#d97706", icone: "⛰️",
    substitui: "Picos Rochosos e Colinas (stony_peaks, jagged_peaks, windswept_hills)",
    visual: "Pedra exposta (45%), andesito (20%), cascalho (10%), céu frio e cinzas brancas.",
    criaturas: ["Grifo", "Cabra-Montês Blindada", "Gárgula de Vigia", "Colosso de Bronze (Chefe)"]
  },
  {
    id: "recife_tritao", nome: "Recife dos Tritões", raca: "Tritão", cor: "#06b6d4", icone: "🪸",
    substitui: "Oceanos Quentes e Mornos (warm_ocean, lukewarm_ocean, deep_lukewarm_ocean)",
    visual: "Água turquesa cristalina (visibilidade 96), fundo de areia (85%) e arenito liso (15%).",
    criaturas: ["Habitat atlante totalmente submerso para cidades dos Tritões"]
  },
  {
    id: "ermos_cinzentos", nome: "Ermos Cinzentos", raca: "Draconiano", cor: "#f97316", icone: "🌋",
    substitui: "Badlands e Platôs de Savana (badlands, savanna_plateau, windswept_savanna)",
    visual: "Céu alaranjado, terra grossa (35%), tufo (20%), pedra negra (10%), magma (2%), cinzas e lava.",
    criaturas: ["Fênix Filhote", "Salamandra de Lava", "Escaravelho de Areia"]
  },
  {
    id: "clareira_das_fadas", nome: "Clareira das Fadas", raca: "Fada", cor: "#ec4899", icone: "🌸",
    substitui: "Floresta de Flores, Prado e Cerejeiras (flower_forest, meadow, cherry_grove)",
    visual: "Folhas rosadas, céu lilás e partículas de pétalas de cerejeira + end_rod.",
    criaturas: ["Caracol Gigante de Musgo", "Vaga-lume Arcano"]
  },
  {
    id: "terras_das_criptas", nome: "Terras das Criptas", raca: "Morto-vivo", cor: "#14b8a6", icone: "🪦",
    substitui: "Floresta Escura e Jardim Pálido (dark_forest, pale_garden)",
    visual: "Névoa roxa, podzol (30%), terra grossa (25%), terra das almas (6%), cinzas e almas.",
    criaturas: ["Rei Lich (Chefe — ritual)", "Espectro", "Gárgula de Vigia", "Lobo Gigante", "Javali Selvagem"]
  }
];

window.REINOS_CREATURES = [
  { id: "cervo_astral", nome: "Cervo Astral", tipo: "Passivo", hp: 16, dano: 0, hora: "Qualquer", lugar: "Superfície", rig: false, biomas: ["bosque_prateado", "Florestas", "Planícies"], especial: "Foge ao se aproximar; brilha à noite.", drops: "Chifre Estelar (60%), Couro, Carneiro" },
  { id: "javali", nome: "Javali Selvagem", tipo: "Montaria", hp: 22, dano: 0, hora: "Qualquer", lugar: "Superfície", rig: false, biomas: ["terras_das_criptas", "Florestas", "Taiga", "Planícies"], especial: "Doma com Cenoura. Anda em manada (2–4).", drops: "Carne de Javali (1–3), Couro" },
  { id: "caracol_musgo", nome: "Caracol Gigante de Musgo", tipo: "Passivo", hp: 20, dano: 0, hora: "Qualquer", lugar: "Superfície", rig: false, biomas: ["pantano_goblin", "clareira_das_fadas", "Pântanos"], especial: "Tosquiável com tesoura (2 cogumelos vermelhos + 1 musgo; recarga 5 min).", drops: "Cogumelos, Bola de Slime (50%)" },
  { id: "vagalume_arcano", nome: "Vaga-lume Arcano", tipo: "Passivo", hp: 4, dano: 0, hora: "Noite", lugar: "Ar", rig: false, biomas: ["pantano_goblin", "clareira_das_fadas", "bosque_prateado", "Pântanos"], especial: "Emite luz (15). Capturável com Frasco de Vidro → Pote de Vaga-lume.", drops: "Pó de Pedra Luminosa (50%)" },
  { id: "rastejador_cristal", nome: "Rastejador de Cristal", tipo: "Hostil", hp: 24, dano: 4, hora: "Qualquer", lugar: "Caverna", rig: true, biomas: ["Cavernas (todos)"], especial: "Reflete flechas e explode em estilhaços (3 de dano) ao morrer.", drops: "Ametista (2–4), Estilhaço Arcano (35%)" },
  { id: "mimic", nome: "Mimic", tipo: "Hostil", hp: 40, dano: 6, hora: "Qualquer", lugar: "Caverna", rig: false, biomas: ["Cavernas (todos)"], especial: "Disfarçado de baú; acorda quando alguém abre ou bate.", drops: "Ouro (1–3), Fragmento de Filactério (40%), Esmeraldas (1–4)" },
  { id: "gargula", nome: "Gárgula de Vigia", tipo: "Hostil", hp: 30, dano: 5, hora: "Qualquer", lugar: "Superfície", rig: true, biomas: ["terras_das_criptas", "picos_anoes", "Colinas"], especial: "Vira estátua invulnerável sob o céu durante o dia.", drops: "Pedregulho, Fragmento de Filactério (25%), Estilhaço Arcano (30%)" },
  { id: "duende_ladrao", nome: "Duende Ladrão", tipo: "Hostil", hp: 10, dano: 1, hora: "Noite", lugar: "Superfície", rig: false, biomas: ["pantano_goblin", "Pântano", "Taiga", "Florestas"], especial: "Muito rápido; rouba 1 item do inventário e foge (devolve ao morrer).", drops: "Pepitas de Ouro (1–4)" },
  { id: "grifo", nome: "Grifo", tipo: "Montaria", hp: 40, dano: 0, hora: "Dia", lugar: "Superfície", rig: true, biomas: ["picos_anoes", "Picos", "Colinas", "Prado"], especial: "Montaria VOADORA! Doma com Bacalhau Cru. Sem dano de queda.", drops: "Pena de Grifo (1–3)" },
  { id: "lobo_gigante", nome: "Lobo Gigante", tipo: "Montaria", hp: 34, dano: 0, hora: "Noite", lugar: "Superfície", rig: false, biomas: ["terras_das_criptas", "Taigas", "Bosque"], especial: "Doma com Osso. Uiva durante a noite.", drops: "Couro, Osso" },
  { id: "ent_guardiao", nome: "Ent Guardião", tipo: "Neutro", hp: 80, dano: 10, hora: "Qualquer", lugar: "Superfície", rig: false, biomas: ["bosque_prateado", "Florestas Antigas"], especial: "Ataca quem derrubar árvores num raio de 20 blocos.", drops: "Casca de Ent (1–2), Muda de Carvalho" },
  { id: "rei_lich", nome: "Rei Lich", tipo: "Chefe", hp: 420, dano: 9, hora: "Noite", lugar: "Ritual", rig: false, biomas: ["terras_das_criptas"], especial: "Invocação: clique com 4 Fragmentos de Filactério em Areia/Terra das Almas à noite nas Terras das Criptas. Teleporta, invoca esqueletos e usa feitiços.", drops: "Coroa do Rei Lich (Troféu Tier III), Essência Arcana (4–8), Diamantes (2–5)" },
  { id: "raposa_espiritual", nome: "Raposa Espiritual", tipo: "Passivo", hp: 14, dano: 0, hora: "Noite", lugar: "Superfície", rig: true, biomas: ["bosque_prateado", "Taiga Nevada"], especial: "Brilha no escuro e foge rapidamente.", drops: "Essência Arcana (35%)" },
  { id: "tigre_dente_sabre", nome: "Tigre-dente-de-sabre", tipo: "Montaria", hp: 30, dano: 0, hora: "Qualquer", lugar: "Superfície", rig: true, biomas: ["Selvas", "Savana"], especial: "Montaria veloz (0,36). Doma com Bife Cru.", drops: "Couro, Osso" },
  { id: "cabra_montes", nome: "Cabra-Montês Blindada", tipo: "Montaria", hp: 26, dano: 0, hora: "Qualquer", lugar: "Superfície", rig: true, biomas: ["picos_anoes", "Picos", "Prado"], especial: "Doma com Trigo. Sobe degraus de 1,5+ bloco e salta alto.", drops: "Carneiro, Pepitas de Ferro" },
  { id: "coruja_neves", nome: "Coruja das Neves", tipo: "Passivo", hp: 8, dano: 0, hora: "Noite", lugar: "Ar", rig: true, biomas: ["Taigas", "Planícies Nevadas"], especial: "Ave noturna voadora.", drops: "Penas" },
  { id: "fenix_filhote", nome: "Fênix Filhote", tipo: "Passivo", hp: 12, dano: 0, hora: "Dia", lugar: "Ar", rig: true, biomas: ["ermos_cinzentos", "Badlands", "Savana"], especial: "Voa, brilha e tem 30% de chance de renascer das cinzas ao morrer.", drops: "Pena de Fênix" },
  { id: "sapo_boi", nome: "Sapo-Boi", tipo: "Passivo", hp: 18, dano: 0, hora: "Qualquer", lugar: "Superfície", rig: true, biomas: ["pantano_goblin", "Pântanos"], especial: "Anfíbio gigante dos pântanos.", drops: "Bola de Slime (1–2)" },
  { id: "escaravelho", nome: "Escaravelho de Areia", tipo: "Hostil", hp: 10, dano: 3, hora: "Qualquer", lugar: "Superfície", rig: true, biomas: ["ermos_cinzentos", "Deserto", "Badlands"], especial: "Inseto agressivo das areias e badlands.", drops: "Pepitas de Ouro, Estilhaço Arcano (20%)" },
  { id: "salamandra_lava", nome: "Salamandra de Lava", tipo: "Montaria", hp: 32, dano: 0, hora: "Qualquer", lugar: "Superfície", rig: true, biomas: ["ermos_cinzentos", "Badlands"], especial: "Doma com Creme de Magma. Imune a fogo e sobe blocos altos.", drops: "Creme de Magma (1–2)" },
  { id: "colosso_bronze", nome: "Colosso de Bronze", tipo: "Chefe", hp: 500, dano: 16, hora: "Qualquer", lugar: "Superfície", rig: true, biomas: ["picos_anoes"], especial: "Spawn natural raro nos Picos Anões. Persegue a 24 blocos e desfere pisão em área (6 dano + arremesso em 6 blocos).", drops: "Coração de Bronze (Troféu Tier III), Blocos de Cobre (4–8), Diamantes (2–4)" },
  { id: "cavaleiro_sem_cabeca", nome: "Cavaleiro Sem Cabeça", tipo: "Chefe", hp: 60, dano: 8, hora: "Noite", lugar: "Superfície", rig: true, biomas: ["Qualquer bioma à noite"], especial: "Mini-chefe noturno errante.", drops: "Barras de Ferro (2–5), Fragmento de Filactério (50%)" },
  { id: "espectro", nome: "Espectro", tipo: "Hostil", hp: 24, dano: 5, hora: "Noite", lugar: "Ar", rig: true, biomas: ["terras_das_criptas", "Floresta Escura"], especial: "Flutua e atravessa paredes.", drops: "Membrana de Phantom, Essência Arcana (25%)" },
  { id: "verme_escavador", nome: "Verme Escavador", tipo: "Hostil", hp: 40, dano: 7, hora: "Qualquer", lugar: "Superfície", rig: true, biomas: ["Deserto"], especial: "Predador subterrâneo dos desertos.", drops: "Areia, Estilhaço Arcano (50%)" }
];

window.REINOS_RECIPES = [
  // Magias
  { cat: "Magia", nome: "Varinha de Faíscas", custo: "12 mana · 0,6 s", receita: "1 Pó de Blaze + 2 Gravetos", efeito: "Raio de fogo (22 blocos), causa 4 de dano e incendeia o alvo." },
  { cat: "Magia", nome: "Varinha de Brisa", custo: "18 mana · 2,5 s", receita: "1 Pena de Grifo + 2 Gravetos", efeito: "Impulsiona o jogador (sem queda por 5 s) e empurra inimigos a 5 blocos." },
  { cat: "Magia", nome: "Cajado Glacial", custo: "30 mana · 6 s", receita: "1 Estilhaço Arcano + 2 Gelo Compactado", efeito: "Raio de gelo (24 blocos): 3 dano + Lentidão III (4 s) + congela em raio 3." },
  { cat: "Magia", nome: "Cajado de Cura Natural", custo: "40 mana · 15 s", receita: "1 Essência Arcana + 2 Casca de Ent", efeito: "Cura 6 HP em si e 4 HP em jogadores a até 6 blocos." },
  { cat: "Magia", nome: "Grimório de Teleporte", custo: "35 mana · 8 s", receita: "8 Pérolas do Ender em volta de 1 Livro", efeito: "Teleporta para o bloco mirado (alcance até 24 blocos)." },
  // Armas Mundo
  { cat: "Armas Mundo", nome: "Adaga", custo: "4,5 dano · 2,6 vel.", receita: "2 Ferros + 1 Graveto (diagonal)", efeito: "Alcance 2,6 blocos; dano dobrado ao atacar pelas costas." },
  { cat: "Armas Mundo", nome: "Alabarda", custo: "7,5 dano · 0,9 vel.", receita: "3 Ferros + 2 Gravetos", efeito: "Alcance estendido de 4,5 blocos." },
  { cat: "Armas Mundo", nome: "Martelo de Guerra", custo: "10 dano · 0,7 vel.", receita: "5 Blocos de Ferro + 2 Gravetos", efeito: "Golpe carregado aplica Lentidão IV (2 s), Náusea (3 s) e quebra escudo por 5 s." },
  { cat: "Armas Mundo", nome: "Foice", custo: "6,5 dano · 1,0 vel.", receita: "2 Ferros + 2 Gravetos", efeito: "Golpe em arco causa 60% do dano em alvos a até 2,5 blocos." },
  // Sol e Hidratação
  { cat: "Sol & Água", nome: "Capuz das Sombras", custo: "Proteção solar total", receita: "5 Couros + 1 Membrana de Phantom", efeito: "Protege totalmente Vampiro, Morto-vivo e Elfo Sombrio da luz solar." },
  { cat: "Sol & Água", nome: "Sombrinha Mágica", custo: "Mão secundária", receita: "3 Lãs Pretas + 2 Gravetos", efeito: "Proteção solar total enquanto segurada; ocupa o slot do escudo e bloqueia arco/tridente." },
  { cat: "Sol & Água", nome: "Ataduras de Múmia (×2)", custo: "Exclusivo Múmia · 20 min", receita: "5 Papéis + 4 Linhas", efeito: "Concede proteção solar total por 20 minutos." },
  { cat: "Sol & Água", nome: "Pó de Fada (×4)", custo: "Exclusivo Fada", receita: "2 Pó de Pedra Luminosa + 1 Pétalas Rosas + 1 Açúcar", efeito: "Ingrediente exclusivo das Fadas para fabricar Elixires de Filtro Solar." },
  { cat: "Sol & Água", nome: "Elixir de Filtro Solar", custo: "6 min (Forte: 20 min)", receita: "1 Flor de Lua + 2 Pós de Fada + Frasco (+1 Cinzas de Vampiro p/ Forte)", efeito: "Imunidade temporária ao sol para qualquer raça sensível." },
  { cat: "Sol & Água", nome: "Cantil das Marés", custo: "3 goles (+50% cada)", receita: "1 Membrana de Phantom + 3 Fragmentos de Prismarinho + Frasco", efeito: "Hidrata Tritões em terra firme; recarrega em rios ou oceanos." },
  { cat: "Sol & Água", nome: "Peitoral de Escamas de Tritão", custo: "Passivo contínuo", receita: "6 Fragmentos + 1 Cristal de Prismarinho + 1 Escama de Tartaruga", efeito: "Reduz pela metade a velocidade de desidratação do Tritão fora d'água." },
  { cat: "Sol & Água", nome: "Poção de Pele Anfíbia", custo: "8 minutos", receita: "1 Alga + 2 Cristais de Prismarinho + Frasco + Baiacu", efeito: "Trava a hidratação do Tritão em 100% por 8 minutos." },
  // Comida & Plantas
  { cat: "Culinária", nome: "Ensopado de Javali", custo: "+10 fome · 12 sat.", receita: "Carne de Javali + Tomate + Cenoura + Tigela", efeito: "Concede Força I (120 s) + Regeneração I (30 s)." },
  { cat: "Culinária", nome: "Torta de Frutas Silvestres", custo: "+8 fome · 6 sat.", receita: "2 Uvas + Açúcar + Ovo", efeito: "Concede Pressa I (180 s) + Velocidade I (180 s)." },
  { cat: "Culinária", nome: "Vinho Élfico", custo: "+2 fome · 2 sat.", receita: "3 Uvas + Frasco de Vidro", efeito: "Concede Resistência I (120 s) + Tontura (6 s)." },
  { cat: "Culinária", nome: "Pão de Milho", custo: "+6 fome · 7 sat.", receita: "3 Milhos", efeito: "Alimento prático feito de plantações perenes (sementes caem 4% do mato)." },
  // Móveis & Runas
  { cat: "Móveis & Runas", nome: "Cadeira / Banco de Taverna", custo: "Sentável", receita: "4 Tábuas Carvalho + 2 Gravetos (ou 3 Pinheiro + 2 Gravetos)", efeito: "Clique direito coloca ou senta; clique esquerdo desmonta." },
  { cat: "Móveis & Runas", nome: "Mesa & Barril de Taverna", custo: "Decoração", receita: "Mesa: 3 Tábuas + 4 Gravetos · Barril: 2 Pepitas Ferro + 2 Tábuas + 1 Barril", efeito: "Mobiliário temático medieval para tavernas e casas." },
  { cat: "Móveis & Runas", nome: "Lustre de Velas & Cristais", custo: "Luz 12 a 15", receita: "Lustre (luz 15): 1 Corrente + 3 Tochas + 3 Pepitas · Cristais (luz 12): 4 Ametistas + Corante", efeito: "Iluminação decorativa para salões e tetos. Flor de Lua (luz 9): Pó Luminoso + Lírio." },
  { cat: "Móveis & Runas", nome: "Runa de Impulso", custo: "Luz 6 · Pisável", receita: "2 Estilhaços Arcanos + Açúcar + 3 Andesito Polido", efeito: "Concede Velocidade III por 4 s ao pisar." },
  { cat: "Móveis & Runas", nome: "Runa de Salto", custo: "Luz 6 · Pisável", receita: "2 Estilhaços Arcanos + Slime + 3 Andesito Polido", efeito: "Concede Super Salto IV por 2 s ao pisar." },
  // 8 Blocos Novos
  { cat: "Blocos (×8)", nome: "Mármore Élfico", custo: "8 blocos", receita: "8 Calcitas em volta de 1 Pepita de Ferro", efeito: "Bloco ornamental claro de arquitetura élfica." },
  { cat: "Blocos (×8)", nome: "Pedra Rúnica Anã", custo: "8 blocos", receita: "8 Tijolos de Ardósia em volta de 1 Estilhaço Arcano", efeito: "Alvenaria rúnica para salões e forjas anãs." },
  { cat: "Blocos (×8)", nome: "Coral Luminoso", custo: "8 blocos · Brilha", receita: "8 Corais Cérebro em volta de 1 Pó de Pedra Luminosa", efeito: "Iluminação subaquática para cidades atlantes." },
  { cat: "Blocos (×8)", nome: "Basalto Dracônico", custo: "8 blocos", receita: "8 Basaltos Polidos em volta de 1 Creme de Magma", efeito: "Pedra vulcânica escura com veios de brasa." },
  { cat: "Blocos (×8)", nome: "Pedra de Cripta", custo: "8 blocos", receita: "8 Tijolos de Pedra em volta de 1 Areia das Almas", efeito: "Pedra funerária envelhecida para criptas." },
  { cat: "Blocos (×8)", nome: "Chapéu de Cogumelo Azul", custo: "8 blocos · Brilha", receita: "8 Blocos Cogumelo Marrom em volta de 1 Lápis-Lazúli", efeito: "Cogumelo bioluminescente de florestas mágicas." },
  { cat: "Blocos (×8)", nome: "Caule de Cogumelo Gigante", custo: "8 blocos", receita: "8 Caules de Cogumelo em volta de 1 Farinha de Osso", efeito: "Estruturas orgânicas para vilas feéricas e pântanos." },
  { cat: "Blocos (×8)", nome: "Cristal Bruto", custo: "8 blocos · Brilha", receita: "8 Blocos de Ametista em volta de 1 Corante Azul-Claro", efeito: "Cristais luminescentes para cavernas sombrias." }
];

window.REINOS_COMMANDS = [
  // Origem & Progressão
  { cat: "Origem & Classe", cmd: "/origem", desc: "Abre o Salão das Origens (raça, aparência e classe)." },
  { cat: "Origem & Classe", cmd: "/origem classe", desc: "Troca sua classe jogável (recarga de 3 dias reais; mantém talentos salvos)." },
  { cat: "Origem & Classe", cmd: "/origem skin propria", desc: "Alterna para a sua skin pessoal (/origem skin raca volta para a da raça)." },
  { cat: "Origem & Classe", cmd: "/habilidades", desc: "Exibe as 3 habilidades da classe e seus atalhos. Na progressão da integração, já estão disponíveis desde o início." },
  { cat: "Origem & Classe", cmd: "/poder", desc: "Ativa seu poder racial (ou agachar + clique esquerdo no ar). /poder info consulta; Vampiro usa /poder morcego." },
  { cat: "Origem & Classe", cmd: "/arma", desc: "Mostra os 3 tiers da arma racial. Use /arma melhorar (segurando) ou /arma recuperar." },
  { cat: "Origem & Classe", cmd: "/nivel", desc: "Mostra nível pessoal (1–20), XP acumulada, XP descansada e pontos de talento." },
  { cat: "Origem & Classe", cmd: "/talentos", desc: "Menu de talentos: treinar (ritmo/alcance/controle), prova, especializar e redefinir." },
  { cat: "Origem & Classe", cmd: "/missoes", desc: "Abre o livro pessoal 'Crônicas de REINOS' (26 missões sem prazo diário)." },
  { cat: "Origem & Classe", cmd: "/titulo [nome|nenhum]", desc: "Escolhe o título exibido ao lado do seu nome no chat." },
  // Reino
  { cat: "Reino & Obras", cmd: "/reino fundar <nome>", desc: "Funda seu reino no local atual (entre 400 e 1.500 blocos do spawn; 1 reino por raça)." },
  { cat: "Reino & Obras", cmd: "/reino info", desc: "Painel completo de estoque, produção, cidadãos, tesouro e lealdade." },
  { cat: "Reino & Obras", cmd: "/reino requisitos", desc: "Examina automaticamente suas construções, estoque e missão para evoluir." },
  { cat: "Reino & Obras", cmd: "/reino evoluir", desc: "Solicita a ampliação: construções, objetivo da etapa, população/lealdade, materiais e obra dos cidadãos. Sem dias fixos de espera." },
  { cat: "Reino & Obras", cmd: "/reino obra <estradas|luzes|palicada|fazenda|parar>", desc: "Aciona os trabalhadores para construir infraestrutura sem quebrar blocos dos jogadores." },
  { cat: "Reino & Obras", cmd: "/reino molde <canto1|canto2|salvar|construir|lista>", desc: "Salva uma construção sua (até 21×32×21) para trabalhadores replicarem." },
  { cat: "Reino & Obras", cmd: "/reino ajudantes <bau|ligar|desligar>", desc: "Trabalhadores entregam 32 tábuas e 32 pedregulhos/min no baú + Pressa I no território." },
  { cat: "Reino & Obras", cmd: "/reino cultivo", desc: "Marca cultivo marinho de algas 9×9 para fazendeiros e coletores Tritões." },
  { cat: "Reino & Obras", cmd: "/reino pedreira", desc: "Marca a área 7×7×12 onde os Mineradores (nível 3+) podem escavar." },
  { cat: "Reino & Obras", cmd: "/reino casa", desc: "Teleporta para o centro do seu reino após 5 s parado (recarga 5 min)." },
  { cat: "Reino & Obras", cmd: "/reino painel", desc: "Liga ou desliga o placar lateral na tela." },
  { cat: "Reino & Obras", cmd: "/reino ranking [nivel|populacao|riqueza]", desc: "Exibe o ranking geral dos reinos do servidor." },
  { cat: "Reino & Obras", cmd: "/reino convidar <jogador>", desc: "Convida alguém para o reino (/reino entrar <reino> confirmar muda a raça para a do reino)." },
  { cat: "Reino & Obras", cmd: "/reino pedidos", desc: "Lista os pedidos diários dos cidadãos (até 3 por dia do jogo, dão coroas e lealdade)." },
  { cat: "Reino & Obras", cmd: "/reino festa", desc: "Promove uma festa para elevar a lealdade do povo." },
  { cat: "Reino & Obras", cmd: "/reino impostos <0,5 a 2,0>", desc: "Ajusta a taxa de impostos do reino (impacta receita e humor do povo)." },
  { cat: "Reino & Obras", cmd: "/reino cronica [reino]", desc: "Gera o livro escrito com toda a história registrada do reino." },
  // Diplomacia & Intrigas
  { cat: "Diplomacia & Guerra", cmd: "/diplomacia lista", desc: "Mostra relações, reputação e tratados com todos os reinos." },
  { cat: "Diplomacia & Guerra", cmd: "/diplomacia aliar|guerra|paz <reino>", desc: "Propõe aliança, declara guerra (libera PvP e Bússola de Guerra) ou negocia paz (3 dias de trégua)." },
  { cat: "Diplomacia & Guerra", cmd: "/reino bussola", desc: "Recupera a Bússola de Guerra enquanto houver guerra ativa (some automaticamente com a paz)." },
  { cat: "Diplomacia & Guerra", cmd: "/diplomacia missao <reino> [cumprir]", desc: "Aceita ou entrega encomenda de um reino NPC (+1,5× coroas e +15 reputação)." },
  { cat: "Diplomacia & Guerra", cmd: "/espiao enviar <reino>", desc: "Envia espião (100 coroas; 50 para Ladino/Assassino) para roubar, sabotar, vazar coords ou incitar." },
  { cat: "Diplomacia & Guerra", cmd: "/reino investigar", desc: "Contrainformação (20×nível coroas) para descobrir espiões infiltrados." },
  { cat: "Diplomacia & Guerra", cmd: "/reino espiao <prender|expulsar|executar|duplo>", desc: "Decide o destino de um espião capturado (agente duplo envia informações falsas!)." },
  { cat: "Diplomacia & Guerra", cmd: "/casar <pedir|aceitar|nobre|herdeiro|intrigas|info>", desc: "Casamentos políticos, alianças, herdeiros (regentes) e intrigas opcionais." },
  // Economia & Social
  { cat: "Economia & Social", cmd: "/coroas [pagar <jogador> <valor>]", desc: "Consulta seu saldo pessoal ou transfere coroas." },
  { cat: "Economia & Social", cmd: "/mercado [vender <preço>|minhas]", desc: "Mercado entre jogadores (até 10 ofertas, 7 dias, taxa 5% vai pro tesouro do reino)." },
  { cat: "Economia & Social", cmd: "/recompensa <jogador> <valor>", desc: "Coloca coroas pela cabeça de um jogador (mínimo 50 coroas). /recompensa lista." },
  { cat: "Economia & Social", cmd: "/perfil [jogador|top <pvp|monstros|tempo|vendas>]", desc: "Estatísticas pessoais e rankings do servidor." },
  { cat: "Economia & Social", cmd: "/carta <jogador> <mensagem>", desc: "Envia correio mesmo se o jogador estiver offline (/cartas lê)." },
  { cat: "Economia & Social", cmd: "/rc [mensagem] · /ac [mensagem]", desc: "Chat exclusivo do reino (/rc) ou com reinos aliados (/ac)." },
  { cat: "Economia & Social", cmd: "/cartas [limpar]", desc: "Lê as cartas recebidas ou limpa sua caixa de entrada. Referência confirmada na main." },
  // REINOS Mundo
  { cat: "REINOS Mundo", cmd: "/spawn", desc: "Volta para a praça protegida do spawn após 5 s parado." },
  { cat: "REINOS Mundo", cmd: "/mundo guia", desc: "Resumo rápido no chat de biomas, criaturas, montarias, magia, plantas e Rei Lich." },
  { cat: "REINOS Mundo", cmd: "/mundo livro", desc: "Entrega outra cópia do livro 'Guia do REINOS' (na branch claude/mundo)." },
  { cat: "REINOS Mundo", cmd: "/mundo mana", desc: "Consulta sua mana atual (máx. 100, regenera 2,5/s)." },
  { cat: "REINOS Mundo", cmd: "/mundo pack", desc: "Reenvia o resource pack do REINOS Mundo caso alguma textura não carregue." },
  { cat: "REINOS Mundo", cmd: "/mundo spawn", desc: "Mostra sua distância até o spawn (útil para checar a faixa 400–1.500 blocos)." }
];
