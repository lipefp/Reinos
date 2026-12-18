// ============================================================================
// REINOS — Wiki Interativa · Motor de Navegação, Filtros e Simuladores
// Funciona 100% offline (file://) e em GitHub Pages sem dependências externas
// ============================================================================

(function () {
  const RACES = window.REINOS_RACES || [];
  const CLASSES = window.REINOS_CLASSES || [];
  const KINGDOMS = window.REINOS_KINGDOM_LEVELS || [];
  const PROFESSIONS = window.REINOS_PROFESSIONS || [];
  const BIOMES = window.REINOS_BIOMES || [];
  const CREATURES = window.REINOS_CREATURES || [];
  const RECIPES = window.REINOS_RECIPES || [];
  const COMMANDS = window.REINOS_COMMANDS || [];
  const SERVER = window.REINOS_SERVER || {};

  // ---------------- STATE ----------------
  const state = {
    view: "inicio",
    raceMode: "compendio", // "compendio" | "atual"
    raceFilterStatus: "todas",
    raceFilterStyle: "Todos",
    raceFilterWeak: "Todas",
    raceSort: "num",
    raceQuery: "",
    compareIds: [],
    classGroup: "Todas",
    classQuery: "",
    kingdomLevel: 2,
    kingdomHumanDiscount: false,
    biomeFilter: "todos",
    creatureType: "Todos",
    creatureTime: "Todos",
    creatureQuery: "",
    recipeCat: "Todos",
    recipeQuery: "",
    cmdCat: "Todos",
    cmdQuery: "",
    build: {
      raceId: "humano",
      classId: "guerreiro",
      personalLevel: 10,
      kingdomLevel: 3,
      weaponStage: 2,
      ritmo: 2,
      alcance: 1,
      controle: 1,
      spec: "disciplina"
    },
    quizStep: 0,
    quizScores: {},
    mana: 100,
    manaInterval: null,
    survSun: { race: "vampiro", env: "sol", gear: "capacete" },
    survWater: { env: "terra", chest: false, helmet: false, potion: false },
    counterSpy: { cls: "outro", level: 3, clues: 1 }
  };

  // ---------------- HELPERS ----------------
  const $ = (sel, root = document) => root.querySelector(sel);
  const $$ = (sel, root = document) => Array.from(root.querySelectorAll(sel));
  const esc = (s) => String(s == null ? "" : s).replace(/[&<>"']/g, (m) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[m]));
  const fmtNum = (n) => Number.isInteger(n) ? String(n) : String(n).replace(".", ",");

  function showToast(msg) {
    const t = $("#toast");
    t.textContent = msg;
    t.classList.add("show");
    clearTimeout(t._timer);
    t._timer = setTimeout(() => t.classList.remove("show"), 2400);
  }

  function copyText(text, label) {
    if (navigator.clipboard && navigator.clipboard.writeText) {
      navigator.clipboard.writeText(text).then(() => showToast(label || `Copiado: ${text}`)).catch(() => fallbackCopy(text, label));
    } else {
      fallbackCopy(text, label);
    }
  }

  function fallbackCopy(text, label) {
    const ta = document.createElement("textarea");
    ta.value = text;
    ta.style.position = "fixed";
    ta.style.opacity = "0";
    document.body.appendChild(ta);
    ta.select();
    try { document.execCommand("copy"); showToast(label || `Copiado: ${text}`); } catch (e) { showToast("Copie manualmente: " + text); }
    document.body.removeChild(ta);
  }

  function getSavedChecks(key) {
    try { return JSON.parse(localStorage.getItem("reinos_wiki_" + key) || "{}"); } catch (e) { return {}; }
  }
  function saveCheck(key, id, val) {
    try {
      const cur = getSavedChecks(key);
      cur[id] = val;
      localStorage.setItem("reinos_wiki_" + key, JSON.stringify(cur));
    } catch (e) { }
  }

  function xpForLevel(n) {
    return 60 * (n - 1) + 10 * (n - 1) * (n - 2);
  }

  function heartsHtml(count) {
    let out = "";
    const full = Math.floor(count);
    for (let i = 0; i < full; i++) out += `<span class="heart-icon">♥</span>`;
    return out;
  }

  // ---------------- NAVIGATION ----------------
  function navigate(viewId) {
    if (!/^[a-z]+$/.test(viewId) || !$(`#view-${viewId}`)) viewId = "inicio";
    state.view = viewId;
    $$(".view").forEach((v) => v.classList.toggle("active", v.id === `view-${viewId}`));
    $$(".nav-item").forEach((b) => b.classList.toggle("active", b.dataset.nav === viewId));
    closeNavigation();
    renderCurrentView();
    if(location.hash!=="#"+viewId) history[location.hash?"pushState":"replaceState"](null,"", "#"+viewId);
    window.scrollTo({ top: 0, behavior: "smooth" });
  }

  function renderCurrentView() {
    const map = {
      inicio: renderInicio,
      racas: renderRacas,
      comparador: renderComparador,
      classes: renderClasses,
      simulador: renderSimulador,
      reinos: renderReinos,
      diplomacia: renderDiplomacia,
      arquitetura: renderArquitetura,
      biomas: renderBiomas,
      magia: renderMagia,
      sobrevivencia: renderSobrevivencia,
      comandos: renderComandos,
      integracao: renderIntegracao
    };
    if (map[state.view]) map[state.view]();
    $$('.page-title,.card-title', $('#view-'+state.view)).forEach(title=>{
      for(const node of title.childNodes)if(node.nodeType===Node.TEXT_NODE)node.textContent=node.textContent.replace(/[\p{Extended_Pictographic}\uFE0F\u200D]/gu,'').trim();
    });
    updateCompareDock();
  }

  // Visual do guia: as ilustrações e os dados são os arquivos fornecidos pelo projeto.
  const ROLE = {
    humano:['Versátil','Liderança e sobrevivência'],anao:['Tanque','Resistência e combate pesado'],gnomo:['Mago','Emboscada e camuflagem'],elfo:['Atirador','Precisão e mobilidade'],elfo_sombrio:['Assassino','Veneno e penumbra'],goblin:['Assassino','Astúcia e ataques pelas costas'],orc:['Lutador','Fúria e conquista'],gigante:['Tanque','Alcance e impacto'],draconiano:['Lutador','Escamas e fogo'],morto_vivo:['Tanque','Regeneração e persistência'],tritao:['Lutador','Domínio submerso'],licantropo:['Lutador','Caça e perseguição'],fada:['Suporte','Cura e evasão'],vampiro:['Lutador','Roubo de vida'],mumia:['Tanque','Iniciação e maldições'],saci:['Mobilidade','Vento e travessura'],anansi:['Controle','Redes e armadilhas'],kitsune:['Mago','Ilusão e reposicionamento'],valhalla:['Tanque','Proteção dos aliados'],arboreo:['Tanque','Escudos e raízes']
  };
  const art = r => `assets/personagens/${r.num}-${r.id.replace(/_/g,'-')}.png`;
  const skin = r => `assets/skins/${r.num}_${r.id.replace(/_/g,'-')}.png`;
  const cleanText = s => String(s).normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLowerCase();
  let spotlight = 0;
  let returnFocus = null;
  let searchReturnFocus = null;
  const featuredIds = ['humano','elfo','vampiro'];

  function raceTile(r, compact=false) {
    return `<article class="portrait-card" style="--race-color:${r.cor}">
      <button class="portrait-open" data-open-race="${r.id}" aria-label="Conhecer ${esc(r.nome)}">
        <span class="portrait-num">${r.num} <span>/ 20</span></span><span class="portrait-role">${ROLE[r.id][0]}</span>
        <div class="portrait-stage"><div class="portrait-orbit"></div><img src="${art(r)}" alt="Ilustração conceitual de ${esc(r.nome)}" loading="lazy" width="1254" height="1254"></div>
        <div class="portrait-caption"><div><h3>${esc(r.nome)}</h3><p>${esc(ROLE[r.id][1])}</p></div><span class="portrait-arrow" aria-hidden="true"><svg class="arrow-up" viewBox="0 0 20 20" aria-hidden="true"><path d="M5 15 15 5M5 5h10v10"/></svg></span></div>
      </button>
      ${!compact ? `<div class="portrait-utility"><span class="health"><span aria-hidden="true">♥</span> ${state.raceMode==='atual'&&r.atual050?esc(r.atual050.vida.split(' (')[0]):r.coracoes+' corações'}</span><button class="compare-toggle ${state.compareIds.includes(r.id)?'selected':''}" data-toggle-compare="${r.id}" aria-pressed="${state.compareIds.includes(r.id)}">${state.compareIds.includes(r.id)?'✓ Comparando':'+ Comparar'}</button></div>`:''}
    </article>`;
  }

  function renderInicio() {
    const r = RACES.find(x=>x.id===featuredIds[spotlight]);
    const checks = getSavedChecks('onboarding');
    $('#view-inicio').innerHTML = `
      <section class="origin-hero" aria-label="Conheça o mundo de REINOS">
        <div class="hero-copy"><p class="section-kicker"><span class="pixel-dot"></span> MINECRAFT / UNIVERSO REINOS</p>
          <h1>Toda lenda<br>começa com<br><span>uma escolha.</span></h1>
          <p class="hero-description">Das raízes da floresta às profundezas do oceano.<br class="desktop-break"> Encontre sua origem e escreva o resto da história.</p>
          <div class="hero-cta"><button class="btn btn-primary" data-go="racas">Encontre sua raça <span><svg class="arrow-up" viewBox="0 0 20 20" aria-hidden="true"><path d="M5 15 15 5M5 5h10v10"/></svg></span></button><button class="text-button" data-scroll-gallery>Conheça os personagens <span>↓</span></button></div>
          <div class="hero-footnote"><span>20 origens para explorar</span><i></i><span>Sua classe, sua escolha</span></div>
        </div>
        <div class="hero-illustration" style="--race-color:${r.cor}">
          <span class="hero-word" aria-hidden="true">${r.nome.toUpperCase()}</span><div class="hero-rings" aria-hidden="true"></div><span class="pixel-particle p1"></span><span class="pixel-particle p2"></span><span class="pixel-particle p3"></span>
          <button class="hero-character" data-open-race="${r.id}" aria-label="Abrir ficha de ${esc(r.nome)}"><img src="${art(r)}" alt="${esc(r.nome)}, ilustração do guia visual" width="1254" height="1254" fetchpriority="high"></button>
          <div class="hero-character-label"><span class="section-kicker">EM DESTAQUE / ${r.num}</span><button data-open-race="${r.id}">${esc(r.nome)} <span><svg class="arrow-up" viewBox="0 0 20 20" aria-hidden="true"><path d="M5 15 15 5M5 5h10v10"/></svg></span></button><p>${esc(ROLE[r.id][1])}</p></div>
          <div class="hero-selector" aria-label="Personagem em destaque">${featuredIds.map((id,i)=>{const p=RACES.find(x=>x.id===id);return `<button class="${i===spotlight?'selected':''}" data-spotlight="${i}" aria-label="Destacar ${p.nome}" aria-pressed="${i===spotlight}"><img src="${art(p)}" alt="" width="70" height="70"><span>${p.nome}</span></button>`}).join('')}</div>
          <div class="hero-counter"><span>0${spotlight+1}</span> / 03 <button data-next-spotlight aria-label="Próximo destaque">→</button></div>
        </div>
      </section>
      <div class="world-strip"><span>UM MUNDO. INÚMERAS HISTÓRIAS.</span><p>Escolha uma origem <i>✦</i> Domine sua arma <i>✦</i> Construa seu reino <i>✦</i> Faça sua história</p><span class="strip-coordinate">JAVA 26.3</span></div>
      <section class="character-gallery" id="origin-gallery"><div class="gallery-heading"><div><p class="section-kicker">01 / AS ORIGENS</p><h2>Quem você vai ser?</h2><p>Cada raça tem seus dons. E um preço para pagá-los.</p></div><button class="text-button" data-go="racas">Ver as 20 raças <span><svg class="arrow-up" viewBox="0 0 20 20" aria-hidden="true"><path d="M5 15 15 5M5 5h10v10"/></svg></span></button></div>
        <div class="editorial-grid">${[0,3,13,17].map(i=>raceTile(RACES[i])).join('')}</div>
        <div class="gallery-bottom"><p>Raça e classe são independentes. O seu jeito de jogar é o que manda.</p><button class="text-button" data-go="comparador">Ainda em dúvida? Faça o quiz <span><svg class="arrow-up" viewBox="0 0 20 20" aria-hidden="true"><path d="M5 15 15 5M5 5h10v10"/></svg></span></button></div>
      </section>
      <section class="journey-section"><div class="journey-art" aria-hidden="true"><img src="${art(RACES[18])}" alt="" loading="lazy"><span>SEU PRÓXIMO<br>CAPÍTULO.</span></div><div class="journey-copy"><p class="section-kicker">02 / ALÉM DA ORIGEM</p><h2>Um personagem.<br>Um reino inteiro.</h2><p>Sua arma cresce com você. Sua vila também. Descubra o que muda a cada etapa da jornada.</p><div class="journey-links"><button data-go="classes"><span>01</span> Encontre sua classe <b><svg class="arrow-up" viewBox="0 0 20 20" aria-hidden="true"><path d="M5 15 15 5M5 5h10v10"/></svg></b></button><button data-go="reinos"><span>02</span> Do acampamento ao reino <b><svg class="arrow-up" viewBox="0 0 20 20" aria-hidden="true"><path d="M5 15 15 5M5 5h10v10"/></svg></b></button><button data-go="simulador"><span>03</span> Planeje seu personagem <b><svg class="arrow-up" viewBox="0 0 20 20" aria-hidden="true"><path d="M5 15 15 5M5 5h10v10"/></svg></b></button></div></div></section>
      <section class="start-section"><div><p class="section-kicker">03 / PRIMEIROS PASSOS</p><h2>A aventura começa aqui.</h2><p>Entre no servidor e escolha sua origem.<br>Este pequeno roteiro fica salvo neste navegador.</p><button class="btn btn-primary" data-copy="${esc(SERVER.ip)}">Copiar endereço do servidor <span><svg class="arrow-up" viewBox="0 0 20 20" aria-hidden="true"><path d="M5 15 15 5M5 5h10v10"/></svg></span></button><code>${esc(SERVER.ip)}</code></div><div class="start-checklist">${[['pack','Aceite os pacotes de recursos','Eles dão vida às aparências de REINOS.'],['origem','Escolha sua origem','Conheça a raça, a aparência e a classe.'],['arma','Conheça sua arma de assinatura','Ela é inquebrável e evolui com a jornada.'],['reino','Encontre um lugar para chamar de seu','Funde uma vila ou junte-se a um reino.']].map(([id,title,desc],i)=>`<label class="check-item ${checks[id]?'checked':''}"><input type="checkbox" data-check-key="onboarding" data-check-id="${id}" ${checks[id]?'checked':''}><span class="step-number">0${i+1}</span><span><strong>${title}</strong><small>${desc}</small></span></label>`).join('')}</div></section>
      <section class="guide-banner"><span class="pixel-mark-text" aria-hidden="true">R</span><div><h3>O guia que você pode levar.</h3><p>As 20 raças, seus poderes e armas. Na mesma edição visual.</p></div><a class="btn" href="downloads/REINOS-Guia-Visual.pdf" target="_blank" rel="noopener">Abrir o PDF <span><svg class="arrow-up" viewBox="0 0 20 20" aria-hidden="true"><path d="M5 15 15 5M5 5h10v10"/></svg></span></a></section>`;
  }

  function renderRacas() {
    const roles=['Todos','Tanque','Assassino','Lutador','Atirador','Mago','Suporte','Controle','Mobilidade','Versátil'];
    let list=RACES.filter(r=>{
      if(state.raceMode==='atual'&&!r.atual050)return false;
      if(state.raceFilterStyle!=='Todos'&&ROLE[r.id][0]!==state.raceFilterStyle&&!r.estilos.includes(state.raceFilterStyle))return false;
      if(state.raceFilterWeak!=='Todas'&&!r.tagsFraqueza.includes(state.raceFilterWeak))return false;
      if(state.raceFilterStatus==='ativo'&&r.statusServidor!=='ativo')return false;
      if(state.raceFilterStatus==='nova'&&r.statusServidor!=='nova')return false;
      return cleanText([r.nome,r.resumo,r.arma.nome,...r.passivas.map(x=>x.nome+' '+x.desc),...r.ativas.map(x=>x.nome)].join(' ')).includes(cleanText(state.raceQuery.trim()));
    });
    list.sort((a,b)=>state.raceSort==='vida'?b.coracoes-a.coracoes:state.raceSort==='dano'?b.arma.dano[2]-a.arma.dano[2]:state.raceSort==='nome'?a.nome.localeCompare(b.nome,'pt-BR'):a.num.localeCompare(b.num));
    $('#view-racas').innerHTML=`<div class="gallery-heading full-gallery-heading"><div><p class="section-kicker">O COMPÊNDIO / 20 ORIGENS</p><h1>Encontre sua origem.</h1><p>Conheça os dons, as fraquezas e a arma de cada personagem.</p></div><div class="segmented"><button data-race-mode="compendio" class="${state.raceMode==='compendio'?'active':''}">As 20 raças</button><button data-race-mode="atual" class="${state.raceMode==='atual'?'active':''}">Referência v0.5.0</button></div></div>
      <div class="gallery-filters"><div class="role-filters" role="group" aria-label="Filtrar por perfil">${roles.map(role=>`<button data-race-style="${role}" class="${state.raceFilterStyle===role?'active':''}" aria-pressed="${state.raceFilterStyle===role}">${role}</button>`).join('')}</div><div class="gallery-search-row"><label class="gallery-search"><span aria-hidden="true">⌕</span><input id="raceSearch" type="search" placeholder="Buscar personagem, arma ou poder" aria-label="Buscar personagens" value="${esc(state.raceQuery)}"></label><span class="result-count" aria-live="polite">${list.length} ${list.length===1?'personagem':'personagens'}</span><select id="raceSortSel" class="filter-select" aria-label="Ordenar personagens">${[['num','Ordem do guia'],['nome','Nome: A–Z'],['vida','Maior vida'],['dano','Maior dano III']].map(([v,t])=>`<option value="${v}" ${state.raceSort===v?'selected':''}>${t}</option>`).join('')}</select><button class="filter-reset text-button" data-reset-filters>Limpar filtros</button></div></div>
      <div class="editorial-grid full-gallery">${list.map(r=>raceTile(r)).join('')}</div>${!list.length?'<div class="gallery-empty"><h2>Nenhuma origem por aqui.</h2><p>Tente outro nome ou limpe os filtros para continuar explorando.</p><button class="btn" data-reset-filters>Ver todas as raças</button></div>':''}<p class="gallery-note">Ilustrações conceituais • Os dados do compêndio são propostas de design; a referência v0.5.0 reúne os dados da versão enviada.</p>`;
    $('#raceSearch').addEventListener('input',e=>{const caret=e.target.selectionStart;state.raceQuery=e.target.value;renderRacas();const input=$('#raceSearch');input.focus();input.setSelectionRange(caret,caret);});
    $('#raceSortSel').addEventListener('change',e=>{state.raceSort=e.target.value;renderRacas();$('#raceSortSel').focus();});
  }

  function openRaceModal(raceId, initialTab='compendio') {
    let r=RACES.find(x=>x.id===raceId);if(!r)return;
    let tab=initialTab==='atual'&&r.atual050?'atual':['arma','arq','skin'].includes(initialTab)?initialTab:'compendio';let tier=0;
    returnFocus=document.activeElement;
    const draw=(focusSelector=null)=>{
      const actual=tab==='atual'&&r.atual050;
      const content=tab==='compendio'?`<div class="sheet-power-grid"><section><h3>Pontos fortes <span>+</span></h3>${r.passivas.map(a=>`<div class="sheet-ability"><h4>${esc(a.nome)}</h4><p>${esc(a.desc)}</p></div>`).join('')}${r.ativas.length?`<h3 class="active-heading">Habilidades ativas</h3>${r.ativas.map(a=>`<div class="sheet-ability"><h4>${esc(a.nome)}</h4><p>${esc(a.desc)}</p></div>`).join('')}`:''}</section><section class="sheet-weakness"><h3>Pontos fracos <span>−</span></h3>${r.fraquezas.map(f=>`<p>${esc(f)}</p>`).join('')}<div class="sheet-hint">Qualquer uma das 16 classes.<br>A raça não limita sua arma.</div></section></div>`:
      tab==='arma'?`<section class="sheet-weapon"><div class="section-kicker">ARMA DE ASSINATURA ${r.arma.estado==='proposta'?' / PROPOSTA':''}</div><h3>${esc(r.arma.nome)}</h3><p>${esc(r.arma.mecanica)}</p><div class="weapon-switch" role="tablist" aria-label="Estágio da arma">${[0,1,2].map(i=>`<button role="tab" aria-selected="${tier===i}" class="${tier===i?'active':''}" data-sheet-tier="${i}"><span>Tier ${['I','II','III'][i]}</span><strong>${fmtNum(r.arma.dano[i])}<small> DANO</small></strong></button>`).join('')}</div><div class="weapon-effect" role="tabpanel"><span class="section-kicker">ESTÁGIO ${['I','II','III'][tier]}</span><p>${esc(r.arma.estagios[tier])}</p><div class="weapon-stats"><span>Tipo <b>${esc(r.arma.tipoDano)}</b></span><span>Alcance <b>${esc(r.arma.alcance)}</b></span></div></div><p class="sheet-footnote">Inquebrável e permanente. Dano base antes de bônus e defesas.</p><details class="sheet-details"><summary>Ritmo, limites e observações</summary><p>${esc(r.arma.ritmo)}</p><p>${esc(r.arma.limites)}</p>${r.arma.estado==='proposta'?'<p>Proposta de arma: ainda sem confirmação individual no material original.</p>':''}</details></section>`:
      actual?`<section class="sheet-reference"><p class="section-kicker">DADOS DA VERSÃO ENVIADA / 0.5.0</p><h3>${esc(r.atual050.poder)}</h3><dl><dt>Vida</dt><dd>${esc(r.atual050.vida)}</dd><dt>Escala</dt><dd>${esc(r.atual050.escala)}</dd><dt>Passivas</dt><dd>${esc(r.atual050.passivas)}</dd><dt>Fraquezas</dt><dd>${esc(r.atual050.fraquezas)}</dd></dl><h3>Armas dessa versão</h3>${r.atual050.armas.map((w,i)=>`<div class="sheet-ability"><h4>${['I','II','III'][i]} / ${esc(w.nome)}</h4><p>${esc(w.dano)} dano · ${esc(w.vel)} ataques/s</p><p>${esc(w.efeito)}</p></div>`).join('')}</section>`:
      tab==='skin'?`<section class="sheet-skin"><p class="section-kicker">APARÊNCIA / MINECRAFT JAVA</p><h3>Sua próxima aparência.</h3><div class="skin-texture"><img src="${skin(r)}" alt="Textura da skin Java de ${esc(r.nome)}" width="64" height="64"></div><p>Textura PNG 64 × 64, do pacote enviado. A ilustração conceitual ao lado não representa o modelo da skin dentro do jogo.</p>${r.id==='saci'?'<p>O modelo padrão de skin Java tem duas pernas. A perna única do Saci exige um modelo próprio no jogo.</p>':''}<a class="btn btn-primary" href="${skin(r)}" download="reinos-${r.id}.png">Baixar skin PNG <span>↓</span></a></section>`:
      `<section class="sheet-architecture"><p class="section-kicker">CULTURA / A BASE DA SUA RAÇA</p><h3>Um lugar para pertencer.</h3><p>${esc(r.arquitetura.resumo)}</p>${r.arquitetura.estado!=='definida'?'<p>Direção arquitetônica ainda em definição.</p>':''}<div class="settlement-stages">${['Acampamento','Vila','Cidade','Fortaleza','Reino'].map((name,i)=>`<span><b>0${i+1}</b>${name}</span>`).join('')}</div><p class="sheet-footnote">A vila acompanha o terreno e preserva o que já foi construído.</p></section>`;
      $('#detailModalContent').className='modal character-sheet';
      $('#detailModalContent').innerHTML=`<button class="sheet-close icon-button" id="closeDetailModal" aria-label="Fechar ficha">×</button><aside class="sheet-art" style="--race-color:${r.cor}"><span class="sheet-art-number">${r.num}</span><div class="sheet-art-orbit"></div><img src="${art(r)}" alt="Ilustração conceitual de ${esc(r.nome)}" width="1254" height="1254"><span class="sheet-art-caption">ILUSTRAÇÃO CONCEITUAL</span><div class="sheet-race-nav"><button data-sheet-prev aria-label="Personagem anterior">←</button><span>${r.num} / 20</span><button data-sheet-next aria-label="Próximo personagem">→</button></div></aside><div class="sheet-content"><div class="section-kicker">CONHEÇA SUA ORIGEM / ${ROLE[r.id][0].toUpperCase()}</div><div class="sheet-title-row"><h2 id="sheetTitle">${esc(r.nome)}</h2><span class="health sheet-health">♥ ${actual?esc(r.atual050.vida):r.coracoes+' corações'}</span></div><p class="sheet-subtitle">${esc(r.resumo)}</p><nav class="sheet-tabs" aria-label="Seções da ficha">${[['compendio','Poderes'],['arma','Arma'],['arq','Arquitetura'],['skin','Skin'],...(r.atual050?[['atual','Versão 0.5.0']]:[])].map(([id,label])=>`<button class="${tab===id?'active':''}" data-sheet-tab="${id}" aria-pressed="${tab===id}">${label}</button>`).join('')}</nav><div class="sheet-tab-content">${content}</div><div class="sheet-actions"><button class="text-button" data-toggle-compare="${r.id}">${state.compareIds.includes(r.id)?'✓ No comparador':'+ Comparar raça'}</button><button class="btn btn-primary btn-sm" id="sheetBuild">Planejar personagem <svg class="arrow-up" viewBox="0 0 20 20" aria-hidden="true"><path d="M5 15 15 5M5 5h10v10"/></svg></button></div></div>`;
      $('#detailModal').setAttribute('aria-labelledby','sheetTitle');
      $('#closeDetailModal').addEventListener('click',closeDetailModal);
      $$('[data-sheet-tab]').forEach(b=>b.addEventListener('click',()=>{tab=b.dataset.sheetTab;draw(`[data-sheet-tab="${tab}"]`);}));
      $$('[data-sheet-tier]').forEach(b=>b.addEventListener('click',()=>{tier=Number(b.dataset.sheetTier);draw(`[data-sheet-tier="${tier}"]`);}));
      const change=dir=>{const i=(RACES.findIndex(x=>x.id===r.id)+dir+RACES.length)%RACES.length;r=RACES[i];if(tab==='atual'&&!r.atual050)tab='compendio';tier=0;draw(dir>0?'[data-sheet-next]':'[data-sheet-prev]');};
      $('[data-sheet-prev]').addEventListener('click',()=>change(-1));$('[data-sheet-next]').addEventListener('click',()=>change(1));
      $('#sheetBuild').addEventListener('click',()=>{state.build.raceId=r.id;closeDetailModal();navigate('simulador');});
      if(focusSelector)$(focusSelector).focus({preventScroll:true});
    };
    draw();$('#detailModal').classList.add('open');document.body.classList.add('dialog-open');$('#closeDetailModal').focus({preventScroll:true});
  }

  function closeDetailModal() {
    if(!$("#detailModal").classList.contains("open")) return;
    $("#detailModal").classList.remove("open");
    document.body.classList.remove("dialog-open");
    if(returnFocus && returnFocus.isConnected)returnFocus.focus({preventScroll:true});
  }

  // ---------------- COMPARE DOCK ----------------
  function toggleCompare(raceId) {
    const idx = state.compareIds.indexOf(raceId);
    if (idx >= 0) {
      state.compareIds.splice(idx, 1);
      showToast("Raça removida do comparador.");
    } else {
      if (state.compareIds.length >= 3) {
        state.compareIds.shift();
      }
      state.compareIds.push(raceId);
      const r = RACES.find((x) => x.id === raceId);
      showToast(`${r ? r.nome : raceId} adicionada ao comparador (${state.compareIds.length}/3).`);
    }
    updateCompareDock();
    if (state.view === "racas") renderRacas();
    if (state.view === "comparador") renderComparador();
  }

  function updateCompareDock() {
    const dock = $("#compareDock");
    if (state.compareIds.length > 0 && state.view === "racas") {
      const names = state.compareIds.map((id) => (RACES.find((r) => r.id === id) || {}).nome).filter(Boolean);
      $("#compareDockText").textContent = `Comparando (${names.length}/3): ${names.join(" vs ")}`;
      dock.classList.add("visible");
    } else {
      dock.classList.remove("visible");
    }
  }

  // ---------------- 3. COMPARADOR & QUIZ ----------------
  const QUIZ_QUESTIONS = [
    {
      q: "Como você prefere resolver um conflito em REINOS?",
      opts: [
        { label: "Na linha de frente, aguentando porrada e quebrando escudos", tags: ["Tanque", "Combate"], boost: ["orc", "gigante", "anao", "valhalla", "mumia"] },
        { label: "Nas sombras, emboscadas, ilusões e ataques pelas costas", tags: ["Furtivo", "Emboscada"], boost: ["elfo_sombrio", "goblin", "gnomo", "kitsune", "anansi"] },
        { label: "À distância, com precisão, magia ou controle do campo", tags: ["Magia & Distância", "Controle"], boost: ["elfo", "fada", "gnomo", "kitsune", "arboreo"] },
        { label: "Dominando a noite, os oceanos ou o ritmo do reino inteiro", tags: ["Noturno", "Aquático", "Reino"], boost: ["vampiro", "licantropo", "tritao", "humano", "morto_vivo"] }
      ]
    },
    {
      q: "Qual ambiente faz seus olhos brilharem no Minecraft?",
      opts: [
        { label: "Montanhas, cavernas profundas, forjas ou terras vulcânicas", tags: ["Mineração"], boost: ["anao", "draconiano", "gigante", "elfo_sombrio", "gnomo"] },
        { label: "Florestas vivas, jardins mágicos e vilas nas árvores", tags: ["Suporte"], boost: ["elfo", "fada", "arboreo", "saci", "licantropo"] },
        { label: "O fundo cristalino do oceano ou pântanos cheios de palafitas", tags: ["Aquático"], boost: ["tritao", "goblin", "anansi"] },
        { label: "Cidades medievais, castelos góticos, criptas ou oásis antigos", tags: ["Reino"], boost: ["humano", "vampiro", "morto_vivo", "mumia", "valhalla"] }
      ]
    },
    {
      q: "O que você mais valoriza num personagem?",
      opts: [
        { label: "Vida alta e presença física imponente (14–18 corações)", tags: ["Tanque"], boost: ["gigante", "arboreo", "anao", "orc", "mumia", "valhalla"] },
        { label: "Mobilidade absurda, saltos, voo ou teleporte/troca", tags: ["Mobilidade"], boost: ["saci", "fada", "kitsune", "goblin", "vampiro", "elfo"] },
        { label: "Sustentação em combate: cura, roubo de vida ou escudos", tags: ["Suporte"], boost: ["vampiro", "morto_vivo", "arboreo", "valhalla", "fada", "orc"] },
        { label: "Utilidade tática, armadilhas, rastreio e vantagem econômica", tags: ["Controle"], boost: ["anansi", "gnomo", "humano", "licantropo", "tritao"] }
      ]
    },
    {
      q: "Qual desafio de sobrevivência você acha mais divertido gerenciar?",
      opts: [
        { label: "Sobreviver ao sol no começo e conquistar meu capuz na Vila", tags: ["Noturno"], boost: ["vampiro", "morto_vivo", "elfo_sombrio"] },
        { label: "Administrar hidratação em terra e reinar absoluto na água", tags: ["Aquático"], boost: ["tritao"] },
        { label: "Jogar com vida baixa compensando com reflexo, fuga ou furtividade", tags: ["Furtivo"], boost: ["fada", "goblin", "gnomo", "elfo", "kitsune", "saci"] },
        { label: "Quero estabilidade — sem precisar fugir do sol nem da seca", tags: ["Versátil"], boost: ["humano", "anao", "orc", "gigante", "draconiano", "valhalla", "arboreo", "mumia", "anansi", "licantropo"] }
      ]
    }
  ];

  function renderComparador() {
    const selected = state.compareIds.map((id) => RACES.find((r) => r.id === id)).filter(Boolean);
    const slots = [0, 1, 2];

    // Quiz rendering
    let quizHtml = "";
    if (state.quizStep < QUIZ_QUESTIONS.length) {
      const cur = QUIZ_QUESTIONS[state.quizStep];
      quizHtml = `
        <div style="margin-bottom:10px;font-size:0.78rem;color:var(--gold);font-weight:700;">PERGUNTA ${state.quizStep + 1} DE ${QUIZ_QUESTIONS.length}</div>
        <h3 style="margin:0 0 14px;font-family:var(--font-display);font-size:1.18rem;">${esc(cur.q)}</h3>
        <div style="display:flex;flex-direction:column;gap:9px;">
          ${cur.opts.map((o, idx) => `<button class="quiz-option" data-quiz-opt="${idx}">${esc(o.label)}</button>`).join("")}
        </div>
      `;
    } else {
      const ranked = RACES.map((r) => ({ race: r, score: state.quizScores[r.id] || 0 }))
        .sort((a, b) => b.score - a.score)
        .slice(0, 3);
      const maxS = Math.max(1, ranked[0].score);
      quizHtml = `
        <div class="eyebrow">Resultado do Quiz das Origens</div>
        <h3 style="margin:0 0 14px;font-family:var(--font-display);">Suas 3 Raças Mais Compatíveis</h3>
        <div class="grid-3">
          ${ranked.map((item, i) => {
        const pct = Math.min(99, Math.round(72 + (item.score / maxS) * 26 - i * 4));
        return `
              <div class="card" style="background:var(--bg-surface);border-color:${i === 0 ? "var(--gold)" : "var(--border)"};">
                <div style="display:flex;align-items:center;gap:12px;margin-bottom:10px;">
                  <div class="race-emblem" style="width:48px;height:48px;--race-color:${item.race.cor}">${item.race.svg}</div>
                  <div>
                    <div style="font-size:0.74rem;color:var(--gold);font-weight:700;">#${i + 1} · ${pct}% afinidade</div>
                    <div style="font-family:var(--font-display);font-size:1.08rem;font-weight:700;">${esc(item.race.nome)}</div>
                  </div>
                </div>
                <p style="font-size:0.82rem;color:var(--text-secondary);margin:0 0 12px;">${esc(item.race.resumo)}</p>
                <div style="display:flex;gap:6px;">
                  <button class="btn btn-primary btn-sm" data-open-race="${item.race.id}">Ver Ficha</button>
                  <button class="btn btn-sm" data-build-race="${item.race.id}">Simular Build</button>
                </div>
              </div>
            `;
      }).join("")}
        </div>
        <button class="btn btn-sm" id="restartQuiz" style="margin-top:14px;">↻ Refazer Quiz</button>
      `;
    }

    $("#view-comparador").innerHTML = `
      <div class="page-header">
        <div>
          <div class="eyebrow">Ferramentas de Escolha</div>
          <h1 class="page-title">Comparador de Raças &amp; Quiz</h1>
          <p class="page-desc">Compare até 3 raças lado a lado (vida, dano I/II/III, ritmo, poderes e fraquezas) ou faça o quiz rápido.</p>
        </div>
      </div>

      <div class="card" style="margin-bottom:24px;border-color:var(--border-gold);">
        ${quizHtml}
      </div>

      <div class="card">
        <div class="card-header">
          <h2 class="card-title">⚖️ Comparador Lado a Lado (Compêndio 20 Raças)</h2>
          <div style="display:flex;flex-wrap:wrap;gap:8px;">
            ${slots.map((sIdx) => `
              <select class="filter-select" data-cmp-slot="${sIdx}">
                <option value="">— Slot ${sIdx + 1} vazio —</option>
                ${RACES.map((r) => `<option value="${r.id}" ${state.compareIds[sIdx] === r.id ? "selected" : ""}>${r.num} · ${esc(r.nome)}</option>`).join("")}
              </select>
            `).join("")}
          </div>
        </div>

        ${selected.length === 0 ? `<p style="color:var(--text-muted);">Selecione ao menos uma raça acima para comparar.</p>` : `
          <div class="table-wrap">
            <table>
              <thead>
                <tr>
                  <th style="width:160px;">Atributo</th>
                  ${selected.map((r) => `
                    <th>
                      <div style="display:flex;align-items:center;gap:8px;">
                        <span style="color:${r.cor};font-size:1.1rem;">${r.icone}</span>
                        <span style="color:var(--text-primary);font-size:0.92rem;">${esc(r.nome)}</span>
                      </div>
                    </th>
                  `).join("")}
                </tr>
              </thead>
              <tbody>
                <tr>
                  <td><strong>Vida Máxima</strong></td>
                  ${selected.map((r) => `
                    <td>
                      <div style="font-weight:700;color:var(--rose);margin-bottom:4px;">♥ ${r.coracoes} corações (${r.coracoes * 2} HP)</div>
                      <div class="bar-track"><div class="bar-fill" style="width:${(r.coracoes / 18) * 100}%;background:var(--rose);"></div></div>
                    </td>
                  `).join("")}
                </tr>
                <tr>
                  <td><strong>Arma de Assinatura</strong></td>
                  ${selected.map((r) => `
                    <td>
                      <strong>${esc(r.arma.nome)}</strong><br>
                      <span class="pill ${r.arma.estado === "proposta" ? "pill-proposta" : "pill-live"}" style="margin-top:4px;">${r.arma.estado === "proposta" ? "Proposta" : "Aprovada"}</span>
                    </td>
                  `).join("")}
                </tr>
                <tr>
                  <td><strong>Dano (I / II / III)</strong></td>
                  ${selected.map((r) => `
                    <td>
                      <div style="font-family:var(--font-mono);color:var(--gold);font-weight:700;margin-bottom:4px;">
                        ${fmtNum(r.arma.dano[0])} / ${fmtNum(r.arma.dano[1])} / ${fmtNum(r.arma.dano[2])}
                      </div>
                      <div class="bar-track"><div class="bar-fill" style="width:${(r.arma.dano[2] / 17) * 100}%;"></div></div>
                      <div style="font-size:0.76rem;color:var(--text-muted);margin-top:3px;">${esc(r.arma.ritmo)} · ${esc(r.arma.alcance)}</div>
                    </td>
                  `).join("")}
                </tr>
                <tr>
                  <td><strong>Passivas</strong></td>
                  ${selected.map((r) => `<td>${r.passivas.map((p) => `<div style="margin-bottom:6px;"><strong>${esc(p.nome)}:</strong> ${esc(p.desc)}</div>`).join("")}</td>`).join("")}
                </tr>
                <tr>
                  <td><strong>Ativas</strong></td>
                  ${selected.map((r) => `<td>${r.ativas.length ? r.ativas.map((a) => `<div style="margin-bottom:6px;"><strong style="color:var(--cyan);">${esc(a.nome)}:</strong> ${esc(a.desc)}</div>`).join("") : `<span style="color:var(--text-muted);">Sem ativa racial dedicada (foco em passivas + arma)</span>`}</td>`).join("")}
                </tr>
                <tr>
                  <td><strong>Fraquezas</strong></td>
                  ${selected.map((r) => `<td>${r.fraquezas.map((f) => `<div style="color:var(--rose);margin-bottom:5px;">• ${esc(f)}</div>`).join("")}</td>`).join("")}
                </tr>
                <tr>
                  <td><strong>Arquitetura</strong></td>
                  ${selected.map((r) => `<td>${r.arquitetura.estado === "pendente" ? `<span class="pill pill-proposta">Pendente</span><br>` : ""}${esc(r.arquitetura.resumo)}</td>`).join("")}
                </tr>
              </tbody>
            </table>
          </div>
        `}
      </div>
    `;

    $$("[data-cmp-slot]").forEach((sel) => {
      sel.addEventListener("change", () => {
        const vals = $$("[data-cmp-slot]").map((s) => s.value).filter(Boolean);
        state.compareIds = Array.from(new Set(vals));
        renderComparador();
      });
    });

    $$("[data-quiz-opt]").forEach((btn) => {
      btn.addEventListener("click", () => {
        const opt = QUIZ_QUESTIONS[state.quizStep].opts[Number(btn.dataset.quizOpt)];
        RACES.forEach((r) => {
          let add = 0;
          if (opt.boost.includes(r.id)) add += 3;
          opt.tags.forEach((t) => { if (r.estilos.includes(t)) add += 1; });
          state.quizScores[r.id] = (state.quizScores[r.id] || 0) + add;
        });
        state.quizStep++;
        renderComparador();
      });
    });

    const restart = $("#restartQuiz");
    if (restart) restart.addEventListener("click", () => { state.quizStep = 0; state.quizScores = {}; renderComparador(); });
  }

  // ---------------- 4. CLASSES & TALENTOS ----------------
  function renderClasses() {
    const groups = ["Todas", "Combate", "Tanque / Suporte", "Distância", "Furtividade", "Magia", "Utilidade"];
    const list = CLASSES.filter((c) => {
      if (state.classGroup !== "Todas" && c.grupo !== state.classGroup) return false;
      if (state.classQuery.trim()) {
        const q = state.classQuery.toLowerCase();
        const hay = `${c.nome} ${c.papel} ${c.h1.nome} ${c.h1.desc} ${c.h2.nome} ${c.h2.desc} ${c.h3.nome} ${c.h3.desc}`.toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });

    $("#view-classes").innerHTML = `
      <div class="page-header">
        <div>
          <div class="eyebrow">Sistema Independente de Raça · Troca a cada 3 dias (/origem classe)</div>
          <h1 class="page-title">16 Classes, Habilidades &amp; Talentos</h1>
          <p class="page-desc">
            Classes <strong>não impõem aparência nem arma</strong>. As três habilidades ficam disponíveis desde a entrada no mundo; sua vila melhora potência, duração e recarga.
          </p>
        </div>
      </div>

      <div class="grid-3" style="margin-bottom:20px;">
        <div class="card">
          <div class="eyebrow">Habilidade 1 · 15 s</div>
          <strong>Agachar + Botão Direito</strong>
          <p style="margin:6px 0 0;font-size:0.83rem;color:var(--text-secondary);">Com qualquer item na mão. Disponível desde o início. Recarga base no Acampamento.</p>
        </div>
        <div class="card">
          <div class="eyebrow">Habilidade 2 · 25 s</div>
          <strong>Agachar + F (Trocar mão)</strong>
          <p style="margin:6px 0 0;font-size:0.83rem;color:var(--text-secondary);">Disponível desde o início. Evolui com o nível da vila.</p>
        </div>
        <div class="card">
          <div class="eyebrow">Habilidade 3 · 45 s</div>
          <strong>Botão Direito com Arma</strong>
          <p style="margin:6px 0 0;font-size:0.83rem;color:var(--text-secondary);">Com uma arma compatível. Disponível desde o início; usa as condições próprias de cada habilidade.</p>
        </div>
      </div>

      <div class="card" style="margin-bottom:20px;">
        <div class="card-header">
          <h2 class="card-title">📈 Calculadora de Nível Pessoal (1–20) &amp; XP Descansada</h2>
          <span class="pill pill-gold">1 pt talento / 2 níveis</span>
        </div>
        <div class="grid-3">
          <div>
            <label style="font-size:0.8rem;color:var(--text-secondary);">Nível Pessoal alvo: <strong id="calcLvVal">10</strong></label>
            <input type="range" id="calcLv" min="1" max="20" value="10" style="width:100%;accent-color:var(--gold);" />
            <div id="calcLvOut" style="font-size:0.83rem;color:var(--text-secondary);margin-top:6px;"></div>
          </div>
          <div>
            <label style="font-size:0.8rem;color:var(--text-secondary);">Horas offline (XP descansada): <strong id="calcOffVal">24 h</strong></label>
            <input type="range" id="calcOff" min="0" max="48" value="24" style="width:100%;accent-color:var(--cyan);" />
            <div id="calcOffOut" style="font-size:0.83rem;color:var(--text-secondary);margin-top:6px;"></div>
          </div>
          <div class="callout info" style="margin:0;">
            <strong>Recuperação (Catch-up):</strong> Se o maior nível do servidor estiver <strong>3+ níveis</strong> acima do seu, você recebe <strong>+50% de XP</strong>.<br>
            <strong>Talentos (/talentos):</strong> Ritmo (−4%/pt, máx. 3), Alcance (+5%/pt, máx. 3), Controle (+10% duração/pt, máx. 3) + Especialização no nv 10 (Disciplina −5% recarga ou Versatilidade +5% alcance/duração). Redefinir é gratuito!
          </div>
        </div>
      </div>

      <div class="toolbar">
        <input class="filter-input" style="min-width:220px;flex:1;" id="classSearch" placeholder="Buscar classe ou habilidade (ex: Teleporte, Lobos, Cura)..." value="${esc(state.classQuery)}" />
        <div class="chip-row">
          ${groups.map((g) => `<button class="chip ${state.classGroup === g ? "active" : ""}" data-cls-group="${g}">${g}</button>`).join("")}
        </div>
      </div>

      <div class="grid-2">
        ${list.map((c) => `
          <div class="card">
            <div class="card-header">
              <div style="display:flex;align-items:center;gap:10px;">
                <span style="font-size:1.45rem;">${c.icone}</span>
                <div>
                  <h3 class="card-title">${esc(c.nome)}</h3>
                  <div style="font-size:0.78rem;color:var(--gold);">${esc(c.papel)}</div>
                </div>
              </div>
              <button class="btn btn-sm" data-build-class="${c.id}">🧪 Simular</button>
            </div>
            <div class="ability-list" style="margin-bottom:12px;">
              <div class="ability-item"><strong>1. ${esc(c.h1.nome)} <span style="color:var(--text-muted);font-weight:400;">(${c.h1.cd} s)</span></strong><p>${esc(c.h1.desc)}</p></div>
              <div class="ability-item active-skill"><strong>2. ${esc(c.h2.nome)} <span style="color:var(--text-muted);font-weight:400;">(${c.h2.cd} s)</span></strong><p>${esc(c.h2.desc)}</p></div>
              <div class="ability-item" style="border-left-color:var(--gold);"><strong>3. ${esc(c.h3.nome)} <span style="color:var(--text-muted);font-weight:400;">(${c.h3.cd} s)</span></strong><p>${esc(c.h3.desc)}</p></div>
            </div>
            <div style="font-size:0.78rem;color:var(--text-muted);">
              <strong>Ramos de talento:</strong> ${c.talentos.map(esc).join(" · ")}
            </div>
            ${c.extra ? `<div class="callout" style="margin-top:10px;padding:8px 12px;font-size:0.8rem;"><strong>Bônus extra:</strong> ${esc(c.extra)}</div>` : ""}
          </div>
        `).join("")}
      </div>
    `;

    function updateXpCalc() {
      const lv = Number($("#calcLv").value);
      const off = Number($("#calcOff").value);
      $("#calcLvVal").textContent = lv;
      $("#calcOffVal").textContent = `${off} h`;
      const pts = Math.floor(lv / 2);
      const unlocks = "Todas as 3 habilidades disponíveis desde o início";
      $("#calcLvOut").innerHTML = `XP acumulada: <strong style="color:var(--gold);">${xpForLevel(lv)} XP</strong> · Talentos: <strong>${pts} pts</strong><br>${unlocks}${lv >= 10 ? " · <span style='color:var(--emerald);'>Especialização liberada!</span>" : ""}`;
      $("#calcOffOut").innerHTML = `XP descansada acumulada: <strong style="color:var(--cyan);">${Math.min(240, off * 5)} XP</strong> (teto 240 XP).<br>Dobra o ganho de XP de aventura até consumir o saldo.`;
    }
    $("#calcLv").addEventListener("input", updateXpCalc);
    $("#calcOff").addEventListener("input", updateXpCalc);
    updateXpCalc();

    $("#classSearch").addEventListener("input", (e) => {
      state.classQuery = e.target.value;
      renderClasses();
      const el = $("#classSearch");
      if (el) { el.focus(); el.setSelectionRange(el.value.length, el.value.length); }
    });
  }

  // ---------------- 5. SIMULADOR DE BUILD ----------------
  function renderSimulador() {
    const b = state.build;
    const race = RACES.find((r) => r.id === b.raceId) || RACES[0];
    const cls = CLASSES.find((c) => c.id === b.classId) || CLASSES[0];
    const maxPts = Math.floor(b.personalLevel / 2);
    const specCost = b.personalLevel >= 10 && b.spec !== "nenhuma" ? 1 : 0;
    const usedPts = b.ritmo + b.alcance + b.controle + specCost;

    const nivelVila = Math.max(1, Math.min(5, b.kingdomLevel));
    const poderVila = 1 + .10 * (nivelVila - 1);
    const duracaoVila = 1 + .05 * (nivelVila - 1);
    const recargaVila = 1 - .05 * (nivelVila - 1);
    const talentoCd = b.ritmo * 4 + (b.personalLevel >= 10 && b.spec === "disciplina" ? 5 : 0);
    const cdRed = Number((100 - (100 - talentoCd) * recargaVila).toFixed(1));
    const rngBoost = b.alcance * 5 + (b.personalLevel >= 10 && b.spec === "versatilidade" ? 5 : 0);
    const durBoost = Number((((1 + (b.controle * 10 + (b.personalLevel >= 10 && b.spec === "versatilidade" ? 5 : 0)) / 100) * duracaoVila - 1) * 100).toFixed(1));

    const h1Open = true;
    const h2Open = true;
    const h3Open = true;
    const stageIdx = b.weaponStage - 1;

    const adjCd = (cd) => fmtNum(Number((cd * (1 - cdRed / 100)).toFixed(1)));

    const alerts = [];
    if (race.tagsFraqueza.includes("Sol")) alerts.push("☀ <strong>Atenção ao Sol:</strong> Comece com capacete comum para atrasar a queima e conquiste proteção total (Couro completo, Capuz, Sombrinha, Ataduras ou Elixir).");
    if (race.id === "tritao") alerts.push("💧 <strong>Hidratação do Tritão:</strong> Produza um Cantil das Marés e encante seu capacete com Afinidade Aquática para minerar em terra.");
    if (race.id === "humano") alerts.push("👑 <strong>Liderança Humana:</strong> Seu reino economiza 15% nos recursos exigidos para evoluir.");
    if (cls.id === "ladino" || cls.id === "assassino") alerts.push("🕵️ <strong>Mestre das Sombras:</strong> Espiões custam metade (50 coroas) e você ganha +25% ao investigar espiões.");
    if (cls.id === "paladino" || cls.id === "clerigo") alerts.push("⚖️ <strong>Vigilância Sagrada:</strong> +15% de chance ao investigar espiões no seu reino.");
    if (b.weaponStage === 2 && b.kingdomLevel < 3) alerts.push("🔨 <strong>Requisito da Arma II:</strong> Na regra v0.5.0 exige Reino nível 3 (Cidade) + 1 Netherite + 8 Diamantes.");
    if (b.weaponStage === 3 && b.kingdomLevel < 5) alerts.push("🏆 <strong>Requisito da Arma III:</strong> Na regra v0.5.0 exige Reino nível 5 (Reino) + 2 Netherites + 1 Troféu de Chefe.");
    if (usedPts > maxPts) alerts.push(`⚠️ <strong>Pontos excedidos:</strong> Você distribuiu ${usedPts} pontos, mas o nível ${b.personalLevel} concede no máximo ${maxPts}.`);

    const summaryText = `Build REINOS: ${race.nome} (${race.coracoes} corações) + ${cls.nome} | Nv Pessoal ${b.personalLevel} / Reino Nv ${b.kingdomLevel} | ${race.arma.nome} Estágio ${["I", "II", "III"][stageIdx]} (${fmtNum(race.arma.dano[stageIdx])} dano) | Talentos: Ritmo ${b.ritmo}, Alcance ${b.alcance}, Controle ${b.controle}${b.personalLevel >= 10 && b.spec !== "nenhuma" ? ", Esp: " + b.spec : ""} | Recarga -${cdRed}%, Alcance +${rngBoost}%, Duração +${durBoost}%`;

    $("#view-simulador").innerHTML = `
      <div class="page-header">
        <div>
          <div class="eyebrow">Planejador Interativo de Personagem</div>
          <h1 class="page-title">Simulador de Origem &amp; Build</h1>
          <p class="page-desc">Combine qualquer uma das 20 raças com qualquer uma das 16 classes, ajuste nível pessoal, reino e talentos e veja recargas e sinergias ao vivo.</p>
        </div>
        <button class="btn btn-primary" id="copyBuildBtn">📋 Copiar Resumo da Build</button>
      </div>

      <div class="grid-2" style="align-items:start;">
        <div class="card" style="display:flex;flex-direction:column;gap:14px;">
          <h3 class="card-title">⚙️ Configurar Personagem</h3>

          <div class="grid-2">
            <div>
              <label style="font-size:0.78rem;color:var(--text-secondary);display:block;margin-bottom:5px;">Raça (Compêndio)</label>
              <select class="filter-select" style="width:100%;" id="simRace">
                ${RACES.map((r) => `<option value="${r.id}" ${b.raceId === r.id ? "selected" : ""}>${r.num} · ${esc(r.nome)} (${r.coracoes} ♥)</option>`).join("")}
              </select>
            </div>
            <div>
              <label style="font-size:0.78rem;color:var(--text-secondary);display:block;margin-bottom:5px;">Classe (Independente)</label>
              <select class="filter-select" style="width:100%;" id="simClass">
                ${CLASSES.map((c) => `<option value="${c.id}" ${b.classId === c.id ? "selected" : ""}>${c.icone} ${esc(c.nome)} (${esc(c.papel)})</option>`).join("")}
              </select>
            </div>
          </div>

          <div class="grid-2">
            <div>
              <label style="font-size:0.78rem;color:var(--text-secondary);">Nível Pessoal: <strong style="color:var(--gold);">${b.personalLevel}</strong> (${maxPts} pts de talento)</label>
              <input type="range" id="simPersonalLv" min="1" max="20" value="${b.personalLevel}" style="width:100%;accent-color:var(--gold);" />
            </div>
            <div>
              <label style="font-size:0.78rem;color:var(--text-secondary);">Nível do Reino: <strong style="color:var(--cyan);">${b.kingdomLevel} (${KINGDOMS[Math.min(5, b.kingdomLevel - 1)].nome})</strong></label>
              <input type="range" id="simKingdomLv" min="1" max="6" value="${b.kingdomLevel}" style="width:100%;accent-color:var(--cyan);" />
            </div>
          </div>

          <div>
            <label style="font-size:0.78rem;color:var(--text-secondary);display:block;margin-bottom:6px;">Estágio da Arma Racial (${esc(race.arma.nome)})</label>
            <div class="segmented" style="width:100%;display:grid;grid-template-columns:repeat(3,1fr);">
              ${[1, 2, 3].map((st) => `<button class="${b.weaponStage === st ? "active" : ""}" data-sim-stage="${st}">Estágio ${["I", "II", "III"][st - 1]} (${fmtNum(race.arma.dano[st - 1])} dano)</button>`).join("")}
            </div>
          </div>

          <div style="padding:14px;background:var(--bg-surface);border-radius:10px;border:1px solid var(--border);">
            <div style="display:flex;justify-content:space-between;margin-bottom:10px;font-size:0.82rem;">
              <strong>Árvore de Talentos (/talentos)</strong>
              <span style="color:${usedPts > maxPts ? "var(--rose)" : "var(--emerald)"};font-weight:700;">${usedPts} / ${maxPts} pts usados</span>
            </div>
            <div class="grid-3" style="gap:10px;">
              <div>
                <div style="font-size:0.75rem;color:var(--text-secondary);">Ritmo: <strong>${b.ritmo}/3</strong> (−${b.ritmo * 4}% CD)</div>
                <input type="range" id="simRitmo" min="0" max="3" value="${b.ritmo}" style="width:100%;accent-color:var(--gold);" />
              </div>
              <div>
                <div style="font-size:0.75rem;color:var(--text-secondary);">Alcance: <strong>${b.alcance}/3</strong> (+${b.alcance * 5}%)</div>
                <input type="range" id="simAlcance" min="0" max="3" value="${b.alcance}" style="width:100%;accent-color:var(--gold);" />
              </div>
              <div>
                <div style="font-size:0.75rem;color:var(--text-secondary);">Controle: <strong>${b.controle}/3</strong> (+${b.controle * 10}% dur.)</div>
                <input type="range" id="simControle" min="0" max="3" value="${b.controle}" style="width:100%;accent-color:var(--gold);" />
              </div>
            </div>
            <div style="margin-top:12px;">
              <label style="font-size:0.76rem;color:var(--text-secondary);display:block;margin-bottom:5px;">
                Especialização (custa 1 pt · exige Nível Pessoal ≥ 10 ${b.personalLevel < 10 ? "— bloqueada" : "— liberada"}):
              </label>
              <select class="filter-select" style="width:100%;" id="simSpec" ${b.personalLevel < 10 ? "disabled" : ""}>
                <option value="nenhuma" ${b.spec === "nenhuma" ? "selected" : ""}>Nenhuma</option>
                <option value="disciplina" ${b.spec === "disciplina" ? "selected" : ""}>Disciplina (−5% recarga adicional)</option>
                <option value="versatilidade" ${b.spec === "versatilidade" ? "selected" : ""}>Versatilidade (+5% alcance e +5% duração)</option>
              </select>
            </div>
          </div>
        </div>

        <div style="display:flex;flex-direction:column;gap:16px;">
          <div class="card" style="border-color:${race.cor};">
            <div style="display:flex;align-items:center;gap:14px;margin-bottom:14px;">
              <div class="race-emblem" style="--race-color:${race.cor}">${race.svg}</div>
              <div>
                <div class="eyebrow" style="margin-bottom:2px;">Ficha Combinada</div>
                <h2 style="margin:0;font-family:var(--font-display);font-size:1.45rem;">${esc(race.nome)} · ${esc(cls.nome)}</h2>
                <div class="heart-bar">${heartsHtml(race.coracoes)} <span style="margin-left:6px;font-size:0.8rem;font-weight:700;">${race.coracoes} ♥ (${race.coracoes * 2} HP)</span></div>
              </div>
            </div>

            <div class="grid-3" style="margin-bottom:14px;">
              <div style="padding:10px;background:var(--bg-surface);border-radius:8px;border:1px solid var(--border);">
                <div style="font-size:0.72rem;color:var(--text-muted);">RECARGA CLASSE</div>
                <div style="font-size:1.2rem;font-weight:700;color:var(--emerald);">−${cdRed}%</div>
              </div>
              <div style="padding:10px;background:var(--bg-surface);border-radius:8px;border:1px solid var(--border);">
                <div style="font-size:0.72rem;color:var(--text-muted);">ALCANCE / ÁREA</div>
                <div style="font-size:1.2rem;font-weight:700;color:var(--cyan);">+${rngBoost}%</div>
              </div>
              <div style="padding:10px;background:var(--bg-surface);border-radius:8px;border:1px solid var(--border);">
                <div style="font-size:0.72rem;color:var(--text-muted);">DURAÇÃO EFEITOS</div>
                <div style="font-size:1.2rem;font-weight:700;color:var(--purple);">+${durBoost}%</div>
              </div>
            </div>

            <div class="weapon-box" style="margin-bottom:14px;padding:14px;">
              <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;">
                <strong>🗡️ ${esc(race.arma.nome)} · Estágio ${["I", "II", "III"][stageIdx]}</strong>
                <span style="font-family:var(--font-mono);color:var(--gold);font-weight:700;">${fmtNum(race.arma.dano[stageIdx])} DANO</span>
              </div>
              <p style="margin:6px 0 0;font-size:0.83rem;color:var(--text-secondary);">${esc(race.arma.estagios[stageIdx])}</p>
            </div>

            <h4 class="detail-section-title">Habilidades de ${esc(cls.nome)} (vila + talentos)</h4><p class="tool-note">Potência pela vila: +${Math.round((poderVila - 1) * 100)}%. As descrições usam os valores base do Acampamento; as recargas abaixo já estão ajustadas. Curva de referência da integração.</p>
            <div class="ability-list">
              <div class="ability-item" style="${!h1Open ? "opacity:0.45;" : ""}">
                <strong>1. ${esc(cls.h1.nome)} · ${h1Open ? `<span style="color:var(--emerald);">${adjCd(cls.h1.cd)} s</span>` : `<span style="color:var(--rose);">Bloqueada (Vila ou Nv 4)</span>`}</strong>
                <p>${esc(cls.h1.desc)}</p>
              </div>
              <div class="ability-item active-skill" style="${!h2Open ? "opacity:0.45;" : ""}">
                <strong>2. ${esc(cls.h2.nome)} · ${h2Open ? `<span style="color:var(--cyan);">${adjCd(cls.h2.cd)} s</span>` : `<span style="color:var(--rose);">Bloqueada (Cidade ou Nv 9)</span>`}</strong>
                <p>${esc(cls.h2.desc)}</p>
              </div>
              <div class="ability-item" style="border-left-color:var(--gold);${!h3Open ? "opacity:0.45;" : ""}">
                <strong>3. ${esc(cls.h3.nome)} · ${h3Open ? `<span style="color:var(--gold);">${adjCd(cls.h3.cd)} s</span>` : `<span style="color:var(--rose);">Bloqueada (Reino ou Nv 15)</span>`}</strong>
                <p>${esc(cls.h3.desc)}</p>
              </div>
            </div>
          </div>

          ${alerts.length ? `<div class="card"><h4 class="detail-section-title">Notas &amp; Sinergias da Build</h4><div style="display:flex;flex-direction:column;gap:8px;">${alerts.map((a) => `<div class="callout" style="padding:10px 12px;">${a}</div>`).join("")}</div></div>` : ""}
        </div>
      </div>
    `;

    $("#simRace").addEventListener("change", (e) => { b.raceId = e.target.value; renderSimulador(); });
    $("#simClass").addEventListener("change", (e) => { b.classId = e.target.value; renderSimulador(); });
    $("#simPersonalLv").addEventListener("input", (e) => { b.personalLevel = Number(e.target.value); renderSimulador(); });
    $("#simKingdomLv").addEventListener("input", (e) => { b.kingdomLevel = Number(e.target.value); renderSimulador(); });
    $("#simRitmo").addEventListener("input", (e) => { b.ritmo = Number(e.target.value); renderSimulador(); });
    $("#simAlcance").addEventListener("input", (e) => { b.alcance = Number(e.target.value); renderSimulador(); });
    $("#simControle").addEventListener("input", (e) => { b.controle = Number(e.target.value); renderSimulador(); });
    $("#simSpec").addEventListener("change", (e) => { b.spec = e.target.value; renderSimulador(); });
    $$("[data-sim-stage]").forEach((btn) => btn.addEventListener("click", () => { b.weaponStage = Number(btn.dataset.simStage); renderSimulador(); }));
    $("#copyBuildBtn").addEventListener("click", () => copyText(summaryText, "Resumo da build copiado!"));
  }

  // ---------------- 6. REINOS & EVOLUÇÃO ----------------
  function renderReinos() {
    const lvObj = KINGDOMS.find((k) => k.nivel === state.kingdomLevel) || KINGDOMS[1];
    const checks = getSavedChecks("kingdom_lv_" + lvObj.nivel);
    const mult = state.kingdomHumanDiscount ? 0.85 : 1;

    $("#view-reinos").innerHTML = `
      <div class="page-header">
        <div>
          <div class="eyebrow">Evolução por Construção Real · /reino requisitos</div>
          <h1 class="page-title">Reinos, Cidadãos &amp; Obras</h1>
          <p class="page-desc">
            Os jogadores constroem o próprio reino. Os raios abaixo são os territórios de jogadores da integração atual; reinos NPC usam outra escala. Não é possível pular níveis.
          </p>
        </div>
      </div>

      <div class="toolbar" style="justify-content:space-between;">
        <div class="chip-row">
          ${KINGDOMS.map((k) => `<button class="chip ${state.kingdomLevel === k.nivel ? "active" : ""}" data-klv="${k.nivel}">Nv ${k.nivel} · ${esc(k.nome)}</button>`).join("")}
        </div>
        <label style="display:flex;align-items:center;gap:8px;font-size:0.83rem;cursor:pointer;">
          <input type="checkbox" id="humanDiscCheck" ${state.kingdomHumanDiscount ? "checked" : ""} style="accent-color:var(--gold);" />
          <span>Aplicar Liderança Humana (−15% estoque)</span>
        </label>
      </div>

      <div class="grid-2" style="margin-bottom:20px;">
        <div class="card" style="border-color:var(--border-gold);">
          <div class="card-header">
            <h2 class="card-title">👑 Nível ${lvObj.nivel}: ${esc(lvObj.nome)}</h2>
            <span class="pill pill-gold">Raio ${lvObj.raio} blocos · ${lvObj.cidadaos} cidadãos</span>
          </div>
          <div style="display:flex;flex-wrap:wrap;gap:10px;margin-bottom:14px;">
            <span class="pill pill-cyan">⚒ Evolução: ${lvObj.nivel === 1 ? "Fundação" : "Objetivos + obra dos cidadãos"}</span>
            ${lvObj.estoque.length ? lvObj.estoque.map((e) => `<span class="pill pill-live">📦 ${Math.ceil(e.qtd * mult)} ${esc(e.item)}</span>`).join("") : `<span class="pill pill-muted">Sem custo de estoque</span>`}
          </div>

          <h4 class="detail-section-title">Checklist de Construções &amp; Missão (Salvo)</h4>
          <div style="display:flex;flex-direction:column;gap:8px;">
            ${lvObj.construcoes.map((c, i) => `
              <label class="check-item ${checks["c" + i] ? "checked" : ""}">
                <input type="checkbox" data-check-key="kingdom_lv_${lvObj.nivel}" data-check-id="c${i}" ${checks["c" + i] ? "checked" : ""} />
                <span style="font-size:0.85rem;">${esc(c)}</span>
              </label>
            `).join("")}
            <label class="check-item ${checks["missao"] ? "checked" : ""}" style="border-left:3px solid var(--gold);">
              <input type="checkbox" data-check-key="kingdom_lv_${lvObj.nivel}" data-check-id="missao" ${checks["missao"] ? "checked" : ""} />
              <span style="font-size:0.85rem;"><strong>Missão do Reino:</strong> ${esc(lvObj.missao)}</span>
            </label>
          </div>
        </div>

        <div class="card">
          <div class="card-header"><h3 class="card-title">🔓 Desbloqueios &amp; Ajuda de Obras</h3></div>
          <ul style="margin:0 0 16px;padding-left:18px;font-size:0.87rem;color:var(--text-secondary);">
            ${lvObj.desbloqueios.map((d) => `<li style="margin-bottom:5px;">${esc(d)}</li>`).join("")}
          </ul>
          <h4 class="detail-section-title">Ferramentas dos Trabalhadores</h4>
          <div style="display:flex;flex-direction:column;gap:8px;font-size:0.84rem;color:var(--text-secondary);">
            <div class="callout info" style="padding:10px 12px;"><strong>/reino obra</strong> — Constrói <code>estradas</code>, <code>luzes</code>, <code>palicada</code> ou <code>fazenda</code> (9×9) usando o estoque, sem quebrar blocos dos jogadores.</div>
            <div class="callout" style="padding:10px 12px;"><strong>/reino molde</strong> — Salva uma construção sua (até 21×32×21) e manda os cidadãos replicarem na direção em que você olhar.</div>
            <div class="callout" style="padding:10px 12px;"><strong>/reino ajudantes</strong> — Abastece seu baú de obra com <strong>32 tábuas + 32 pedregulhos/min</strong> do estoque e dá <strong>Pressa I</strong> no território.</div>
          </div>
        </div>
      </div>

      <div class="grid-2">
        <div class="card">
          <div class="card-header"><h3 class="card-title">👷 As 7 Profissões dos Cidadãos</h3><span class="pill pill-muted">Máx. 10 físicos</span></div>
          <p style="font-size:0.82rem;color:var(--text-secondary);margin-top:0;">
            Produção ganha <strong>+10% por nível acima de 1</strong> (acumula até 48 h offline). Cidadãos diurnos trabalham 7h–12h e 13h–17h;
            <strong>Elfo Sombrio, Morto-vivo, Licantropo e Vampiro</strong> vivem em horário invertido (+12 h).
          </p>
          <div class="table-wrap">
            <table>
              <thead><tr><th>Profissão</th><th>Nv</th><th>Produção base</th><th>Regra</th></tr></thead>
              <tbody>
                ${PROFESSIONS.map((p) => `<tr><td><strong>${esc(p.nome)}</strong></td><td>${p.nivel}</td><td style="color:var(--emerald);">${esc(p.prod)}</td><td>${esc(p.nota)}</td></tr>`).join("")}
              </tbody>
            </table>
          </div>
        </div>

        <div class="card">
          <div class="card-header"><h3 class="card-title">💰 Calculadora de Impostos &amp; Estoque Offline</h3></div>
          <div style="display:flex;flex-direction:column;gap:12px;">
            <div>
              <label style="font-size:0.8rem;color:var(--text-secondary);">Horas offline (teto 48 h): <strong id="prodHVal">24 h</strong></label>
              <input type="range" id="prodH" min="1" max="48" value="24" style="width:100%;accent-color:var(--gold);" />
            </div>
            <div>
              <label style="font-size:0.8rem;color:var(--text-secondary);">Taxa de impostos (/reino impostos): <strong id="prodTaxVal">1,0×</strong></label>
              <input type="range" id="prodTax" min="5" max="20" value="10" style="width:100%;accent-color:var(--cyan);" />
            </div>
            <div id="prodOut" style="padding:14px;background:var(--bg-surface);border-radius:10px;border:1px solid var(--border);font-size:0.86rem;"></div>
            <div class="callout info">
              <strong>Proteção total do território:</strong> Dentro do raio do reino, estranhos não quebram blocos, não abrem baús (exceto Ladino com <em>Arrombar</em>), e TNT/creeper/fogo/lava/pistões/animais ficam protegidos mesmo durante guerra.
            </div>
          </div>
        </div>
      </div>
    `;

    $("#humanDiscCheck").addEventListener("change", (e) => { state.kingdomHumanDiscount = e.target.checked; renderReinos(); });

    function updateProd() {
      const h = Number($("#prodH").value);
      const tax = Number($("#prodTax").value) / 10;
      $("#prodHVal").textContent = `${h} h`;
      $("#prodTaxVal").textContent = `${fmtNum(tax)}×`;
      const bonus = 1 + 0.1 * (lvObj.nivel - 1);
      const crowns = Math.round(lvObj.cidadaos * 0.25 * bonus * tax * h);
      const foodDay = lvObj.cidadaos;
      const wood = Math.round(6 * bonus * h);
      const stone = lvObj.nivel >= 3 ? Math.round(16 * bonus * h) : 0;
      const iron = lvObj.nivel >= 3 ? Math.round(2.5 * bonus * h) : 0;
      $("#prodOut").innerHTML = `
        <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;">
          <div>🪙 <strong>Impostos (${lvObj.cidadaos} cid.):</strong> <span style="color:var(--gold);">${crowns} coroas</span></div>
          <div>🍖 <strong>Consumo do povo:</strong> <span style="color:var(--rose);">${foodDay} comida/dia</span></div>
          <div>🪵 <strong>1 Lenhador:</strong> ${wood} madeira</div>
          <div>🪨 <strong>1 Minerador + Ferreiro:</strong> ${stone} pedra · ${iron} ferro</div>
        </div>
        <div style="font-size:0.76rem;color:var(--text-muted);margin-top:8px;">
          ${tax > 1.3 ? "⚠️ Impostos altos derrubam a lealdade do povo (abaixo de 30 há risco de traição!)." : tax < 0.9 ? "💚 Impostos baixos elevam o humor e a lealdade." : "⚖️ Taxa equilibrada para manter lealdade estável."}
        </div>
      `;
    }
    $("#prodH").addEventListener("input", updateProd);
    $("#prodTax").addEventListener("input", updateProd);
    updateProd();
  }

  // ---------------- 7. DIPLOMACIA, GUERRA & ESPIÕES ----------------
  function renderDiplomacia() {
    const cs = state.counterSpy;
    const base = 25;
    const clsBonus = cs.cls === "furtivo" ? 25 : cs.cls === "sagrado" ? 15 : 0;
    const capBonus = cs.level >= 3 ? 20 : 0;
    const clueBonus = cs.clues * 10;
    const totalChance = Math.min(90, base + clsBonus + capBonus + clueBonus);
    const invCost = 20 * cs.level;

    $("#view-diplomacia").innerHTML = `
      <div class="page-header">
        <div>
          <div class="eyebrow">Política, Conflitos, Intrigas &amp; Dinastias</div>
          <h1 class="page-title">Diplomacia, Guerra, Espiões &amp; Casamentos</h1>
          <p class="page-desc">Regras de PvP protegido, 4 reinos NPC com personalidades próprias, raids, contrainformação e herdeiros regentes.</p>
        </div>
      </div>

      <div class="grid-3" style="margin-bottom:20px;">
        <div class="card">
          <div class="card-header"><h3 class="card-title">⚔️ Regras de Guerra &amp; PvP</h3></div>
          <ul style="margin:0;padding-left:18px;font-size:0.85rem;color:var(--text-secondary);">
            <li><strong>PvP só em guerra:</strong> jogadores de reinos diferentes só lutam se houver guerra declarada.</li>
            <li><strong>Proteção aos pequenos:</strong> diferença de <strong>2+ níveis</strong> bloqueia ataques contra o reino menor.</li>
            <li><strong>Proteção de novatos:</strong> reinos recém-fundados ficam <strong>3 dias reais</strong> imunes a guerra/raid de NPCs.</li>
            <li><strong>Bússola de Guerra:</strong> entregue aos dois lados ao declarar guerra (<code>/reino bussola</code>) e some com a paz (3 dias de trégua).</li>
          </ul>
        </div>

        <div class="card">
          <div class="card-header"><h3 class="card-title">🏴 Personalidades NPC (4 Reinos)</h3></div>
          <div style="display:flex;flex-direction:column;gap:7px;font-size:0.84rem;color:var(--text-secondary);">
            <div><strong style="color:var(--emerald);">Mercador (+10):</strong> paga +15% e dá 2× reputação no comércio.</div>
            <div><strong style="color:var(--amber);">Expansionista (−10):</strong> evolui rápido (3 dias/nível até nv 6).</div>
            <div><strong style="color:var(--rose);">Bárbaro (−60):</strong> sempre hostil, não comercia nem faz aliança.</div>
            <div><strong style="color:var(--purple);">Místico (0):</strong> neutro e equilibrado (4,5 dias/nível).</div>
          </div>
          <div class="callout danger" style="margin-top:10px;padding:9px 12px;font-size:0.8rem;">
            <strong>Pares Inimigos (−20 rep inicial):</strong> Elfo×Orc · Elfo×Goblin · Anão×Goblin · Tritão×Draconiano · Morto-vivo×Fada.
          </div>
        </div>

        <div class="card">
          <div class="card-header"><h3 class="card-title">💍 Casamentos &amp; Dinastias</h3></div>
          <ul style="margin:0;padding-left:18px;font-size:0.85rem;color:var(--text-secondary);">
            <li><strong>Casar com jogador:</strong> gera aliança automática e acesso ao território do cônjuge.</li>
            <li><strong>Nobre NPC (/casar nobre):</strong> exige reino nível <strong>Cidade (3)+</strong>.</li>
            <li><strong>Herdeiros:</strong> nascem após 2 dias; viram <strong>Adultos em 14 dias</strong> e podem assumir como <strong>Regentes</strong> se o soberano ficar 10 dias offline.</li>
            <li><strong>Intrigas (/casar intrigas):</strong> opcional (exige aceite de ambos) — casos secretos, escândalos e bastardos.</li>
          </ul>
        </div>
      </div>

      <div class="grid-2">
        <div class="card" style="border-color:var(--border-gold);">
          <div class="card-header">
            <h3 class="card-title">🕵️ Simulador de Contrainformação (/reino investigar)</h3>
            <span class="pill pill-gold">Custo: ${invCost} coroas</span>
          </div>
          <div class="grid-3" style="margin-bottom:14px;">
            <div>
              <label style="font-size:0.76rem;color:var(--text-secondary);display:block;margin-bottom:4px;">Sua Classe</label>
              <select class="filter-select" style="width:100%;" id="csCls">
                <option value="outro" ${cs.cls === "outro" ? "selected" : ""}>Outra (+0%)</option>
                <option value="furtivo" ${cs.cls === "furtivo" ? "selected" : ""}>Ladino / Assassino (+25%)</option>
                <option value="sagrado" ${cs.cls === "sagrado" ? "selected" : ""}>Clérigo / Paladino (+15%)</option>
              </select>
            </div>
            <div>
              <label style="font-size:0.76rem;color:var(--text-secondary);display:block;margin-bottom:4px;">Nível do Reino: ${cs.level}</label>
              <input type="range" id="csLv" min="1" max="6" value="${cs.level}" style="width:100%;accent-color:var(--gold);" />
              <div style="font-size:0.72rem;color:var(--text-muted);">${cs.level >= 3 ? "Capitão da Guarda (+20%)" : "Sem Capitão (< nv 3)"}</div>
            </div>
            <div>
              <label style="font-size:0.76rem;color:var(--text-secondary);display:block;margin-bottom:4px;">Pistas recentes: ${cs.clues}/4</label>
              <input type="range" id="csClues" min="0" max="4" value="${cs.clues}" style="width:100%;accent-color:var(--cyan);" />
              <div style="font-size:0.72rem;color:var(--text-muted);">+${clueBonus}% de bônus</div>
            </div>
          </div>
          <div style="padding:14px;background:var(--bg-surface);border-radius:10px;border:1px solid var(--border);">
            <div style="display:flex;justify-content:space-between;margin-bottom:6px;">
              <span>Chance de descobrir o espião (teto 90%):</span>
              <strong style="color:var(--emerald);font-size:1.1rem;">${totalChance}%</strong>
            </div>
            <div class="bar-track"><div class="bar-fill" style="width:${totalChance}%;background:var(--emerald);"></div></div>
            <div style="font-size:0.8rem;color:var(--text-secondary);margin-top:8px;">
              Ao capturar, escolha com <code>/reino espiao</code>: <strong>prender</strong>, <strong>expulsar</strong>, <strong>executar</strong> (+5 lealdade) ou transformar em <strong>agente duplo</strong> (envia dados falsos e espiona de volta!).
            </div>
          </div>
        </div>

        <div class="card">
          <div class="card-header"><h3 class="card-title">🎭 Operações de Espiões &amp; Raids</h3></div>
          <div style="font-size:0.85rem;color:var(--text-secondary);display:flex;flex-direction:column;gap:8px;">
            <div><strong>Enviar espião (/espiao enviar):</strong> custa <strong>100 coroas</strong> (50 p/ Ladino/Assassino). 1 dia viajando + 2 dias disfarçado; faz até 3 ações:</div>
            <div class="chip-row">
              <span class="pill pill-danger">Roubar 35% (até 10% estoque)</span>
              <span class="pill pill-proposta">Sabotar 25% (1/4 comida, −5 lealdade)</span>
              <span class="pill pill-cyan">Vazar 25% (coords &amp; estoque)</span>
              <span class="pill pill-design">Incitar 15% (−15 lealdade)</span>
            </div>
            <div style="margin-top:6px;"><strong>Raids NPC (em guerra, 10 min):</strong> <code>2 + nívelNPC</code> saqueadores (<strong>+2</strong> se houver espião infiltrado abrindo o portão).</div>
            <div>• <strong>Vitória:</strong> +20 × tamanho em coroas + lealdade.<br>• <strong>Derrota:</strong> saqueadores levam 10% de cada item do estoque.</div>
            <div><strong>Economia extra:</strong> <code>/mercado</code> (taxa 5% vai pro tesouro do reino), <code>/recompensa</code> (mín. 50 coroas) e <code>/carta</code> (correio offline).</div>
          </div>
        </div>
      </div>
    `;

    $("#csCls").addEventListener("change", (e) => { cs.cls = e.target.value; renderDiplomacia(); });
    $("#csLv").addEventListener("input", (e) => { cs.level = Number(e.target.value); renderDiplomacia(); });
    $("#csClues").addEventListener("input", (e) => { cs.clues = Number(e.target.value); renderDiplomacia(); });
  }

  // ---------------- 8. ARQUITETURA DAS BASES ----------------
  function renderArquitetura() {
    const definidas = RACES.filter((r) => r.arquitetura.estado === "definida");
    const pendentes = RACES.filter((r) => r.arquitetura.estado === "pendente");

    $("#view-arquitetura").innerHTML = `
      <div class="page-header">
        <div>
          <div class="eyebrow">Direção Artística Consolidada · Páginas 24–25 do Compêndio</div>
          <h1 class="page-title">Arquitetura &amp; Identidade das Bases</h1>
          <p class="page-desc">Linguagens arquitetônicas por raça, princípios de preservação de terreno e separação clara entre referências e capturas reais.</p>
        </div>
      </div>

      <div class="grid-3" style="margin-bottom:22px;">
        ${window.REINOS_ARCH_PRINCIPLES.map((p) => `
          <div class="card">
            <h3 class="card-title" style="color:var(--gold);margin-bottom:6px;">${esc(p.titulo)}</h3>
            <p style="margin:0;font-size:0.85rem;color:var(--text-secondary);">${esc(p.texto)}</p>
          </div>
        `).join("")}
      </div>

      <h2 style="font-family:var(--font-display);margin:0 0 14px;">15 Linguagens Arquitetônicas Definidas</h2>
      <div class="grid-3" style="margin-bottom:24px;">
        ${definidas.map((r) => `
          <div class="card" style="border-top:3px solid ${r.cor};cursor:pointer;" data-open-race="${r.id}">
            <div style="display:flex;align-items:center;gap:10px;margin-bottom:8px;">
              <span style="font-size:1.3rem;">${r.icone}</span>
              <div>
                <div style="font-size:0.7rem;color:var(--text-muted);font-family:var(--font-mono);">RAÇA ${r.num}</div>
                <strong style="font-family:var(--font-display);font-size:1.05rem;">${esc(r.nome)}</strong>
              </div>
            </div>
            <p style="margin:0;font-size:0.85rem;color:var(--text-secondary);">${esc(r.arquitetura.resumo)}</p>
          </div>
        `).join("")}
      </div>

      <div class="grid-2">
        <div class="card" style="border-color:rgba(245,158,11,0.4);">
          <div class="card-header">
            <h3 class="card-title">⏳ 5 Novas Culturas (Arquitetura Pendente)</h3>
            <span class="pill pill-proposta">Não inventar</span>
          </div>
          <p style="font-size:0.86rem;color:var(--text-secondary);margin-top:0;">
            A arquitetura de <strong>${pendentes.map((r) => r.nome).join(", ")}</strong> ainda não foi detalhada e aprovada.
            As referências das 15 culturas anteriores não autorizam inventar projetos definitivos para essas cinco.
          </p>
          <div class="chip-row">
            ${pendentes.map((r) => `<button class="chip" data-open-race="${r.id}">${r.icone} ${esc(r.nome)}</button>`).join("")}
          </div>
        </div>

        <div class="card">
          <div class="card-header"><h3 class="card-title">📸 O Que Cada Imagem Comprova</h3></div>
          <ul style="margin:0;padding-left:18px;font-size:0.85rem;color:var(--text-secondary);">
            <li style="margin-bottom:6px;"><strong>Referências e conceitos:</strong> orientam a estética; não são capturas produzidas pelo plugin.</li>
            <li style="margin-bottom:6px;"><strong>Renderizações técnicas:</strong> ajudam a inspecionar geometria, mas não reproduzem iluminação/textura reais.</li>
            <li><strong>Capturas reais:</strong> somente imagens dentro do cliente Minecraft comprovam o resultado final no jogo.</li>
          </ul>
        </div>
      </div>
    `;
  }

  // ---------------- 9. BIOMAS & BESTIÁRIO ----------------
  function renderBiomas() {
    const types = ["Todos", "Passivo", "Montaria", "Neutro", "Hostil", "Chefe"];
    const filtered = CREATURES.filter((c) => {
      if (state.biomeFilter !== "todos") {
        const bObj = BIOMES.find((b) => b.id === state.biomeFilter);
        if (!c.biomas.includes(state.biomeFilter) && !(bObj && c.biomas.some((x) => x.toLowerCase().includes(bObj.nome.toLowerCase())))) return false;
      }
      if (state.creatureType !== "Todos" && c.tipo !== state.creatureType) return false;
      if (state.creatureTime !== "Todos" && c.hora !== state.creatureTime) return false;
      if (state.creatureQuery.trim()) {
        const q = state.creatureQuery.toLowerCase();
        const hay = `${c.nome} ${c.tipo} ${c.especial} ${c.drops} ${c.biomas.join(" ")}`.toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });

    const typePill = (t) => ({
      Passivo: "pill-live",
      Montaria: "pill-cyan",
      Neutro: "pill-proposta",
      Hostil: "pill-danger",
      Chefe: "pill-gold"
    }[t] || "pill-muted");

    $("#view-biomas").innerHTML = `
      <div class="page-header">
        <div>
          <div class="eyebrow">REINOS Mundo v0.1.0 · Gerador Próprio</div>
          <h1 class="page-title">7 Biomas de Raça &amp; Bestiário (24 Criaturas)</h1>
          <p class="page-desc">Clique em um bioma para filtrar as criaturas nativas dele, ou busque por drop, montaria e alimento de doma.</p>
        </div>
      </div>

      <div class="grid-4" style="margin-bottom:22px;">
        <div class="card" style="cursor:pointer;border-color:${state.biomeFilter === "todos" ? "var(--gold)" : "var(--border)"};" data-biome-sel="todos">
          <div style="font-size:1.3rem;">🌍</div>
          <strong style="font-family:var(--font-display);">Todos os Biomas</strong>
          <p style="margin:6px 0 0;font-size:0.8rem;color:var(--text-secondary);">Mostra todas as 24 criaturas do mundo, cavernas, oceanos e desertos.</p>
        </div>
        ${BIOMES.map((b) => `
          <div class="card" style="cursor:pointer;border-top:3px solid ${b.cor};border-color:${state.biomeFilter === b.id ? b.cor : "var(--border)"};background:${state.biomeFilter === b.id ? "var(--bg-elevated)" : "var(--bg-card)"};" data-biome-sel="${b.id}">
            <div style="display:flex;justify-content:space-between;align-items:center;">
              <span style="font-size:1.3rem;">${b.icone}</span>
              <span class="pill pill-muted">${esc(b.raca)}</span>
            </div>
            <strong style="font-family:var(--font-display);display:block;margin-top:6px;">${esc(b.nome)}</strong>
            <p style="margin:5px 0 0;font-size:0.78rem;color:var(--text-secondary);">${esc(b.visual)}</p>
          </div>
        `).join("")}
      </div>

      <div class="grid-2" style="margin-bottom:20px;">
        <div class="callout warn" style="margin:0;">
          <strong>👑 Ritual do Rei Lich (Chefe · 420 HP):</strong> À <strong>noite</strong>, nas <strong>Terras das Criptas</strong>, clique com <strong>4 Fragmentos de Filactério</strong> em Areia ou Terra das Almas. Dropa a <strong>Coroa do Rei Lich</strong> (troféu para Arma Racial Tier III).
        </div>
        <div class="callout info" style="margin:0;">
          <strong>🗿 Colosso de Bronze (Chefe · 500 HP):</strong> Spawn natural raro nos <strong>Picos Anões</strong>. Dropa o <strong>Coração de Bronze</strong> (troféu para Arma Racial Tier III).
        </div>
      </div>

      <div class="toolbar">
        <input class="filter-input" style="min-width:220px;flex:1;" id="creatureSearch" placeholder="Buscar criatura, drop ou item de doma (ex: Bacalhau, Filactério, Pena)..." value="${esc(state.creatureQuery)}" />
        <select class="filter-select" id="creatureTimeSel">
          <option value="Todos" ${state.creatureTime === "Todos" ? "selected" : ""}>Horário: Todos</option>
          <option value="Dia" ${state.creatureTime === "Dia" ? "selected" : ""}>Dia</option>
          <option value="Noite" ${state.creatureTime === "Noite" ? "selected" : ""}>Noite</option>
          <option value="Qualquer" ${state.creatureTime === "Qualquer" ? "selected" : ""}>Qualquer hora</option>
        </select>
        <div class="chip-row">
          ${types.map((t) => `<button class="chip ${state.creatureType === t ? "active" : ""}" data-ctype="${t}">${t}</button>`).join("")}
        </div>
      </div>

      <div class="grid-3">
        ${filtered.map((c) => `
          <div class="card">
            <div class="card-header" style="margin-bottom:8px;">
              <div>
                <h3 class="card-title">${esc(c.nome)}</h3>
                <div style="font-size:0.75rem;color:var(--text-muted);">${esc(c.lugar)} · ${esc(c.hora)} ${c.rig ? "· 🦴 Rig animado" : ""}</div>
              </div>
              <span class="pill ${typePill(c.tipo)}">${esc(c.tipo)}</span>
            </div>
            <div style="display:flex;gap:12px;font-size:0.8rem;margin-bottom:8px;font-family:var(--font-mono);">
              <span style="color:var(--rose);">♥ ${c.hp} HP (${c.hp / 2} ♥)</span>
              ${c.dano > 0 ? `<span style="color:var(--amber);">⚔ ${c.dano} dano</span>` : `<span style="color:var(--emerald);">Pacífico</span>`}
            </div>
            <p style="margin:0 0 8px;font-size:0.83rem;color:var(--text-primary);">${esc(c.especial)}</p>
            <div style="font-size:0.78rem;color:var(--text-secondary);"><strong>Drops:</strong> ${esc(c.drops)}</div>
            <div style="font-size:0.75rem;color:var(--text-muted);margin-top:4px;"><strong>Biomas:</strong> ${c.biomas.map((b) => (BIOMES.find((x) => x.id === b) || { nome: b }).nome).join(", ")}</div>
          </div>
        `).join("")}
      </div>
    `;

    $("#creatureSearch").addEventListener("input", (e) => {
      state.creatureQuery = e.target.value;
      renderBiomas();
      const el = $("#creatureSearch");
      if (el) { el.focus(); el.setSelectionRange(el.value.length, el.value.length); }
    });
    $("#creatureTimeSel").addEventListener("change", (e) => { state.creatureTime = e.target.value; renderBiomas(); });
  }

  // ---------------- 10. MAGIA, ITENS & RECEITAS ----------------
  function renderMagia() {
    const cats = ["Todos", "Magia", "Armas Mundo", "Sol & Água", "Culinária", "Móveis & Runas", "Blocos (×8)"];
    const list = RECIPES.filter((r) => {
      if (state.recipeCat !== "Todos" && r.cat !== state.recipeCat) return false;
      if (state.recipeQuery.trim()) {
        const q = state.recipeQuery.toLowerCase();
        if (!`${r.nome} ${r.receita} ${r.efeito} ${r.cat}`.toLowerCase().includes(q)) return false;
      }
      return true;
    });

    const spells = [
      { nome: "Varinha de Faíscas", cost: 12, fx: "🔥 Raio de fogo (22 bl · 4 dano + fogo)" },
      { nome: "Varinha de Brisa", cost: 18, fx: "💨 Impulso sem queda + empurra 5 bl" },
      { nome: "Cajado Glacial", cost: 30, fx: "❄️ Raio de gelo (24 bl · Lentidão III)" },
      { nome: "Grimório de Teleporte", cost: 35, fx: "🌀 Teleporta até 24 blocos" },
      { nome: "Cajado de Cura Natural", cost: 40, fx: "💚 Cura 6 HP em si + 4 HP aliados" }
    ];

    $("#view-magia").innerHTML = `
      <div class="page-header">
        <div>
          <div class="eyebrow">Grimório &amp; Livro de Receitas · REINOS Mundo</div>
          <h1 class="page-title">Magia, Armas, Culinária, Móveis &amp; Blocos</h1>
          <p class="page-desc">Teste a barra de mana interativa e pesquise todas as receitas de feitiços, itens de sol/hidratação, pratos, runas e 8 blocos customizados.</p>
        </div>
      </div>

      <div class="card" style="margin-bottom:20px;border-color:rgba(56,189,248,0.4);">
        <div class="card-header">
          <h2 class="card-title">✨ Simulador de Mana em Tempo Real</h2>
          <span class="pill pill-cyan">Regeneração: +2,5 mana/s</span>
        </div>
        <div style="display:flex;align-items:center;gap:14px;margin-bottom:12px;">
          <div class="bar-track" style="flex:1;height:14px;">
            <div class="bar-fill" id="manaBarFill" style="width:${state.mana}%;background:linear-gradient(90deg,#0284c7,#38bdf8);"></div>
          </div>
          <strong id="manaVal" style="font-family:var(--font-mono);color:var(--cyan);min-width:85px;">${Math.round(state.mana)} / 100</strong>
        </div>
        <div style="display:flex;flex-wrap:wrap;gap:8px;">
          ${spells.map((s) => `<button class="btn btn-sm" data-cast-cost="${s.cost}" data-cast-fx="${esc(s.fx)}">${esc(s.nome)} <span style="color:var(--cyan);">(${s.cost})</span></button>`).join("")}
        </div>
        <div id="manaLog" style="margin-top:10px;font-size:0.82rem;color:var(--text-secondary);">Clique em qualquer feitiço acima para simular o gasto e a regeneração de mana.</div>
      </div>

      <div class="toolbar">
        <input class="filter-input" style="min-width:220px;flex:1;" id="recipeSearch" placeholder="Buscar item, ingrediente (ex: Ametista, Estilhaço, Uva, Prismarinho)..." value="${esc(state.recipeQuery)}" />
        <div class="chip-row">
          ${cats.map((c) => `<button class="chip ${state.recipeCat === c ? "active" : ""}" data-rcat="${c}">${c}</button>`).join("")}
        </div>
      </div>

      <div class="grid-3">
        ${list.map((r) => `
          <div class="card">
            <div class="card-header" style="margin-bottom:6px;">
              <strong style="font-size:0.96rem;">${esc(r.nome)}</strong>
              <span class="pill pill-muted">${esc(r.cat)}</span>
            </div>
            <div style="font-size:0.78rem;color:var(--gold);font-family:var(--font-mono);margin-bottom:6px;">${esc(r.custo)}</div>
            <div style="padding:8px 10px;background:var(--bg-surface);border-radius:7px;border:1px solid var(--border);font-size:0.81rem;margin-bottom:8px;">
              <strong>Receita:</strong> ${esc(r.receita)}
            </div>
            <p style="margin:0;font-size:0.83rem;color:var(--text-secondary);">${esc(r.efeito)}</p>
          </div>
        `).join("")}
      </div>
    `;

    clearInterval(state.manaInterval);
    state.manaInterval = setInterval(() => {
      if (state.view !== "magia") return;
      if (state.mana < 100) {
        state.mana = Math.min(100, state.mana + 0.5);
        const fill = $("#manaBarFill");
        const val = $("#manaVal");
        if (fill) fill.style.width = `${state.mana}%`;
        if (val) val.textContent = `${Math.round(state.mana)} / 100`;
      }
    }, 200);

    $$("[data-cast-cost]").forEach((btn) => {
      btn.addEventListener("click", () => {
        const cost = Number(btn.dataset.castCost);
        if (state.mana < cost) {
          $("#manaLog").innerHTML = `<span style="color:var(--rose);">Mana insuficiente! Precisa de ${cost} (atual: ${Math.round(state.mana)}).</span>`;
          return;
        }
        state.mana -= cost;
        $("#manaBarFill").style.width = `${state.mana}%`;
        $("#manaVal").textContent = `${Math.round(state.mana)} / 100`;
        $("#manaLog").innerHTML = `<strong style="color:var(--cyan);">Conjurado:</strong> ${btn.dataset.castFx} (−${cost} mana)`;
      });
    });

    $("#recipeSearch").addEventListener("input", (e) => {
      state.recipeQuery = e.target.value;
      renderMagia();
      const el = $("#recipeSearch");
      if (el) { el.focus(); el.setSelectionRange(el.value.length, el.value.length); }
    });
  }

  // ---------------- 11. SOL & HIDRATAÇÃO ----------------
  function renderSobrevivencia() {
    const s = state.survSun;
    const w = state.survWater;

    let sunStatus = "";
    if (s.env !== "sol") {
      sunStatus = `<div class="callout" style="border-left-color:var(--emerald);background:rgba(61,214,140,0.08);"><strong>✅ Seguro!</strong> À noite, na chuva, na água ou na sombra (luz do céu &lt; 14), a exposição solar é zero.</div>`;
    } else if (["couro", "capuz", "sombrinha", "ataduras", "elixir"].includes(s.gear)) {
      const notes = {
        couro: "Armadura completa de couro (4 peças) concede proteção solar total.",
        capuz: "Capuz das Sombras (5 Couros + 1 Membrana de Phantom; no Compêndio, capuzes especiais vêm a partir da Vila) bloqueia totalmente o sol.",
        sombrinha: "Sombrinha Mágica na mão secundária protege 100%, mas ocupa o slot do escudo e bloqueia arco/besta/tridente.",
        ataduras: "Ataduras de Múmia (fabricadas só por Múmias) protegem totalmente por 20 minutos.",
        elixir: "Elixir de Filtro Solar (6 min) ou Forte com Cinzas de Vampiro (20 min) dá proteção total."
      };
      sunStatus = `<div class="callout" style="border-left-color:var(--emerald);background:rgba(61,214,140,0.08);"><strong>🛡️ Proteção Solar Total!</strong> ${notes[s.gear]}</div>`;
    } else if (s.race === "elfo_sombrio") {
      sunStatus = s.gear === "capacete"
        ? `<div class="callout warn"><strong>🕶️ Ofuscamento Atrasado (3×):</strong> Capacete comum triplica os limiares do Elfo Sombrio (Fraqueza 9, Lentidão 30, Escuridão 60, Cegueira 135). No Compêndio: −10% dano sob sol direto.</div>`
        : `<div class="callout danger"><strong>☀️ Ofuscado pelo Sol!</strong> Elfo Sombrio sem proteção acumula Fraqueza (3), Lentidão (10), Escuridão (20) e Cegueira (45).</div>`;
    } else {
      sunStatus = s.gear === "capacete"
        ? `<div class="callout warn"><strong>🔥 Queima Atrasada + Metade do Dano:</strong> Capacete comum aumenta o limite de ignição de 3 para 10 e reduz o dano de fogo solar pela metade — mas NÃO dá imunidade total.</div>`
        : `<div class="callout danger"><strong>🔥 Queimando no Sol!</strong> ${s.race === "vampiro" ? "Vampiro" : "Morto-vivo"} sem proteção entra em ignição rápida (limite 3). ${s.race === "vampiro" ? "Morrer queimado no sol dropa 1–2 Cinzas de Vampiro." : "Morto-vivo também sofre +30% de dano de fogo no Compêndio."}</div>`;
    }

    let rate = 0;
    if (w.env === "agua") rate = 10;
    else if (w.potion) rate = 0;
    else {
      let loss = 0.33;
      if (w.env === "quente") loss *= 3;
      if (w.env === "nether") loss *= 10;
      if (w.chest) loss *= 0.5;
      rate = -loss;
    }
    const secTo30 = rate < 0 ? Math.round(70 / Math.abs(rate)) : null;
    const secTo10 = rate < 0 ? Math.round(90 / Math.abs(rate)) : null;
    const mineSpeed = w.env === "agua" || w.helmet ? "Normal (100%)" : "5× mais lenta (20%)";
    const placeRate = w.env === "agua" ? "Normal (ilimitado)" : "Limitada a 2 blocos/s (1 a cada 500 ms)";

    $("#view-sobrevivencia").innerHTML = `
      <div class="page-header">
        <div>
          <div class="eyebrow">Mecânicas Ambientais · Exposicao.java &amp; TritaoBlocos.java</div>
          <h1 class="page-title">Guia Interativo: Sol &amp; Hidratação</h1>
          <p class="page-desc">Simule exatamente o que acontece com Vampiros, Mortos-vivos, Elfos Sombrios sob o sol e Tritões fora d'água.</p>
        </div>
      </div>

      <div class="grid-2">
        <div class="card">
          <div class="card-header"><h2 class="card-title">☀️ Simulador de Exposição Solar</h2></div>
          <div style="display:flex;flex-direction:column;gap:12px;">
            <div>
              <label style="font-size:0.78rem;color:var(--text-secondary);display:block;margin-bottom:4px;">Raça sensível</label>
              <select class="filter-select" style="width:100%;" id="sunRace">
                <option value="vampiro" ${s.race === "vampiro" ? "selected" : ""}>🦇 Vampiro</option>
                <option value="morto_vivo" ${s.race === "morto_vivo" ? "selected" : ""}>💀 Morto-vivo</option>
                <option value="elfo_sombrio" ${s.race === "elfo_sombrio" ? "selected" : ""}>🗡️ Elfo Sombrio</option>
              </select>
            </div>
            <div>
              <label style="font-size:0.78rem;color:var(--text-secondary);display:block;margin-bottom:4px;">Condição climática / local</label>
              <select class="filter-select" style="width:100%;" id="sunEnv">
                <option value="sol" ${s.env === "sol" ? "selected" : ""}>Sol direto (céu aberto de dia)</option>
                <option value="sombra" ${s.env === "sombra" ? "selected" : ""}>Noite, chuva, água ou sombra (luz céu &lt; 14)</option>
              </select>
            </div>
            <div>
              <label style="font-size:0.78rem;color:var(--text-secondary);display:block;margin-bottom:4px;">Proteção equipada / ativa</label>
              <select class="filter-select" style="width:100%;" id="sunGear">
                <option value="nenhum" ${s.gear === "nenhum" ? "selected" : ""}>Nenhuma proteção</option>
                <option value="capacete" ${s.gear === "capacete" ? "selected" : ""}>Capacete comum</option>
                <option value="couro" ${s.gear === "couro" ? "selected" : ""}>Armadura completa de couro (4 peças)</option>
                <option value="capuz" ${s.gear === "capuz" ? "selected" : ""}>Capuz das Sombras / Funerário</option>
                <option value="sombrinha" ${s.gear === "sombrinha" ? "selected" : ""}>Sombrinha Mágica (mão secundária)</option>
                <option value="ataduras" ${s.gear === "ataduras" ? "selected" : ""}>Ataduras de Múmia (20 min)</option>
                <option value="elixir" ${s.gear === "elixir" ? "selected" : ""}>Elixir de Filtro Solar (6 ou 20 min)</option>
              </select>
            </div>
            ${sunStatus}
          </div>
        </div>

        <div class="card">
          <div class="card-header"><h2 class="card-title">💧 Simulador de Hidratação do Tritão</h2></div>
          <div style="display:flex;flex-direction:column;gap:12px;">
            <div>
              <label style="font-size:0.78rem;color:var(--text-secondary);display:block;margin-bottom:4px;">Ambiente atual</label>
              <select class="filter-select" style="width:100%;" id="watEnv">
                <option value="agua" ${w.env === "agua" ? "selected" : ""}>Submerso na água ou sob chuva</option>
                <option value="terra" ${w.env === "terra" ? "selected" : ""}>Terra seca (bioma temperado)</option>
                <option value="quente" ${w.env === "quente" ? "selected" : ""}>Bioma quente (Deserto/Savana · 3× perda)</option>
                <option value="nether" ${w.env === "nether" ? "selected" : ""}>Nether (10× perda!)</option>
              </select>
            </div>
            <div style="display:flex;flex-direction:column;gap:7px;font-size:0.84rem;">
              <label style="display:flex;align-items:center;gap:8px;cursor:pointer;"><input type="checkbox" id="watChest" ${w.chest ? "checked" : ""} style="accent-color:var(--cyan);" /> Peitoral de Escamas de Tritão (−50% perda)</label>
              <label style="display:flex;align-items:center;gap:8px;cursor:pointer;"><input type="checkbox" id="watHelm" ${w.helmet ? "checked" : ""} style="accent-color:var(--cyan);" /> Capacete com Afinidade Aquática (corrige só mineração)</label>
              <label style="display:flex;align-items:center;gap:8px;cursor:pointer;"><input type="checkbox" id="watPot" ${w.potion ? "checked" : ""} style="accent-color:var(--cyan);" /> Poção de Pele Anfíbia (trava em 100% por 8 min)</label>
            </div>
            <div style="padding:14px;background:var(--bg-surface);border-radius:10px;border:1px solid var(--border);font-size:0.85rem;display:flex;flex-direction:column;gap:6px;">
              <div><strong>Taxa de hidratação:</strong> <span style="color:${rate >= 0 ? "var(--emerald)" : "var(--rose)"};font-family:var(--font-mono);">${rate > 0 ? "+10%/s (recuperando)" : rate === 0 ? "0%/s (travada em 100%)" : fmtNum(Number(rate.toFixed(2))) + "%/s"}</span></div>
              ${secTo30 ? `<div><strong>Tempo até &lt;30% (Lentidão I):</strong> ~${Math.floor(secTo30 / 60)}m ${secTo30 % 60}s · <strong>&lt;10% (dano):</strong> ~${Math.floor(secTo10 / 60)}m ${secTo10 % 60}s</div>` : ""}
              <div><strong>Velocidade de mineração:</strong> ${mineSpeed}</div>
              <div><strong>Colocação de blocos:</strong> ${placeRate}</div>
              <div style="font-size:0.77rem;color:var(--text-muted);margin-top:4px;">Dica: Cantil das Marés recupera +50% (3 goles, recarrega em mar/rio); balde d'água fora de mar/rio dá +20% (recarga 60 s).</div>
            </div>
          </div>
        </div>
      </div>
    `;

    $("#sunRace").addEventListener("change", (e) => { s.race = e.target.value; renderSobrevivencia(); });
    $("#sunEnv").addEventListener("change", (e) => { s.env = e.target.value; renderSobrevivencia(); });
    $("#sunGear").addEventListener("change", (e) => { s.gear = e.target.value; renderSobrevivencia(); });
    $("#watEnv").addEventListener("change", (e) => { w.env = e.target.value; renderSobrevivencia(); });
    $("#watChest").addEventListener("change", (e) => { w.chest = e.target.checked; renderSobrevivencia(); });
    $("#watHelm").addEventListener("change", (e) => { w.helmet = e.target.checked; renderSobrevivencia(); });
    $("#watPot").addEventListener("change", (e) => { w.potion = e.target.checked; renderSobrevivencia(); });
  }

  // ---------------- 12. COMANDOS ----------------
  function renderComandos() {
    const cats = ["Todos", "Origem & Classe", "Reino & Obras", "Diplomacia & Guerra", "Economia & Social", "REINOS Mundo"];
    const list = COMMANDS.filter((c) => {
      if (state.cmdCat !== "Todos" && c.cat !== state.cmdCat) return false;
      if (state.cmdQuery.trim()) {
        const q = state.cmdQuery.toLowerCase();
        if (!`${c.cmd} ${c.desc} ${c.cat}`.toLowerCase().includes(q)) return false;
      }
      return true;
    });

    $("#view-comandos").innerHTML = `
      <div class="page-header">
        <div>
          <div class="eyebrow">Referência Rápida · Clique para copiar</div>
          <h1 class="page-title">Guia de Comandos dos Jogadores</h1>
          <p class="page-desc">Todos os comandos de <strong>REINOS</strong> e <strong>REINOS Mundo</strong>. Comandos destrutivos de teste administrativo não aparecem aqui.</p>
        </div>
      </div>

      <div class="toolbar">
        <input class="filter-input" style="min-width:220px;flex:1;" id="cmdSearch" placeholder="Pesquisar comando (ex: /reino, /arma, /mercado, /spawn)..." value="${esc(state.cmdQuery)}" />
        <div class="chip-row">
          ${cats.map((c) => `<button class="chip ${state.cmdCat === c ? "active" : ""}" data-cmdcat="${c}">${c}</button>`).join("")}
        </div>
      </div>

      <div class="grid-2">
        ${list.map((c) => `
          <div class="cmd-card">
            <div style="min-width:0;">
              <div class="cmd-code">${esc(c.cmd)}</div>
              <div class="cmd-desc">${esc(c.desc)}</div>
            </div>
            <button class="copy-btn" data-copy="${esc(c.cmd.split(" ")[0])}">Copiar</button>
          </div>
        `).join("")}
      </div>
    `;

    $("#cmdSearch").addEventListener("input", (e) => {
      state.cmdQuery = e.target.value;
      renderComandos();
      const el = $("#cmdSearch");
      if (el) { el.focus(); el.setSelectionRange(el.value.length, el.value.length); }
    });
  }

  // ---------------- 13. REGRAS & INTEGRAÇÃO ----------------
  function renderIntegracao() {
    $("#view-integracao").innerHTML = `
      <div class="page-header">
        <div>
          <div class="eyebrow">Páginas 3 e 26 do Compêndio · AGENTS.md &amp; docs/INTEGRACAO.md</div>
          <h1 class="page-title">Regras Comuns, Aprovações &amp; Integração</h1>
          <p class="page-desc">Documentação transparente do que já está rodando no servidor e do que é decisão de design aguardando integração e testes no cliente.</p>
        </div>
      </div>

      <h2 style="font-family:var(--font-display);margin:0 0 12px;">Regras Comuns do Compêndio</h2>
      <div class="grid-2" style="margin-bottom:24px;">
        ${window.REINOS_COMMON_RULES.map((r) => `
          <div class="card">
            <h3 class="card-title" style="color:var(--gold);margin-bottom:6px;">${esc(r.titulo)}</h3>
            <p style="margin:0;font-size:0.86rem;color:var(--text-secondary);">${esc(r.texto)}</p>
          </div>
        `).join("")}
      </div>

      <h2 style="font-family:var(--font-display);margin:0 0 12px;">Estado das Aprovações &amp; Pendências</h2>
      <div style="display:flex;flex-direction:column;gap:10px;margin-bottom:24px;">
        ${window.REINOS_INTEGRATION_STATUS.map((s) => `
          <div class="callout ${s.status === "aprovada" ? "" : s.status === "proposta" ? "warn" : s.status}">
            <strong>${esc(s.area)}:</strong> ${esc(s.detalhe)}
          </div>
        `).join("")}
      </div>

      <div class="card">
        <div class="card-header"><h3 class="card-title">🌿 Mapa das Branches do Repositório (ZogaP/Reinos)</h3></div>
        <div class="table-wrap">
          <table>
            <thead><tr><th>Branch</th><th>Conteúdo e Papel</th></tr></thead>
            <tbody>
              <tr><td><code>claude/mundo</code></td><td>Branch de trabalho atual e mais completa: REINOS 0.5.0 + REINOS Mundo + validações de jogabilidade.</td></tr>
              <tr><td><code>docs/racas-20</code></td><td>Compêndio das 20 raças (design consolidado, ainda não implementado no plugin).</td></tr>
              <tr><td><code>integracao/0.5.0</code></td><td>União das frentes 0.4.2 (rotina/eventos) e 0.5.0 (aventura/missões/armas).</td></tr>
              <tr><td><code>main</code></td><td>Referência base (0.4.1 / árvore sincronizada).</td></tr>
              <tr><td><code>claude/visual-felipe</code></td><td>Frente visual com skins redesenhadas, acessórios 3D, chat de reino, painel e propostas de fases 3–4 (torres/cerco pendentes de aval).</td></tr>
            </tbody>
          </table>
        </div>
      </div>
    `;
  }

  // ---------------- GLOBAL SEARCH (CTRL+K) ----------------
  function buildSearchIndex() {
    const items = [];
    RACES.forEach((r) => items.push({
      cat: "Raça", title: `${r.num} · ${r.nome}`, sub: `${r.coracoes} corações · ${r.arma.nome}`,
      hay: `${r.nome} ${r.resumo} ${r.arma.nome} ${r.passivas.map((p) => p.nome).join(" ")} ${r.ativas.map((a) => a.nome).join(" ")}`.toLowerCase(),
      action: () => { navigate("racas"); openRaceModal(r.id); }
    }));
    CLASSES.forEach((c) => items.push({
      cat: "Classe", title: `${c.icone} ${c.nome}`, sub: `${c.papel} · ${c.h1.nome}, ${c.h2.nome}, ${c.h3.nome}`,
      hay: `${c.nome} ${c.papel} ${c.h1.nome} ${c.h2.nome} ${c.h3.nome}`.toLowerCase(),
      action: () => { state.classQuery = c.nome; navigate("classes"); }
    }));
    BIOMES.forEach((b) => items.push({
      cat: "Bioma", title: `${b.icone} ${b.nome}`, sub: `Raça: ${b.raca}`,
      hay: `${b.nome} ${b.raca} ${b.visual}`.toLowerCase(),
      action: () => { state.biomeFilter = b.id; navigate("biomas"); }
    }));
    CREATURES.forEach((c) => items.push({
      cat: "Criatura", title: c.nome, sub: `${c.tipo} · ${c.hp} HP · ${c.drops}`,
      hay: `${c.nome} ${c.tipo} ${c.especial} ${c.drops}`.toLowerCase(),
      action: () => { state.biomeFilter = "todos"; state.creatureQuery = c.nome; navigate("biomas"); }
    }));
    RECIPES.forEach((r) => items.push({
      cat: "Receita", title: r.nome, sub: `${r.cat} · ${r.receita}`,
      hay: `${r.nome} ${r.cat} ${r.receita} ${r.efeito}`.toLowerCase(),
      action: () => { state.recipeCat = "Todos"; state.recipeQuery = r.nome; navigate("magia"); }
    }));
    COMMANDS.forEach((c) => items.push({
      cat: "Comando", title: c.cmd, sub: c.desc,
      hay: `${c.cmd} ${c.desc} ${c.cat}`.toLowerCase(),
      action: () => { state.cmdCat = "Todos"; state.cmdQuery = c.cmd.split(" ")[0]; navigate("comandos"); }
    }));
    return items;
  }

  const SEARCH_INDEX = buildSearchIndex();

  function openSearchModal() {
    searchReturnFocus=$("#detailModal").classList.contains("open")?returnFocus:document.activeElement;
    closeDetailModal();
    document.body.classList.add("dialog-open");
    $("#searchModal").classList.add("open");
    const inp = $("#globalSearchInput");
    inp.value = "";
    renderSearchResults("");
    setTimeout(() => inp.focus(), 30);
  }

  function closeSearchModal() {
    if(!$("#searchModal").classList.contains("open"))return;
    $("#searchModal").classList.remove("open");
    document.body.classList.remove("dialog-open");
    if(searchReturnFocus?.isConnected)searchReturnFocus.focus({preventScroll:true});
  }

  function renderSearchResults(q) {
    const clean = q.trim().toLowerCase();
    const hits = clean
      ? SEARCH_INDEX.filter((x) => x.hay.includes(clean)).slice(0, 18)
      : SEARCH_INDEX.slice(0, 12);

    const wrap = $("#globalSearchResults");
    if (!hits.length) {
      wrap.innerHTML = `<div style="padding:24px;text-align:center;color:var(--text-muted);">Nenhum resultado para "${esc(q)}".</div>`;
      return;
    }
    wrap.innerHTML = hits.map((h, i) => `
      <button class="search-row" data-sidx="${i}">
        <span class="search-cat">${esc(h.cat)}</span>
        <div style="min-width:0;">
          <div class="search-title">${esc(h.title)}</div>
          <div class="search-sub">${esc(h.sub)}</div>
        </div>
      </button>
    `).join("");

    $$("[data-sidx]", wrap).forEach((btn) => {
      btn.addEventListener("click", () => {
        closeSearchModal();
        hits[Number(btn.dataset.sidx)].action();
      });
    });
  }

  // ---------------- GLOBAL EVENT DELEGATION ----------------
  document.addEventListener("click", (e) => {
    const navBtn = e.target.closest("[data-nav]");
    if (navBtn) { navigate(navBtn.dataset.nav); return; }

    const goBtn = e.target.closest("[data-go]");
    if (goBtn) { navigate(goBtn.dataset.go); return; }

    const cmpBtn = e.target.closest("[data-toggle-compare]");
    if (cmpBtn) { e.stopPropagation(); toggleCompare(cmpBtn.dataset.toggleCompare); cmpBtn.classList.toggle("selected",state.compareIds.includes(cmpBtn.dataset.toggleCompare));cmpBtn.setAttribute("aria-pressed",state.compareIds.includes(cmpBtn.dataset.toggleCompare));cmpBtn.textContent=state.compareIds.includes(cmpBtn.dataset.toggleCompare)?"✓ Comparando":"+ Comparar"; return; }

    const openRace = e.target.closest("[data-open-race]");
    if (openRace) { openRaceModal(openRace.dataset.openRace, state.raceMode); return; }

    const buildRace = e.target.closest("[data-build-race]");
    if (buildRace) { state.build.raceId = buildRace.dataset.buildRace; navigate("simulador"); return; }

    const buildClass = e.target.closest("[data-build-class]");
    if (buildClass) { state.build.classId = buildClass.dataset.buildClass; navigate("simulador"); return; }

    const rMode = e.target.closest("[data-race-mode]");
    if (rMode) { state.raceMode = rMode.dataset.raceMode; renderRacas(); $(`[data-race-mode="${state.raceMode}"]`).focus({preventScroll:true}); return; }

    const rStyle = e.target.closest("[data-race-style]");
    if (rStyle) { state.raceFilterStyle = rStyle.dataset.raceStyle; renderRacas(); $(`[data-race-style="${state.raceFilterStyle}"]`).focus({preventScroll:true}); return; }

    const clsG = e.target.closest("[data-cls-group]");
    if (clsG) { state.classGroup = clsG.dataset.clsGroup; renderClasses(); return; }

    const kLv = e.target.closest("[data-klv]");
    if (kLv) { state.kingdomLevel = Number(kLv.dataset.klv); renderReinos(); return; }

    const bSel = e.target.closest("[data-biome-sel]");
    if (bSel) { state.biomeFilter = bSel.dataset.biomeSel; renderBiomas(); return; }

    const cType = e.target.closest("[data-ctype]");
    if (cType) { state.creatureType = cType.dataset.ctype; renderBiomas(); return; }

    const rCat = e.target.closest("[data-rcat]");
    if (rCat) { state.recipeCat = rCat.dataset.rcat; renderMagia(); return; }

    const cmdCat = e.target.closest("[data-cmdcat]");
    if (cmdCat) { state.cmdCat = cmdCat.dataset.cmdcat; renderComandos(); return; }

    const copyBtn = e.target.closest("[data-copy]");
    if (copyBtn) { copyText(copyBtn.dataset.copy); return; }
  });

  document.addEventListener("change", (e) => {
    const chk = e.target.closest("input[data-check-key]");
    if (chk) {
      saveCheck(chk.dataset.checkKey, chk.dataset.checkId, chk.checked);
      chk.closest(".check-item").classList.toggle("checked", chk.checked);
    }
  });

  function closeNavigation(){ $('#sidebar').classList.remove('open');$('#sidebar').hidden=true;$('#menuToggle').setAttribute('aria-expanded','false'); }
  $('#menuToggle').addEventListener('click',()=>{const open=$('#sidebar').hidden;$('#sidebar').hidden=!open;$('#sidebar').classList.toggle('open',open);$('#menuToggle').setAttribute('aria-expanded',String(open));});
  $('#closeNavigation').addEventListener('click',()=>{closeNavigation();$('#menuToggle').focus();});
  $('#closeSearch').addEventListener('click',closeSearchModal);
  document.addEventListener('click',e=>{
    const spot=e.target.closest('[data-spotlight]');
    if(spot){spotlight=Number(spot.dataset.spotlight);renderInicio();$('[data-spotlight="'+spotlight+'"]').focus({preventScroll:true});return;}
    if(e.target.closest('[data-next-spotlight]')){spotlight=(spotlight+1)%featuredIds.length;renderInicio();$('[data-next-spotlight]').focus({preventScroll:true});return;}
    if(e.target.closest('[data-scroll-gallery]'))$('#origin-gallery').scrollIntoView({behavior:'smooth'});
    if(e.target.closest('[data-reset-filters]')){state.raceFilterStyle='Todos';state.raceFilterWeak='Todas';state.raceFilterStatus='todas';state.raceQuery='';state.raceSort='num';renderRacas();}
    if(!e.target.closest('#sidebar,#menuToggle')&&!$('#sidebar').hidden)closeNavigation();
  });
  document.addEventListener('keydown',e=>{
    if(e.key==='Escape')closeNavigation();
    const dialog=$('.modal-backdrop.open');
    if(dialog&&e.key==='Tab'){
      const nodes=$$('button:not([disabled]),a[href],input,select,summary,[tabindex="0"]',dialog).filter(x=>x.getClientRects().length);
      const first=nodes[0],last=nodes.at(-1);
      if(e.shiftKey&&document.activeElement===first){e.preventDefault();last.focus();}
      else if(!e.shiftKey&&document.activeElement===last){e.preventDefault();first.focus();}
    }
  });
  $("#copyServerIp").addEventListener("click", () => copyText(SERVER.ip, `IP copiado: ${SERVER.ip}`));
  $("#openSearch").addEventListener("click", openSearchModal);
  $("#globalSearchInput").addEventListener("input", (e) => renderSearchResults(e.target.value));
  $("#detailModal").addEventListener("click", (e) => { if (e.target.id === "detailModal") closeDetailModal(); });
  $("#searchModal").addEventListener("click", (e) => { if (e.target.id === "searchModal") closeSearchModal(); });
  $("#goToCompare").addEventListener("click", () => navigate("comparador"));
  $("#clearCompare").addEventListener("click", () => { state.compareIds = []; updateCompareDock(); if (state.view === "racas") renderRacas(); });

  document.addEventListener("keydown", (e) => {
    if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "k") {
      e.preventDefault();
      openSearchModal();
    } else if (e.key === "Escape") {
      closeDetailModal();
      closeSearchModal();
    }
  });

  window.addEventListener("popstate",()=>navigate(location.hash.slice(1)||"inicio"));

  // Initial render
  navigate(location.hash.slice(1)||"inicio");
})();

