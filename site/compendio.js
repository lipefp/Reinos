/* Catálogo e receitas derivados dos mesmos JSON usados pelo servidor. */
(() => {
  const dados = window.REINOS_CONTEUDO;
  if (!dados) return;
  const itens = new Map(dados.itens.map(i => [i.id, i]));
  const grid = document.getElementById('catalogo-grid');
  const busca = document.getElementById('catalogo-busca');
  const filtro = document.getElementById('catalogo-tipo');
  const modo = document.getElementById('catalogo-modo');
  const contador = document.getElementById('catalogo-contador');
  const mais = document.getElementById('catalogo-mais');
  const dialogo = document.getElementById('catalogo-detalhe');
  if (!grid || !dialogo) return;
  const escapar = s => String(s ?? '').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
  const normalizar = s => String(s).normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();
  const tipos = {arma:'Armas',magia:'Magias',comida:'Alimentos',material:'Materiais',bloco:'Blocos',movel:'Móveis',semente:'Sementes',equipamento:'Equipamentos',ferramenta:'Ferramentas',sistemas:'Sangue e defesas'};
  const nome = id => itens.get(id)?.nome || dados.materiais?.[id] || id.replaceAll('_',' ').toLowerCase();
  const icone = i => i?.imagem ? `<img src="${escapar(i.imagem)}" alt="" loading="lazy" width="40" height="40">` : '<span class="item-sem-icone" aria-hidden="true">◇</span>';
  let limite = 24;
  let ultimoFoco;
  Object.keys(tipos).filter(t => dados.itens.some(i => i.tipo === t)).forEach(t => {
    const op = document.createElement('option'); op.value=t; op.textContent=tipos[t]; filtro.append(op);
  });
  function receita(i) {
    if (!i.forma.length) return `<p class="obtencao">${escapar(i.obtencao)}</p>`;
    const simbolos = new Map(i.ingredientes.map(a => [a.simbolo,a]));
    const linhas = [...i.forma]; while (linhas.length < 3) linhas.push('   ');
    return `<div class="receita-esquema"><div class="bancada" aria-label="Grade de fabricação de ${escapar(i.nome)}">${linhas.flatMap((linha,y) => [...linha.padEnd(3)].map((s,x) => {
      const a = simbolos.get(s); const item = a && itens.get(a.id);
      return a ? `<button type="button" class="craft-slot" data-ingrediente="${escapar(a.id)}" aria-label="Linha ${y+1}, coluna ${x+1}: ${escapar(a.nome)}" title="${escapar(a.nome)}">${item?.imagem ? icone(item) : `<span aria-hidden="true">${escapar(a.simbolo)}</span>`}</button>` : '<span class="craft-slot vazio" aria-hidden="true"></span>';
    })).join('')}</div><span class="craft-seta" aria-hidden="true">→</span><div class="craft-resultado">${icone(i)}<b>×${i.quantidade}</b></div></div>
    <ul class="ingredientes">${i.ingredientes.map(a => `<li><span class="craft-letra">${escapar(a.simbolo)}</span><button type="button" data-ingrediente="${escapar(a.id)}">${a.quantidade}× ${escapar(a.nome)}</button></li>`).join('')}</ul>`;
  }
  function abrir(id, origem) {
    const i=itens.get(id); if(!dialogo.open) ultimoFoco=origem;
    const detalhe = i ? `${icone(i)}<h2 id="catalogo-detalhe-titulo">${escapar(i.nome)}</h2><p>${escapar(i.dados.descricao || i.obtencao)}</p>${receita(i)}<dl class="item-atributos">${[['tipo',tipos[i.tipo]||i.tipo],['origem',i.fonte],['fome',i.dados.fome],['saturação',i.dados.saturacao],['dano',i.dados.dano],['mana',i.dados.mana],['recarga (s)',i.dados.recarga],['alcance',i.dados.alcance],['luz',typeof i.dados.luz==='number'&&i.dados.luz>0?i.dados.luz:(i.dados.luz===true?'Sim':undefined)],['sentável',i.dados.sentar?'Sim (clique direito)':undefined],['montagem',i.dados.teto?'Teto (pendurado)':undefined]].filter(([,v])=>v!==undefined).map(([k,v])=>`<div><dt>${escapar(k)}</dt><dd>${escapar(v)}</dd></div>`).join('')}</dl>${i.dados.efeitos ? `<p>Efeitos: ${escapar(i.dados.efeitos.map(e=>`${e[0]} ${e[2]+1} por ${e[1]}s`).join('; '))}</p>`:''}<small>ID do catálogo: ${escapar(i.id)}</small>` : `<h2 id="catalogo-detalhe-titulo">${escapar(nome(id))}</h2><p>Ingrediente do Minecraft: ${escapar(id)}. Use o item comum, sem modificações do REINOS.</p>`;
    dialogo.querySelector('.catalogo-detalhe-corpo').innerHTML=detalhe;
    if(!dialogo.open) dialogo.showModal();
  }
  function render() {
    const q=normalizar(busca.value);
    const lista=dados.itens.filter(i => (!filtro.value || i.tipo===filtro.value) && (modo.value!=='receitas'||i.forma.length) && (modo.value!=='obtencao'||!i.forma.length) && normalizar([i.nome,i.id,i.obtencao,i.dados.descricao,...i.ingredientes.map(a=>a.nome)].join(' ')).includes(q));
    contador.textContent=`${lista.length} resultados · ${dados.receitas} receitas e ${dados.itens.length} itens no catálogo`;
    grid.innerHTML=lista.slice(0,limite).map(i => `<article class="catalogo-card"><div class="catalogo-item-cabecalho">${icone(i)}<div><span class="catalogo-origem">${escapar(i.fonte)} · ${escapar(tipos[i.tipo]||i.tipo)}</span><h3><button type="button" data-ingrediente="${escapar(i.id)}">${escapar(i.nome)}</button></h3></div></div>${receita(i)}</article>`).join('') || '<p class="catalogo-vazio">Nenhum item encontrado. Tente outro nome ou ingrediente.</p>';
    mais.hidden=lista.length<=limite;
    mais.textContent=`Mostrar mais (${Math.max(0,lista.length-limite)} restantes)`;
  }
  [busca,filtro,modo].forEach(el=>el.addEventListener(el===busca?'input':'change',()=>{limite=24;render();}));
  const atalhos = document.getElementById('compendio-atalhos');
  if (atalhos) {
    const botoes = [...atalhos.querySelectorAll('.chip')];
    const marcar = ativo => botoes.forEach(b => b.classList.toggle('active', b === ativo));
    atalhos.addEventListener('click', e => {
      const btn = e.target.closest('.chip');
      if (!btn) return;
      marcar(btn);
      if (btn.dataset.compBusca !== undefined) {
        filtro.value = '';
        busca.value = btn.dataset.compBusca;
        modo.value = 'todos';
      } else {
        busca.value = '';
        filtro.value = btn.dataset.compTipo || '';
        modo.value = btn.dataset.compTipo === 'sistemas' ? 'todos' : 'receitas';
      }
      limite = 36;
      render();
    });
    if (botoes[0]) marcar(botoes[0]);
  }
  mais.addEventListener('click',()=>{limite+=24;render();});
  document.addEventListener('click',e=>{const alvo=e.target.closest('[data-ingrediente]');if(alvo)abrir(alvo.dataset.ingrediente,alvo);});
  dialogo.querySelector('[data-fechar]').addEventListener('click',()=>dialogo.close());
  dialogo.addEventListener('close',()=>ultimoFoco?.focus());
  dialogo.addEventListener('click',e=>{if(e.target===dialogo)dialogo.close();});
  document.getElementById('catalogo-numeros').textContent=`${dados.receitas} receitas · ${dados.itens.length} itens · ${Object.keys(dados.criaturas).length} criaturas · ${Object.keys(dados.biomas).length} biomas`;
  document.getElementById('cultivos-grid').innerHTML=Object.entries(dados.plantas).map(([id,p])=>`<article class="catalogo-card"><h3>${escapar(nome(p.fruto))}</h3>${icone(itens.get(p.fruto))}<p>Plante ${escapar(nome(p.semente))} em terra arada.</p><dl class="item-atributos"><div><dt>Crescimento</dt><dd>${p.minutos} min</dd></div><div><dt>Estágios</dt><dd>${p.estagios}</dd></div><div><dt>Colheita</dt><dd>${p.rende.join('–')} unidades</dd></div></dl><button type="button" data-ingrediente="${id}">Consultar item</button></article>`).join('');
  document.getElementById('criaturas-grid').innerHTML=Object.values(dados.criaturas).map(c=>`<details class="criatura-item"><summary><strong>${escapar(c.nome)}</strong><span>${c.vida} HP · ${escapar(c.comportamento)}</span></summary><p>Horário: ${escapar(c.spawn?.hora||'catálogo')} · ${escapar(c.spawn?.lugar||'mundo')}</p><p>Biomas: ${escapar((c.spawn?.biomas||[]).map(b=>b.split(':').pop().replaceAll('_',' ')).join(', '))}</p><h4>Possíveis drops</h4><ul>${(c.drops||[]).map(([item,min,max,chance])=>`<li><button type="button" data-ingrediente="${escapar(item)}">${escapar(nome(item))}</button> · ${min}–${max} · ${Math.round(chance*100)}%</li>`).join('')}</ul></details>`).join('');
  document.getElementById('biomas-grid').innerHTML=Object.entries(dados.biomas).map(([id,b])=>`<article class="catalogo-card"><h3>${escapar(b.nome||id.replaceAll('_',' '))}</h3><p>${escapar(b.descricao||'Bioma próprio do REINOS Mundo.')}</p><small>reinos_mundo:${escapar(id)}</small></article>`).join('');
  render();
})();
