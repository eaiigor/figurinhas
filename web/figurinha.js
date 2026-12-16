// O desenho da figurinha: as mesmas contas do app de Android
// (StickerGeometry, StickerRenderer, Shapes, StickerText e Crop), em canvas.

export const LADO = 512;
const MARGEM = 16;

export const limitar = (v, min, max) => Math.min(max, Math.max(min, v));

export function novaTela(w, h = w) {
  const c = document.createElement('canvas');
  c.width = Math.max(1, Math.round(w));
  c.height = Math.max(1, Math.round(h));
  return c;
}

/** Contorno da forma dentro do quadrado que começa em (x, y). */
export function caminhoForma(tipo, x, y, lado) {
  const p = new Path2D();
  const X = (v) => x + v * lado;
  const Y = (v) => y + v * lado;
  if (tipo === 'circulo') p.arc(X(.5), Y(.5), lado / 2, 0, Math.PI * 2);
  else if (tipo === 'quadrado') p.rect(x, y, lado, lado);
  else if (tipo === 'coracao') {
    p.moveTo(X(.5), Y(.25));
    for (const c of [
      [.5, .10, .35, 0, .22, .02], [.06, .05, 0, .24, .04, .40], [.10, .58, .35, .78, .5, .95],
      [.65, .78, .90, .58, .96, .40], [1, .24, .94, .05, .78, .02], [.65, 0, .5, .10, .5, .25],
    ]) p.bezierCurveTo(X(c[0]), Y(c[1]), X(c[2]), Y(c[3]), X(c[4]), Y(c[5]));
    p.closePath();
  } else {
    for (let i = 0; i < 10; i++) {
      const r = (lado / 2) * (i % 2 ? .45 : 1);
      const a = (-90 + i * 36) * Math.PI / 180;
      p.lineTo(X(.5) + Math.cos(a) * r, Y(.5) + Math.sin(a) * r);
    }
    p.closePath();
  }
  return p;
}

/** A forma em cima de uma foto de w×h: centro em 0..1 e lado como fração do lado menor. */
export function formaNaFoto(forma, w, h, x = 0, y = 0) {
  const lado = forma.tam * Math.min(w, h);
  return caminhoForma(forma.tipo, x + forma.cx * w - lado / 2, y + forma.cy * h - lado / 2, lado);
}

/** Foto recortada por um contorno. */
export function recortar(foto, caminho) {
  const c = novaTela(foto.width, foto.height);
  const x = c.getContext('2d');
  x.fill(caminho);
  x.globalCompositeOperation = 'source-in';
  x.drawImage(foto, 0, 0);
  return c;
}

export function cortar(foto, corte) {
  const w = (corte.r - corte.l) * foto.width;
  const h = (corte.b - corte.t) * foto.height;
  const c = novaTela(w, h);
  c.getContext('2d').drawImage(foto, corte.l * foto.width, corte.t * foto.height, w, h, 0, 0, c.width, c.height);
  return c;
}

/** Caixa dos pixels visíveis. */
function caixaVisivel(c) {
  const { width: w, height: h } = c;
  const d = c.getContext('2d').getImageData(0, 0, w, h).data;
  let l = w, t = h, r = -1, b = -1;
  for (let y = 0, i = 3; y < h; y++) for (let x = 0; x < w; x++, i += 4) if (d[i]) {
    if (x < l) l = x;
    if (x > r) r = x;
    if (y < t) t = y;
    b = y;
  }
  return r < 0 ? { x: 0, y: 0, w, h } : { x: l, y: t, w: r - l + 1, h: b - t + 1 };
}

/** Monta a figurinha de 512×512: centraliza, encaixa e põe a borda seguindo o recorte. */
export function montar(conteudo, borda, quinaReta = false) {
  const v = caixaVisivel(conteudo);
  const livre = LADO - 2 * (MARGEM + (borda.ligada ? borda.px : 0));
  const k = Math.min(livre / v.w, livre / v.h);
  const w = v.w * k, h = v.h * k;
  const camada = novaTela(LADO);
  const cx = camada.getContext('2d');
  cx.imageSmoothingQuality = 'high';
  cx.drawImage(conteudo, v.x, v.y, v.w, v.h, (LADO - w) / 2, (LADO - h) / 2, w, h);

  const saida = novaTela(LADO);
  const x = saida.getContext('2d');
  if (borda.ligada) {
    const sombra = novaTela(LADO);
    const s = sombra.getContext('2d');
    s.drawImage(camada, 0, 0);
    s.globalCompositeOperation = 'source-in';
    s.fillStyle = borda.cor;
    s.fillRect(0, 0, LADO, LADO);
    for (const raio of [borda.px, borda.px / 2]) for (let i = 0; i < 24; i++) {
      const a = i * 15 * Math.PI / 180;
      // Em círculo a quina sai redonda; esticado até o quadrado em volta dele, sai reta.
      const r = quinaReta ? raio / Math.max(Math.abs(Math.cos(a)), Math.abs(Math.sin(a))) : raio;
      x.drawImage(sombra, Math.cos(a) * r, Math.sin(a) * r);
    }
  }
  x.drawImage(camada, 0, 0);
  return saida;
}

export function luz(hex) {
  const n = parseInt(hex.slice(1), 16);
  return (.299 * (n >> 16) + .587 * ((n >> 8) & 255) + .114 * (n & 255)) / 255;
}

/** Preto em cima de cor clara, branco em cima de cor escura. */
export const contraste = (hex) => (luz(hex) > .5 ? '#1A1B26' : '#FFFFFF');

/** A frase num quadrado de `lado` px: serve pra prévia e pro arquivo, então um sai igual ao outro. */
export function desenharFrase(x, lado, frase, ox = 0, oy = 0) {
  if (!frase.texto.trim()) return;
  const px = frase.tam * lado;
  x.save();
  x.translate(ox + frase.cx * lado, oy + frase.cy * lado);
  x.rotate(frase.giro * Math.PI / 180);
  x.font = `${frase.fonte === 'Bricolage' ? 800 : 400} ${px}px "${frase.fonte}"`;
  x.textAlign = 'center';
  x.textBaseline = 'alphabetic';
  x.lineJoin = 'round';
  x.lineWidth = px * .16;
  x.strokeStyle = luz(frase.cor) > .5 ? '#000' : '#fff';
  x.fillStyle = frase.cor;
  const linhas = frase.texto.trimEnd().split('\n');
  const m = x.measureText('M');
  const alt = m.fontBoundingBoxAscent + m.fontBoundingBoxDescent;
  linhas.forEach((linha, i) => {
    const y = -alt * linhas.length / 2 + i * alt + m.fontBoundingBoxAscent;
    x.strokeText(linha, 0, y);
    x.fillText(linha, 0, y);
  });
  x.restore();
}

/** WebP de até 100 KB, que é o limite do WhatsApp. Navegador sem WebP (Safari) devolve PNG. */
export function emArquivo(tela) {
  let url = '';
  for (const q of [.92, .8, .65, .5, .35, .2]) {
    url = tela.toDataURL('image/webp', q);
    if (!url.startsWith('data:image/webp') || url.length * .75 < 100 * 1024) break;
  }
  return url;
}

// ---------- Quadro de cores ----------

const FIM = .92, CLARO = .88, ESCURO = .85;
const hex2 = (v) => Math.round(v * 255).toString(16).padStart(2, '0').toUpperCase();

function deHsv(h, s, v) {
  const f = (n) => { const k = (n + h / 60) % 6; return v - v * s * Math.max(0, Math.min(k, 4 - k, 1)); };
  return '#' + hex2(f(5)) + hex2(f(3)) + hex2(f(1));
}

/** Cor num ponto do quadro (0..1): clara em cima, viva no meio, escura embaixo; cinzas na direita. */
export function corDoQuadro(x, y) {
  if (x > FIM) return deHsv(0, 0, 1 - y);
  return deHsv(Math.min(359.9, x / FIM * 360), y < .5 ? 1 - CLARO * (1 - 2 * y) : 1, y > .5 ? 1 - ESCURO * (2 * y - 1) : 1);
}

export function lugarNoQuadro(hex) {
  const n = parseInt(hex.slice(1), 16);
  const r = (n >> 16) / 255, g = ((n >> 8) & 255) / 255, b = (n & 255) / 255;
  const v = Math.max(r, g, b), d = v - Math.min(r, g, b), s = v ? d / v : 0;
  if (s < .06) return { x: (1 + FIM) / 2, y: 1 - v };
  const h = 60 * (v === r ? ((g - b) / d + 6) % 6 : v === g ? (b - r) / d + 2 : (r - g) / d + 4);
  const claro = (1 - s) / CLARO, escuro = (1 - v) / ESCURO;
  return { x: h / 360 * FIM, y: limitar(escuro > claro ? .5 + escuro / 2 : .5 - claro / 2, 0, 1) };
}
