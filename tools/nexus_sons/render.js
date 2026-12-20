// Renders the editor's approved sounds (editor9 "SOM", estilo Vidro, alto-falante Depois) offline, sample-exact
// to what Web Audio plays in the editor with the volume at its default (.8). One file per sound; pans are applied
// by the app (left/right gains), so every clip is rendered at pan 0.
const w = require('node-web-audio-api'); const fs = require('fs');
let SRC = fs.readFileSync(process.argv[2], 'utf8');
// Given the editor's page itself (tools/nexus_visual_compare/editor-inicio.html), take its sound engine out of it.
if (process.argv[2].endsWith('.html')) SRC = SRC.slice(SRC.indexOf('const SOM=(()=>{'), SRC.indexOf('// ---------- ligar o som e o cartão'));
const OUT = process.argv[3]; fs.mkdirSync(OUT, { recursive: true });
const SR = 48000;
let mod = SRC
  .replace('return {ST,resumo,', 'return {UI,FX,pad,bell,out,init,get master(){return master},get ambBus(){return ambBus},get revIn(){return revIn},get ac(){return ac},ST,resumo,')
  // estojo: render centred; the app adds the editor's random pan of -0.2..0.2.
  .replace("estojo(t){const d=out(ST.cel!=='antes'?2:1,.12,rnd(-.2,.2));", "estojo(t){const d=out(ST.cel!=='antes'?2:1,.12,0);");
if (mod.indexOf("out(ST.cel!=='antes'?2:1,.12,0)") < 0) throw new Error('estojo patch missing');
function make(sec, seed) {
  let ctx = null;
  const win = { AudioContext: function () { ctx = new w.OfflineAudioContext(2, Math.ceil(sec * SR), SR); return ctx } };
  const doc = { addEventListener() {}, getElementById: () => null, querySelectorAll: () => [], querySelector: () => null, hidden: false };
  const SEED = `let __s=${seed};const Math=Object.create(globalThis.Math);Math.random=()=>{__s=(__s*1103515245+12345)%2147483648;return __s/2147483648};`;
  const f = new Function('window', 'localStorage', 'document', 'setInterval', 'setTimeout', 'clearTimeout', 'performance', 'O', SEED + mod + ';return SOM;');
  const S = f(win, { getItem: () => null, setItem() {} }, doc, () => 0, () => 0, () => 0, { now: () => 0 }, { tela: 'inicio' });
  S.init(); return { S, ctx: () => ctx };
}
function wav(path, chans) {
  const n = chans[0].length, ch = chans.length, b = Buffer.alloc(44 + n * ch * 2);
  b.write('RIFF', 0); b.writeUInt32LE(36 + n * ch * 2, 4); b.write('WAVEfmt ', 8); b.writeUInt32LE(16, 16); b.writeUInt16LE(1, 20); b.writeUInt16LE(ch, 22);
  b.writeUInt32LE(SR, 24); b.writeUInt32LE(SR * ch * 2, 28); b.writeUInt16LE(ch * 2, 32); b.writeUInt16LE(16, 34); b.write('data', 36); b.writeUInt32LE(n * ch * 2, 40);
  let o = 44; for (let i = 0; i < n; i++) for (let c = 0; c < ch; c++) { b.writeInt16LE(Math.max(-32768, Math.min(32767, Math.round(chans[c][i] * 32767))), o); o += 2 }
  fs.writeFileSync(path, b);
}
// Cut the silence after the reverb has died away (below -72 dBFS), with a 30 ms fade so nothing clicks.
function trim(chans) {
  const lim = Math.pow(10, -72 / 20); let last = 0;
  for (const d of chans) for (let i = d.length - 1; i > last; i--) if (Math.abs(d[i]) > lim) { last = i; break }
  const n = Math.min(chans[0].length, last + Math.round(.03 * SR));
  return chans.map(d => { const x = d.slice(0, n); const f = Math.round(.03 * SR); for (let i = 0; i < f; i++) x[n - 1 - i] *= i / f; return x });
}
const T = .01;
const px = x => ((x + .5) / 4 * 2 - 1) * .6; // the editor's pan for bar item x of 4
const ONE = {
  capas: S => S.UI.tick(T, {}),
  anos: S => S.UI.tick(T, { pitch: .75 }),
  ordem: S => S.UI.tick(T, { pitch: .6 }),
  troca_bib: S => S.UI.troca(T, { toBib: true }),
  troca_inicio: S => S.UI.troca(T, { toBib: false }),
  botao_down: S => S.UI.down(T),
  botao_up: S => S.UI.up(T),
  tampa_abre: S => S.FX.tampaAbre(T),
  tampa_vai: S => S.FX.tampaVai(T),
  trava: S => S.FX.trava(T, { k: 1 }),
  quique: S => S.FX.quique(T, { k: 1 }),
  mc_sai: S => S.FX.mcSai(T),
  mc_entra: S => S.FX.mcEntra(T),
  estojo: S => S.FX.estojo(T),
  aviso: S => S.UI.aviso(T),
  salvar: S => S.UI.salvar(T),
  carregar: S => S.UI.carregar(T),
  captura: S => S.UI.captura(T),
  chave_on: S => S.UI.chave(T, { on: true }),
  chave_off: S => S.UI.chave(T, { on: false }),
  nao: S => S.UI.nao(T),
};
for (let a = 0; a < 4; a++) for (let b = 0; b < 4; b++) if (a !== b) ONE[`nav_${a}${b}`] = S => S.UI.nav(T, { p0: px(a), p1: px(b) });
// Glints of "Luz e poeira": one bell per chord note x4 and x8, at the top of the editor's random gain
// (.008-.016); the app varies the gain and the pan (-.7..+.7) per glint, as glint() does.
const CH = { inicio: [146.83, 220, 277.18, 329.63, 369.99], bib: [98, 146.83, 220, 246.94, 369.99] };
const notes = [...new Set([...CH.inicio, ...CH.bib])].sort((x, y) => x - y);
const GL = {};
notes.forEach(f => [4, 8].forEach(m => { GL[`brilho_${Math.round(f * m)}`] = S => {
  const ac = S.ac, d = ac.createGain(); d.gain.value = S.ST.ambVol; const s = ac.createGain(); s.gain.value = 1; d.connect(s); s.connect(S.revIn);
  const g2 = ac.createGain(); g2.gain.value = .35; d.connect(g2); g2.connect(S.master); S.bell(d, T, f * m, .016, 1.4) } }));
(async () => {
  const meta = {};
  let seed = 101;
  for (const [k, fn] of Object.entries({ ...ONE, ...GL })) {
    const { S, ctx } = make(5, seed++); S.ST.on = true; fn(S);
    const b = await ctx().startRendering();
    const ch = trim([b.getChannelData(0), b.getChannelData(1)]);
    wav(`${OUT}/${k}.wav`, ch); meta[k] = +(ch[0].length / SR).toFixed(3);
  }
  // The pad: 80 s, the ambient bus at its editor level (ambVol .6 x .9 = .54); the reverb send of the pad is
  // outside that bus, as in the editor. A 60 s loop is cut from 12-72 s with a 6 s equal-power crossfade.
  for (const [name, chord] of Object.entries(CH)) {
    const { S, ctx } = make(80, 7); S.ST.on = true; S.ambBus.gain.value = .54; S.pad(1, chord);
    const b = await ctx().startRendering();
    const A = 12 * SR, L = 60 * SR, F = 6 * SR;
    const ch = [0, 1].map(c => { const d = b.getChannelData(c), y = new Float32Array(L);
      for (let i = 0; i < L; i++) y[i] = d[A + i];
      for (let i = 0; i < F; i++) { const x = i / F; y[i] = d[A + i] * Math.sin(x * Math.PI / 2) + d[A + L + i] * Math.cos(x * Math.PI / 2) }
      return y });
    wav(`${OUT}/ambiente_${name}.wav`, ch); meta[`ambiente_${name}`] = 60;
  }
  fs.writeFileSync(`${OUT}/meta.json`, JSON.stringify(meta, null, 1));
  console.log(Object.keys(meta).length, 'files');
})();
