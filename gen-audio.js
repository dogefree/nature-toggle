// 合成两段循环音效：圣诞音乐盒（铃儿响叮当，公版旋律）与半夜蟋蟀
const fs = require('fs');
const SR = 22050;
function wav(path, samples) {
  const n = samples.length, buf = Buffer.alloc(44 + n * 2);
  buf.write('RIFF', 0); buf.writeUInt32LE(36 + n * 2, 4); buf.write('WAVEfmt ', 8);
  buf.writeUInt32LE(16, 16); buf.writeUInt16LE(1, 20); buf.writeUInt16LE(1, 22);
  buf.writeUInt32LE(SR, 24); buf.writeUInt32LE(SR * 2, 28); buf.writeUInt16LE(2, 32);
  buf.writeUInt16LE(16, 34); buf.write('data', 36); buf.writeUInt32LE(n * 2, 40);
  for (let i = 0; i < n; i++) {
    const s = Math.max(-1, Math.min(1, samples[i]));
    buf.writeInt16LE(Math.round(s * 32767), 44 + i * 2);
  }
  fs.writeFileSync(path, buf);
  console.log(path, (n / SR).toFixed(1) + 's');
}
const F = { C4:261.63, D4:293.66, E4:329.63, F4:349.23, G4:392.00, A4:440.00, B4:493.88,
            C5:523.25, D5:587.33, E5:659.25, G5:783.99, C3:130.81, G3:196.00, A3:220.00, F3:174.61 };
// 铃儿响叮当：[音, 拍数]，四分音符一拍
const MEL = [
  ['E5',1],['E5',1],['E5',2],['E5',1],['E5',1],['E5',2],
  ['E5',1],['G5',1],['C5',1.5],['D5',0.5],['E5',4],
  ['F5',1],['F5',1],['F5',1.5],['F5',0.5],['F5',1],['E5',1],['E5',1],['E5',0.5],['E5',0.5],
  ['E5',1],['D5',1],['D5',1],['E5',1],['D5',2],['G4',2],
  ['E5',1],['E5',1],['E5',2],['E5',1],['E5',1],['E5',2],
  ['E5',1],['G5',1],['C5',1.5],['D5',0.5],['E5',4],
  ['F5',1],['F5',1],['F5',1.5],['F5',0.5],['F5',1],['E5',1],['E5',1],['E5',0.5],['E5',0.5],
  ['G5',1],['G5',1],['F5',1],['D5',1],['C5',4]
];
F.F5 = 698.46;
const BEAT = 60 / 132;
const totalBeats = MEL.reduce((a, m) => a + m[1], 0);
const dur = totalBeats * BEAT + 2.0; // 多渲染2秒尾音用于循环绕回
const xmas = new Float32Array(Math.ceil(dur * SR));
let t = 0;
for (const [note, beats] of MEL) {
  const f = F[note], start = Math.floor(t * SR), len = Math.floor(1.4 * SR);
  for (let i = 0; i < len && start + i < xmas.length; i++) {
    const tt = i / SR, env = Math.exp(-tt * 3.2);
    xmas[start + i] += 0.34 * env * (Math.sin(2*Math.PI*f*tt)
      + 0.45 * Math.sin(2*Math.PI*f*2*tt) + 0.18 * Math.sin(2*Math.PI*f*3*tt));
  }
  t += beats * BEAT;
}
// 和弦垫：C G Am F 循环，每小节一和弦
const CHORDS = [[F.C3,F.E4,F.G4],[F.G3,F.B4,F.D5],[F.A3,F.C5,F.E5],[F.F3,F.A4,F.C5]];
for (let bar = 0; bar * 4 * BEAT < dur - 1; bar++) {
  const chord = CHORDS[bar % 4], start = Math.floor(bar * 4 * BEAT * SR);
  const len = Math.floor(4 * BEAT * SR);
  for (const f of chord) for (let i = 0; i < len && start + i < xmas.length; i++) {
    const tt = i / SR, env = Math.min(1, tt * 4) * Math.min(1, (len / SR - tt) * 2);
    xmas[start + i] += 0.045 * env * Math.sin(2 * Math.PI * f * tt);
  }
}
// 雪橇铃：每拍三下高频噪声抖动
let seed = 42; const rnd = () => (seed = (seed * 1103515245 + 12345) & 0x7fffffff) / 0x7fffffff;
for (let beat = 0; beat * BEAT < dur - 1; beat++) {
  for (let shake = 0; shake < 3; shake++) {
    const start = Math.floor((beat * BEAT + shake * 0.07) * SR);
    const len = Math.floor(0.05 * SR); let prev = 0;
    for (let i = 0; i < len && start + i < xmas.length; i++) {
      const noise = rnd() * 2 - 1, hp = noise - prev; prev = noise;
      xmas[start + i] += 0.10 * hp * Math.exp(-i / len * 4);
    }
  }
}
// 无缝循环：把多渲染的尾音等功率交叉混合绕回开头，接缝听不出来
function loopify(samples, fadeSec) {
  const fade = Math.floor(fadeSec * SR);
  const out = new Float32Array(samples.length - fade);
  out.set(samples.subarray(0, out.length));
  for (let i = 0; i < fade; i++) {
    const w = i / fade;
    out[i] = samples[i] * Math.sqrt(w) + samples[out.length + i] * Math.sqrt(1 - w);
  }
  return out;
}
wav(__dirname + '/xmas.wav', loopify(xmas, 2));

// 蟋蟀：三只不同音高，脉冲鸣叫组 + 夜风底噪
const cdur = 16, crick = new Float32Array(cdur * SR);
const voices = [
  { f: 4200, rate: 21, group: 0.55, gap: 0.75, phase: 0.0, amp: 0.16 },
  { f: 4750, rate: 24, group: 0.42, gap: 1.05, phase: 0.37, amp: 0.11 },
  { f: 5150, rate: 18, group: 0.68, gap: 0.55, phase: 0.71, amp: 0.08 }
];
for (const v of voices) {
  for (let i = 0; i < crick.length; i++) {
    const tt = i / SR + v.phase;
    const cycle = tt % (v.group + v.gap);
    if (cycle > v.group) continue;
    const pulse = Math.max(0, Math.sin(2 * Math.PI * v.rate * tt));
    const env = Math.pow(pulse, 3) * Math.min(1, cycle * 12) * Math.min(1, (v.group - cycle) * 12);
    crick[i] += v.amp * env * Math.sin(2 * Math.PI * v.f * tt);
  }
}
let brown = 0;
for (let i = 0; i < crick.length; i++) {
  brown = (brown + 0.02 * (rnd() * 2 - 1)) / 1.02;
  crick[i] += brown * 0.55 * (0.7 + 0.3 * Math.sin(2 * Math.PI * i / SR / 7));
}
wav(__dirname + '/crickets.wav', loopify(crick, 2));
