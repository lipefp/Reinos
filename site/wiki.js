/* ==========================================================================
   REINOS WIKI — Interatividade, Canvas Neon, 3D Tilt e Dados 0.5.0
   ========================================================================== */
(() => {
  // ---------------- 1. Spotlight & 3D Tilt nos cards Glass ----------------
  function attachGlassFX(root = document) {
    root.querySelectorAll('.glass').forEach(el => {
      if (el.dataset.fx) return;
      el.dataset.fx = '1';
      el.addEventListener('mousemove', e => {
        const r = el.getBoundingClientRect();
        const x = e.clientX - r.left, y = e.clientY - r.top;
        el.style.setProperty('--mx', `${x}px`);
        el.style.setProperty('--my', `${y}px`);
        if (el.classList.contains('tilt')) {
          const rx = ((y / r.height) - 0.5) * -7;
          const ry = ((x / r.width) - 0.5) * 7;
          el.style.transform = `perspective(900px) rotateX(${rx}deg) rotateY(${ry}deg) translateY(-4px)`;
        }
      });
      el.addEventListener('mouseleave', () => {
        if (el.classList.contains('tilt')) el.style.transform = '';
      });
    });
  }

  // ---------------- 3. Dados atualizados da v0.5.0 (4 Estágios) ----------------
  const ARMAS_4_ESTAGIOS = {
    humano:      { nome: 'Espada Longa do Legado',       dano: [5.0, 7.0, 9.0, 11.0],  tipo: 'Físico · 1,6–1,8/s' },
    anao:        { nome: 'Picareta-Martelo da Forja',    dano: [6.0, 8.5, 11.0, 14.0], tipo: 'Físico · Minera 3x3 (IV)' },
    gnomo:       { nome: 'Cetro Telúrico',               dano: [4.5, 6.5, 8.5, 11.0],  tipo: 'Mágico · 12–20 blocos + Carga' },
    elfo:        { nome: 'Arco da Madeira Viva',         dano: [5.0, 7.5, 10.0, 12.0], tipo: 'Arco · Infinito + Rajada (IV)' },
    'elfo-sombrio': { nome: 'Adaga do Crepúsculo',       dano: [4.0, 5.5, 7.5, 9.5],   tipo: 'Físico · Crítico nas costas' },
    goblin:      { nome: 'Faca do Trapaceiro',           dano: [4.0, 5.5, 7.5, 9.5],   tipo: 'Físico · Rápida + Veneno' },
    orc:         { nome: 'Machado de Guerra do Clã',     dano: [6.5, 9.0, 12.0, 15.5], tipo: 'Físico · Quebra Escudos' },
    gigante:     { nome: 'Clava dos Antigos',            dano: [7.0, 10.0, 13.5, 17.0],tipo: 'Físico · +0,5 Alcance + Onda' },
    draconiano:  { nome: 'Cimitarra da Brasa Ancestral', dano: [5.0, 7.5, 10.0, 13.0], tipo: 'Físico · Fogo + Calor' },
    'morto-vivo':{ nome: 'Foice das Criptas',            dano: [5.0, 7.5, 10.0, 13.0], tipo: 'Físico · Cura + Esqueleto' },
    tritao:      { nome: 'Tridente das Marés',           dano: [5.0, 7.5, 10.0, 13.0], tipo: 'Arremesso · Visão Noturna na água' },
    licantropo:  { nome: 'Garra da Lua',                 dano: [4.5, 6.0, 8.0, 10.0],  tipo: 'Físico · Bônus à noite' },
    fada:        { nome: 'Varinha do Pólen Estelar',     dano: [4.5, 6.5, 9.0, 12.0],  tipo: 'Mágico · Cura aliados (III+)' },
    vampiro:     { nome: 'Presas Sanguinárias',          dano: [5.0, 7.0, 9.5, 12.0],  tipo: 'Físico · Roubo de vida' },
    mumia:       { nome: 'Khopesh dos Selos Antigos',    dano: [5.0, 7.5, 10.0, 13.5], tipo: 'Físico · Maldição + Areia' },
    saci:        { nome: 'Bastão de Taquara',            dano: [4.5, 6.0, 8.0, 10.0],  tipo: 'Físico · Dano no salto + Vento' },
    anansi:      { nome: 'Agulha do Tecelão',            dano: [4.0, 5.5, 7.5, 9.5],   tipo: 'Físico · Lentidão + Veneno' },
    kitsune:     { nome: 'Leque das Chamas de Raposa',   dano: [4.5, 6.5, 8.5, 11.0],  tipo: 'Mágico · 14–24 blocos' },
    valhalla:    { nome: 'Lança do Salão Dourado',       dano: [5.5, 7.5, 10.0, 13.0], tipo: 'Físico · +1 Alcance + Aura' },
    arboreo:     { nome: 'Bastão de Seiva Viva',         dano: [5.0, 7.0, 9.5, 12.0],  tipo: 'Físico · Cura atrasada + Controle' }
  };

  const PERFIS = {
    humano: 'Versátil', anao: 'Tanque', gnomo: 'Mago', elfo: 'Atirador',
    'elfo-sombrio': 'Assassino', goblin: 'Assassino', orc: 'Lutador', gigante: 'Tanque',
    draconiano: 'Lutador', 'morto-vivo': 'Tanque', tritao: 'Lutador', licantropo: 'Lutador',
    fada: 'Suporte', vampiro: 'Lutador', mumia: 'Tanque', saci: 'Escaramuçador',
    anansi: 'Controlador', kitsune: 'Mago', valhalla: 'Tanque', arboreo: 'Tanque'
  };

  const ART_FILES = {
    humano: '01-humano.png', anao: '02-anao.png', gnomo: '03-gnomo.png', elfo: '04-elfo.png',
    'elfo-sombrio': '05-elfo-sombrio.png', goblin: '06-goblin.png', orc: '07-orc.png', gigante: '08-gigante.png',
    draconiano: '09-draconiano.png', 'morto-vivo': '10-morto-vivo.png', tritao: '11-tritao.png', licantropo: '12-licantropo.png',
    fada: '13-fada.png', vampiro: '14-vampiro.png', mumia: '15-mumia.png', saci: '16-saci.png',
    anansi: '17-anansi.png', kitsune: '18-kitsune.png', valhalla: '19-valhalla.png', arboreo: '20-arboreo.png'
  };

  const SKIN_FILES = {
    humano: '01_humano.png', anao: '02_anao.png', gnomo: '03_gnomo.png', elfo: '04_elfo.png',
    'elfo-sombrio': '05_elfo-sombrio.png', goblin: '06_goblin.png', orc: '07_orc.png', gigante: '08_gigante.png',
    draconiano: '09_draconiano.png', 'morto-vivo': '10_morto-vivo.png', tritao: '11_tritao.png', licantropo: '12_licantropo.png',
    fada: '13_fada.png', vampiro: '14_vampiro.png', mumia: '15_mumia.png', saci: '16_saci.png',
    anansi: '17_anansi.png', kitsune: '18_kitsune.png', valhalla: '19_valhalla.png', arboreo: '20_arboreo.png'
  };

  const RECEITAS_4 = [
    'Gratuita ao escolher sua origem (Soulbound — nunca dropa!)',
    'Reino Nível 2 (Vila) · 16 Lingotes de Ferro + 8 Lingotes de Ouro',
    'Reino Nível 3 (Cidade) · 24 Diamantes + 16 Lingotes de Ouro',
    'Reino Nível 5 (Reino) · 4 Lingotes de Netherite + 16 Diamantes + 1 Troféu de Chefe'
  ];

  const CLASSES_16 = [
    { nome: 'Guerreiro', papel: 'Linha de frente', habs: ['Investida', 'Grito provocador', 'Escudo de ferro'] },
    { nome: 'Berserker', papel: 'Dano bruto', habs: ['Fúria', 'Giro com machado', 'Salto esmagador'] },
    { nome: 'Paladino', papel: 'Tanque e cura', habs: ['Escudo sagrado', 'Aura protetora', 'Golpe contra mortos-vivos'] },
    { nome: 'Cavaleiro', papel: 'Combate montado', habs: ['Carga', 'Chamar o cavalo', 'Pisoteio'] },
    { nome: 'Arqueiro', papel: 'Dano à distância', habs: ['Chuva de flechas', 'Flecha perfurante', 'Salto para trás'] },
    { nome: 'Caçador', papel: 'Pets e rastreio', habs: ['Lobos de companhia', 'Armadilha', 'Marcar o inimigo'] },
    { nome: 'Ladino', papel: 'Furtivo', habs: ['Invisibilidade curta', 'Golpe nas costas', 'Arrombar'] },
    { nome: 'Assassino', papel: 'Eliminação', habs: ['Veneno na arma', 'Teleporte atrás do alvo', 'Execução'] },
    { nome: 'Mago', papel: 'Controle de área', habs: ['Bola de fogo', 'Raízes', 'Teleporte curto'] },
    { nome: 'Necromante', papel: 'Invocação', habs: ['Erguer esqueletos', 'Roubar vida', 'Servo dos caídos'] },
    { nome: 'Druida', papel: 'Natureza', habs: ['Abelhas e lobo aliados', 'Cura em área', 'Crescimento das plantas'] },
    { nome: 'Xamã', papel: 'Totens', habs: ['Totem de cura', 'Totem de dano', 'Totem de velocidade'] },
    { nome: 'Clérigo', papel: 'Suporte', habs: ['Cura', 'Bênção de resistência', 'Sopro de vida'] },
    { nome: 'Bardo', papel: 'Buffs do grupo', habs: ['Canção da pressa', 'Canção da força', 'Canção da regeneração'] },
    { nome: 'Alquimista', papel: 'Poções', habs: ['Poção explosiva', 'Névoa de cura', 'Poção exclusiva'] },
    { nome: 'Engenheiro', papel: 'Cerco e defesa', habs: ['Torreta', 'Armadilha', 'Catapulta'] }
  ];

  const COMANDOS = [
    { cmd: '/origem', desc: 'Abre o Salão das Origens (20 raças, skins — incluindo Fada Negra — e 16 classes).' },
    { cmd: '/origem classe', desc: 'Troca de classe (cooldown padrão de 3 dias).' },
    { cmd: '/origem skin propria', desc: 'Alterna entre a sua skin pessoal e a da raça (/origem skin raca).' },
    { cmd: '/arma', desc: 'Mostra os 4 estágios da sua arma racial Soulbound.' },
    { cmd: '/arma melhorar', desc: 'Evolui sua arma racial (segurando-a na mão) até o Estágio 4.' },
    { cmd: '/poder', desc: 'Ativa o poder da sua raça (ou use Agachar + Clique Esquerdo no ar).' },
    { cmd: '/poder morcego', desc: 'Vampiro: alterna a Forma de Morcego (ou use pulo duplo Espaço 2×).' },
    { cmd: '/habilidades', desc: 'Lista as 3 habilidades da sua classe e seus atalhos (Shift+Dir ignora blocos).' },
    { cmd: '/missoes', desc: 'Abre o livro pessoal de missões e progresso de aventura.' },
    { cmd: '/nivel', desc: 'Mostra nível pessoal, XP descansada e pontos livres da Árvore de Habilidades.' },
    { cmd: '/talentos', desc: 'Abre a Árvore de Habilidades completa (4 ramos: Raça, Classe, Combate e Império — 212 nós + Keystones).' },
    { cmd: '/talentos raca', desc: 'Abre direto o ramo exclusivo da sua Raça (também aceita classe, combate, imperio ou classicos).' },
    { cmd: '/estacao', desc: 'Mostra a Estação do Ano atual (Primavera, Verão, Outono ou Inverno) e seus efeitos.' },
    { cmd: '/posto', desc: 'Lista os Postos Avançados neutros disputáveis (Minas Ricas e Bandeiras de Domínio).' },
    { cmd: '/monumentos', desc: 'Abre o painel de Monumentos da Vila (Quartel, Biblioteca, Grande Mercado e Santuário).' },
    { cmd: '/chefe', desc: 'Mostra Chefes Mundiais ativos, coordenadas e como montar o Altar de Invocação.' },
    { cmd: '/runas', desc: 'Abre o guia das 6 Pedras Rúnicas forjáveis na Bigorna (Vampirismo, Colheita 3×3, Ímã, etc.).' },
    { cmd: '/contrato', desc: 'Mostra o Contrato Semanal entre Reinos, ranking e o atual ★ Reino Campeão.' },
    { cmd: '/torneio abrir', desc: 'Abre inscrições de 60s para um Torneio de Duelos mata-mata seguro no Spawn (/torneio entrar).' },
    { cmd: '/masmorra', desc: 'Abre ou entra em Masmorras Co-op (1–5 jogadores, 4 ondas + Chefe, sem perder itens).' },
    { cmd: '/reliquias', desc: 'Mostra as 4 Relíquias Únicas 1-de-1 do servidor, seus portadores e região aproximada.' },
    { cmd: '/profissoes', desc: 'Abre suas profissões pessoais (Ferreiro, Pescador, Alquimista e Fazendeiro) e chance de forja Lendária.' },
    { cmd: '/rotas propor <reino>', desc: 'Propõe uma Rota Comercial de caravanas entre reinos (/rotas aceitar para inaugurar).' },
    { cmd: '/bestiario', desc: 'Abre o Bestiário do Aventureiro (+5% dano por maestria e +1 ponto bônus em /talentos a cada 5!).' },
    { cmd: '/feira', desc: 'Abre a loja do Mercador Viajante da Feira Itinerante no Spawn quando ativa.' },
    { cmd: '/festival', desc: '(Rei) Dá um Festival de 15 min na vila (150 coroas: buffs para visitantes e +25% felicidade).' },
    { cmd: '/casar tp', desc: 'Teleporta até o seu cônjuge (use /casar alianca para forjar sua Aliança de Casamento).' },
    { cmd: '/pet', desc: 'Adota e chama o Mascote Exclusivo da sua raça (20 mascotes únicos!) + /pet mochila (9–18 slots).' },
    { cmd: '/tesouro comprar', desc: 'Compra um Mapa do Tesouro Lacrado (120 coroas) para achar Baús Ancestrais enterrados.' },
    { cmd: '/lojabau <preco> [qtd]', desc: 'Transforma o Baú/Barril mirado numa barraca física com vitrine 3D giratória!' },
    { cmd: '/senado', desc: 'Abre o Senado dos Reis para consultar e votar na Lei Global do servidor.' },
    { cmd: '/cerco iniciar <reino>', desc: 'Inicia um Cerco Oficial de 15 min na fronteira de um reino inimigo em guerra.' },
    { cmd: '/pesca abrir', desc: 'Abre um Torneio de Pesca de 10 min com peixes raros por peso e prêmio em coroas + Runa.' },
    { cmd: '/reino fundar <nome>', desc: 'Funda seu reino (a 300+ blocos do Spawn) com 70 blocos de diâmetro inicial.' },
    { cmd: '/reino info', desc: 'Mostra estoque, produção, felicidade, cota, impostos, hortas e currais da vila.' },
    { cmd: '/reino expandir <blocos>', desc: 'Expande manualmente o raio do território (10 coroas/bloco, até 250 de raio).' },
    { cmd: '/reino cota [0-100]', desc: 'Abre o painel visual ou define % da produção que vai para a vila (afeta felicidade).' },
    { cmd: '/reino impostos [0,5-2,0]', desc: 'Abre o painel visual ou ajusta impostos em coroas pagos pelos cidadãos.' },
    { cmd: '/reino estoque [remover]', desc: 'Mire num Baú ou Barril da vila para definir o Baú de Estoque físico dos trabalhadores.' },
    { cmd: '/reino mercador', desc: 'Posiciona o Mercador da Vila exatamente onde você está (só soberano).' },
    { cmd: '/reino bairro [raio|limpar]', desc: 'Delimita a área onde os cidadãos podem morar (padrão 20 blocos).' },
    { cmd: '/reino casaprivada [raio|limpar]', desc: 'Marca sua casa como privada (/reino minhacasa): cidadãos não moram nem fazem horta ali.' },
    { cmd: '/reino eclipse [raio|modo|listar]', desc: 'Gerencia seus Obeliscos do Eclipse (Noite/Chuva local que protege do sol).' },
    { cmd: '/reino depositar', desc: 'Deposita recursos do inventário no estoque do reino (/reino retirar <cat> <qtd>).' },
    { cmd: '/reino tesouro', desc: 'Consulta, deposita ou retira coroas do tesouro do reino (impostos por hora).' },
    { cmd: '/reino requisitos', desc: 'Mostra construções (casas, oficinas, plantações), objetivos e progresso da ampliação.' },
    { cmd: '/reino evoluir', desc: 'Inicia/conclui a ampliação do reino com obra presencial dos cidadãos (sem espera por dias reais).' },
    { cmd: '/reino defesas [remover]', desc: 'Lista armadilhas e camuflagens do reino; remover devolve a armadilha mirado.' },
    { cmd: '/reino camuflagem remover', desc: 'Remove a camuflagem do bloco mirado sem alterar o bloco real nem seu conteúdo.' },
    { cmd: '/reino cultivo', desc: 'Marca um cultivo de algas 9×9 submerso para fazendeiros e coletores Tritões.' },
    { cmd: '/reino pedidos', desc: 'Pedidos diários de escambo dos cidadãos (itens + felicidade, sem coroas).' },
    { cmd: '/reino casa', desc: 'Teleporta ao centro do seu reino após 5s parado.' },
    { cmd: '/reino painel', desc: 'Liga ou desliga o placar lateral na tela.' },
    { cmd: '/reino ranking', desc: 'Mostra os maiores reinos em nível, população ou riqueza.' },
    { cmd: '/duelo <jogador>', desc: 'Desafia para um x1 amistoso (/x1) sem morte nem perda de itens.' },
    { cmd: '/perfil top duelos', desc: 'Mostra o ranking de vitórias em duelos (/perfil para suas estatísticas).' },
    { cmd: '/spawn', desc: 'Volta ao Spawn protegido (300 blocos de raio sem PvP/construção).' },
    { cmd: '/mundo guia', desc: 'Consulta biomas, criaturas, montarias e magias do REINOS Mundo (/mundo mana).' },
    { cmd: '/tpa <jogador>', desc: 'Pede para se teleportar até outro jogador (fora de combate).' },
    { cmd: '/tpaccept', desc: 'Aceita o pedido de teleporte (/tpdeny para recusar).' },
    { cmd: '/echest', desc: 'Abre o Baú do Fim portátil (fora de combate).' },
    { cmd: '/mercado', desc: 'Abre o mercado entre jogadores em coroas (/mercado vender <preço>).' },
    { cmd: '/coroas pagar <jogador> <valor>', desc: 'Transfere coroas para outro jogador (todo jogador começa com 300 coroas).' },
    { cmd: '/recompensa <jogador> <valor>', desc: 'Coloca coroas pela cabeça de outro jogador.' },
    { cmd: '/carta <jogador> <msg>', desc: 'Envia carta offline (/cartas para ler).' },
    { cmd: '/rc <msg>', desc: 'Chat exclusivo do seu reino (/ac para aliados).' },
    { cmd: '/diplomacia', desc: 'Abre o painel visual de Diplomacia (alianças, guerras, paz e propostas) — também /reino guerra e /reino aliados.' },
    { cmd: '/casar pedir <jogador>', desc: 'Casamento, herdeiros e dinastia.' },
    { cmd: '/pix', desc: 'Contribuição voluntária para apoiar o servidor (+ QR Code no Spawn).' }
  ];

  // ---------------- 4. Renderização das 20 Raças + Filtros + Modal ----------------
  const races = (window.REINOS_RACES || []).map(r => {
    const a4 = ARMAS_4_ESTAGIOS[r.id] || { nome: r.arma?.nome || 'Arma Racial', dano: [5, 7, 9, 11], tipo: 'Físico' };
    return {
      ...r,
      perfil: PERFIS[r.id] || 'Versátil',
      art: `assets/personagens/${ART_FILES[r.id] || '01-humano.png'}`,
      skin: `assets/skins/${SKIN_FILES[r.id] || '01_humano.png'}`,
      arma4: a4
    };
  });

  const filterBar = document.getElementById('race-filters');
  const racesGrid = document.getElementById('races-grid');
  const uniquePerfis = ['Todos', 'Tanque', 'Lutador', 'Assassino', 'Mago', 'Atirador', 'Suporte', 'Controlador', 'Escaramuçador', 'Versátil'];
  let activePerfil = 'Todos';

  function renderFilters() {
    filterBar.innerHTML = uniquePerfis.map(p =>
      `<button class="chip ${p === activePerfil ? 'active' : ''}" data-perfil="${p}">${p}</button>`
    ).join('');
    filterBar.querySelectorAll('.chip').forEach(btn => {
      btn.addEventListener('click', () => {
        activePerfil = btn.dataset.perfil;
        renderFilters();
        renderRaces();
      });
    });
  }

  function renderRaces(query = '') {
    const q = query.trim().toLowerCase();
    const list = races.filter(r => {
      const okP = activePerfil === 'Todos' || r.perfil === activePerfil;
      const okQ = !q || r.nome.toLowerCase().includes(q) || r.perfil.toLowerCase().includes(q) || r.arma4.nome.toLowerCase().includes(q) || r.resumo.toLowerCase().includes(q);
      return okP && okQ;
    });
    racesGrid.innerHTML = list.map(r => `
      <article class="glass tilt race-card" data-id="${r.id}">
        <div class="race-top">
          <img class="race-art" src="${r.art}" alt="${r.nome}" loading="lazy">
          <div>
            <div class="race-num">#${r.num} · ${r.coracoes || 10} ❤</div>
            <div class="race-name">${r.nome}</div>
            <span class="race-role">${r.perfil}</span>
          </div>
        </div>
        <p class="race-desc">${r.resumo}</p>
        <div class="race-weapon-pill">
          <strong>⚔ ${r.arma4.nome}</strong>
          <span>${r.arma4.dano[0]} → ${r.arma4.dano[3]} dano</span>
        </div>
      </article>
    `).join('');
    racesGrid.querySelectorAll('.race-card').forEach(card => {
      card.addEventListener('click', () => openRaceModal(card.dataset.id));
    });
    attachGlassFX(racesGrid);
  }

  // Modal interativo da Raça com simulador de 4 estágios
  const modal = document.getElementById('race-modal');
  const modalBody = document.getElementById('modal-body');

  function openRaceModal(id) {
    const r = races.find(x => x.id === id);
    if (!r) return;
    let tier = 0;
    function draw() {
      const d = r.arma4.dano[tier];
      const pct = Math.min(100, Math.round((d / 18) * 100));
      modalBody.innerHTML = `
        <div class="modal-head">
          <img class="modal-art" src="${r.art}" alt="${r.nome}">
          <div>
            <div class="eyebrow">#${r.num} · ${r.perfil} · ${r.coracoes || 10} corações</div>
            <h2 style="margin:0">${r.nome}</h2>
            <p class="sec-sub" style="margin-top:6px">${r.resumo}</p>
            <div style="margin-top:12px;display:flex;gap:10px;flex-wrap:wrap">
              <a class="btn btn-glass" style="padding:8px 14px;font-size:0.82rem" href="${r.skin}" download>⬇ Baixar Skin Java</a>
            </div>
          </div>
          <button class="modal-close" id="close-modal" aria-label="Fechar">✕</button>
        </div>

        <div class="modal-box" style="margin-bottom:16px">
          <h4>⚔ Arma Racial Soulbound — ${r.arma4.nome} (${r.arma4.tipo})</h4>
          <div class="tier-tabs">
            ${[0,1,2,3].map(i => `<button class="chip ${i === tier ? 'active' : ''}" data-t="${i}">Estágio ${i+1} (${r.arma4.dano[i]} dano)</button>`).join('')}
          </div>
          <div style="display:flex;justify-content:space-between;font-size:0.84rem;margin-top:4px">
            <span>Dano no Estágio ${tier+1}: <strong style="color:var(--gold)">${d}</strong> (${(d/2).toFixed(1)} corações)</span>
            <span style="color:var(--emerald)">Soulbound · Inquebrável</span>
          </div>
          <div class="dmg-bar-wrap"><div class="dmg-bar" style="width:${pct}%"></div></div>
          <p style="font-size:0.82rem;color:var(--muted)"><strong>Como obter/evoluir:</strong> ${RECEITAS_4[tier]}</p>
        </div>

        <div class="modal-cols">
          <div class="modal-box">
            <h4>✦ Passivas & Poderes</h4>
            <ul class="feature-list">
              ${(r.passivas || []).map(p => `<li><strong>${p.nome}:</strong> ${p.desc}</li>`).join('')}
              ${(r.ativas || []).map(a => `<li><strong>${a.nome}:</strong> ${a.desc}</li>`).join('')}
            </ul>
          </div>
          <div class="modal-box">
            <h4 style="color:var(--rose)">⚠ Fraquezas & Limites</h4>
            <ul class="feature-list">
              ${(r.fraquezas || []).map(f => `<li>${f}</li>`).join('')}
            </ul>
          </div>
        </div>
      `;
      modalBody.querySelector('#close-modal').onclick = closeModal;
      modalBody.querySelectorAll('[data-t]').forEach(b => {
        b.onclick = () => { tier = Number(b.dataset.t); draw(); };
      });
    }
    draw();
    modal.classList.add('open');
  }

  function closeModal() { modal.classList.remove('open'); }
  modal.addEventListener('click', e => { if (e.target === modal) closeModal(); });
  window.addEventListener('keydown', e => {
    if (e.key === 'Escape') closeModal();
    if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
      e.preventDefault();
      document.getElementById('global-search').focus();
      document.getElementById('comandos').scrollIntoView({ behavior: 'smooth' });
    }
  });

  // ---------------- 5. Renderização das 16 Classes ----------------
  const classesGrid = document.getElementById('classes-grid');
  classesGrid.innerHTML = CLASSES_16.map(c => `
    <article class="glass tilt class-card">
      <div class="class-head">
        <h3>${c.nome}</h3>
        <span class="class-role">${c.papel}</span>
      </div>
      <ul class="skill-list">
        <li><span class="skill-badge">Shift+Dir</span> ${c.habs[0]}</li>
        <li><span class="skill-badge">Shift+F</span> ${c.habs[1]}</li>
        <li><span class="skill-badge">Shift+Q</span> ${c.habs[2]}</li>
      </ul>
    </article>
  `).join('');

  // ---------------- 6. Renderização dos Comandos Copiáveis ----------------
  const cmdGrid = document.getElementById('cmd-grid');
  const toast = document.getElementById('toast');
  let toastTimer;

  function showToast(msg) {
    toast.textContent = msg;
    toast.classList.add('show');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => toast.classList.remove('show'), 2200);
  }

  function renderCmds(query = '') {
    const q = query.trim().toLowerCase();
    const list = COMANDOS.filter(c => !q || c.cmd.toLowerCase().includes(q) || c.desc.toLowerCase().includes(q));
    cmdGrid.innerHTML = list.map(c => `
      <div class="glass cmd-card" data-cmd="${c.cmd}">
        <div class="cmd-code"><span>${c.cmd}</span><span class="cmd-copy">📋 Copiar</span></div>
        <div class="cmd-desc">${c.desc}</div>
      </div>
    `).join('');
    cmdGrid.querySelectorAll('.cmd-card').forEach(el => {
      el.addEventListener('click', () => {
        navigator.clipboard?.writeText(el.dataset.cmd).catch(() => {});
        showToast(`Copiado: ${el.dataset.cmd}`);
      });
    });
    attachGlassFX(cmdGrid);
  }

  document.getElementById('global-search').addEventListener('input', e => {
    renderCmds(e.target.value);
  });
  document.getElementById('race-search').addEventListener('input', e => {
    renderRaces(e.target.value);
  });
  document.getElementById('open-search').addEventListener('click', () => {
    document.getElementById('comandos').scrollIntoView({ behavior: 'smooth' });
    setTimeout(() => document.getElementById('global-search').focus(), 350);
  });

  // ---------------- 7. Contadores Animados & Scroll Reveal ----------------
  const io = new IntersectionObserver(entries => {
    entries.forEach(en => {
      if (en.isIntersecting) {
        en.target.classList.add('visible');
        if (en.target.dataset.count && !en.target.dataset.counted) {
          en.target.dataset.counted = '1';
          const target = Number(en.target.dataset.count);
          const suffix = en.target.dataset.suffix || '';
          let cur = 0;
          const step = Math.max(1, Math.ceil(target / 28));
          const iv = setInterval(() => {
            cur = Math.min(target, cur + step);
            en.target.textContent = cur + suffix;
            if (cur >= target) clearInterval(iv);
          }, 26);
        }
      }
    });
  }, { threshold: 0.12 });

  document.querySelectorAll('.reveal, [data-count]').forEach(el => io.observe(el));

  renderFilters();
  renderRaces();
  renderCmds();
  attachGlassFX(document);
})();
