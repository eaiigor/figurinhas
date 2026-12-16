import { EXEMPLOS, svg } from './exemplos.js';
import {
  LADO, limitar, novaTela, formaNaFoto, recortar, cortar, montar, contraste, desenharFrase, emArquivo, corDoQuadro, lugarNoQuadro,
} from './figurinha.js';

const app = document.getElementById('app');
const $ = (s) => app.querySelector(s);
const esc = (s) => s.replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));

const ICONES = {
  voltar: 'M15 5l-7 7 7 7', mais: 'M12 5v14M5 12h14', check: 'M5 12.5l4.5 4.5L19 7.5', fechar: 'M6 6l12 12M18 6L6 18', baixo: 'M6 9l6 6 6-6',
  galeria: 'M6 4h12a3 3 0 0 1 3 3v10a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3V7a3 3 0 0 1 3-3zM9 8a2 2 0 1 1 0 4a2 2 0 1 1 0-4zM21 16l-5-5-9 9',
  pasta: 'M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2zM12 10v6M9 13h6', lapis: 'M4 20h4L19 9l-4-4L4 16z',
  varinha: 'M4 20L15 9M17 3v4M15 5h4M20 10v3M18.5 11.5h3M9 3v3M7.5 4.5h3', laco: 'M15 3l4 4-8 8H7v-4zM3 20c2.5-1.5 4.5-1.5 7 0s4.5 1.5 7 0',
  formas: 'M8.5 3.5a5 5 0 1 1 0 10a5 5 0 1 1 0-10zM12 12h8v8h-8z', moldura: 'M4 4h16v16H4zM4 16l5-5 4 4 2-2 5 5', cortar: 'M7 2v15h15M2 7h15v15',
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
const CHAVE = 'figurinhas-demo';

// ---------- Pastas (ficam só neste navegador) ----------

let pastas = [];
let tela = { nome: 'inicio' };
let janela = null;
let ed = null;

function guardar() {
  try { localStorage.setItem(CHAVE, JSON.stringify(pastas)); } catch { avisar('O navegador ficou sem espaço: ao fechar a página, as últimas figurinhas somem.'); }
}
function carregar() {
  try { const p = JSON.parse(localStorage.getItem(CHAVE)); if (Array.isArray(p) && p.length) return p; } catch { /* começa do zero */ }
  return null;
}
const pastaDe = (id) => pastas.find((p) => p.id === id);
const plural = (n, s) => `${n} ${s}${n === 1 ? '' : 's'}`;
const faltam = (p) => { const n = MIN - p.figs.length; return n > 0 ? (n === 1 ? 'Falta 1' : `Faltam ${n}`) : null; };

// ---------- Navegação ----------

function ir(nova, trocar = false) {
  tela = nova;
  history[trocar ? 'replaceState' : 'pushState'](nova, '');
  janela = null;
  desenhar();
}
addEventListener('popstate', (e) => {
  tela = e.state ?? { nome: 'inicio' };
  if ((tela.nome === 'editor' && !ed) || (tela.nome === 'pasta' && !pastaDe(tela.id))) tela = { nome: 'inicio' };
  if (tela.nome !== 'editor') ed = null;
  janela = null;
  desenhar();
});

let relogio;
function avisar(texto) {
  $('.aviso')?.remove();
  app.insertAdjacentHTML('beforeend', `<div class="aviso" role="status">${esc(texto)}</div>`);
  clearTimeout(relogio);
  relogio = setTimeout(() => $('.aviso')?.remove(), 3200);
}

// ---------- Telas ----------

const LUGARES = [[40, 24, -8], [56, 14, 6], [72, 26, -4], [87, 18, 9]];
const GIROS = [-3, 2, -1.5, 3, -2, 1.5];

function telaInicio() {
  return `<section class="tela papel"><header class="topo"><h1 class="titulo">Figurinhas</h1><p>${plural(pastas.length, 'pasta')}</p></header>
    <div class="rola pastas">${pastas.map((p) => `
      <button class="pasta" style="--cor:${p.cor};--sobre:${contraste(p.cor)}" data-a="abrir" data-v="${p.id}" aria-label="Abrir pasta ${esc(p.nome)}">
        <span class="fundo"></span><span class="aba"></span>
        ${p.figs.slice(0, 4).map((f, i) => `<img src="${f}" alt="" style="left:${LUGARES[i][0]}%;top:${LUGARES[i][1]}px;rotate:${LUGARES[i][2]}deg">`).join('')}
        <span class="bolso"><span class="selo">${faltam(p) ? faltam(p) + ' pra mandar' : 'Pronta pra mandar'}</span><b>${esc(p.nome)}</b><span>${plural(p.figs.length, 'figurinha')}</span></span>
      </button>`).join('')}</div>
    <footer class="rodape"><button class="secundario" style="width:auto;height:54px" data-a="nova-pasta">${ic('pasta')}Nova pasta</button>
      <button class="principal" data-a="nova">${ic('mais')}Nova figurinha</button></footer></section>`;
}

function telaPasta() {
  const p = pastaDe(tela.id);
  return `<section class="tela papel"><header class="capa" style="--cor:${p.cor};--sobre:${contraste(p.cor)}">
      <div><button class="icone" data-a="voltar" aria-label="Voltar para as pastas">${ic('voltar')}</button><button class="icone" data-a="editar-pasta" aria-label="Editar nome e cor">${ic('lapis')}</button></div>
      <h1 class="titulo">${esc(p.nome)}</h1><p>${p.figs.length} de ${MAX} figurinhas</p></header>
    <div class="rola"><div class="figurinhas">${p.figs.map((f, i) => `<button data-a="ver" data-v="${i}" aria-label="Abrir figurinha ${i + 1}"><img src="${f}" alt="" style="rotate:${GIROS[i % 6]}deg"></button>`).join('')}</div>
      <p class="dica">${p.figs.length ? 'Toque numa figurinha para baixar ou apagar' : 'Nenhuma figurinha ainda. Toque em Nova figurinha pra começar.'}</p></div>
    <footer class="rodape empilha"><button class="secundario" data-a="whatsapp" ${faltam(p) ? 'disabled' : ''}>${faltam(p) ? faltam(p) + ' pra mandar ao WhatsApp' : 'Adicionar ao WhatsApp'}</button>
      <button class="principal" data-a="nova">${ic('mais')}Nova figurinha</button></footer></section>`;
}

function telaEditor() {
  const p = pastaDe(ed.pasta);
  return `<section class="tela editor"><header class="cabeca"><button class="icone" data-a="voltar" aria-label="Voltar">${ic('voltar')}</button><h1>Nova figurinha</h1>
      <button class="mini papel" data-a="previa" aria-label="Ver figurinha"><canvas width="96" height="96"></canvas></button></header>
    <div class="foto papel"><canvas id="palco" aria-label="Foto da figurinha"></canvas><div class="aviso-foto" hidden>Contorne com o dedo ou o mouse o que vai virar figurinha.</div></div>
    <div class="abas" role="tablist">${[['recorte', 'Recorte'], ['frase', 'Frase'], ['borda', 'Borda']].map(([id, n]) => `<button role="tab" aria-selected="${ed.aba === id}" data-a="aba" data-v="${id}">${n}</button>`).join('')}</div>
    <div class="painel">${painel()}</div>
    <footer class="salvar"><button class="salvar-em" data-a="escolher-pasta"><i style="background:${p.cor}"></i><span>Salvar em</span><b>${esc(p.nome)}</b>${ic('baixo')}</button>
      <button class="principal" data-a="salvar">Salvar figurinha</button></footer></section>`;
}

function painel() {
  if (ed.aba === 'frase') return `
    <div class="campo"><textarea id="frase" rows="1" maxlength="60" placeholder="Escreva a frase" aria-label="Frase">${esc(ed.frase.texto)}</textarea><button class="icone" data-a="tirar-frase" aria-label="Tirar frase" ${ed.frase.texto ? '' : 'hidden'}>${ic('fechar')}</button></div>
    <div class="fontes">${FONTES.map((f) => `<button class="opcao" aria-pressed="${ed.frase.fonte === f}" data-a="fonte" data-v="${f}" aria-label="Fonte ${f}"><b style="font-family:'${f}'">Aa</b><small>${f}</small></button>`).join('')}</div>
    <div class="cores">${CORES_FRASE.map(([c, n]) => bolinha(c, n, ed.frase.cor, 'cor-frase')).join('')}</div>
    <p>Arraste a frase na foto. Dois dedos ou a roda do mouse mudam o tamanho.</p>`;
  if (ed.aba === 'borda') return `
    <div class="entre"><span id="r-borda">Borda em volta</span><button class="chave" role="switch" aria-checked="${ed.borda.ligada}" aria-labelledby="r-borda" data-a="borda"></button></div>
    ${ed.borda.ligada ? `<div class="linha">${[['#FFFFFF', 'Branca'], ['#000000', 'Preta']].map(([c, n]) => `<button class="opcao" aria-pressed="${ed.borda.cor === c}" data-a="cor-borda" data-v="${c}"><span class="bola" style="background:${c}"></span>${n}</button>`).join('')}</div>
    <label class="deslizar">Espessura<input type="range" id="espessura" min="4" max="24" value="${ed.borda.px}"></label>` : ''}`;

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

// ---------- Janelas ----------

const miniaturas = EXEMPLOS.map((e) => 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svg(e.fundo + e.sujeito, 300)));

function telaJanela() {
  const j = janela;
  const moldura = (titulo, corpo) => `<div class="veu" data-a="fechar"><div class="janela" role="dialog" aria-modal="true" aria-label="${titulo}" data-a=""><h2>${titulo}</h2>${corpo}</div></div>`;
  const cancelar = '<button class="secundario" data-a="fechar">Cancelar</button>';
  if (j.tipo === 'foto') return moldura('Nova figurinha', `
    <button class="principal" data-a="galeria">${ic('galeria')}Escolher uma foto</button><input type="file" id="arquivo" accept="image/*" hidden>
    <p>Ou teste com um destes desenhos:</p>
    <div class="exemplos">${EXEMPLOS.map((e, i) => `<button data-a="exemplo" data-v="${i}"><img src="${miniaturas[i]}" alt="">${e.nome}</button>`).join('')}</div>${cancelar}`);
  if (j.tipo === 'pasta') {
    const livre = !PALETA.some(([c]) => c === j.cor);
    const l = lugarNoQuadro(j.cor);
    return moldura(j.id ? 'Editar pasta' : 'Nova pasta', `
      <div class="campo"><input id="nome" maxlength="40" placeholder="Nome da pasta" aria-label="Nome da pasta" value="${esc(j.nome)}" autocomplete="off"></div>
      <div class="paleta">${PALETA.map(([c, n]) => bolinha(c, n, j.cor, 'cor-pasta')).join('')}</div>
      <button class="mais-cores" data-a="mais-cores" aria-expanded="${j.aberta}"><i style="background:${livre ? j.cor : 'conic-gradient(#FF5A5A,#FFD84D,#6EE07A,#5AC8FF,#8A7BFF,#FF6FD8,#FF5A5A)'}"></i><span>Mais cores</span>${ic('baixo')}</button>
      ${j.aberta ? `<div class="quadro" id="quadro" aria-label="Quadro de cores: toque na cor que quiser"><i style="left:${l.x * 100}%;top:${l.y * 100}%;background:${j.cor}"></i></div>` : ''}
      <div class="linha">${cancelar}<button class="principal" data-a="salvar-pasta">${j.id ? 'Salvar' : 'Criar pasta'}</button></div>`);
  }
  if (j.tipo === 'figurinha') {
    const f = pastaDe(tela.id).figs[j.i];
    return moldura('Figurinha', `<img class="grande papel" src="${f}" alt="Figurinha ${j.i + 1}">
      <a class="principal" style="text-decoration:none" href="${f}" download="figurinha.${f.startsWith('data:image/webp') ? 'webp' : 'png'}">Baixar</a>
      <div class="linha"><button class="secundario" data-a="apagar">Apagar</button><button class="secundario" data-a="fechar">Fechar</button></div>`);
  }
  if (j.tipo === 'previa') return moldura('Assim vai ficar', `<img class="grande papel" src="${j.url}" alt="Prévia da figurinha"><button class="secundario" data-a="fechar">Fechar</button>`);
  if (j.tipo === 'whatsapp') return moldura('Isso é com o Android', '<p>No app, este botão adiciona a pasta inteira no WhatsApp. O navegador não tem permissão pra isso, então aqui dá pra baixar cada figurinha.</p><button class="principal" data-a="fechar">Entendi</button>');
  return moldura('Salvar em', `<div class="lista">${pastas.map((p) => `<button class="opcao" aria-pressed="${p.id === ed.pasta}" data-a="usar-pasta" data-v="${p.id}"><i style="background:${p.cor}"></i>${esc(p.nome)}</button>`).join('')}</div>${cancelar}`);
}

let antes = null;
function desenhar() {
  const rolagem = $('.painel, .rola')?.scrollTop ?? 0;
  const fontes = $('.fontes')?.scrollLeft ?? 0;
  const foco = app.contains(document.activeElement) ? document.activeElement.dataset : null;
  const [a, v] = [foco?.a, foco?.v];
  const chave = tela.nome + (ed?.aba ?? '');
  app.innerHTML = { inicio: telaInicio, pasta: telaPasta, editor: telaEditor }[tela.nome]() + (janela ? telaJanela() : '');
  if (chave === antes) {
    const r = $('.painel, .rola'); if (r) r.scrollTop = rolagem;
    const f = $('.fontes'); if (f) f.scrollLeft = fontes;
  }
  antes = chave;
  if (janela) $('.tela').inert = true;
  // Redesenhar troca os botões; devolve o foco pra quem usa teclado.
  if (a) [...app.querySelectorAll(`[data-a="${a}"]`)].find((b) => b.dataset.v === v)?.focus({ preventScroll: true });
  if (janela && !$('.janela').contains(document.activeElement)) $('.janela button, .janela a')?.focus({ preventScroll: true, focusVisible: false });
  if (tela.nome === 'editor') { olho.disconnect(); olho.observe($('.foto')); pintar(); }
}

// ---------- Editor ----------

const inteira = () => ed.corte.l <= 0 && ed.corte.t <= 0 && ed.corte.r >= 1 && ed.corte.b >= 1;
const desenhando = () => ed.modo === 'manual' && (ed.redesenhar || ed.traco.length < 3);
/** O que a área da foto mostra: a figurinha pronta, ou a foto sendo recortada. */
function vista() {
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
  const [fw, fh] = v === 'pronta' ? [1, 1] : [ed.foto.width, ed.foto.height];
  const k = Math.min((r.width - 2 * folga) / fw, (r.height - 2 * folga) / fh);
  return { x: (r.width - fw * k) / 2, y: (r.height - fh * k) / 2, w: fw * k, h: fh * k, W: r.width, H: r.height };
}

function pintar() {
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

// ---------- Gestos na foto ----------

const dedos = new Map();
let lados = null;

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
  if (v === 'forma') { ed.forma.cx = limitar(ed.forma.cx + dx, 0, 1); ed.forma.cy = limitar(ed.forma.cy + dy, 0, 1); mudou(); }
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

app.addEventListener('pointerdown', (e) => {
  if (e.target.id === 'quadro') { e.target.setPointerCapture(e.pointerId); return escolherNoQuadro(e); }
  if (e.target.id !== 'palco') return;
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

// ---------- Abrir fotos ----------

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
  const atual = tela.nome === 'pasta' ? pastaDe(tela.id) : pastas[0];
  ed = {
    foto, sujeito, pasta: atual.id, aba: 'recorte', modo: sujeito ? 'auto' : 'forma', traco: [], rascunho: null, redesenhar: false, cortando: false,
    forma: { tipo: 'circulo', cx: .5, cy: .5, tam: .7 }, corte: { l: 0, t: 0, r: 1, b: 1 },
    frase: { texto: '', fonte: 'Anton', cor: '#FFFFFF', cx: .5, cy: .82, tam: .13, giro: 0 }, borda: { ligada: false, px: 12, cor: '#FFFFFF' },
  };
  refazer();
  ir({ nome: 'editor' });
}

async function abrirArquivo(arq) {
  const url = URL.createObjectURL(arq);
  try { abrirEditor(emTela(await imagem(url)), null); } catch { avisar('Não deu pra abrir essa foto. Tente uma em JPG ou PNG.'); } finally { URL.revokeObjectURL(url); }
}

// ---------- Ações ----------

const acoes = {
  abrir: (id) => ir({ nome: 'pasta', id }),
  voltar: () => history.back(),
  nova: () => abrirJanela({ tipo: 'foto' }),
  galeria: () => $('#arquivo').click(),
  exemplo: async (i) => { const e = EXEMPLOS[i]; abrirEditor(await desenho(e.fundo + e.sujeito), await desenho(e.sujeito)); },
  'nova-pasta': () => abrirJanela({ tipo: 'pasta', nome: '', cor: (PALETA.find(([c]) => !pastas.some((p) => p.cor === c)) ?? PALETA[0])[0], aberta: false }),
  'editar-pasta': () => { const p = pastaDe(tela.id); abrirJanela({ tipo: 'pasta', id: p.id, nome: p.nome, cor: p.cor, aberta: !PALETA.some(([c]) => c === p.cor) }); },
  'cor-pasta': (c) => { janela.cor = c; desenhar(); },
  'mais-cores': () => { janela.aberta = !janela.aberta; desenhar(); },
  'salvar-pasta': () => {
    const nome = janela.nome.trim() || 'Minha pasta';
    if (janela.id) Object.assign(pastaDe(janela.id), { nome, cor: janela.cor });
    else pastas.push({ id: 'p' + Date.now(), nome, cor: janela.cor, figs: [] });
    janela = null;
    desenhar();
    guardar();
  },
  fechar: () => { janela = null; desenhar(); },
  ver: (i) => abrirJanela({ tipo: 'figurinha', i: +i }),
  apagar: () => { pastaDe(tela.id).figs.splice(janela.i, 1); janela = null; desenhar(); guardar(); avisar('Figurinha apagada'); },
  whatsapp: () => abrirJanela({ tipo: 'whatsapp' }),
  previa: () => abrirJanela({ tipo: 'previa', url: pronta().toDataURL() }),
  'escolher-pasta': () => abrirJanela({ tipo: 'salvar-em' }),
  'usar-pasta': (id) => { ed.pasta = id; janela = null; desenhar(); },
  aba: (v) => { ed.aba = v; ed.cortando = false; if (ed.traco.length > 2) ed.redesenhar = false; desenhar(); },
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
  salvar: () => {
    if (desenhando()) { ed.aba = 'recorte'; desenhar(); return avisar('Contorne a foto antes de salvar'); }
    const p = pastaDe(ed.pasta);
    if (p.figs.length >= MAX) return avisar(`A pasta já tem ${MAX} figurinhas. Escolha outra.`);
    refazer();
    p.figs.push(emArquivo(pronta()));
    ed = null;
    ir({ nome: 'pasta', id: p.id }, true);
    guardar();
    avisar('Figurinha salva!');
  },
};
function abrirJanela(j) { janela = j; desenhar(); if (j.tipo === 'pasta') $('#nome').focus(); }

app.addEventListener('click', (e) => {
  const alvo = e.target.closest('[data-a]');
  if (alvo && acoes[alvo.dataset.a]) acoes[alvo.dataset.a](alvo.dataset.v);
});
app.addEventListener('input', (e) => {
  const { id, value } = e.target;
  if (id === 'nome') janela.nome = value;
  if (id === 'frase') { ed.frase.texto = value; $('[data-a=tirar-frase]').hidden = !value; pintar(); }
  if (id === 'tamanho') { ed.forma.tam = value / 100; mudou(); }
  if (id === 'espessura') { ed.borda.px = +value; mudou(); }
});
app.addEventListener('change', (e) => { if (e.target.id === 'arquivo' && e.target.files[0]) abrirArquivo(e.target.files[0]); });
addEventListener('keydown', (e) => {
  if (e.key === 'Escape' && janela) acoes.fechar();
  if (e.key === 'Enter' && e.target.id === 'nome') acoes['salvar-pasta']();
});

// ---------- Começo ----------

async function comecar() {
  history.replaceState({ nome: 'inicio' }, '');
  app.innerHTML = '<div class="abertura papel"><img src="abertura.webp" alt=""><h1 class="titulo">Figurinhas</h1></div>';
  const inicio = Date.now();
  // As fontes precisam estar prontas antes de desenhar frase no canvas.
  await Promise.all(FONTES.map((f) => document.fonts.load(`${f === 'Bricolage' ? 800 : 400} 40px "${f}"`).catch(() => {})));
  pastas = carregar();
  if (!pastas) {
    const modelos = [
      { borda: { ligada: true, px: 12, cor: '#FFFFFF' }, fonte: 'Anton', cor: '#FFFFFF', tam: .15, cy: .86, giro: -4 },
      { borda: { ligada: true, px: 10, cor: '#FFFFFF' }, fonte: 'Pacifico', cor: '#FF7EB6', tam: .13, cy: .88, giro: 5 },
      { borda: { ligada: true, px: 10, cor: '#000000' }, fonte: 'Bangers', cor: '#FFE14D', tam: .13, cy: .88, giro: -3 },
    ];
    const figs = [];
    for (const [i, e] of EXEMPLOS.entries()) {
      const m = modelos[i];
      const c = montar(await desenho(e.sujeito), m.borda);
      desenharFrase(c.getContext('2d'), LADO, { texto: e.frase, cx: .5, ...m });
      figs.push(emArquivo(c));
    }
    pastas = [{ id: 'p1', nome: 'Minhas figurinhas', cor: PALETA[0][0], figs }];
  }
  const mostrar = () => { if (!$('.abertura')) return; desenhar(); };
  $('.abertura').addEventListener('click', mostrar);
  setTimeout(mostrar, Math.max(0, 1300 - (Date.now() - inicio)));
}
comecar();
