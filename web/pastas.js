// Organizar as pastas: as mesmas regras do app de Android (packs/Organizar.kt).

export const ORDENS = [
  ['meu', 'Do meu jeito', 'Meu jeito'],
  ['recentes', 'Mais recentes primeiro', 'Recentes'],
  ['antigas', 'Mais antigas primeiro', 'Antigas'],
  ['nome', 'Pelo nome, de A a Z', 'A a Z'],
];
export const rotulo = (ordem) => ORDENS.find(([id]) => id === ordem)[2];

/** Sem acento e em minúsculas: "Ágape" e "agape" são a mesma coisa pra busca e pra ordem. */
export const simples = (t) => t.normalize('NFD').replace(/\p{Mn}+/gu, '').toLowerCase().trim();
const porNome = (a, b) => simples(a).localeCompare(simples(b), 'pt-BR');

/** Momento em que a pasta foi criada, tirado do id (`p<milissegundos>`). */
const criadaEm = (p) => Number(p.id.slice(1)) || 0;

function ordenar(ps, ordem) {
  if (ordem === 'recentes') return [...ps].sort((a, b) => criadaEm(b) - criadaEm(a));
  if (ordem === 'antigas') return [...ps].sort((a, b) => criadaEm(a) - criadaEm(b));
  if (ordem === 'nome') return [...ps].sort((a, b) => porNome(a.nome, b.nome));
  return ps;
}

/**
 * Itens da tela inicial: pastas do mesmo grupo viram um item só (grupo de uma pasta só aparece como pasta).
 * A busca acha pelo nome da pasta ou do grupo.
 */
export function entradas(pastas, ordem, busca = '') {
  const membros = new Map();
  for (const p of pastas) if (p.grupo) membros.set(p.grupo, [...(membros.get(p.grupo) ?? []), p]);
  const vistos = new Set();
  let todas = [];
  for (const p of ordenar(pastas, ordem)) {
    const g = membros.get(p.grupo)?.length > 1 ? p.grupo : null;
    if (!g) todas.push({ pasta: p, nome: p.nome });
    else if (!vistos.has(g)) { vistos.add(g); todas.push({ grupo: g, nome: g, pastas: ordenar(membros.get(g), ordem === 'nome' ? 'nome' : 'meu') }); }
  }
  if (ordem === 'nome') todas = todas.sort((a, b) => porNome(a.nome, b.nome));
  const q = simples(busca);
  if (!q) return todas;
  return todas.filter((e) => simples(e.nome).includes(q) || e.pastas?.some((p) => simples(p.nome).includes(q)));
}

export const grupos = (pastas) => [...new Set(pastas.map((p) => p.grupo).filter(Boolean))].sort(porNome);
export const doGrupo = (pastas, g) => pastas.filter((p) => p.grupo === g);

/** O WhatsApp não mistura figurinha parada com animada; pasta vazia ainda não tem tipo. */
export const aceita = (p, animada) => !p.figs.length || !!p.animada === animada;

/** "12 de foto" ou "5 animadas". */
export function contagem(p) {
  const n = p.figs.length;
  if (!n) return 'Vazia';
  if (p.animada) return n === 1 ? '1 animada' : `${n} animadas`;
  return `${n} de foto`;
}

export function contagemDoGrupo(ps) {
  const n = ps.reduce((s, p) => s + p.figs.length, 0);
  const cheias = ps.filter((p) => p.figs.length);
  let tipo = n === 1 ? 'figurinha' : 'figurinhas';
  if (cheias.length && cheias.every((p) => p.animada)) tipo = n === 1 ? 'animada' : 'animadas';
  else if (cheias.length && cheias.every((p) => !p.animada)) tipo = 'de foto';
  return `${ps.length} pastas, ${n} ${tipo}`;
}

// ---------- Guardar no navegador ----------
// IndexedDB, porque figurinha animada pesa: o localStorage só guarda uns 5 MB.

let banco;
function abrir() {
  banco ??= new Promise((ok, erro) => {
    const r = indexedDB.open('figurinhas', 1);
    r.onupgradeneeded = () => r.result.createObjectStore('dados');
    r.onsuccess = () => ok(r.result);
    r.onerror = () => erro(r.error);
  });
  return banco;
}
function pedido(modo, fazer) {
  return abrir().then((b) => new Promise((ok, erro) => {
    const t = b.transaction('dados', modo);
    const r = fazer(t.objectStore('dados'));
    t.oncomplete = () => ok(r.result);
    t.onerror = t.onabort = () => erro(t.error);
  }));
}
export const ler = (chave) => pedido('readonly', (s) => s.get(chave));
export const gravar = (chave, valor) => pedido('readwrite', (s) => s.put(valor, chave));
