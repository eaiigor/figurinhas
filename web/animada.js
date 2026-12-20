// Vídeo e GIF viram figurinha animada: as mesmas contas do app (video/Trecho.kt e sticker/AnimatedWebp.kt).
import { LADO, novaTela, montar, desenharFrase, limitar } from './figurinha.js';

export const MAX_S = 10, MIN_S = .5, JANELA = 15, PADRAO = 3;
const LIMITE = 490000, FPS = 15;

/** Safari ainda não gera WebP; sem isso não dá pra montar a animada. */
export const geraWebp = (() => { try { return novaTela(2).toDataURL('image/webp').startsWith('data:image/webp'); } catch { return false; } })();

const esperar = (alvo, ok, erro = 'error') => new Promise((sim, nao) => {
  alvo.addEventListener(ok, sim, { once: true });
  alvo.addEventListener(erro, () => nao(new Error('O navegador não abre esse formato de vídeo.')), { once: true });
});

/** Vai até o momento `t` e espera o quadro aparecer. */
function irPara(v, t) {
  return new Promise((ok, erro) => {
    const prazo = setTimeout(() => erro(new Error('O vídeo não respondeu.')), 8000);
    v.addEventListener('seeked', () => { clearTimeout(prazo); ok(); }, { once: true });
    v.currentTime = limitar(t, 0, Math.max(0, v.duration - .02));
  });
}

async function lerAudio(arq) {
  if (arq.size > 150e6) return null;
  try {
    const buf = await new OfflineAudioContext(1, 1, 44100).decodeAudioData(await arq.arrayBuffer());
    const d = buf.getChannelData(0);
    let pico = 0;
    for (let i = 0; i < d.length; i += 64) pico = Math.max(pico, Math.abs(d[i]));
    return pico > .003 ? buf : null; // trilha muda conta como sem som
  } catch { return null; }
}

async function abrirVideo(arq) {
  const url = URL.createObjectURL(arq);
  const novo = () => Object.assign(document.createElement('video'), { muted: true, playsInline: true, preload: 'auto', src: url });
  const v = novo(), aux = novo();
  try {
    await Promise.all([esperar(v, 'loadeddata'), esperar(aux, 'loadeddata')]);
    // Vídeo gravado sem a duração anotada: vai até o fim pra descobrir.
    for (const x of [v, aux]) if (!isFinite(x.duration)) { x.currentTime = 1e7; await esperar(x, 'durationchange'); await irPara(x, 0); }
  } catch (e) { URL.revokeObjectURL(url); throw e; }
  const audio = await lerAudio(arq);
  let fila = Promise.resolve();
  return {
    dur: v.duration, w: v.videoWidth, h: v.videoHeight, audio,
    /** Roda `usar` com o quadro do momento `t`, um pedido de cada vez. */
    comQuadro(t, usar) { const r = fila.then(() => irPara(aux, t)).then(() => usar(aux)); fila = r.catch(() => {}); return r; },
    /** O que a prévia mostra agora: o trecho tocando, ou parado em `parado` enquanto o dedo arrasta uma ponta. */
    passo(a, b, parado) {
      if (parado != null) {
        if (!v.paused) v.pause();
        if (!v.seeking && Math.abs(v.currentTime - parado) > .03) v.currentTime = parado;
      } else if (!v.seeking) {
        if (v.currentTime >= b || v.currentTime < a - .2 || v.ended) v.currentTime = a;
        if (v.paused) v.play().catch(() => { v.muted = true; v.play().catch(() => {}); });
      }
      return { img: v.readyState >= 2 ? v : null, t: v.currentTime };
    },
    som(ligado) { v.muted = !ligado; if (ligado) v.play().catch(() => {}); },
    parar() { v.pause(); },
    fechar() { v.pause(); v.removeAttribute('src'); aux.removeAttribute('src'); URL.revokeObjectURL(url); },
  };
}

async function abrirGif(arq) {
  if (!('ImageDecoder' in window)) throw new Error('Este navegador não abre GIF animado. Tente no Chrome ou no Edge.');
  const dec = new ImageDecoder({ data: await arq.arrayBuffer(), type: 'image/gif' });
  await dec.tracks.ready;
  await dec.completed;
  const n = Math.min(dec.tracks.selectedTrack.frameCount, 600);
  if (n < 2) { dec.close(); return null; }
  const quadros = [];
  let t = 0;
  for (let i = 0; i < n; i++) {
    const { image } = await dec.decode({ frameIndex: i });
    quadros.push({ t, img: await createImageBitmap(image) });
    const ms = (image.duration ?? 0) / 1000;
    t += (ms < 20 ? 100 : ms) / 1000; // GIF sem tempo (ou de 10 ms) toca a 10 quadros/s, como nos navegadores
    image.close();
  }
  dec.close();
  const em = (s) => { let lo = 0, hi = quadros.length - 1; while (lo < hi) { const m = (lo + hi + 1) >> 1; if (quadros[m].t <= s) lo = m; else hi = m - 1; } return quadros[lo].img; };
  let inicio = performance.now();
  return {
    dur: t, w: quadros[0].img.width, h: quadros[0].img.height, audio: null,
    comQuadro: async (s, usar) => usar(em(s)),
    passo(a, b, parado) {
      if (parado != null) { inicio = performance.now(); return { img: em(parado), t: parado }; }
      const s = a + ((performance.now() - inicio) / 1000) % Math.max(.05, b - a);
      return { img: em(s), t: s };
    },
    som() {}, parar() {},
    fechar() { quadros.forEach((q) => q.img.close()); },
  };
}

/** Vídeo ou GIF animado. GIF de um quadro só devolve null: é foto. */
export const abrirAnimacao = (arq) => (arq.type === 'image/gif' ? abrirGif(arq) : abrirVideo(arq));

/** Desenha o quadro no quadrado: preenchendo (e cortando o que sobra) ou inteiro, com faixas transparentes. */
export function enquadrar(x, img, w, h, enq, lado = LADO) {
  x.clearRect(0, 0, lado, lado);
  if (enq.cheio) { const s = Math.min(w, h); x.drawImage(img, (w - s) * enq.px, (h - s) * enq.py, s, s, 0, 0, lado, lado); }
  else { const k = lado / Math.max(w, h); x.drawImage(img, (lado - w * k) / 2, (lado - h * k) / 2, w * k, h * k); }
}

/** Um quadro da figurinha: enquadrado, com margem, borda e frase, igual ao que sai no arquivo. */
export function quadroPronto(img, fonte, enq, borda, frase) {
  const c = novaTela(LADO);
  enquadrar(c.getContext('2d'), img, fonte.w, fonte.h, enq);
  const f = montar(c, borda, enq.cheio);
  desenharFrase(f.getContext('2d'), LADO, frase);
  return f;
}

// ---------- WebP animado: cada quadro é um WebP normal, e os pedaços vão juntos num arquivo só ----------

async function partes(blob) { // só os pedaços de imagem (ALPH, VP8, VP8L) do WebP
  const u = new Uint8Array(await blob.arrayBuffer()), d = new DataView(u.buffer), r = [];
  for (let i = 12; i + 8 <= u.length;) {
    const nome = String.fromCharCode(...u.subarray(i, i + 4)), t = d.getUint32(i + 4, true), fim = i + 8 + t + (t & 1);
    if (['ALPH', 'VP8 ', 'VP8L'].includes(nome)) r.push(u.subarray(i, fim));
    i = fim;
  }
  return r;
}
const n24 = (v) => [v & 255, v >> 8 & 255, v >> 16 & 255];
function bloco(nome, ...dados) {
  const t = dados.reduce((s, x) => s + x.length, 0), u = new Uint8Array(8 + t + (t & 1));
  u.set([...nome].map((c) => c.charCodeAt(0)));
  new DataView(u.buffer).setUint32(4, t, true);
  let i = 8;
  for (const x of dados) { u.set(x, i); i += x.length; }
  return u;
}
function juntar(quadros, ms) {
  const q = quadros.map((p) => bloco('ANMF', [0, 0, 0, 0, 0, 0, ...n24(LADO - 1), ...n24(LADO - 1), ...n24(ms), 2], ...p));
  const webp = [...'WEBP'].map((c) => c.charCodeAt(0));
  return bloco('RIFF', webp, bloco('VP8X', [0x12, 0, 0, 0, ...n24(LADO - 1), ...n24(LADO - 1)]), bloco('ANIM', [0, 0, 0, 0, 0, 0]), ...q);
}
export async function animar(telas, ms, q) {
  const r = [];
  for (const t of telas) r.push(await partes(await new Promise((ok) => t.toBlob(ok, 'image/webp', q / 100))));
  return juntar(r, ms);
}

const emUrl = (blob) => new Promise((ok) => { const f = new FileReader(); f.onload = () => ok(f.result); f.readAsDataURL(blob); });

/** A melhor imagem que cabe em 500 KB. Se ficar feia demais, tira quadros e tenta de novo. */
export async function criarAnimada(fonte, a, b, fazer, progresso = () => {}) {
  const total = Math.max(2, Math.round((b - a) * FPS)), todas = [];
  for (let i = 0; i < total; i++) {
    todas.push(await fonte.comQuadro(a + i / FPS, fazer));
    progresso((i + 1) / total * .6);
  }
  let melhor;
  for (const passo of [1, 1.5, 2, 3]) { // 15, 10, 7,5 e 5 quadros por segundo
    const n = Math.max(2, Math.round(total / passo));
    const telas = Array.from({ length: n }, (_, i) => todas[Math.min(total - 1, Math.floor(i * passo))]);
    const ms = Math.min(Math.round((b - a) * 1000 / n), Math.floor(10000 / n));
    let lo = 5, hi = 85, achou = null;
    while (lo <= hi) {
      const q = Math.round((lo + hi) / 2), bytes = await animar(telas, ms, q);
      if (bytes.length <= LIMITE) { achou = { bytes, q }; lo = q + 6; } else hi = q - 6;
    }
    progresso(.6 + passo / 3 * .4);
    if (achou && (!melhor || achou.q > melhor.q)) melhor = achou;
    if (melhor && melhor.q >= 45) break;
  }
  if (!melhor) throw new Error('Esse trecho não coube. Escolha um pedaço menor.');
  return emUrl(new Blob([melhor.bytes], { type: 'image/webp' }));
}

// ---------- Som do trecho ----------

/** O som do trecho, em WAV mono de 16 kHz, com as pontas suavizadas pra não estalar. */
export async function somDoTrecho(audio, a, b) {
  const TAXA = 16000, n = Math.max(1, Math.round((b - a) * TAXA));
  const ctx = new OfflineAudioContext(1, n, TAXA);
  const s = ctx.createBufferSource();
  s.buffer = audio;
  s.connect(ctx.destination);
  s.start(0, a, b - a);
  const d = (await ctx.startRendering()).getChannelData(0);
  const pontas = Math.min(n >> 1, TAXA / 100);
  for (let i = 0; i < pontas; i++) { d[i] *= i / pontas; d[n - 1 - i] *= i / pontas; }
  return emUrl(wav(d, TAXA));
}

export function wav(d, taxa) {
  const u = new DataView(new ArrayBuffer(44 + d.length * 2));
  const txt = (i, s) => [...s].forEach((c, j) => u.setUint8(i + j, c.charCodeAt(0)));
  txt(0, 'RIFF'); u.setUint32(4, 36 + d.length * 2, true); txt(8, 'WAVEfmt ');
  u.setUint32(16, 16, true); u.setUint16(20, 1, true); u.setUint16(22, 1, true);
  u.setUint32(24, taxa, true); u.setUint32(28, taxa * 2, true); u.setUint16(32, 2, true); u.setUint16(34, 16, true);
  txt(36, 'data'); u.setUint32(40, d.length * 2, true);
  d.forEach((v, i) => u.setInt16(44 + i * 2, limitar(v, -1, 1) * 32767, true));
  return new Blob([u], { type: 'audio/wav' });
}
export const urlDoSom = emUrl;
