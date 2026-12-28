// Teste de jogabilidade 0.5.0 com dois jogadores reais (robôs):
// livro de missões, recompensas sem duplicação, XP/recuperação, talentos, troca de classe,
// poderes raciais, armas tradicionais e restrições de PvP (corpo a corpo, poder e poção arremessada).
const mineflayer = require('mineflayer')
const { aceitarPack, escolherNoProvador } = require('./provador')
const fs = require('fs')
const w = ms => new Promise(r => setTimeout(r, ms))
const res = []
const checar = (n, c) => { res.push(!!c); console.log(c ? '[OK]' : '[FALHOU]', n) }
// comandos de console: o servidor de teste lê a entrada padrão de um arquivo (tail -f ARQUIVO | java -jar paper.jar)
const CONSOLE = process.env.REINOS_CONSOLE || '/tmp/srv261_keep'
const PORTA = +(process.env.REINOS_PORTA || 25566)
const consola = c => fs.appendFileSync(CONSOLE, c + '\n')
function criar(nome) {
  const b = mineflayer.createBot({ host: '127.0.0.1', port: PORTA, username: nome, version: '26.1', auth: 'offline' })
  b.msgs = []; b.on('messagestr', m => b.msgs.push(m)); b.on('error', e => console.log(nome, 'erro', e.message)); aceitarPack(b)
  b.livros = 0; b._client.on('open_book', () => b.livros++)
  // o Paper manda a barra de ação num pacote próprio (action_bar), que o mineflayer não repassa como mensagem
  const textoDe = x => { try { return typeof x === 'string' ? x : JSON.stringify(x) } catch { return '' } }
  b._client.on('action_bar', d => b.msgs.push('[barra] ' + textoDe(d.text)))
  b.barras = []; b.on('bossBarCreated', x => b.barras.push(String(x.title))); b.on('bossBarUpdated', x => b.barras.push(String(x.title)))
  return b
}
const spawn = b => new Promise(r => b.once('spawn', r))
const janela = (b, ms = 8000) => new Promise((ok, no) => { const t = setTimeout(() => no(new Error('janela não abriu')), ms); b.once('windowOpen', x => { clearTimeout(t); ok(x) }) })
async function origem(b, raca, ap, classe, jaAberta) {
  await (jaAberta || janela(b, 20000))
  const r = b.currentWindow.slots.findIndex(it => it && it.name === 'paper' && JSON.stringify(it).includes(raca))
  await b.clickWindow(r, 0, 0); const p = janela(b); await escolherNoProvador(b, ap); await p; await b.clickWindow(classe, 0, 0); await w(2000)
}
const desde = b => b.msgs.length
const viu = (b, i, t) => b.msgs.slice(i).some(m => m.includes(t))
const quantas = (b, i, t) => b.msgs.slice(i).filter(m => m.includes(t)).length
const ultimas = (b, i) => b.msgs.slice(i).join(' | ').slice(0, 240)
async function cmd(b, c, ms = 1200) { const i = desde(b); b.chat(c); await w(ms); return i }
const contar = (b, nome) => b.inventory.items().filter(it => it.name === nome).reduce((s, it) => s + it.count, 0)
const xpDe = async b => { const i = await cmd(b, '/nivel', 1000); const m = b.msgs.slice(i).join(' ').match(/XP (\d+)/); return m ? +m[1] : -1 }
const pontosDe = async b => { const i = await cmd(b, '/nivel', 1000); const m = b.msgs.slice(i).join(' ').match(/pontos (-?\d+)/); return m ? +m[1] : -99 }
const efeito = (b, nome) => { const e = Object.values(b.registry.effectsByName).find(x => x.name.toLowerCase() === nome.toLowerCase()); if (!e) throw new Error('efeito desconhecido ' + nome); return !!b.entity.effects[e.id] }
const perto = (b, x, y, z) => consola(`tp ${b.username} ${x} ${y} ${z}`)
async function arremessar(de, alvo, pocao) {
  consola(`give ${de.username} minecraft:splash_potion[minecraft:potion_contents={potion:"minecraft:${pocao}"}] 1`); await w(900)
  const p = alvo.entity.position
  consola(`tp ${de.username} ${p.x.toFixed(2)} ${p.y.toFixed(2)} ${(p.z + 2).toFixed(2)}`); await w(1200)
  const it = de.inventory.items().find(i => i.name === 'splash_potion'); if (!it) return false
  await de.equip(it, 'hand'); await de.lookAt(alvo.entity.position.offset(0, 1.1, 0), true); await w(200)
  de.activateItem(); await w(2500); return true
}
async function bater(b, alvo, vezes = 1) { for (let k = 0; k < vezes; k++) { const e = b.players[alvo.username]?.entity; if (e) { await b.lookAt(e.position.offset(0, 1.4, 0), true); b.attack(e) } await w(700) } }

;(async () => {
  const ana = criar('Ana_Teste'); const menuAna = janela(ana, 30000)
  await spawn(ana); await w(1500)
  await origem(ana, 'Anão', 'Anã', 29, menuAna)                  // anã engenheira
  const bia = criar('Bia_Teste'); const menuBia = janela(bia, 30000)
  await spawn(bia); await w(1500)
  await origem(bia, 'Goblin', 'Goblin', 14, menuBia)              // goblin arqueira
  await w(1500)
  consola('gamemode survival Ana_Teste'); consola('gamemode survival Bia_Teste')
  consola('time set 1000'); consola('difficulty easy'); await w(500)

  // ---------------- livro e missões
  let i = desde(ana); ana.chat('/missoes'); await w(1500)
  checar('/missoes abre o livro (pacote open_book recebido)', ana.livros >= 1)
  checar('XP inicial é 0', (await xpDe(ana)) === 0)
  i = await cmd(ana, '/missoes concluir origem', 1500)
  checar('Concluir "origem" dá 100 XP (' + ultimas(ana, i) + ')', viu(ana, i, '+100 XP') && viu(ana, i, 'Missão concluída'))
  i = await cmd(ana, '/missoes concluir origem', 1200)
  checar('Concluir "origem" de novo é recusado e não dá XP', viu(ana, i, 'indisponível') && !viu(ana, i, 'XP de aventura'))
  i = await cmd(ana, '/missoes concluir madeira', 1200)
  checar('Missão bloqueada (requer anterior) é recusada', viu(ana, i, 'indisponível'))
  i = await cmd(ana, '/reino fundar Pedraforte', 3500)
  checar('Aviso clicável de missão pronta aparece sozinho (' + ultimas(ana, i) + ')', viu(ana, i, 'Missão pronta: Um lugar para chamar de lar'))
  i = await cmd(ana, '/missoes concluir cidadao', 1500)
  checar('Fundar reino libera "cidadao" (+180 XP)', viu(ana, i, '+180 XP'))

  // entrega parcial: nada some
  consola('give Ana_Teste minecraft:oak_log 20'); await w(1000)
  i = await cmd(ana, '/missoes concluir madeira', 1200)
  checar('Entrega parcial (20/32 troncos) é recusada e os troncos ficam (' + contar(ana, 'oak_log') + ')', viu(ana, i, 'indisponível') && contar(ana, 'oak_log') === 20)
  // spam de conclusão com estoque para duas entregas
  consola('give Ana_Teste minecraft:oak_log 44'); await w(1000)
  i = desde(ana)
  for (let k = 0; k < 5; k++) ana.chat('/missoes concluir madeira')
  await w(2500)
  checar('Cinco cliques seguidos em "Concluir" pagam uma vez só (' + quantas(ana, i, 'Missão concluída') + 'x)', quantas(ana, i, 'Missão concluída') === 1 && quantas(ana, i, '+200 XP') === 1)
  checar('Só 32 troncos saem do inventário (64 → ' + contar(ana, 'oak_log') + ')', contar(ana, 'oak_log') === 32)
  const xpAna = await xpDe(ana)
  checar('XP total da Ana = 100 + 180 + 200 = 480 (' + xpAna + ')', xpAna === 480)
  checar('Barra de XP mostra nível e progresso (' + ana.barras.slice(-1)[0] + ')', ana.barras.some(t => t.includes('Nível pessoal')))
  checar('Ao chegar no nível pessoal 4, avisa que a habilidade 1 da classe foi liberada', viu(ana, 0, 'Habilidade liberada'))

  // recuperação: Bia está 3+ níveis atrás de Ana → +50% (100 → 150)
  i = await cmd(bia, '/missoes concluir origem', 1500)
  checar('Recuperação: Bia, 3+ níveis atrás, ganha 150 XP pela origem (' + ultimas(bia, i) + ')', viu(bia, i, '+150 XP'))

  // XP de combate: monstro invocado por comando não dá XP (anti-fazenda)
  consola('give Ana_Teste minecraft:netherite_sword 1'); await w(800)
  const espada = ana.inventory.items().find(it => it.name === 'netherite_sword'); if (espada) await ana.equip(espada, 'hand')
  const pa = ana.entity.position
  consola(`summon minecraft:zombie ${pa.x.toFixed(1)} ${pa.y.toFixed(1)} ${(pa.z + 2).toFixed(1)} {NoAI:1b}`); await w(1200)
  i = desde(ana)
  const zumbi = ana.nearestEntity(e => e.name === 'zombie')
  for (let k = 0; k < 8 && zumbi && ana.entities[zumbi.id]; k++) { await ana.lookAt(zumbi.position.offset(0, 1.5, 0), true); ana.attack(zumbi); await w(650) }
  const zVivo = !zumbi || !!ana.entities[zumbi.id]
  checar('Zumbi invocado por comando morre (' + (zVivo ? 'ainda vivo' : 'morto') + ') sem dar XP de aventura (' + ultimas(ana, i) + ')', !zVivo && !viu(ana, i, 'XP de aventura'))
  consola('kill @e[type=minecraft:zombie]')

  // ---------------- talentos
  checar('Nível 5 (480 XP) dá 2 pontos de talento', (await pontosDe(ana)) === 2)
  i = await cmd(ana, '/talentos treinar ritmo', 1200)
  checar('Logo depois de lutar, talento é recusado (em combate)', viu(ana, i, 'em combate'))
  await w(15500)
  let jt = janela(ana); ana.chat('/talentos'); let wt = await jt.catch(() => null)
  checar('/talentos abre o menu', !!wt && JSON.stringify(wt.title).includes('talentos'))
  if (wt) {
    const toras = contar(ana, 'oak_log')
    const slotTora = wt.slots.findIndex((it, k) => k >= 27 && it && it.name === 'oak_log')
    if (slotTora >= 0) await ana.clickWindow(slotTora, 0, 1)   // shift-clique de um item do inventário para o menu
    await w(800)
    const topo = (ana.currentWindow?.slots || []).slice(0, 27).filter(it => it && it.name === 'oak_log').length
    checar('Shift-clique não coloca itens no menu de talentos e não some nada', topo === 0 && contar(ana, 'oak_log') === toras)
    i = desde(ana); await ana.clickWindow(10, 0, 0); await w(900)
    checar('Clique no ramo 1 aprende talento', viu(ana, i, 'Talento aprendido'))
    i = desde(ana); await ana.clickWindow(13, 0, 0); await w(900)
    i = desde(ana); await ana.clickWindow(16, 0, 0); await w(900)
    checar('Sem pontos, o terceiro clique é recusado', viu(ana, i, 'Faltam pontos'))
    ana.closeWindow(ana.currentWindow); await w(500)
  }
  checar('Pontos acabaram (0)', (await pontosDe(ana)) === 0)
  i = await cmd(ana, '/talentos redefinir', 1200)
  checar('Redefinir devolve os 2 pontos', viu(ana, i, 'Pontos devolvidos') && (await pontosDe(ana)) === 2)
  await cmd(ana, '/talentos treinar ritmo', 1000)   // Engenheiro fica com ritmo 1

  // ---------------- troca de classe
  let jc = janela(ana); ana.chat('/origem classe'); let wc = await jc.catch(() => null)
  if (wc) { i = desde(ana); await ana.clickWindow(14, 0, 0); await w(1200) }
  checar('Troca de classe antes de 3 dias é recusada (' + ultimas(ana, i) + ')', viu(ana, i, 'só pode trocar de classe'))
  consola('reinos tempo 4'); await w(800)
  // em combate não troca
  consola(`summon minecraft:zombie ${ana.entity.position.x.toFixed(1)} ${ana.entity.position.y.toFixed(1)} ${(ana.entity.position.z + 2).toFixed(1)} {NoAI:1b,Health:200f,Attributes:[{id:"minecraft:max_health",base:200}]}`); await w(1000)
  { const z = ana.nearestEntity(e => e.name === 'zombie'); if (z) { await ana.lookAt(z.position.offset(0, 1.5, 0), true); ana.attack(z); await w(500) } }
  jc = janela(ana); ana.chat('/origem classe'); wc = await jc.catch(() => null)
  if (wc) { i = desde(ana); await ana.clickWindow(14, 0, 0); await w(1200) }
  checar('Em combate, a troca de classe é recusada (' + ultimas(ana, i) + ')', !viu(ana, i, 'Classe trocada') && viu(ana, i, 'combate'))
  consola('kill @e[type=minecraft:zombie]'); await w(16000)
  jc = janela(ana); ana.chat('/origem classe'); wc = await jc.catch(() => null)
  if (wc) { i = desde(ana); await ana.clickWindow(14, 0, 0); await w(1500) }
  checar('Depois do prazo e fora de combate, troca para Arqueiro (' + ultimas(ana, i) + ')', viu(ana, i, 'Classe trocada para Arqueiro'))
  checar('Nova classe tem os próprios 2 pontos', (await pontosDe(ana)) === 2)
  consola('reinos tempo 4'); await w(800)
  jc = janela(ana); ana.chat('/origem classe'); wc = await jc.catch(() => null)
  if (wc) { await ana.clickWindow(29, 0, 0); await w(1500) }
  jt = janela(ana); ana.chat('/talentos'); wt = await jt.catch(() => null)
  checar('De volta a Engenheiro, o talento de ritmo 1/3 foi guardado', !!wt && JSON.stringify(wt.slots[10] || {}).includes('1/3'))
  if (wt) { ana.closeWindow(ana.currentWindow); await w(400) }

  // ---------------- armas tradicionais
  checar('A arma tradicional do anão chega ao concluir a origem', ana.inventory.items().some(it => JSON.stringify(it).includes('Martelo da Montanha')))
  const armas = ana.inventory.items().filter(it => JSON.stringify(it).includes('Martelo da Montanha')).length
  await cmd(ana, '/arma', 1000)
  checar('/arma de novo não dá outra arma', ana.inventory.items().filter(it => JSON.stringify(it).includes('Martelo da Montanha')).length === armas)
  i = await cmd(ana, '/arma recuperar', 1000)
  checar('Recuperar com a arma no inventário é recusado', viu(ana, i, 'já está carregando'))
  const martelo = ana.inventory.items().find(it => JSON.stringify(it).includes('Martelo da Montanha'))
  if (martelo) await ana.equip(martelo, 'hand')
  i = await cmd(ana, '/arma melhorar', 1000)
  checar('Melhorar no Acampamento é recusado (precisa de Cidade)', viu(ana, i, 'precisa ser Cidade'))
  // habilidade 1 da classe no Acampamento, liberada pelo nível pessoal 5
  { const tora = ana.inventory.items().find(it => it.name === 'oak_log'); if (tora) await ana.equip(tora, 'hand') }
  await ana.look(0, -0.2, true); ana.setControlState('sneak', true); await w(400)
  i = desde(ana); ana.activateItem(); await w(1500); ana.setControlState('sneak', false)
  checar('Engenheira usa a Torreta ainda no Acampamento, pelo nível pessoal (' + ultimas(ana, i) + ')', !!ana.nearestEntity(e => e.name === 'snow_golem') && !viu(ana, i, 'libera com'))
  // recuperar arma: uma vez por dia
  { const m = ana.inventory.items().find(it => JSON.stringify(it).includes('Martelo da Montanha')); if (m) { await ana.tossStack(m); await w(300); consola('kill @e[type=minecraft:item]'); await w(600) } }
  consola('give Ana_Teste minecraft:iron_ingot 4'); consola('give Ana_Teste minecraft:oak_log 16'); await w(1000)
  i = await cmd(ana, '/arma recuperar', 1200)
  checar('Sem a arma, /arma recuperar fabrica outra (' + ultimas(ana, i) + ')', viu(ana, i, 'nova versão inicial'))
  { const m = ana.inventory.items().find(it => JSON.stringify(it).includes('Martelo da Montanha')); if (m) { await ana.tossStack(m); await w(300); consola('kill @e[type=minecraft:item]'); await w(600) } }
  i = await cmd(ana, '/arma recuperar', 1200)
  checar('Recuperar de novo no mesmo dia é recusado (' + ultimas(ana, i) + ')', viu(ana, i, 'daqui a'))
  checar('Goblin recebe a besta de engenhocas como ARCO (sem besta carregada)', bia.inventory.items().some(it => it.name === 'bow' && JSON.stringify(it).includes('Besta de Engenhocas')))

  // ---------------- poderes raciais
  i = await cmd(ana, '/poder', 1200)
  checar('Anã: Pele de Pedra dá Resistência', efeito(ana, 'resistance'))
  i = await cmd(ana, '/poder', 1000)
  checar('Poder em seguida está recarregando', viu(ana, i, 'recarregando'))

  // ---------------- PvP: Bia (sem guerra) contra Ana
  consola('execute in minecraft:overworld run forceload add 400 400'); await w(4000)
  consola('execute in minecraft:overworld positioned 400 320 400 positioned over motion_blocking run tp Bia_Teste ~ ~ ~'); await w(5000)
  i = await cmd(bia, '/reino fundar Folhaverde', 2500)
  checar('Bia funda Folhaverde longe da Ana (' + ultimas(bia, i) + ' · pos ' + bia.entity.position.floored() + ')', viu(bia, i, 'Folhaverde foi fundado'))
  // arena: plataforma de pedra no alto, sem árvores nem desníveis entre as duas
  consola('execute in minecraft:overworld run forceload add 200 200'); await w(3000)
  consola('execute in minecraft:overworld run fill 194 150 194 206 150 206 minecraft:stone'); consola('execute in minecraft:overworld run fill 194 151 194 206 156 206 minecraft:air'); await w(1000)
  consola('execute in minecraft:overworld run tp Ana_Teste 200.5 151 200.5 0 0'); await w(2500)
  const pos = ana.entity.position
  perto(bia, pos.x.toFixed(1), pos.y.toFixed(1), (pos.z + 2.5).toFixed(1)); await w(2500)
  consola('effect clear Ana_Teste'); await w(500)
  let vida = ana.health
  await bater(bia, ana, 3)
  checar('Sem guerra, golpe da Bia não tira vida da Ana (' + vida + ' → ' + ana.health + ')', ana.health >= vida)
  i = await cmd(bia, '/poder', 1200)
  const truque1 = Date.now()
  checar('Sem guerra, Truque Sujo da goblin não cega a Ana (' + ultimas(bia, i) + ')', !efeito(ana, 'blindness') && !viu(bia, i, 'recarregando'))
  await arremessar(bia, ana, 'poison')
  checar('Sem guerra, poção de veneno arremessada pela Bia não envenena a Ana', !efeito(ana, 'poison'))
  checar('Bia é avisada de que a poção não afeta quem ela não pode atacar', viu(bia, 0, 'A poção não afeta'))
  consola('effect give Ana_Teste minecraft:instant_damage 1 0'); await w(1500)
  const ferida = ana.health
  await arremessar(bia, ana, 'healing')
  checar('Sem guerra, poção de cura arremessada pela Bia ainda cura a Ana (' + ferida + ' → ' + ana.health + ')', ana.health > ferida)

  // ---------------- PvP em guerra
  i = desde(bia); await cmd(bia, '/diplomacia guerra Pedraforte', 2500)
  await bia.clickWindow(24, 0, 0); await w(1500)   // tela de confirmação: o botão libera depois de 1 s
  checar('Bia declara guerra a Pedraforte (' + ultimas(bia, i) + ')', viu(bia, i, 'guerra'))
  consola('effect clear Ana_Teste'); consola('effect give Ana_Teste minecraft:instant_health 1 5'); await w(1500)
  vida = ana.health
  await bater(bia, ana, 3)
  checar('Em guerra, golpe da Bia tira vida da Ana (' + vida + ' → ' + ana.health + ')', ana.health < vida)
  await arremessar(bia, ana, 'poison')
  checar('Em guerra, a poção de veneno pega na Ana', efeito(ana, 'poison'))
  await w(Math.max(0, 47000 - (Date.now() - truque1)))
  { const p = ana.entity.position; consola(`tp Bia_Teste ${p.x.toFixed(2)} ${p.y.toFixed(2)} ${(p.z + 2).toFixed(2)}`); await w(1500) }
  i = await cmd(bia, '/poder', 1500)
  checar('Em guerra, Truque Sujo cega a Ana (' + ultimas(bia, i) + ')', efeito(ana, 'blindness'))

  // atalho do poder racial: agachar + clique esquerdo no ar
  consola('effect clear Ana_Teste'); consola('tp Bia_Teste ~ ~ ~20'); await w(1200)
  await ana.look(0, Math.PI / 2, true); ana.setControlState('sneak', true); await w(400)
  i = desde(ana); ana.swingArm('right'); await w(1500); ana.setControlState('sneak', false)
  checar('Agachar + clique esquerdo no ar usa o poder racial (' + ultimas(ana, i) + ')', efeito(ana, 'resistance') || viu(ana, i, 'recarregando'))

  const ok = res.filter(x => x).length
  console.log(`=== Jogabilidade 0.5.0: ${ok} ok, ${res.length - ok} falhas ===`)
  ana.quit(); bia.quit(); await w(500); process.exit(0)
})().catch(e => { console.log('ERRO', e); process.exit(1) })
