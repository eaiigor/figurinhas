import { EXEMPLOS, svg } from './exemplos.js';
import {
  LADO, limitar, novaTela, formaNaFoto, recortar, cortar, montar, contraste, desenharFrase, emArquivo, corDoQuadro, lugarNoQuadro,
} from './figurinha.js';
import { ORDENS, rotulo, entradas, grupos, doGrupo, aceita, contagem, contagemDoGrupo, ler, gravar } from './pastas.js';
import {
  MAX_S, MIN_S, JANELA, PADRAO, geraWebp, abrirAnimacao, enquadrar, quadroPronto, criarAnimada, somDoTrecho, animar, wav, urlDoSom,
} from './animada.js';

const app = document.getElementById('app');
const $ = (s) => app.querySelector(s);
const esc = (s) => s.replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));

const ICONES = {
  voltar: 'M15 5l-7 7 7 7', mais: 'M12 5v14M5 12h14', check: 'M5 12.5l4.5 4.5L19 7.5', fechar: 'M6 6l12 12M18 6L6 18', baixo: 'M6 9l6 6 6-6',
  galeria: 'M6 4h12a3 3 0 0 1 3 3v10a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3V7a3 3 0 0 1 3-3zM9 8a2 2 0 1 1 0 4a2 2 0 1 1 0-4zM21 16l-5-5-9 9',
  pasta: 'M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2zM12 10v6M9 13h6', lapis: 'M4 20h4L19 9l-4-4L4 16z',
  varinha: 'M4 20L15 9M17 3v4M15 5h4M20 10v3M18.5 11.5h3M9 3v3M7.5 4.5h3', laco: 'M15 3l4 4-8 8H7v-4zM3 20c2.5-1.5 4.5-1.5 7 0s4.5 1.5 7 0',
  formas: 'M8.5 3.5a5 5 0 1 1 0 10a5 5 0 1 1 0-10zM12 12h8v8h-8z', moldura: 'M4 4h16v16H4zM4 16l5-5 4 4 2-2 5 5', cortar: 'M7 2v15h15M2 7h15v15',
  lupa: 'M10.5 4a6.5 6.5 0 1 1 0 13a6.5 6.5 0 1 1 0-13zM15.5 15.5L20 20', alca: 'M5 8h14M5 12h14M5 16h14',
  pontos: 'M11 12a1 1 0 1 0 2 0a1 1 0 1 0-2 0M4 12a1 1 0 1 0 2 0a1 1 0 1 0-2 0M18 12a1 1 0 1 0 2 0a1 1 0 1 0-2 0',
  som: 'M4 9.5h3.5L12 5.5v13l-4.5-4H4zM15.5 9a4 4 0 0 1 0 6M18.5 6.5a7.5 7.5 0 0 1 0 11', semsom: 'M4 9.5h3.5L12 5.5v13l-4.5-4H4zM16 9.5l5 5M21 9.5l-5 5',
  video: 'M3.5 7h11v10h-11zM14.5 10.5l5.5-3v9l-5.5-3', mover: 'M4 12h14M13 7l5 5-5 5',
};
const ic = (n) => `<svg class="i" viewBox="0 0 24 24" aria-hidden="true"><path d="${ICONES[n]}"/></svg>`;

const PALETA = [['#FFE14D', 'Amarela'], ['#FF9EC4', 'Rosa'], ['#8EE3B5', 'Verde'], ['#9CC8FF', 'Azul'], ['#C9B6FF', 'Lilás'], ['#FFB566', 'Laranja'], ['#FF8F80', 'Coral'], ['#7FDCD6', 'Água']];
const CORES_FRASE = [['#FFFFFF', 'Branca'], ['#000000', 'Preta'], ['#FFE14D', 'Amarela'], ['#FF7EB6', 'Rosa'], ['#2D46F5', 'Azul'], ['#E53935', 'Vermelha']];
const FONTES = ['Anton', 'Bangers', 'Bebas Neue', 'Pacifico', 'Lobster', 'Marker', 'Comic', 'Bricolage'];
const MODOS = [['auto', 'Automático', 'varinha'], ['manual', 'Manual', 'laco'], ['forma', 'Forma', 'formas'], ['foto', 'Foto', 'moldura']];
const FORMAS = [
  ['circulo', 'Círculo', 'M12 2a10 10 0 1 0 .01 0z'], ['quadrado', 'Quadrado', 'M3 3h18v18H3z'],
  ['coracao', 'Coração', 'M12 7C12 4 9 2 6.500 2.500 3 3 1.500 7 2.500 10.500 4 15 8.500 18 12 22 15.500 18 20 15 21.500 10.500 22.500 7 21 3 17.500 2.500 15 2 12 4 12 7z'],
  ['estrela', 'Estrela', 'M12 1.500l3.100 6.900 7.500.8-5.600 5.100 1.600 7.400L12 17.900l-6.600 3.800L7 14.300 1.400 9.200l7.500-.8z'],
];
const MAX = 30, MIN = 3;
/** A partir de quantas pastas aparecem "Procurar" e a ordem. */
const PASTAS_PARA_FERRAMENTAS = 4;
const CHAVE_ANTIGA = 'figurinhas-demo';

// ---------- Pastas (ficam só neste navegador) ----------

let pastas = [];
let ordem = 'meu';
let busca = '';
let tela = { nome: 'inicio' };
let janela = null;
let ed = null;

function guardar() {
  Promise.all([gravar('pastas', pastas), gravar('ordem', ordem)])
    .catch(() => avisar('O navegador ficou sem espaço: ao fechar a página, as últimas figurinhas somem.'));
}
async function carregar() {
  try {
    ordem = (await ler('ordem')) ?? 'meu';
    const p = await ler('pastas');
    if (Array.isArray(p) && p.length) return p;
  } catch { /* sem IndexedDB: começa do zero */ }
  // Versão antiga guardava no localStorage, com a figurinha como texto solto.
  try {
    const p = JSON.parse(localStorage.getItem(CHAVE_ANTIGA));
    if (Array.isArray(p) && p.length) return p.map((x) => ({ ...x, figs: x.figs.map((f) => (typeof f === 'string' ? { img: f } : f)) }));
  } catch { /* começa do zero */ }
  return null;
}
const pastaDe = (id) => pastas.find((p) => p.id === id);
const plural = (n, s) => `${n} ${s}${n === 1 ? '' : 's'}`;
const faltam = (p) => { const n = MIN - p.figs.length; return n > 0 ? (n === 1 ? 'Falta 1' : `Faltam ${n}`) : null; };
const corLivre = () => (PALETA.find(([c]) => !pastas.some((p) => p.cor === c)) ?? PALETA[0])[0];
const corDoGrupo = (g) => doGrupo(pastas, g)[0]?.cor;

/** Onde a figurinha nova vai: a pasta aberta, se aceitar; senão a primeira que aceitar; senão uma pasta nova. */
function pastaParaSalvar(animada) {
  const cabe = (p) => p && aceita(p, animada) && p.figs.length < MAX;
  const daqui = tela.nome === 'pasta' ? [pastaDe(tela.id)] : tela.nome === 'grupo' ? doGrupo(pastas, tela.g) : [];
  let p = [...daqui, ...pastas].find(cabe);
  if (!p) {
    p = { id: 'p' + Date.now(), nome: animada ? 'Minhas animadas' : 'Minhas figurinhas', cor: corLivre(), figs: [], grupo: null };
    pastas.push(p);
  }
  return p;
}

// ---------- Navegação ----------

function ir(nova, trocar = false) {
  tela = nova;
  history[trocar ? 'replaceState' : 'pushState'](nova, '');
  janela = null;
  desenhar();
}
function fecharEditor() { ed?.fonte?.fechar(); ed = null; }
addEventListener('popstate', (e) => {
  tela = e.state ?? { nome: 'inicio' };
  const sem = (tela.nome === 'editor' && ed?.tipo !== 'foto') || (tela.nome === 'video' && ed?.tipo !== 'video')
    || (tela.nome === 'pasta' && !pastaDe(tela.id)) || (tela.nome === 'grupo' && doGrupo(pastas, tela.g).length < 2);
  if (sem) tela = { nome: 'inicio' };
  if (tela.nome !== 'editor' && tela.nome !== 'video') fecharEditor();
  janela = null;
  pararSom();
  desenhar();
});

let relogio;
function avisar(texto) {
  $('.aviso')?.remove();
  app.insertAdjacentHTML('beforeend', `<div class="aviso" role="status">${esc(texto)}</div>`);
  clearTimeout(relogio);
  relogio = setTimeout(() => $('.aviso')?.remove(), 3200);
}

let somAtual = null;
function tocarSom(url) { pararSom(); somAtual = new Audio(url); somAtual.play().catch(() => {}); }
function pararSom() { somAtual?.pause(); somAtual = null; }

// ---------- Telas das pastas ----------

const LUGARES = [[40, 24, -8], [56, 14, 6], [72, 26, -4], [87, 18, 9]];
const GIROS = [-3, 2, -1.5, 3, -2, 1.5];
const bolinhas = (figs) => figs.slice(0, 4).map((f, i) => `<img src="${f.img}" alt="" style="left:${LUGARES[i][0]}%;top:${LUGARES[i][1]}px;rotate:${LUGARES[i][2]}deg">`).join('');
const tipo = (p) => (p.figs.length ? ic(p.animada ? 'video' : 'galeria') : '');

function cartaoPasta(p) {
  return `<button class="pasta" style="--cor:${p.cor};--sobre:${contraste(p.cor)}" data-a="abrir" data-v="${p.id}" aria-label="Abrir pasta ${esc(p.nome)}, ${contagem(p)}">
    <span class="fundo"></span><span class="aba"></span>${bolinhas(p.figs)}
    <span class="bolso"><span class="selo">${faltam(p) ? faltam(p) + ' pra mandar' : 'Pronta pra mandar'}</span><b>${esc(p.nome)}</b><span class="conta">${tipo(p)}${contagem(p)}</span></span>
  </button>`;
}
function cartaoGrupo(g, ps) {
  const cor = ps[0].cor;
  return `<button class="pasta grupo" style="--cor:${cor};--sobre:${contraste(cor)}" data-a="abrir-grupo" data-v="${esc(g)}" aria-label="Abrir grupo ${esc(g)}, ${ps.length} pastas">
    <span class="atras a1"></span><span class="atras a2"></span><span class="fundo"></span><span class="aba"></span>${bolinhas(ps.flatMap((p) => p.figs))}
    <span class="bolso"><b>${esc(g)}</b><span class="conta">${ic('pasta')}${contagemDoGrupo(ps)}</span></span>
  </button>`;
}

function listaInicio() {
  const es = entradas(pastas, ordem, busca);
  if (!es.length) return `<p class="dica">Nenhuma pasta com “${esc(busca.trim())}”.</p>`;
  return es.map((e) => (e.grupo ? cartaoGrupo(e.grupo, e.pastas) : cartaoPasta(e.pasta))).join('');
}

function telaInicio() {
  const ferramentas = pastas.length < PASTAS_PARA_FERRAMENTAS ? '' : `<div class="ferramentas">
      <label class="busca">${ic('lupa')}<input id="busca" placeholder="Procurar pasta" aria-label="Procurar pasta" value="${esc(busca)}" autocomplete="off" enterkeyhint="search">
        <button class="limpar" data-a="limpar-busca" aria-label="Limpar busca" ${busca ? '' : 'hidden'}>${ic('fechar')}</button></label>
      <button class="ordem" data-a="ordem" aria-label="Ordem: ${rotulo(ordem)}">${rotulo(ordem)}${ic('baixo')}</button></div>`;
  return `<section class="tela papel"><header class="topo"><h1 class="titulo">Figurinhas</h1><p>${plural(pastas.length, 'pasta')}</p></header>${ferramentas}
    <div class="rola pastas">${listaInicio()}</div>
    <footer class="rodape"><button class="secundario" style="width:auto;height:54px" data-a="nova-pasta">${ic('pasta')}Nova pasta</button>
      <button class="principal" data-a="nova">${ic('mais')}Nova figurinha</button></footer></section>`;
}

function telaGrupo() {
  const ps = doGrupo(pastas, tela.g);
  const cor = ps[0].cor;
  return `<section class="tela papel"><header class="capa" style="--cor:${cor};--sobre:${contraste(cor)}">
      <div><button class="icone" data-a="voltar" aria-label="Voltar para as pastas">${ic('voltar')}</button><button class="icone" data-a="menu-grupo" aria-label="Opções do grupo">${ic('pontos')}</button></div>
      <h1 class="titulo">${esc(tela.g)}</h1><p>${contagemDoGrupo(ps)}</p></header>
    <div class="rola pastas">${ps.map(cartaoPasta).join('')}</div>
    <footer class="rodape"><button class="secundario" style="width:auto;height:54px" data-a="nova-pasta">${ic('pasta')}Nova pasta</button>
      <button class="principal" data-a="nova">${ic('mais')}Nova figurinha</button></footer></section>`;
}

function telaPasta() {
  const p = pastaDe(tela.id);
  return `<section class="tela papel"><header class="capa" style="--cor:${p.cor};--sobre:${contraste(p.cor)}">
      <div><button class="icone" data-a="voltar" aria-label="Voltar">${ic('voltar')}</button><button class="icone" data-a="editar-pasta" aria-label="Editar nome, cor e grupo">${ic('lapis')}</button></div>
      <h1 class="titulo">${esc(p.nome)}</h1><p>${p.figs.length} de ${MAX} figurinhas${p.grupo ? `, no grupo ${esc(p.grupo)}` : ''}</p></header>
    <div class="rola"><div class="figurinhas">${p.figs.map((f, i) => `<button data-a="ver" data-v="${i}" aria-label="Ver figurinha ${i + 1}${f.som ? ', com som' : ''}"><img src="${f.img}" alt="" style="rotate:${GIROS[i % 6]}deg">${f.som ? `<span class="tem-som">${ic('som')}</span>` : ''}</button>`).join('')}</div>
      <p class="dica">${p.figs.length ? 'Toque numa figurinha pra ver, mover ou apagar' : 'Nenhuma figurinha ainda. Toque em Nova figurinha pra começar.'}</p></div>
    <footer class="rodape empilha"><button class="secundario" data-a="whatsapp" ${faltam(p) ? 'disabled' : ''}>${faltam(p) ? faltam(p) + ' pra mandar ao WhatsApp' : 'Adicionar ao WhatsApp'}</button>
      <button class="principal" data-a="nova">${ic('mais')}Nova figurinha</button></footer></section>`;
}

/** Chave de cada item da ordem: grupo ou pasta. */
const chave = (e) => (e.grupo ? 'g:' + e.grupo : e.pasta.id);
function linhasOrdem() {
  const porChave = new Map(entradas(pastas, 'meu').map((e) => [chave(e), e]));
  return tela.lista.map((k, i) => {
    const e = porChave.get(k);
    const cor = e.grupo ? e.pastas[0].cor : e.pasta.cor;
    return `<li class="${arrastoOrdem?.i === i ? 'arrastando' : ''}"><i style="background:${cor}"></i><span><b>${esc(e.nome)}</b><small>${e.grupo ? 'Grupo: ' + contagemDoGrupo(e.pastas) : contagem(e.pasta)}</small></span>
      <button class="alca" data-i="${i}" aria-label="Arrastar ${esc(e.nome)}. Setas pra cima e pra baixo mudam o lugar">${ic('alca')}</button></li>`;
  }).join('');
}
function telaOrdenar() {
  return `<section class="tela papel"><header class="cabeca"><button class="icone" data-a="voltar" aria-label="Voltar">${ic('voltar')}</button><h1>Ordem das pastas</h1></header>
    <p class="dica">Arraste as pastas pra onde quiser</p>
    <div class="rola"><ol class="ordenar" id="ordenar">${linhasOrdem()}</ol></div></section>`;
}

// ---------- Editor de foto ----------

function telaEditor() {
  const p = pastaDe(ed.pasta);
  return `<section class="tela editor"><header class="cabeca"><button class="icone" data-a="voltar" aria-label="Voltar">${ic('voltar')}</button><h1>Nova figurinha</h1>
      <button class="mini papel" data-a="previa" aria-label="Ver figurinha"><canvas width="96" height="96"></canvas></button></header>
    <div class="foto papel"><canvas id="palco" aria-label="Foto da figurinha"></canvas><div class="aviso-foto" hidden>Contorne com o dedo ou o mouse o que vai virar figurinha.</div></div>
    ${abas([['recorte', 'Recorte'], ['frase', 'Frase'], ['borda', 'Borda']])}
    <div class="painel">${painel()}</div>
    ${rodapeSalvar(p, 'salvar', 'Salvar figurinha')}</section>`;
}
const abas = (lista) => `<div class="abas" role="tablist">${lista.map(([id, n]) => `<button role="tab" aria-selected="${ed.aba === id}" data-a="aba" data-v="${id}">${n}</button>`).join('')}</div>`;
const rodapeSalvar = (p, acao, texto) => `<footer class="salvar"><button class="salvar-em" data-a="escolher-pasta" ${ed.salvando ? 'disabled' : ''}><i style="background:${p.cor}"></i><span>Salvar em</span><b>${esc(p.nome)}</b>${ic('baixo')}</button>
      <button class="principal" data-a="${acao}" ${ed.salvando ? 'disabled' : ''}>${texto}</button></footer>`;

function painel() {
  if (ed.aba === 'frase') return `
    <div class="campo"><textarea id="frase" rows="1" maxlength="60" placeholder="Escreva a frase" aria-label="Frase">${esc(ed.frase.texto)}</textarea><button class="icone" data-a="tirar-frase" aria-label="Tirar frase" ${ed.frase.texto ? '' : 'hidden'}>${ic('fechar')}</button></div>
    <div class="fontes">${FONTES.map((f) => `<button class="opcao" aria-pressed="${ed.frase.fonte === f}" data-a="fonte" data-v="${f}" aria-label="Fonte ${f}"><b style="font-family:'${f}'">Aa</b><small>${f}</small></button>`).join('')}</div>
    <div class="cores">${CORES_FRASE.map(([c, n]) => bolinha(c, n, ed.frase.cor, 'cor-frase')).join('')}</div>
    <p>Arraste a frase na ${ed.tipo === 'video' ? 'figurinha' : 'foto'}. Dois dedos ou a roda do mouse mudam o tamanho.</p>`;
  if (ed.aba === 'borda') return `
    <div class="entre"><span id="r-borda">Borda em volta</span><button class="chave" role="switch" aria-checked="${ed.borda.ligada}" aria-labelledby="r-borda" data-a="borda"></button></div>
    ${ed.borda.ligada ? `<div class="linha">${[['#FFFFFF', 'Branca'], ['#000000', 'Preta']].map(([c, n]) => `<button class="opcao" aria-pressed="${ed.borda.cor === c}" data-a="cor-borda" data-v="${c}"><span class="bola" style="background:${c}"></span>${n}</button>`).join('')}</div>
    <label class="deslizar">Espessura<input type="range" id="espessura" min="4" max="24" value="${ed.borda.px}"></label>` : ''}`;
  if (ed.aba === 'trecho') return painelTrecho();

  let extra = '';
  if (ed.modo === 'auto' && !ed.sujeito) extra = '<p>Nas suas fotos, o recorte automático só funciona no app de Android. Aqui, use Manual ou Forma.</p>';
  if (ed.modo === 'manual' && !desenhando()) extra = '<button class="atalho" data-a="redesenhar">Desenhar de novo</button>';
  if (ed.modo === 'forma') extra = `<div class="linha">${FORMAS.map(([id, n, d]) => `<button class="opcao forma" aria-pressed="${ed.forma.tipo === id}" data-a="forma" data-v="${id}" aria-label="${n}"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="${d}"/></svg></button>`).join('')}</div>
    <label class="deslizar">Tamanho<input type="range" id="tamanho" min="20" max="100" value="${ed.forma.tam * 100}"></label>`;
  if (ed.modo === 'foto') extra = ed.cortando
    ? `<p>Puxe os cantos para cortar. Dentro do corte, arraste pra mudar de lugar.</p><div class="linha"><button class="secundario" data-a="inteira">Foto inteira</button><button class="secundario" data-a="corte-pronto">${ic('check')}Pronto</button></div>`
    : `<button class="secundario" data-a="cortar">${ic('cortar')}${inteira() ? 'Cortar foto' : 'Mudar o corte'}</button>`;
  return `<div class="linha">${MODOS.map(([id, n, i]) => `<button class="opcao modo" aria-pressed="${ed.modo === id}" data-a="modo" data-v="${id}">${ic(i)}${n}</button>`).join('')}</div>${extra}`;
}

const bolinha = (c, n, atual, acao) => `<button class="cor" style="--c:${c};--sobre:${contraste(c)}" aria-pressed="${c === atual}" aria-label="${n}" data-a="${acao}" data-v="${c}">${c === atual ? ic('check') : ''}</button>`;

// ---------- Editor de vídeo e GIF ----------

function telaVideo() {
  const p = pastaDe(ed.pasta);
  const som = ed.fonte.audio ? `<button class="botao-som" data-a="com-som" aria-pressed="${ed.comSom}" ${ed.salvando ? 'disabled' : ''}>${ic(ed.comSom ? 'som' : 'semsom')}${ed.comSom ? 'Com som' : 'Sem som'}</button>` : '';
  return `<section class="tela editor"><header class="cabeca"><button class="icone" data-a="voltar" aria-label="Voltar">${ic('voltar')}</button><h1>Figurinha animada</h1></header>
    <div class="foto papel"><canvas id="palco" aria-label="Prévia da figurinha animada"></canvas>${som}</div>
    ${abas([['trecho', 'Trecho'], ['frase', 'Frase'], ['borda', 'Borda']])}
    <div class="painel">${painel()}</div>
    ${rodapeSalvar(p, 'salvar-animada', ed.salvando ? 'Criando… 0%' : 'Salvar figurinha')}</section>`;
}

const larg = () => Math.min(JANELA, ed.fonte.dur);
const seg = (s) => s.toFixed(1).replace('.', ',');
const relogioDe = (s) => `${Math.floor(s / 60)}:${(s % 60).toFixed(1).padStart(4, '0').replace('.', ',')}`;

function painelTrecho() {
  const f = ed.fonte;
  return `<div class="tira" id="tira"><canvas class="quadros" width="640" height="80"></canvas><i class="fora f1"></i><i class="fora f2"></i>
      <div class="sel" data-arrasta="sel" aria-label="Trecho do vídeo: arraste as pontas para cortar ou o meio para mover">
        <button class="ponta ini" role="slider" aria-label="Começo do trecho" data-arrasta="ini"></button><button class="ponta fim" role="slider" aria-label="Fim do trecho" data-arrasta="fim"></button></div>
      <i class="agulha"></i></div>
    <div class="entre"><b id="dur"></b><span id="onde"></span></div>
    ${f.dur > JANELA ? `<label class="deslizar coluna">Vídeo longo: ande até a parte que você quer<input type="range" id="janela" min="0" max="${(f.dur - JANELA).toFixed(1)}" step="0.1" value="${ed.w0}"></label>` : ''}
    ${f.w === f.h ? '' : `<div class="linha">${[['cheio', 'Preencher'], ['inteiro', 'Vídeo inteiro']].map(([v, n]) => `<button class="opcao" aria-pressed="${ed.enq.cheio === (v === 'cheio')}" data-a="enquadre" data-v="${v}">${n}</button>`).join('')}</div>
    ${ed.enq.cheio ? '<p>Arraste a imagem para escolher o que aparece.</p>' : ''}`}`;
}

function posicionar() {
  if (!$('#tira')) return;
  const p = (t) => (t - ed.w0) / larg() * 100;
  Object.assign($('.sel').style, { left: p(ed.a) + '%', width: p(ed.b) - p(ed.a) + '%' });
  Object.assign($('.f1').style, { left: 0, width: p(ed.a) + '%' });
  Object.assign($('.f2').style, { right: 0, width: 100 - p(ed.b) + '%' });
  $('#dur').textContent = `${seg(ed.b - ed.a)} segundos`;
  $('#onde').textContent = `${relogioDe(ed.a)} até ${relogioDe(ed.b)}`;
  const [ini, fim] = [$('.ponta.ini'), $('.ponta.fim')];
  ini.setAttribute('aria-valuenow', ed.a.toFixed(1)); ini.setAttribute('aria-valuetext', relogioDe(ed.a));
  fim.setAttribute('aria-valuenow', ed.b.toFixed(1)); fim.setAttribute('aria-valuetext', relogioDe(ed.b));
}

function moverTrecho(tipo, a0, b0, dt) {
  const w0 = ed.w0, fimJ = w0 + larg(), min = Math.min(MIN_S, larg());
  if (tipo === 'ini') ed.a = limitar(a0 + dt, Math.max(w0, b0 - MAX_S), b0 - min);
  else if (tipo === 'fim') ed.b = limitar(b0 + dt, a0 + min, Math.min(fimJ, a0 + MAX_S));
  else { const d = limitar(dt, w0 - a0, fimJ - b0); ed.a = a0 + d; ed.b = b0 + d; }
  ed.parado = tipo === 'fim' ? ed.b - .03 : ed.a;
  posicionar();
}

/** As miniaturas da tira: feitas uma vez por janela e copiadas a cada redesenho. */
let vezDasMiniaturas = 0;
async function miniaturas() {
  const minha = ++vezDasMiniaturas, f = ed.fonte, c = novaTela(640, 80), x = c.getContext('2d'), n = 8, w = c.width / n;
  ed.tiras = c;
  for (let i = 0; i < n; i++) {
    await f.comQuadro(ed.w0 + larg() * (i + .5) / n, (img) => {
      const s = Math.min(f.w / w, f.h / c.height);
      x.drawImage(img, (f.w - w * s) / 2, (f.h - c.height * s) / 2, w * s, c.height * s, i * w, 0, w, c.height);
    }).catch(() => {});
    if (minha !== vezDasMiniaturas || !ed?.fonte) return;
    copiarMiniaturas();
  }
}
function copiarMiniaturas() { const q = $('.quadros'); if (q && ed?.tiras) { const x = q.getContext('2d'); x.clearRect(0, 0, 640, 80); x.drawImage(ed.tiras, 0, 0); } }

/** Toca o trecho na prévia, quadro a quadro. */
function tocar() {
  requestAnimationFrame(tocar);
  if (tela.nome !== 'video' || ed?.tipo !== 'video' || ed.salvando) return;
  const palco = $('#palco');
  if (!palco?.clientWidth) return;
  const { img, t } = ed.fonte.passo(ed.a, ed.b, ed.parado);
  const ag = $('.agulha');
  if (ag) ag.style.left = limitar((t - ed.w0) / larg() * 100, 0, 100) + '%';
  if (!img) return;
  const dpr = Math.min(2, devicePixelRatio || 1), a = area();
  if (palco.width !== Math.round(a.W * dpr)) { palco.width = a.W * dpr; palco.height = a.H * dpr; }
  const x = palco.getContext('2d');
  x.setTransform(dpr, 0, 0, dpr, 0, 0);
  x.clearRect(0, 0, a.W, a.H);
  x.imageSmoothingQuality = 'high';
  if (ed.aba === 'trecho') {
    const q = novaTela(LADO);
    enquadrar(q.getContext('2d'), img, ed.fonte.w, ed.fonte.h, ed.enq);
    x.drawImage(q, a.x, a.y, a.w, a.h);
  } else {
    x.drawImage(quadroPronto(img, ed.fonte, ed.enq, ed.borda, { ...ed.frase, texto: '' }), a.x, a.y, a.w, a.h);
    desenharFrase(x, a.w, ed.frase, a.x, a.y);
  }
  palco.style.cursor = ed.aba === 'borda' || (ed.aba === 'trecho' && !podeArrastarImagem()) ? '' : 'move';
}
const podeArrastarImagem = () => ed.enq.cheio && ed.fonte.w !== ed.fonte.h;

async function abrirAnimada(arq) {
  if (!geraWebp) return avisar('Este navegador não cria figurinha animada. Tente no Chrome, no Edge ou no Firefox.');
  avisar('Abrindo…');
  let fonte;
  try { fonte = await abrirAnimacao(arq); } catch (e) { return avisar(e.message); }
  $('.aviso')?.remove();
  if (!fonte) return abrirFoto(arq); // GIF de um quadro só é foto
  fecharEditor();
  ed = {
    tipo: 'video', fonte, a: 0, b: Math.min(PADRAO, fonte.dur), w0: 0, parado: null, enq: { cheio: true, px: .5, py: .5 },
    comSom: !!fonte.audio, aba: 'trecho', pasta: pastaParaSalvar(true).id, salvando: false,
    frase: { texto: '', fonte: 'Anton', cor: '#FFFFFF', cx: .5, cy: .82, tam: .13, giro: 0 }, borda: { ligada: false, px: 12, cor: '#FFFFFF' },
  };
  fonte.som(ed.comSom);
  ir({ nome: 'video' });
  miniaturas();
}

async function salvarAnimada() {
  const meu = ed;
  const p = pastaDe(meu.pasta);
  if (p.figs.length >= MAX) return avisar(`A pasta já tem ${MAX} figurinhas. Escolha outra.`);
  // A prévia fica parada no último quadro enquanto a figurinha é criada.
  const ultimo = novaTela($('#palco').width, $('#palco').height);
  ultimo.getContext('2d').drawImage($('#palco'), 0, 0);
  meu.salvando = true;
  meu.fonte.parar();
  desenhar();
  const palco = $('#palco');
  [palco.width, palco.height] = [ultimo.width, ultimo.height];
  palco.getContext('2d').drawImage(ultimo, 0, 0);
  const { fonte, a, b } = meu, enq = { ...meu.enq }, borda = { ...meu.borda }, frase = { ...meu.frase };
  try {
    const img = await criarAnimada(fonte, a, b, (q) => quadroPronto(q, fonte, enq, borda, frase), (x) => {
      const bt = $('[data-a=salvar-animada]');
      if (bt && ed === meu) bt.textContent = `Criando… ${Math.round(Math.min(1, x) * 100)}%`;
    });
    let som = null, falhou = false;
    if (meu.comSom && fonte.audio) { try { som = await somDoTrecho(fonte.audio, a, b); } catch { falhou = true; } }
    if (ed !== meu) return; // saiu do editor no meio
    p.figs.push(som ? { img, som } : { img });
    p.animada = true;
    fecharEditor();
    ir({ nome: 'pasta', id: p.id }, true);
    guardar();
    avisar(falhou ? 'Figurinha salva, mas sem som: não consegui ler o áudio desse vídeo.' : 'Figurinha salva!');
  } catch (e) {
    if (ed !== meu) return;
    meu.salvando = false;
    desenhar();
    avisar(e.message);
  }
}

// ---------- Janelas ----------

const miniaturasExemplo = EXEMPLOS.map((e) => 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svg(e.fundo + e.sujeito, 300)));

function campoGrupo(j) {
  const gs = grupos(pastas);
  return `<label class="rotulo" for="grupo">Grupo</label>
    <div class="escolha"><select id="grupo"><option value="">Sem grupo</option>${gs.map((g) => `<option ${!j.novoGrupo && j.grupo === g ? 'selected' : ''}>${esc(g)}</option>`).join('')}
      <option value="+" ${j.novoGrupo ? 'selected' : ''}>Novo grupo…</option></select>${ic('baixo')}</div>
    ${j.novoGrupo ? `<div class="campo"><input id="nome-grupo" maxlength="30" placeholder="Ex.: Bichos" aria-label="Nome do grupo novo" value="${esc(j.nomeGrupo)}" autocomplete="off"></div>` : ''}`;
}

function telaJanela() {
  const j = janela;
  const moldura = (titulo, corpo) => `<div class="veu" data-a="fechar"><div class="janela" role="dialog" aria-modal="true" aria-label="${esc(titulo)}" data-a=""><h2>${esc(titulo)}</h2>${corpo}</div></div>`;
  const cancelar = '<button class="secundario" data-a="fechar">Cancelar</button>';
  if (j.tipo === 'foto') return moldura('Nova figurinha', `
    <button class="principal" data-a="galeria">${ic('galeria')}Escolher foto, vídeo ou GIF</button><input type="file" id="arquivo" accept="image/*,video/*" hidden>
    <p>Ou teste com um destes desenhos:</p>
    <div class="exemplos">${EXEMPLOS.map((e, i) => `<button data-a="exemplo" data-v="${i}"><img src="${miniaturasExemplo[i]}" alt="">${e.nome}</button>`).join('')}</div>${cancelar}`);
  if (j.tipo === 'pasta') {
    const livre = !PALETA.some(([c]) => c === j.cor);
    const l = lugarNoQuadro(j.cor);
    const titulo = j.id ? 'Editar pasta' : 'Nova pasta';
    return moldura(titulo, `
      <div class="campo"><input id="nome" maxlength="40" placeholder="Nome da pasta" aria-label="Nome da pasta" value="${esc(j.nome)}" autocomplete="off"></div>
      ${campoGrupo(j)}
      <div class="paleta">${PALETA.map(([c, n]) => bolinha(c, n, j.cor, 'cor-pasta')).join('')}</div>
      <button class="mais-cores" data-a="mais-cores" aria-expanded="${j.aberta}"><i style="background:${livre ? j.cor : 'conic-gradient(#FF5A5A,#FFD84D,#6EE07A,#5AC8FF,#8A7BFF,#FF6FD8,#FF5A5A)'}"></i><span>Mais cores</span>${ic('baixo')}</button>
      ${j.aberta ? `<div class="quadro" id="quadro" aria-label="Quadro de cores: toque na cor que quiser"><i style="left:${l.x * 100}%;top:${l.y * 100}%;background:${j.cor}"></i></div>` : ''}
      <div class="linha">${cancelar}<button class="principal" data-a="salvar-pasta">${j.id ? 'Salvar' : j.mover != null ? 'Criar e mover' : 'Criar pasta'}</button></div>`);
  }
  if (j.tipo === 'figurinha') {
    const f = pastaDe(tela.id).figs[j.i];
    const ext = f.img.startsWith('data:image/webp') ? 'webp' : 'png';
    return moldura(f.som ? 'Figurinha com som' : 'Figurinha', `<img class="grande papel" src="${f.img}" alt="Figurinha ${j.i + 1}">
      ${f.som ? `<button class="secundario" data-a="ouvir">${ic('som')}Ouvir de novo</button>` : ''}
      <a class="principal" style="text-decoration:none" href="${f.img}" download="figurinha.${ext}">Baixar</a>
      <div class="linha"><button class="secundario" data-a="mover">${ic('mover')}Mover</button><button class="secundario perigo" data-a="apagar">Apagar</button></div>
      <button class="atalho" data-a="fechar">Fechar</button>`);
  }
  if (j.tipo === 'mover') {
    const de = pastaDe(tela.id), animada = !!de.animada;
    const destinos = pastas.filter((p) => p !== de && aceita(p, animada) && p.figs.length < MAX);
    return moldura('Mover para qual pasta?', `
      ${destinos.length ? `<div class="lista">${destinos.map((p) => `<button class="opcao" data-a="mover-para" data-v="${p.id}"><i style="background:${p.cor}"></i><span>${esc(p.nome)}</span><small>${contagem(p)}</small></button>`).join('')}</div>` : ''}
      <p class="nota">Só aparecem pastas ${animada ? 'de animadas' : 'de foto'}: o WhatsApp não mistura foto com animada.</p>
      <button class="secundario" data-a="mover-nova">${ic('pasta')}Nova pasta</button>${cancelar}`);
  }
  if (j.tipo === 'confirmar') return moldura(j.titulo, `<p>${esc(j.texto)}</p><div class="linha">${cancelar}<button class="principal perigo" data-a="${j.acao}">${j.sim}</button></div>`);
  if (j.tipo === 'ordem') return moldura('Ordem das pastas', `
    <div class="lista" role="radiogroup">${ORDENS.map(([id, n]) => `<button class="opcao" role="radio" aria-checked="${ordem === id}" aria-pressed="${ordem === id}" data-a="usar-ordem" data-v="${id}"><span class="radio"></span>${n}</button>`).join('')}</div>
    <button class="secundario" data-a="mudar-ordem">${ic('alca')}Mudar a ordem</button>`);
  if (j.tipo === 'menu-grupo') return moldura('Opções do grupo', `
    <button class="secundario" data-a="renomear-grupo">${ic('lapis')}Renomear grupo</button>
    <button class="secundario" data-a="desfazer-grupo">Desfazer grupo</button>${cancelar}`);
  if (j.tipo === 'renomear') return moldura('Renomear grupo', `
    <div class="campo"><input id="nome" maxlength="30" placeholder="Nome do grupo" aria-label="Nome do grupo" value="${esc(j.nome)}" autocomplete="off"></div>
    <div class="linha">${cancelar}<button class="principal" data-a="salvar-grupo">Salvar</button></div>`);
  if (j.tipo === 'previa') return moldura('Assim vai ficar', `<img class="grande papel" src="${j.url}" alt="Prévia da figurinha"><button class="secundario" data-a="fechar">Fechar</button>`);
  if (j.tipo === 'whatsapp') return moldura('Isso é com o Android', '<p>No app, este botão adiciona a pasta inteira no WhatsApp, com o som de cada figurinha. O navegador não tem permissão pra isso, então aqui dá pra baixar cada figurinha.</p><button class="principal" data-a="fechar">Entendi</button>');
  const animada = ed.tipo === 'video';
  return moldura('Salvar em', `<div class="lista">${pastas.filter((p) => aceita(p, animada)).map((p) => `<button class="opcao" aria-pressed="${p.id === ed.pasta}" data-a="usar-pasta" data-v="${p.id}"><i style="background:${p.cor}"></i><span>${esc(p.nome)}</span><small>${p.figs.length} de ${MAX}</small></button>`).join('')}</div>
    <p class="nota">Só aparecem pastas ${animada ? 'de animadas' : 'de foto'}: o WhatsApp não mistura foto com animada.</p>
    <button class="secundario" data-a="nova-pasta-salvar">${ic('pasta')}Nova pasta</button>${cancelar}`);
}

let antes = null;
function desenhar() {
  const rolagem = $('.painel, .rola')?.scrollTop ?? 0;
  const fontes = $('.fontes')?.scrollLeft ?? 0;
  const foco = app.contains(document.activeElement) ? document.activeElement.dataset : null;
  const [a, v] = [foco?.a, foco?.v];
  const chaveTela = tela.nome + (ed?.aba ?? '') + (tela.g ?? tela.id ?? '');
  app.innerHTML = { inicio: telaInicio, grupo: telaGrupo, pasta: telaPasta, editor: telaEditor, video: telaVideo, ordenar: telaOrdenar }[tela.nome]() + (janela ? telaJanela() : '');
  if (chaveTela === antes) {
    const r = $('.painel, .rola'); if (r) r.scrollTop = rolagem;
    const f = $('.fontes'); if (f) f.scrollLeft = fontes;
  }
  antes = chaveTela;
  if (janela) $('.tela').inert = true;
  // Redesenhar troca os botões; devolve o foco pra quem usa teclado.
  if (a) [...app.querySelectorAll(`[data-a="${a}"]`)].find((b) => b.dataset.v === v)?.focus({ preventScroll: true });
  if (janela && !$('.janela').contains(document.activeElement)) $('.janela button, .janela a')?.focus({ preventScroll: true, focusVisible: false });
  if (tela.nome === 'editor') { olho.disconnect(); olho.observe($('.foto')); pintar(); }
  if (tela.nome === 'video') { posicionar(); copiarMiniaturas(); }
}

// ---------- Editor: recorte e prévia ----------

const inteira = () => ed.corte.l <= 0 && ed.corte.t <= 0 && ed.corte.r >= 1 && ed.corte.b >= 1;
const desenhando = () => ed.modo === 'manual' && (ed.redesenhar || ed.traco.length < 3);
/** O que a área da foto mostra: a figurinha pronta, ou a foto sendo recortada. */
function vista() {
  if (ed.tipo === 'video') return ed.aba === 'trecho' ? 'video' : 'pronta';
  if (ed.aba !== 'recorte') return 'pronta';
  if (desenhando()) return 'traco';
  if (ed.modo === 'forma') return 'forma';
  return ed.modo === 'foto' && ed.cortando ? 'corte' : 'pronta';
}

function caminhoTraco(pts, w, h, x = 0, y = 0) {
  const p = new Path2D();
  pts.forEach(([a, b]) => p.lineTo(x + a * w, y + b * h));
  return p;
}

function refazer() {
  if (ed.tipo !== 'foto') return;
  const f = ed.foto;
  let c = f;
  if (ed.modo === 'auto' && ed.sujeito) c = ed.sujeito;
  else if (ed.modo === 'manual' && ed.traco.length > 2) c = recortar(f, caminhoTraco(ed.traco, f.width, f.height));
  else if (ed.modo === 'forma') c = recortar(f, formaNaFoto(ed.forma, f.width, f.height));
  else if (ed.modo === 'foto') c = cortar(f, ed.corte);
  ed.figurinha = montar(c, ed.borda, ed.modo === 'forma' && ed.forma.tipo === 'quadrado');
}

let pedido = 0;
/** Junta vários movimentos do dedo num desenho só por quadro. */
function mudou() { pedido ||= requestAnimationFrame(() => { pedido = 0; if (ed && tela.nome === 'editor') { refazer(); pintar(); } }); }

function pronta(lado = LADO) {
  const c = novaTela(lado);
  const x = c.getContext('2d');
  x.imageSmoothingQuality = 'high';
  x.drawImage(ed.figurinha, 0, 0, lado, lado);
  desenharFrase(x, lado, ed.frase);
  return c;
}

/** Onde a foto (ou a figurinha, quadrada) fica dentro da área. */
function area() {
  const r = $('#palco').getBoundingClientRect();
  const v = vista();
  const folga = v === 'corte' ? 22 : 10;
  const [fw, fh] = v === 'pronta' || v === 'video' ? [1, 1] : [ed.foto.width, ed.foto.height];
  const k = Math.min((r.width - 2 * folga) / fw, (r.height - 2 * folga) / fh);
  return { x: (r.width - fw * k) / 2, y: (r.height - fh * k) / 2, w: fw * k, h: fh * k, W: r.width, H: r.height };
}

function pintar() {
  if (ed?.tipo !== 'foto') return;
  const palco = $('#palco');
  if (!palco || !palco.clientWidth) return;
  const dpr = Math.min(3, devicePixelRatio || 1);
  const a = area();
  palco.width = a.W * dpr;
  palco.height = a.H * dpr;
  const x = palco.getContext('2d');
  x.scale(dpr, dpr);
  x.imageSmoothingQuality = 'high';
  const v = vista();
  const escurecer = (caminho) => {
    const fora = new Path2D();
    fora.rect(a.x, a.y, a.w, a.h);
    fora.addPath(caminho);
    x.save();
    x.beginPath(); x.rect(a.x, a.y, a.w, a.h); x.clip();
    x.fillStyle = '#1a1b2699';
    x.fill(fora, 'evenodd');
    x.restore();
  };

  if (v === 'pronta') {
    x.drawImage(ed.figurinha, a.x, a.y, a.w, a.h);
    desenharFrase(x, a.w, ed.frase, a.x, a.y);
  } else {
    x.drawImage(ed.foto, a.x, a.y, a.w, a.h);
    if (v === 'forma') {
      const p = formaNaFoto(ed.forma, a.w, a.h, a.x, a.y);
      escurecer(p);
      if (ed.borda.ligada) { x.strokeStyle = ed.borda.cor; x.lineWidth = Math.max(2, ed.borda.px * ed.forma.tam * Math.min(a.w, a.h) / 450); x.lineJoin = ed.forma.tipo === 'quadrado' ? 'miter' : 'round'; x.stroke(p); }
    }
    if (v === 'traco' && ed.rascunho?.length) {
      const p = caminhoTraco(ed.rascunho, a.w, a.h, a.x, a.y);
      x.lineJoin = x.lineCap = 'round';
      x.strokeStyle = '#fff'; x.lineWidth = 8; x.stroke(p);
      x.strokeStyle = '#2D46F5'; x.lineWidth = 4; x.stroke(p);
    }
    if (v === 'corte') {
      const c = ed.corte;
      const [l, t, w, h] = [a.x + c.l * a.w, a.y + c.t * a.h, (c.r - c.l) * a.w, (c.b - c.t) * a.h];
      const p = new Path2D(); p.rect(l, t, w, h);
      escurecer(p);
      x.strokeStyle = '#2D46F5'; x.lineWidth = 2; x.stroke(p);
      const q = Math.min(20, w / 3, h / 3);
      const cantos = new Path2D();
      for (const [px, sx] of [[l, 1], [l + w, -1]]) for (const [py, sy] of [[t, 1], [t + h, -1]]) { cantos.moveTo(px + sx * q, py); cantos.lineTo(px, py); cantos.lineTo(px, py + sy * q); }
      x.strokeStyle = '#fff'; x.lineWidth = 9; x.stroke(cantos);
      x.strokeStyle = '#2D46F5'; x.lineWidth = 5; x.stroke(cantos);
    }
  }
  $('.aviso-foto').hidden = v !== 'traco' || !!ed.rascunho;
  palco.style.cursor = v === 'traco' ? 'crosshair' : v !== 'pronta' || ed.aba === 'frase' ? 'move' : '';
  const mini = $('.mini');
  mini.hidden = v === 'pronta' || v === 'traco';
  if (!mini.hidden) { const m = mini.firstElementChild.getContext('2d'); m.clearRect(0, 0, 96, 96); m.drawImage(pronta(192), 0, 0, 96, 96); }
}
const olho = new ResizeObserver(() => ed && tela.nome === 'editor' && pintar());

// ---------- Gestos ----------

const dedos = new Map();
let lados = null;
let arrastoTrecho = null;
let arrastoOrdem = null;

function ampliar(k, giro = 0) {
  const v = vista();
  if (v === 'forma') { ed.forma.tam = limitar(ed.forma.tam * k, .2, 1); $('#tamanho').value = ed.forma.tam * 100; mudou(); }
  else if (v === 'corte') {
    const c = ed.corte, w = c.r - c.l, h = c.b - c.t;
    const f = limitar(1 / k, Math.min(1, .08 / Math.min(w, h)), 1 / Math.max(w, h));
    const l = limitar(c.l + w * (1 - f) / 2, 0, 1 - w * f), t = limitar(c.t + h * (1 - f) / 2, 0, 1 - h * f);
    ed.corte = { l, t, r: l + w * f, b: t + h * f };
    mudou();
  } else if (ed.aba === 'frase' && ed.frase.texto.trim()) {
    ed.frase.tam = limitar(ed.frase.tam * k, .04, .4);
    ed.frase.giro = (ed.frase.giro + giro) % 360;
    pintar();
  }
}

function mover(dx, dy, a) {
  const v = vista();
  dx /= a.w; dy /= a.h;
  if (v === 'video') {
    const { w, h } = ed.fonte, menor = Math.min(w, h);
    if (!podeArrastarImagem()) return;
    if (w > h) ed.enq.px = limitar(ed.enq.px - dx * menor / (w - h), 0, 1);
    else ed.enq.py = limitar(ed.enq.py - dy * menor / (h - w), 0, 1);
  } else if (v === 'forma') { ed.forma.cx = limitar(ed.forma.cx + dx, 0, 1); ed.forma.cy = limitar(ed.forma.cy + dy, 0, 1); mudou(); }
  else if (v === 'corte') {
    const c = ed.corte, m = .08;
    if (lados) {
      if (lados.l) c.l = limitar(c.l + dx, 0, c.r - m);
      if (lados.r) c.r = limitar(c.r + dx, c.l + m, 1);
      if (lados.t) c.t = limitar(c.t + dy, 0, c.b - m);
      if (lados.b) c.b = limitar(c.b + dy, c.t + m, 1);
    } else {
      dx = limitar(dx, -c.l, 1 - c.r); dy = limitar(dy, -c.t, 1 - c.b);
      c.l += dx; c.r += dx; c.t += dy; c.b += dy;
    }
    mudou();
  } else if (ed.aba === 'frase') { ed.frase.cx = limitar(ed.frase.cx + dx, 0, 1); ed.frase.cy = limitar(ed.frase.cy + dy, 0, 1); pintar(); }
}

const noPalco = (e) => { const r = $('#palco').getBoundingClientRect(); return [e.clientX - r.left, e.clientY - r.top]; };
const pontoNaFoto = ([x, y], a) => [limitar((x - a.x) / a.w, 0, 1), limitar((y - a.y) / a.h, 0, 1)];

/** Leva a linha `de` pra posição `para` na tela de ordem e grava. */
function trocarLugar(de, para) {
  const l = tela.lista;
  l.splice(para, 0, ...l.splice(de, 1));
  if (arrastoOrdem) arrastoOrdem.i = para;
  $('#ordenar').innerHTML = linhasOrdem();
}
function aplicarOrdem() {
  const novas = tela.lista.flatMap((k) => (k.startsWith('g:') ? doGrupo(pastas, k.slice(2)) : [pastaDe(k)]));
  pastas = [...novas, ...pastas.filter((p) => !novas.includes(p))];
  ordem = 'meu';
  history.replaceState(tela, '');
  guardar();
}

app.addEventListener('pointerdown', (e) => {
  if (e.target.id === 'quadro') { e.target.setPointerCapture(e.pointerId); return escolherNoQuadro(e); }
  const alca = e.target.closest('.alca');
  if (alca && tela.nome === 'ordenar') {
    e.preventDefault();
    $('#ordenar').setPointerCapture(e.pointerId);
    arrastoOrdem = { i: +alca.dataset.i };
    $('#ordenar').innerHTML = linhasOrdem();
    return;
  }
  const parte = e.target.closest('[data-arrasta]');
  if (parte && ed?.tipo === 'video' && !ed.salvando) {
    e.preventDefault();
    parte.setPointerCapture(e.pointerId);
    arrastoTrecho = { tipo: parte.dataset.arrasta, x: e.clientX, a: ed.a, b: ed.b };
    return;
  }
  if (e.target.id !== 'palco' || ed?.salvando) return;
  document.activeElement?.blur();
  e.target.setPointerCapture(e.pointerId);
  const p = noPalco(e), a = area();
  if (vista() === 'traco') {
    if (dedos.size) return; // só o primeiro dedo desenha
    ed.rascunho = [pontoNaFoto(p, a)];
  }
  dedos.set(e.pointerId, p);
  if (vista() === 'corte' && dedos.size === 1) {
    const c = ed.corte, perto = 28;
    const [l, t, r, b] = [a.x + c.l * a.w, a.y + c.t * a.h, a.x + c.r * a.w, a.y + c.b * a.h];
    const dl = Math.abs(p[0] - l), dr = Math.abs(p[0] - r), dt = Math.abs(p[1] - t), db = Math.abs(p[1] - b);
    lados = { l: dl < perto && dl <= dr, r: dr < perto && dr < dl, t: dt < perto && dt <= db, b: db < perto && db < dt };
    if (!Object.values(lados).some(Boolean)) lados = null;
  } else lados = null;
  pintar();
});

app.addEventListener('pointermove', (e) => {
  if (e.target.id === 'quadro' && e.buttons) return escolherNoQuadro(e);
  if (arrastoOrdem) {
    const lis = [...$('#ordenar').children];
    const para = lis.filter((li, k) => { const r = li.getBoundingClientRect(); return k !== arrastoOrdem.i && r.top + r.height / 2 < e.clientY; }).length;
    if (para !== arrastoOrdem.i) trocarLugar(arrastoOrdem.i, para);
    return;
  }
  if (arrastoTrecho) {
    const t = arrastoTrecho;
    return moverTrecho(t.tipo, t.a, t.b, (e.clientX - t.x) / $('#tira').clientWidth * larg());
  }
  const ant = dedos.get(e.pointerId);
  if (!ant || !ed) return;
  const p = noPalco(e), a = area();
  if (vista() === 'traco') {
    const n = pontoNaFoto(p, a), u = ed.rascunho.at(-1);
    if (Math.hypot((n[0] - u[0]) * a.w, (n[1] - u[1]) * a.h) > 2) { ed.rascunho.push(n); pintar(); }
  } else if (dedos.size === 1) mover(p[0] - ant[0], p[1] - ant[1], a);
  else {
    const outro = [...dedos].find(([id]) => id !== e.pointerId)[1];
    const [ax, ay] = [ant[0] - outro[0], ant[1] - outro[1]], [bx, by] = [p[0] - outro[0], p[1] - outro[1]];
    let giro = (Math.atan2(by, bx) - Math.atan2(ay, ax)) * 180 / Math.PI;
    if (giro > 180) giro -= 360; else if (giro < -180) giro += 360;
    mover((p[0] - ant[0]) / 2, (p[1] - ant[1]) / 2, a);
    ampliar(Math.hypot(bx, by) / Math.max(1, Math.hypot(ax, ay)), giro);
  }
  dedos.set(e.pointerId, p);
});

function soltar(e) {
  if (arrastoOrdem) { arrastoOrdem = null; $('#ordenar').innerHTML = linhasOrdem(); aplicarOrdem(); return; }
  if (arrastoTrecho) { arrastoTrecho = null; if (ed) ed.parado = null; return; }
  if (!dedos.delete(e.pointerId) || !ed) return;
  lados = null;
  if (vista() !== 'traco' || !ed.rascunho) return;
  const pts = ed.rascunho;
  ed.rascunho = null;
  const xs = pts.map((p) => p[0]), ys = pts.map((p) => p[1]);
  // Um toque sem querer não vale como contorno.
  if (e.type !== 'pointercancel' && pts.length > 5 && Math.max(...xs) - Math.min(...xs) > .05 && Math.max(...ys) - Math.min(...ys) > .05) {
    ed.traco = pts;
    ed.redesenhar = false;
    refazer();
    desenhar();
  } else pintar();
}
app.addEventListener('pointerup', soltar);
app.addEventListener('pointercancel', soltar);
app.addEventListener('wheel', (e) => {
  const fontes = e.target.closest('.fontes');
  if (fontes && !e.deltaX) { e.preventDefault(); fontes.scrollLeft += e.deltaY; return; }
  if (e.target.id !== 'palco') return;
  e.preventDefault();
  const passo = e.deltaY || e.deltaX;
  if (e.shiftKey) ampliar(1, passo > 0 ? 5 : -5); else ampliar(passo > 0 ? .94 : 1.06);
}, { passive: false });

function escolherNoQuadro(e) {
  const r = e.target.getBoundingClientRect();
  const x = limitar((e.clientX - r.left) / r.width, 0, 1), y = limitar((e.clientY - r.top) / r.height, 0, 1);
  janela.cor = corDoQuadro(x, y);
  const b = e.target.firstElementChild;
  b.style.cssText = `left:${x * 100}%;top:${y * 100}%;background:${janela.cor}`;
  $('.mais-cores i').style.background = janela.cor;
  app.querySelectorAll('.paleta .cor').forEach((c) => { c.setAttribute('aria-pressed', 'false'); c.innerHTML = ''; });
}

// ---------- Abrir fotos, vídeos e GIFs ----------

const imagem = (src) => new Promise((ok, erro) => { const i = new Image(); i.onload = () => ok(i); i.onerror = erro; i.src = src; });
const emTela = (img, max = 1200) => {
  const k = Math.min(1, max / Math.max(img.naturalWidth, img.naturalHeight));
  const c = novaTela(img.naturalWidth * k, img.naturalHeight * k);
  const x = c.getContext('2d');
  x.imageSmoothingQuality = 'high';
  x.drawImage(img, 0, 0, c.width, c.height);
  return c;
};
const desenho = async (miolo) => emTela(await imagem('data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svg(miolo))));

function abrirEditor(foto, sujeito) {
  fecharEditor();
  ed = {
    tipo: 'foto', foto, sujeito, pasta: pastaParaSalvar(false).id, aba: 'recorte', modo: sujeito ? 'auto' : 'forma', traco: [], rascunho: null, redesenhar: false, cortando: false,
    forma: { tipo: 'circulo', cx: .5, cy: .5, tam: .7 }, corte: { l: 0, t: 0, r: 1, b: 1 },
    frase: { texto: '', fonte: 'Anton', cor: '#FFFFFF', cx: .5, cy: .82, tam: .13, giro: 0 }, borda: { ligada: false, px: 12, cor: '#FFFFFF' },
  };
  refazer();
  ir({ nome: 'editor' });
}

async function abrirFoto(arq) {
  const url = URL.createObjectURL(arq);
  try { abrirEditor(emTela(await imagem(url)), null); } catch { avisar('Não deu pra abrir essa foto. Tente uma em JPG ou PNG.'); } finally { URL.revokeObjectURL(url); }
}
const abrirArquivo = (arq) => (arq.type.startsWith('video/') || arq.type === 'image/gif' ? abrirAnimada(arq) : abrirFoto(arq));

// ---------- Ações ----------

function moverPara(id, i) {
  const de = pastaDe(tela.id), para = pastaDe(id);
  if (para.figs.length >= MAX) return avisar(`A pasta ${para.nome} está cheia.`);
  const [f] = de.figs.splice(i, 1);
  para.figs.push(f);
  para.animada = !!de.animada;
  janela = null;
  desenhar();
  guardar();
  avisar(`Movida para ${para.nome}`);
}

const novaPasta = (extra = {}) => {
  const grupo = tela.nome === 'grupo' ? tela.g : '';
  abrirJanela({ tipo: 'pasta', nome: '', cor: (grupo && corDoGrupo(grupo)) || corLivre(), aberta: false, grupo, novoGrupo: false, nomeGrupo: '', ...extra });
};

const acoes = {
  abrir: (id) => ir({ nome: 'pasta', id }),
  'abrir-grupo': (g) => ir({ nome: 'grupo', g }),
  voltar: () => history.back(),
  nova: () => abrirJanela({ tipo: 'foto' }),
  galeria: () => $('#arquivo').click(),
  exemplo: async (i) => { const e = EXEMPLOS[i]; abrirEditor(await desenho(e.fundo + e.sujeito), await desenho(e.sujeito)); },
  'nova-pasta': () => novaPasta(),
  'nova-pasta-salvar': () => novaPasta({ salvarEm: true }),
  'mover-nova': () => novaPasta({ mover: janela.i, grupo: pastaDe(tela.id).grupo ?? '' }),
  'editar-pasta': () => {
    const p = pastaDe(tela.id);
    abrirJanela({ tipo: 'pasta', id: p.id, nome: p.nome, cor: p.cor, aberta: !PALETA.some(([c]) => c === p.cor), grupo: p.grupo ?? '', novoGrupo: false, nomeGrupo: '' });
  },
  'cor-pasta': (c) => { janela.cor = c; desenhar(); },
  'mais-cores': () => { janela.aberta = !janela.aberta; desenhar(); },
  'salvar-pasta': () => {
    const j = janela;
    const nome = j.nome.trim() || 'Minha pasta';
    const grupo = (j.novoGrupo ? j.nomeGrupo.trim() : j.grupo) || null;
    if (j.id) Object.assign(pastaDe(j.id), { nome, cor: j.cor, grupo });
    else {
      const p = { id: 'p' + Date.now(), nome, cor: j.cor, figs: [], grupo };
      pastas.push(p);
      if (j.mover != null) { moverPara(p.id, j.mover); return; }
      if (j.salvarEm) ed.pasta = p.id;
    }
    janela = null;
    desenhar();
    guardar();
  },
  fechar: () => { janela = null; pararSom(); desenhar(); },
  ver: (i) => { const f = pastaDe(tela.id).figs[+i]; abrirJanela({ tipo: 'figurinha', i: +i }); if (f.som) tocarSom(f.som); },
  ouvir: () => tocarSom(pastaDe(tela.id).figs[janela.i].som),
  mover: () => { pararSom(); abrirJanela({ tipo: 'mover', i: janela.i }); },
  'mover-para': (id) => moverPara(id, janela.i),
  apagar: () => { pararSom(); abrirJanela({ tipo: 'confirmar', i: janela.i, titulo: 'Apagar figurinha?', texto: 'Ela sai desta pasta e não dá pra desfazer.', sim: 'Apagar', acao: 'apagar-sim' }); },
  'apagar-sim': () => { pastaDe(tela.id).figs.splice(janela.i, 1); janela = null; desenhar(); guardar(); avisar('Figurinha apagada'); },
  whatsapp: () => abrirJanela({ tipo: 'whatsapp' }),
  ordem: () => abrirJanela({ tipo: 'ordem' }),
  'usar-ordem': (v) => { ordem = v; busca = busca.trim(); janela = null; desenhar(); $('.rola').scrollTop = 0; guardar(); },
  'mudar-ordem': () => ir({ nome: 'ordenar', lista: entradas(pastas, 'meu').map(chave) }),
  'limpar-busca': () => { busca = ''; desenhar(); $('#busca')?.focus(); },
  'menu-grupo': () => abrirJanela({ tipo: 'menu-grupo' }),
  'renomear-grupo': () => abrirJanela({ tipo: 'renomear', nome: tela.g }),
  'salvar-grupo': () => {
    const novo = janela.nome.trim();
    if (!novo) return avisar('Escreva o nome do grupo');
    pastas.forEach((p) => { if (p.grupo === tela.g) p.grupo = novo; });
    tela = { nome: 'grupo', g: novo };
    history.replaceState(tela, '');
    janela = null;
    desenhar();
    guardar();
  },
  'desfazer-grupo': () => abrirJanela({ tipo: 'confirmar', titulo: `Desfazer o grupo ${tela.g}?`, texto: 'Desfazer só separa as pastas. Nenhuma figurinha é apagada.', sim: 'Desfazer', acao: 'desfazer-sim' }),
  'desfazer-sim': () => { pastas.forEach((p) => { if (p.grupo === tela.g) p.grupo = null; }); guardar(); ir({ nome: 'inicio' }, true); },
  previa: () => abrirJanela({ tipo: 'previa', url: pronta().toDataURL() }),
  'escolher-pasta': () => abrirJanela({ tipo: 'salvar-em' }),
  'usar-pasta': (id) => { ed.pasta = id; janela = null; desenhar(); },
  aba: (v) => { if (ed.salvando) return; ed.aba = v; ed.cortando = false; if (ed.traco?.length > 2) ed.redesenhar = false; desenhar(); },
  modo: (v) => { ed.modo = v; ed.cortando = false; ed.redesenhar = false; refazer(); desenhar(); },
  redesenhar: () => { ed.redesenhar = true; desenhar(); },
  forma: (v) => { ed.forma.tipo = v; refazer(); desenhar(); },
  cortar: () => { ed.cortando = true; desenhar(); },
  inteira: () => { ed.corte = { l: 0, t: 0, r: 1, b: 1 }; refazer(); desenhar(); },
  'corte-pronto': () => { ed.cortando = false; refazer(); desenhar(); },
  fonte: (v) => { ed.frase.fonte = v; desenhar(); },
  'cor-frase': (v) => { ed.frase.cor = v; desenhar(); },
  'tirar-frase': () => { ed.frase.texto = ''; desenhar(); $('#frase').focus(); },
  borda: () => { ed.borda.ligada = !ed.borda.ligada; refazer(); desenhar(); },
  'cor-borda': (v) => { ed.borda.cor = v; refazer(); desenhar(); },
  enquadre: (v) => { ed.enq.cheio = v === 'cheio'; desenhar(); },
  'com-som': () => { ed.comSom = !ed.comSom; ed.fonte.som(ed.comSom); desenhar(); },
  'salvar-animada': () => { if (!ed.salvando) salvarAnimada(); },
  salvar: () => {
    if (desenhando()) { ed.aba = 'recorte'; desenhar(); return avisar('Contorne a foto antes de salvar'); }
    const p = pastaDe(ed.pasta);
    if (p.figs.length >= MAX) return avisar(`A pasta já tem ${MAX} figurinhas. Escolha outra.`);
    refazer();
    p.figs.push({ img: emArquivo(pronta()) });
    p.animada = false;
    fecharEditor();
    ir({ nome: 'pasta', id: p.id }, true);
    guardar();
    avisar('Figurinha salva!');
  },
};
function abrirJanela(j) {
  janela = j;
  desenhar();
  if (j.tipo === 'pasta' || j.tipo === 'renomear') $('#nome').focus();
}

app.addEventListener('click', (e) => {
  const alvo = e.target.closest('[data-a]');
  if (alvo && acoes[alvo.dataset.a]) acoes[alvo.dataset.a](alvo.dataset.v);
});
let pausaJanela;
app.addEventListener('input', (e) => {
  const { id, value } = e.target;
  if (id === 'nome') janela.nome = value;
  if (id === 'nome-grupo') janela.nomeGrupo = value;
  if (id === 'busca') {
    busca = value;
    $('.pastas').innerHTML = listaInicio();
    $('.pastas').scrollTop = 0;
    $('[data-a=limpar-busca]').hidden = !value;
  }
  if (id === 'frase') { ed.frase.texto = value; $('[data-a=tirar-frase]').hidden = !value; pintar(); }
  if (id === 'tamanho') { ed.forma.tam = value / 100; mudou(); }
  if (id === 'espessura') { ed.borda.px = +value; mudou(); }
  if (id === 'janela') {
    const d = ed.b - ed.a;
    ed.w0 = +value; ed.a = ed.w0; ed.b = Math.min(ed.w0 + d, ed.w0 + larg()); ed.parado = ed.a;
    posicionar();
    clearTimeout(pausaJanela);
    pausaJanela = setTimeout(() => { if (ed) { ed.parado = null; miniaturas(); } }, 250);
  }
});
app.addEventListener('change', (e) => {
  const { id, value } = e.target;
  if (id === 'arquivo' && e.target.files[0]) abrirArquivo(e.target.files[0]);
  if (id === 'grupo') {
    janela.novoGrupo = value === '+';
    if (!janela.novoGrupo) { janela.grupo = value; if (value) janela.cor = corDoGrupo(value) ?? janela.cor; }
    desenhar();
    if (janela.novoGrupo) $('#nome-grupo').focus();
  }
});
addEventListener('keydown', (e) => {
  if (e.key === 'Escape' && janela) acoes.fechar();
  if (e.key === 'Enter' && (e.target.id === 'nome' || e.target.id === 'nome-grupo')) acoes[janela.tipo === 'renomear' ? 'salvar-grupo' : 'salvar-pasta']();
  const alca = e.target.closest?.('.alca');
  if (alca && (e.key === 'ArrowUp' || e.key === 'ArrowDown')) {
    e.preventDefault();
    const i = +alca.dataset.i, para = limitar(i + (e.key === 'ArrowUp' ? -1 : 1), 0, tela.lista.length - 1);
    if (para !== i) { trocarLugar(i, para); aplicarOrdem(); }
    $(`.alca[data-i="${para}"]`).focus();
  }
  const ponta = e.target.closest?.('.ponta');
  if (ponta && ed?.tipo === 'video') {
    const d = { ArrowLeft: -.1, ArrowRight: .1 }[e.key];
    if (d) { e.preventDefault(); moverTrecho(ponta.dataset.arrasta, ed.a, ed.b, d); ed.parado = null; }
  }
});

// ---------- Começo ----------

const MODELOS = [
  { borda: { ligada: true, px: 12, cor: '#FFFFFF' }, fonte: 'Comic', cor: '#FF7EB6', tam: .14, cy: .87, giro: -6 },
  { borda: { ligada: true, px: 12, cor: '#FFFFFF' }, fonte: 'Anton', cor: '#FFFFFF', tam: .15, cy: .88, giro: 0 },
  { borda: { ligada: true, px: 12, cor: '#FFFFFF' }, fonte: 'Anton', cor: '#FFE14D', tam: .15, cy: .88, giro: -3 },
];
const MEMES = ['SEXTOU', 'NEM AÍ', 'SEGUNDA DE NOVO'];

async function figurinhaDeExemplo(i, texto, borda) {
  const e = EXEMPLOS[i], m = MODELOS[i];
  const c = montar(await desenho(e.sujeito), borda ?? m.borda);
  desenharFrase(c.getContext('2d'), LADO, { texto: texto ?? e.frase, cx: .5, ...m });
  return c;
}

/** Os desenhos de exemplo balançando: assim a pasta de animadas já começa com alguma coisa. */
async function animadaDeExemplo(c, jeito) {
  const n = 16, telas = [];
  for (let k = 0; k < n; k++) {
    const t = k / n * Math.PI * 2, q = novaTela(LADO), x = q.getContext('2d');
    x.translate(LADO / 2, LADO / 2);
    if (jeito === 0) x.rotate(Math.sin(t) * .14);
    if (jeito === 1) x.translate(0, -Math.abs(Math.sin(t)) * 34);
    if (jeito === 2) x.scale(1 + Math.sin(t) * .06, 1 - Math.sin(t) * .04);
    x.drawImage(c, -LADO / 2 * .92, -LADO / 2 * .92, LADO * .92, LADO * .92);
    telas.push(q);
  }
  return urlDoSom(new Blob([await animar(telas, 70, 70)], { type: 'image/webp' }));
}

/** Um "boing" feito na hora, pra mostrar figurinha com som. */
function boing() {
  const taxa = 16000, n = taxa * .7, d = new Float32Array(n);
  let fase = 0;
  for (let i = 0; i < n; i++) {
    const t = i / taxa;
    fase += 2 * Math.PI * (180 + 260 * Math.exp(-t * 7) * (1 + .3 * Math.sin(t * 60))) / taxa;
    d[i] = Math.sin(fase) * Math.exp(-t * 4.5) * Math.min(1, i / 80) * .7;
  }
  return urlDoSom(wav(d, taxa));
}

async function pastasDeExemplo() {
  const fotos = [], memes = [];
  for (const i of [0, 1, 2]) fotos.push(await figurinhaDeExemplo(i));
  for (const i of [0, 1, 2]) memes.push(await figurinhaDeExemplo(i, MEMES[i], { ligada: true, px: 14, cor: '#000000' }));
  const lista = [
    { id: 'p1', nome: 'Minhas figurinhas', cor: PALETA[0][0], figs: fotos.map((c) => ({ img: emArquivo(c) })), animada: false, grupo: null },
  ];
  if (geraWebp) {
    const figs = [];
    for (const [i, c] of fotos.entries()) figs.push({ img: await animadaDeExemplo(c, i) });
    figs[0].som = await boing();
    lista.push({ id: 'p2', nome: 'Dancinhas', cor: PALETA[2][0], figs, animada: true, grupo: null });
  }
  lista.push(
    { id: 'p3', nome: 'Memes', cor: PALETA[1][0], figs: memes.slice(0, 2).map((c) => ({ img: emArquivo(c) })), animada: false, grupo: 'Memes' },
    { id: 'p4', nome: 'Memes 2', cor: PALETA[1][0], figs: [{ img: emArquivo(memes[2]) }], animada: false, grupo: 'Memes' },
  );
  return lista;
}

async function comecar() {
  history.replaceState({ nome: 'inicio' }, '');
  app.innerHTML = '<div class="abertura papel"><img src="abertura.webp" alt=""><h1 class="titulo">Figurinhas</h1></div>';
  const inicio = Date.now();
  // As fontes precisam estar prontas antes de desenhar frase no canvas.
  await Promise.all(FONTES.map((f) => document.fonts.load(`${f === 'Bricolage' ? 800 : 400} 40px "${f}"`).catch(() => {})));
  pastas = (await carregar()) ?? await pastasDeExemplo();
  const mostrar = () => { if (!$('.abertura')) return; desenhar(); };
  $('.abertura').addEventListener('click', mostrar);
  setTimeout(mostrar, Math.max(0, 1300 - (Date.now() - inicio)));
  tocar();
}
comecar();
