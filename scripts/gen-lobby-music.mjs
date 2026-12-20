#!/usr/bin/env node
// SPDX-License-Identifier: GPL-3.0-or-later
// Note: Rendered audio output from this script is dedicated to the public domain under CC0 1.0 (see AUDIO-LICENSE.md).
// Vermeil Companion — 4 Full-Length Main Menu Lobby Soundtracks (48 Bars Each · 48 kHz Stereo Seamless Loops)
// 100% original procedural DSP compositions inspired by Vermeil's trailer synth DNA.
import { mkdirSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';

const OUT_DIR = process.argv[2] || './out-lobby-music';
const SR = 48000;

function midiToHz(m) {
  return 440 * Math.pow(2, (m - 69) / 12);
}

function createRng(seed) {
  let s = seed >>> 0;
  return () => {
    s = (Math.imul(s, 1664525) + 1013904223) >>> 0;
    return (s / 4294967296) * 2 - 1;
  };
}

function createSVF() {
  return { ic1eq: 0, ic2eq: 0 };
}

function svfLP(st, x, cutoffHz, q = 0.75) {
  const g = Math.tan(Math.PI * Math.min(0.45, Math.max(0.0005, cutoffHz / SR)));
  const k = 1 / q;
  const a1 = 1 / (1 + g * (g + k));
  const a2 = g * a1;
  const a3 = g * a2;
  const v3 = x - st.ic2eq;
  const v1 = a1 * st.ic1eq + a2 * v3;
  const v2 = st.ic2eq + a2 * st.ic1eq + a3 * v3;
  st.ic1eq = 2 * v1 - st.ic1eq;
  st.ic2eq = 2 * v2 - st.ic2eq;
  return v2;
}

function svfHP(st, x, cutoffHz, q = 0.75) {
  const g = Math.tan(Math.PI * Math.min(0.45, Math.max(0.0005, cutoffHz / SR)));
  const k = 1 / q;
  const a1 = 1 / (1 + g * (g + k));
  const a2 = g * a1;
  const a3 = g * a2;
  const v3 = x - st.ic2eq;
  const v1 = a1 * st.ic1eq + a2 * v3;
  const v2 = st.ic2eq + a2 * st.ic1eq + a3 * v3;
  st.ic1eq = 2 * v1 - st.ic1eq;
  st.ic2eq = 2 * v2 - st.ic2eq;
  return x - k * v1 - v2;
}

function createEngine(loopSec, bpm, seed) {
  const TAIL = 6.5;
  const beatSec = 60 / bpm;
  const loopN = Math.round(loopSec * SR);
  const totalN = loopN + Math.round(TAIL * SR);
  const rand = createRng(seed);
  const drumL = new Float32Array(totalN);
  const drumR = new Float32Array(totalN);
  const bassL = new Float32Array(totalN);
  const bassR = new Float32Array(totalN);
  const padL = new Float32Array(totalN);
  const padR = new Float32Array(totalN);
  const arpL = new Float32Array(totalN);
  const arpR = new Float32Array(totalN);
  const leadL = new Float32Array(totalN);
  const leadR = new Float32Array(totalN);
  const scEnv = new Float32Array(totalN);

  function addStereo(bL, bR, idx, v, pan = 0) {
    if (idx < 0 || idx >= totalN) return;
    const gL = Math.cos(((pan + 1) * Math.PI) / 4);
    const gR = Math.sin(((pan + 1) * Math.PI) / 4);
    bL[idx] += v * gL;
    bR[idx] += v * gR;
  }

  function addPad(startSec, durSec, midis, gain = 0.16, cutMin = 500, cutMax = 1500, atk = 0.28, rel = 0.65, lfoHz = 0.28) {
    const s0 = Math.floor(startSec * SR);
    const len = Math.floor(durSec * SR);
    const detunes = [-0.013, -0.0055, 0.0, 0.0055, 0.013];
    const voices = [];
    for (const m of midis) {
      const f = midiToHz(m);
      for (let d = 0; d < detunes.length; d++) {
        voices.push({
          freq: f * (1 + detunes[d]),
          ph: Math.abs(rand()),
          pan: (d / (detunes.length - 1)) * 1.2 - 0.6,
        });
      }
    }
    const lpL = createSVF();
    const lpR = createSVF();
    const inv = 1 / Math.sqrt(voices.length);
    for (let i = 0; i < len; i++) {
      const t = i / SR;
      const u = i / len;
      const envIn = Math.min(1, t / atk);
      const shapedIn = envIn * (2 - envIn); // Early smooth bloom so chord changes land on beat 1
      const envOut = Math.min(1, Math.max(0, (durSec - t) / rel));
      const env = shapedIn * envOut;
      let vl = 0, vr = 0;
      for (let v = 0; v < voices.length; v++) {
        const vc = voices[v];
        vc.ph = (vc.ph + vc.freq / SR) % 1;
        const s = (vc.ph * 2 - 1) * 0.8 + Math.sin(2 * Math.PI * vc.ph) * 0.2;
        vl += s * (0.5 - vc.pan * 0.38);
        vr += s * (0.5 + vc.pan * 0.38);
      }
      const breathe = 0.5 + 0.5 * Math.sin(2 * Math.PI * lfoHz * t - Math.PI * 0.5);
      const cut = cutMin + (cutMax - cutMin) * (0.45 * u + 0.55 * breathe);
      const idx = s0 + i;
      if (idx >= 0 && idx < totalN) {
        padL[idx] += svfLP(lpL, vl * inv, cut, 0.85) * env * gain;
        padR[idx] += svfLP(lpR, vr * inv, cut, 0.85) * env * gain;
      }
    }
  }

  function addBass(startSec, durSec, midi, gain = 0.34, cutBase = 180, cutPeak = 460, atk = 0.04, rel = 0.14) {
    const s0 = Math.floor(startSec * SR);
    const len = Math.floor(durSec * SR);
    const f0 = midiToHz(midi);
    const fSub = f0 * 0.5;
    let p1 = 0, p2 = 0.25, p3 = 0.62, pSub = 0;
    const lpL = createSVF();
    const lpR = createSVF();
    for (let i = 0; i < len; i++) {
      const t = i / SR;
      const env = Math.min(1, t / atk) * Math.min(1, Math.max(0, (durSec - t) / rel));
      const fEnv = cutBase + (cutPeak - cutBase) * Math.exp(-t * 3.0);
      p1 = (p1 + (f0 * 0.9965) / SR) % 1;
      p2 = (p2 + f0 / SR) % 1;
      p3 = (p3 + (f0 * 1.0035) / SR) % 1;
      pSub = (pSub + fSub / SR) % 1;
      const sawL = (p1 * 2 - 1) * 0.45 + (p2 * 2 - 1) * 0.55;
      const sawR = (p3 * 2 - 1) * 0.45 + (p2 * 2 - 1) * 0.55;
      const sub = Math.sin(2 * Math.PI * pSub) * 0.72;
      const idx = s0 + i;
      if (idx >= 0 && idx < totalN) {
        bassL[idx] += (svfLP(lpL, sawL, fEnv, 1.1) * 0.55 + sub) * env * gain;
        bassR[idx] += (svfLP(lpR, sawR, fEnv, 1.1) * 0.55 + sub) * env * gain;
      }
    }
  }

  function addPluck(startSec, midi, gain = 0.13, pan = 0, bright = 2400, decay = 6.2) {
    const s0 = Math.floor(startSec * SR);
    const len = Math.floor(0.65 * SR);
    const f = midiToHz(midi);
    let ph = 0, ph2 = 0;
    const lp = createSVF();
    for (let i = 0; i < len; i++) {
      const t = i / SR;
      const env = Math.min(1, t / 0.005) * Math.exp(-t * decay);
      ph = (ph + f / SR) % 1;
      ph2 = (ph2 + (f * 2.0018) / SR) % 1;
      const tri = 1 - 4 * Math.abs(ph - 0.5);
      const saw = ph2 * 2 - 1;
      const cut = 340 + bright * Math.exp(-t * 9.5);
      const v = svfLP(lp, tri * 0.74 + saw * 0.26, cut, 1.05) * env * gain;
      addStereo(arpL, arpR, s0 + i, v, pan);
    }
  }

  function addLead(startSec, durSec, midi, gain = 0.14, pan = 0, bright = 1650) {
    const s0 = Math.floor(startSec * SR);
    const len = Math.floor((durSec + 0.55) * SR);
    const f0 = midiToHz(midi);
    let ph1 = 0, ph2 = 0.3;
    const lp = createSVF();
    for (let i = 0; i < len; i++) {
      const t = i / SR;
      const atk = Math.min(1, t / 0.014);
      const rel = t <= durSec ? 1 : Math.exp(-(t - durSec) * 6.0);
      const vib = Math.min(1, Math.max(0, (t - 0.18) / 0.35)) * 0.0038 * Math.sin(2 * Math.PI * 5.2 * t);
      const f = f0 * (1 + vib);
      ph1 = (ph1 + f / SR) % 1;
      ph2 = (ph2 + (f * 1.003) / SR) % 1;
      const tri = 1 - 4 * Math.abs(ph1 - 0.5);
      const saw = ph2 * 2 - 1;
      const sine = Math.sin(2 * Math.PI * ph1);
      const cut = 480 + bright * (0.45 + 0.55 * Math.exp(-t * 2.8));
      const v = svfLP(lp, sine * 0.48 + tri * 0.34 + saw * 0.18, cut, 0.9) * atk * rel * gain;
      addStereo(leadL, leadR, s0 + i, v, pan);
    }
  }

  function addBell(startSec, midi, gain = 0.10, pan = 0, dur = 1.8) {
    const s0 = Math.floor(startSec * SR);
    const len = Math.floor(dur * SR);
    const f = midiToHz(midi);
    for (let i = 0; i < len; i++) {
      const t = i / SR;
      const env = Math.min(1, t / 0.008) * Math.exp(-t * 2.6);
      const h1 = Math.sin(2 * Math.PI * f * t) * 0.65;
      const h2 = Math.sin(2 * Math.PI * f * 2.0 * t) * 0.24 * Math.exp(-t * 5.0);
      const h3 = Math.sin(2 * Math.PI * f * 3.003 * t) * 0.11 * Math.exp(-t * 9.0);
      addStereo(leadL, leadR, s0 + i, (h1 + h2 + h3) * env * gain, pan);
    }
  }

  function addFeltPiano(startSec, durSec, midi, gain = 0.17, pan = 0) {
    const s0 = Math.floor(startSec * SR);
    const len = Math.floor((durSec + 1.4) * SR);
    const f = midiToHz(midi);
    const lp = createSVF();
    const lpNoise = createSVF();
    for (let i = 0; i < len; i++) {
      const t = i / SR;
      const atk = Math.min(1, t / 0.012);
      const dr = 1.15 + (midi - 48) * 0.025;
      const rel = t <= durSec ? Math.exp(-t * dr) : Math.exp(-durSec * dr) * Math.exp(-(t - durSec) * 4.5);
      const body =
        Math.sin(2 * Math.PI * f * t) * 0.68 +
        Math.sin(2 * Math.PI * f * 2.001 * t) * 0.22 * Math.exp(-t * 3.2) +
        Math.sin(2 * Math.PI * f * 3.004 * t) * 0.08 * Math.exp(-t * 6.5) +
        Math.sin(2 * Math.PI * f * 4.008 * t) * 0.03 * Math.exp(-t * 10.0);
      const felt = svfLP(lpNoise, rand(), 680, 0.8) * Math.exp(-t * 95) * 0.12;
      const cut = 950 + 1300 * Math.exp(-t * 4.5);
      const v = svfLP(lp, body + felt, cut, 0.72) * atk * rel * gain;
      addStereo(leadL, leadR, s0 + i, v, pan);
    }
  }

  function addSoftKick(startSec, gain = 0.44, duck = 0.36) {
    const s0 = Math.floor(startSec * SR);
    const len = Math.floor(0.32 * SR);
    let ph = 0;
    for (let i = 0; i < len; i++) {
      const t = i / SR;
      const freq = 42 + 86 * Math.exp(-t * 28);
      ph += (2 * Math.PI * freq) / SR;
      const amp = Math.min(1, t / 0.005) * Math.exp(-t * 9.2);
      const v = Math.tanh(Math.sin(ph) * 1.18) * amp * gain;
      const idx = s0 + i;
      if (idx >= 0 && idx < totalN) {
        drumL[idx] += v;
        drumR[idx] += v;
        const sc = duck * Math.exp(-t / (beatSec * 0.24));
        if (sc > scEnv[idx]) scEnv[idx] = sc;
      }
    }
  }

  function addSoftRim(startSec, gain = 0.20, pan = -0.08) {
    const s0 = Math.floor(startSec * SR);
    const len = Math.floor(0.18 * SR);
    const hp = createSVF();
    const lp = createSVF();
    for (let i = 0; i < len; i++) {
      const t = i / SR;
      const envN = Math.min(1, t / 0.004) * Math.exp(-t * 26);
      const n = svfLP(lp, svfHP(hp, rand(), 750, 0.8), 4200, 0.75);
      const wood = Math.sin(2 * Math.PI * (340 * Math.exp(-t * 18)) * t) * Math.exp(-t * 48) * 0.42;
      addStereo(drumL, drumR, s0 + i, (n * envN * 0.58 + wood) * gain, pan);
    }
  }

  function addSoftHat(startSec, open = false, gain = 0.065, pan = 0.16) {
    const s0 = Math.floor(startSec * SR);
    const len = Math.floor((open ? 0.14 : 0.045) * SR);
    const hp = createSVF();
    const lp = createSVF();
    const decay = open ? 16 : 68;
    for (let i = 0; i < len; i++) {
      const t = i / SR;
      const env = Math.min(1, t / 0.002) * Math.exp(-t * decay);
      const v = svfLP(lp, svfHP(hp, rand(), 5800, 0.8), 11500, 0.7) * env * gain;
      addStereo(drumL, drumR, s0 + i, v, pan);
    }
  }

  function addSoftSwell(endSec, durSec = 1.6, gain = 0.09, peakHz = 2600) {
    const s0 = Math.floor((endSec - durSec) * SR);
    const len = Math.floor(durSec * SR);
    const lpL = createSVF();
    const lpR = createSVF();
    const hp = createSVF();
    for (let i = 0; i < len; i++) {
      const u = i / len;
      const env = Math.pow(u, 2.2) * (u > 0.97 ? (1 - u) / 0.03 : 1);
      const cut = 220 + Math.pow(u, 2.0) * peakHz;
      const n = svfHP(hp, rand(), 180, 0.7);
      const idx = s0 + i;
      if (idx >= 0 && idx < totalN) {
        padL[idx] += svfLP(lpL, n, cut, 1.4) * env * gain;
        padR[idx] += svfLP(lpR, rand(), cut * 1.04, 1.4) * env * gain;
      }
    }
  }

  function renderWav(reverbWet = 0.30, delayMix = 0.22, duckDepth = 0.36) {
    // Tempo-locked straight subdivisions (never dotted-8th fighting straight 8th arps!)
    const arpD1 = Math.round(beatSec * 0.5 * SR);
    const arpD2 = Math.round(beatSec * 1.0 * SR);
    const leadD1 = Math.round(beatSec * 1.0 * SR);
    const leadD2 = Math.round(beatSec * 2.0 * SR);
    const lpDelL = createSVF();
    const lpDelR = createSVF();
    const musL = new Float32Array(totalN);
    const musR = new Float32Array(totalN);
    for (let i = 0; i < totalN; i++) {
      let wL = 0, wR = 0;
      if (i >= arpD1) {
        wL += arpR[i - arpD1] * (delayMix * 0.85);
        wR += arpL[i - arpD1] * (delayMix * 0.78);
      }
      if (i >= arpD2) {
        wL += arpL[i - arpD2] * (delayMix * 0.36);
        wR += arpR[i - arpD2] * (delayMix * 0.34);
      }
      if (i >= leadD1) {
        wL += leadR[i - leadD1] * (delayMix * 0.62);
        wR += leadL[i - leadD1] * (delayMix * 0.56);
      }
      if (i >= leadD2) {
        wL += leadL[i - leadD2] * (delayMix * 0.26);
        wR += leadR[i - leadD2] * (delayMix * 0.24);
      }
      const fDelL = svfLP(lpDelL, wL, 2200, 0.72);
      const fDelR = svfLP(lpDelR, wR, 2200, 0.72);
      musL[i] = padL[i] + arpL[i] + leadL[i] + fDelL;
      musR[i] = padR[i] + arpR[i] + leadR[i] + fDelR;
    }

    const combDelays = [1553, 1789, 2063, 2377, 2719, 3109];
    const revL = new Float32Array(totalN);
    const revR = new Float32Array(totalN);
    for (let c = 0; c < combDelays.length; c++) {
      const d = combDelays[c];
      const fb = 0.69;
      const buf = new Float32Array(d);
      let ptr = 0;
      let lp = 0;
      const isR = c % 2 === 1;
      for (let i = 0; i < totalN; i++) {
        const inp = (musL[i] + musR[i]) * 0.5;
        const out = buf[ptr];
        lp += (out - lp) * 0.25;
        buf[ptr] = inp + lp * fb;
        ptr = (ptr + 1) % d;
        if (isR) revR[i] += lp * (reverbWet * 0.52);
        else revL[i] += lp * (reverbWet * 0.52);
      }
    }

    const rawL = new Float32Array(loopN);
    const rawR = new Float32Array(loopN);
    for (let i = 0; i < totalN; i++) {
      const duck = 1 - scEnv[i] * duckDepth;
      const l = drumL[i] + bassL[i] * (0.55 + 0.45 * duck) + (musL[i] + revL[i]) * (0.62 + 0.38 * duck);
      const r = drumR[i] + bassR[i] * (0.55 + 0.45 * duck) + (musR[i] + revR[i]) * (0.62 + 0.38 * duck);
      const dst = i % loopN;
      rawL[dst] += l;
      rawR[dst] += r;
    }

    const hpL = createSVF();
    const hpR = createSVF();
    const outL = new Float32Array(loopN);
    const outR = new Float32Array(loopN);
    let peak = 0.001;
    for (let i = 0; i < loopN; i++) {
      const sl = Math.tanh(svfHP(hpL, rawL[i], 28, 0.707) * 1.02);
      const sr = Math.tanh(svfHP(hpR, rawR[i], 28, 0.707) * 1.02);
      outL[i] = sl;
      outR[i] = sr;
      const a = Math.max(Math.abs(sl), Math.abs(sr));
      if (a > peak) peak = a;
    }

    const norm = 0.84 / peak;
    const dataBytes = loopN * 4;
    const wav = Buffer.alloc(44 + dataBytes);
    wav.write('RIFF', 0);
    wav.writeUInt32LE(36 + dataBytes, 4);
    wav.write('WAVE', 8);
    wav.write('fmt ', 12);
    wav.writeUInt32LE(16, 16);
    wav.writeUInt16LE(1, 20);
    wav.writeUInt16LE(2, 22);
    wav.writeUInt32LE(SR, 24);
    wav.writeUInt32LE(SR * 4, 28);
    wav.writeUInt16LE(4, 32);
    wav.writeUInt16LE(16, 34);
    wav.write('data', 36);
    wav.writeUInt32LE(dataBytes, 40);
    let off = 44;
    for (let i = 0; i < loopN; i++) {
      wav.writeInt16LE(Math.round(Math.max(-1, Math.min(1, outL[i] * norm)) * 32767), off);
      wav.writeInt16LE(Math.round(Math.max(-1, Math.min(1, outR[i] * norm)) * 32767), off + 2);
      off += 4;
    }
    return wav;
  }

  return { addPad, addBass, addPluck, addLead, addBell, addFeltPiano, addSoftKick, addSoftRim, addSoftHat, addSoftSwell, renderWav };
}

// =========================================================================
// 1. TWILIGHT SHRINE (FULL) — 84 BPM · F# minor · 48 Bars · 2:17 (137.14s)
// Arc: Intro (0-7) -> Theme A (8-15) -> Theme B (16-23) -> Bridge (24-31) -> Climax (32-39) -> Resolve (40-47)
// =========================================================================
function buildFull1() {
  const bpm = 84, beat = 60 / bpm, bar = beat * 4;
  const e = createEngine(48 * bar, bpm, 0x1100a1);

  const progA = [
    { bass: 42, chord: [54, 61, 64, 68], arp: [66, 68, 73, 76, 73, 68, 71, 73] }, // F#m9
    { bass: 38, chord: [50, 57, 61, 66], arp: [62, 66, 69, 73, 69, 66, 68, 69] }, // Dmaj7
    { bass: 45, chord: [52, 57, 59, 64], arp: [64, 69, 71, 76, 71, 69, 73, 76] }, // Aadd9
    { bass: 40, chord: [52, 56, 59, 64], arp: [64, 68, 71, 76, 71, 68, 71, 73] }, // E
  ];
  const progB = [
    { bass: 47, chord: [54, 59, 61, 66], arp: [66, 71, 73, 78, 73, 71, 69, 71] }, // Bm9
    { bass: 49, chord: [56, 61, 64, 68], arp: [68, 73, 76, 80, 76, 73, 71, 73] }, // C#m7
    { bass: 38, chord: [50, 57, 61, 66], arp: [62, 66, 69, 73, 76, 73, 69, 66] }, // Dmaj7
    { bass: 40, chord: [52, 56, 59, 66], arp: [64, 68, 71, 76, 78, 76, 71, 68] }, // Eadd9
  ];
  const progBridge = [
    { bass: 38, chord: [50, 57, 61, 66, 69], arp: [66, 69, 73, 78, 73, 69, 66, 69] }, // Dmaj7
    { bass: 40, chord: [52, 56, 61, 64, 68], arp: [68, 71, 76, 80, 76, 71, 68, 71] }, // E6
    { bass: 42, chord: [54, 57, 61, 64, 68], arp: [66, 69, 73, 76, 73, 69, 66, 69] }, // F#m9
    { bass: 49, chord: [56, 59, 64, 68, 71], arp: [68, 71, 76, 78, 76, 71, 68, 64] }, // C#m7
  ];

  const bellB = [
    [0, 81], [1.5, 78], [2.5, 76], [3.5, 73],
    [4, 76], [6, 80], [7, 78],
    [8, 73], [9.5, 76], [10.5, 78], [11.5, 81],
    [12, 80], [14, 76], [15, 73],
  ];
  const leadPeak = [
    [0.0, 2.2, 78], [2.5, 1.3, 76],
    [4.0, 1.8, 80], [6.0, 1.8, 76],
    [8.0, 1.4, 73], [9.5, 1.0, 76], [10.5, 1.4, 78],
    [12.0, 2.8, 80], [15.0, 0.9, 78],
  ];
  const bridgeChimes = [
    [0, 85], [2, 81], [4, 83], [6, 80],
    [8, 81], [10, 78], [12, 80], [14, 76],
  ];
  const bellPeak = [
    [2.0, 81], [3.0, 78], [6.0, 80], [7.0, 76],
    [10.0, 78], [11.0, 81], [14.0, 76], [15.0, 73],
  ];

  for (let b = 0; b < 48; b++) {
    const t0 = b * bar;
    const isIntro = b < 8;
    const isThemeA = b >= 8 && b < 16;
    const isThemeB = b >= 16 && b < 24;
    const isBridge = b >= 24 && b < 32;
    const isPeak = b >= 32 && b < 40;
    const isOutro = b >= 40;

    const p = (isThemeB || isPeak) ? progB[b % 4] : (isBridge ? progBridge[b % 4] : progA[b % 4]);
    const padGain = isPeak ? 0.20 : isThemeB ? 0.18 : isBridge ? 0.14 : isIntro ? (0.11 + b * 0.007) : (isOutro ? (0.16 - (b - 40) * 0.006) : 0.16);
    const cutMax = isPeak ? 1950 : isThemeB ? 1600 : isBridge ? 1150 : isIntro ? 1100 : 1450;
    const chord = (isThemeB || isPeak) ? [...p.chord, p.chord[0] + 12] : p.chord;

    e.addPad(t0, bar + 0.45, chord, padGain, isBridge ? 340 : 420, cutMax, 0.34, 0.85, isBridge ? (0.5 / bar) : (1 / bar));

    if (!isBridge || b >= 28) {
      const bassG = isBridge ? 0.22 : isPeak ? 0.36 : isIntro && b < 4 ? 0.24 : 0.33;
      e.addBass(t0, bar - 0.08, p.bass, bassG, 140, isPeak ? 390 : 320, 0.04, 0.22);
    }

    // Evolving stereo glass arpeggios (balanced L/R panning even on quarter-note sections!)
    const quarterOnly = (isIntro && b < 4) || isBridge || (isOutro && b >= 44);
    for (let s = 0; s < 8; s++) {
      if (quarterOnly && (s % 2 === 1)) continue;
      const pan = quarterOnly ? (((s >> 1) % 2 === 0) ? -0.30 : 0.30) : (s % 2 === 0 ? -0.35 : 0.35);
      const acc = s === 0 || s === 4 ? 1.0 : 0.74;
      const introRamp = (isIntro && b >= 4) ? (0.76 + (b - 4) * 0.08) : 1.0;
      const g = (isPeak ? 0.13 : isBridge ? 0.085 : isOutro ? 0.10 : 0.115) * acc * introRamp;
      const bright = isIntro && b >= 4 ? (1750 + (b - 4) * 180) : isPeak ? 2950 : isBridge ? 1900 : 2300;
      e.addPluck(t0 + s * (beat * 0.5), p.arp[s], g, pan, bright, isBridge ? 4.4 : 5.5);
    }

    // Gentle felt piano chords floating in the bridge
    if (isBridge) {
      e.addFeltPiano(t0, bar * 0.9, p.chord[1], 0.11, -0.18);
      e.addFeltPiano(t0 + beat * 2.0, beat * 1.9, p.chord[3], 0.095, 0.18);
    }
  }

  // Theme B bells (bars 16..23)
  for (const off of [16, 20]) {
    for (const [bt, n] of bellB) e.addBell(off * bar + bt * beat, n, off === 20 ? 0.105 : 0.085, bt % 2 === 0 ? -0.24 : 0.24, 2.2);
  }
  // Bridge dreamy chimes (bars 24..31) + soft swell into Climax @ Bar 32
  for (const off of [24, 28]) {
    for (const [bt, n] of bridgeChimes) e.addBell(off * bar + bt * beat, n, 0.075, bt % 2 === 0 ? 0.28 : -0.28, 2.5);
  }
  e.addSoftSwell(32 * bar, bar, 0.075, 2200);

  // Climax soaring analog lead + call-and-response starry bells (bars 32..39)
  for (const off of [32, 36]) {
    for (const [bt, durB, n] of leadPeak) {
      e.addLead(off * bar + bt * beat, durB * beat, n, off === 36 ? 0.13 : 0.11, 0.04, 1750);
    }
    for (const [bt, n] of bellPeak) e.addBell(off * bar + bt * beat, n, 0.085, bt % 2 === 0 ? -0.26 : 0.26, 2.0);
  }

  // Gentle closing bells in Outro bars 40..43
  for (const [bt, n] of [[0, 76], [2, 73], [4, 74], [6, 73], [8, 76], [10, 73], [12, 71]]) {
    e.addBell(40 * bar + bt * beat, n, 0.075, 0.15, 2.4);
  }

  return e.renderWav(0.36, 0.22, 0.0);
}

// =========================================================================
// 2. OBSIDIAN PULSE (FULL) — 96 BPM · D minor · 48 Bars · 2:00 (120.00s)
// Arc: Groove Intro (0-7) -> Groove A (8-15) -> Theme B Lead (16-23) -> Orbit Bridge (24-31) -> Peak (32-39) -> Cooldown (40-47)
// =========================================================================
function buildFull2() {
  const bpm = 96, beat = 60 / bpm, bar = beat * 4;
  const e = createEngine(48 * bar, bpm, 0x2200b2);

  // Distinct D minor harmonic identity + descending pulse arp contour
  const progA = [
    { bass: 38, chord: [53, 57, 60, 64], arp: [74, 69, 65, 69, 72, 69, 64, 69] }, // Dm9
    { bass: 46, chord: [50, 53, 57, 62], arp: [74, 70, 65, 70, 74, 69, 65, 69] }, // Bbmaj7
    { bass: 41, chord: [52, 57, 60, 65], arp: [72, 69, 65, 69, 76, 72, 69, 65] }, // Fmaj7
    { bass: 48, chord: [52, 55, 60, 64], arp: [72, 67, 64, 67, 74, 72, 67, 64] }, // C6
  ];
  const progB = [
    { bass: 46, chord: [50, 53, 57, 62], arp: [74, 70, 69, 65, 74, 70, 69, 72] }, // Bbmaj7
    { bass: 48, chord: [52, 55, 60, 64], arp: [76, 72, 67, 64, 74, 72, 67, 69] }, // C6
    { bass: 45, chord: [52, 55, 60, 64], arp: [76, 72, 69, 64, 79, 76, 72, 69] }, // Am7
    { bass: 38, chord: [53, 57, 60, 64], arp: [74, 72, 69, 65, 76, 74, 72, 69] }, // Dm9
  ];
  const progBridge = [
    { bass: 43, chord: [53, 55, 58, 62], arp: [74, 70, 67, 62, 74, 70, 67, 70] }, // Gm9
    { bass: 45, chord: [52, 55, 60, 64], arp: [76, 72, 69, 64, 76, 72, 69, 72] }, // Am7
    { bass: 46, chord: [50, 53, 57, 62], arp: [74, 70, 69, 65, 77, 74, 70, 69] }, // Bbmaj7
    { bass: 48, chord: [53, 55, 60, 65], arp: [77, 74, 72, 67, 79, 77, 74, 72] }, // Csus4
  ];

  const leadB1 = [
    [0.0, 1.4, 74], [1.5, 0.9, 72], [2.5, 1.3, 69],
    [4.0, 1.4, 72], [5.5, 0.9, 76], [6.5, 1.4, 74],
    [8.0, 1.4, 76], [9.5, 0.9, 77], [10.5, 1.3, 72],
    [12.0, 2.2, 69], [14.5, 1.2, 72],
  ];
  const leadPeak = [
    [0.0, 1.4, 77], [1.5, 0.9, 74], [2.5, 1.3, 72],
    [4.0, 1.4, 76], [5.5, 0.9, 79], [6.5, 1.4, 76],
    [8.0, 1.4, 79], [9.5, 0.9, 81], [10.5, 1.3, 76],
    [12.0, 2.4, 74], [14.5, 1.2, 72],
  ];

  for (let b = 0; b < 48; b++) {
    const t0 = b * bar;
    const isIntro = b < 8;
    const isGrooveA = b >= 8 && b < 16;
    const isThemeB = b >= 16 && b < 24;
    const isBridge = b >= 24 && b < 32;
    const isPeak = b >= 32 && b < 40;
    const isOutro = b >= 40;

    const p = (isThemeB || isPeak) ? progB[b % 4] : (isBridge ? progBridge[b % 4] : progA[b % 4]);
    const lift = isPeak ? 1.18 : isThemeB ? 1.10 : isBridge ? 0.92 : 1.0;

    // Intro opens dark & hypnotic (low filtered pad + full rhythm pocket right from beat 1!)
    const padGain = isIntro && b < 4 ? 0.095 : 0.16 * lift;
    const padCutMin = isIntro && b < 4 ? 260 : isBridge ? 380 : 540;
    const padCutMax = isIntro && b < 4 ? 760 : isPeak ? 2050 : isBridge ? 1280 : 1650 * lift;

    e.addPad(
      t0, bar + 0.3,
      (isThemeB || isPeak) ? [...p.chord, p.chord[0] + 12] : p.chord,
      padGain,
      padCutMin,
      padCutMax,
      isBridge ? 0.36 : 0.20,
      isBridge ? 0.72 : 0.48,
      isBridge ? (0.5 / bar) : (1 / bar)
    );

    if (isBridge) {
      e.addBass(t0, bar - 0.08, p.bass, 0.31, 150, 320, 0.04, 0.18);
    } else {
      // Keep low end grounded: never leap high bass notes (Bb2/C3) up into mid-range C4
      const bass2 = (b % 2 === 1 && p.bass <= 42) ? (p.bass + 12) : p.bass;
      e.addBass(t0, beat * 2.4, p.bass, 0.38, 210, isPeak ? 620 : 540, 0.012, 0.09);
      e.addBass(t0 + beat * 2.5, beat * 1.45, bass2, 0.32, 230, isPeak ? 680 : 590, 0.012, 0.09);
    }

    // Bars 0..3 stay pure dark bass+drum groove; descending plucks sweep in at bar 4!
    if (!(isIntro && b < 4)) {
      const qOnly = isOutro && b >= 44;
      for (let s = 0; s < 8; s++) {
        if (qOnly && s % 2 === 1) continue;
        const pan = qOnly ? (((s >> 1) % 2 === 0) ? -0.28 : 0.28) : (s % 2 === 0 ? -0.32 : 0.32);
        const bright = isIntro ? (1450 + (b - 4) * 260) : isPeak ? 3200 : isBridge ? 2050 : 2450;
        const g = (isIntro ? 0.085 : isBridge ? 0.095 : 0.115) * (s % 2 === 0 ? 1.0 : 0.74) * lift;
        e.addPluck(t0 + s * (beat * 0.5), p.arp[s], g, pan, bright, isBridge ? 5.2 : 6.4);
      }
    }

    // Signature downtempo percussion enters right at 0:00 (absent during drumless bridge!)
    if (!isBridge) {
      const kG = isIntro && b < 4 ? 0.40 : isOutro && b >= 44 ? 0.30 : isPeak ? 0.48 : 0.44;
      e.addSoftKick(t0 + beat * 0.0, kG, isIntro && b < 4 ? 0.32 : 0.38);
      // Grounded single beat-1 kick in final 4 outro bars so it winds down cleanly without stumbling
      if (!(isOutro && b >= 44)) {
        e.addSoftKick(t0 + beat * 2.5, kG * 0.82, 0.30);
      }
      if (isIntro || isGrooveA || isThemeB || isPeak || (isOutro && b < 44)) {
        const rG = isIntro && b < 4 ? 0.14 : isPeak ? 0.21 : 0.18;
        e.addSoftRim(t0 + beat * 1.0, rG, -0.10);
        e.addSoftRim(t0 + beat * 3.0, rG * 1.08, 0.10);
        for (let bt = 0; bt < 4; bt++) {
          const hG = (bt === 3 ? 0.070 : 0.052) * (isIntro && b < 4 ? 0.78 : isPeak ? 1.12 : 1.0);
          e.addSoftHat(t0 + bt * beat + beat * 0.5, bt === 3, hG, bt % 2 === 0 ? 0.20 : -0.18);
        }
      }
      if (b === 3 || b === 7 || b === 15) {
        e.addSoftRim(t0 + beat * 3.5, 0.13, 0.06);
      }
    }
    if (b === 31) {
      e.addSoftRim(t0 + beat * 3.0, 0.15, -0.06);
      e.addSoftRim(t0 + beat * 3.5, 0.18, 0.08);
    }
  }

  // Theme B lead (bars 16..23)
  for (const off of [16, 20]) {
    for (const [bt, durB, n] of leadB1) e.addLead(off * bar + bt * beat, durB * beat, n, off === 20 ? 0.13 : 0.11, 0.06, 1700);
  }
  // Bridge dreamy bells + exact 4-beat swell back into Peak @ Bar 32
  for (const off of [24, 28]) {
    for (const [bt, n] of [[0, 74], [2, 70], [4, 76], [6, 72], [8, 74], [10, 77], [12, 79], [14, 74]]) {
      e.addBell(off * bar + bt * beat, n, 0.08, bt % 2 === 0 ? -0.22 : 0.22, 2.0);
    }
  }
  e.addSoftSwell(32 * bar, bar, 0.09, 2800);

  // Peak soaring melody (bars 32..35 leadB1, bars 36..39 elevated leadPeak + bell sparkle!)
  for (const [bt, durB, n] of leadB1) e.addLead(32 * bar + bt * beat, durB * beat, n, 0.135, 0.05, 1950);
  for (const [bt, durB, n] of leadPeak) {
    e.addLead(36 * bar + bt * beat, durB * beat, n, 0.145, -0.04, 2150);
    e.addBell(36 * bar + bt * beat, n, 0.065, 0.24, 1.5);
  }

  return e.renderWav(0.30, 0.21, 0.36);
}

// =========================================================================
// 3. STARLIGHT EMBERS (FULL) — 76 BPM · B minor / D major · 48 Bars · 2:31 (151.58s)
// Arc: Solo Felt Intro (0-7) -> Warm Pads (8-15) -> Night Sky B (16-23) -> Snowfall Bridge (24-31) -> Starlight Bloom (32-39) -> Hearth Outro (40-47)
// =========================================================================
function buildFull3() {
  const bpm = 76, beat = 60 / bpm, bar = beat * 4;
  const e = createEngine(48 * bar, bpm, 0x3300c3);

  const progA = [
    { bass: 47, chord: [54, 59, 61, 66], piano: [59, 62, 66, 69], arp: [71, 73, 78, 81] }, // Bm9
    { bass: 43, chord: [50, 55, 59, 66], piano: [55, 59, 62, 66], arp: [67, 71, 74, 78] }, // Gmaj7
    { bass: 38, chord: [50, 57, 61, 64], piano: [57, 61, 64, 66], arp: [69, 73, 76, 78] }, // Dmaj9
    { bass: 45, chord: [52, 57, 59, 64], piano: [57, 59, 64, 69], arp: [69, 71, 76, 81] }, // Aadd9
  ];
  const progB = [
    { bass: 40, chord: [52, 55, 59, 66], piano: [55, 59, 62, 66], arp: [67, 71, 74, 78] }, // Em9
    { bass: 42, chord: [54, 57, 61, 64], piano: [57, 61, 64, 69], arp: [69, 73, 76, 81] }, // F#m7
    { bass: 43, chord: [50, 55, 59, 66], piano: [55, 59, 62, 66], arp: [67, 71, 74, 78] }, // Gmaj7
    { bass: 45, chord: [52, 57, 62, 64], piano: [57, 62, 64, 69], arp: [69, 74, 76, 81] }, // Asus4
  ];
  const progBridge = [
    { bass: 38, chord: [50, 57, 61, 66], piano: [57, 61, 62, 66], arp: [74, 78, 81, 85] }, // Dmaj7
    { bass: 45, chord: [52, 57, 61, 64], piano: [57, 61, 64, 68], arp: [73, 76, 81, 83] }, // Aadd9
    { bass: 43, chord: [50, 55, 59, 66], piano: [55, 59, 62, 66], arp: [71, 74, 78, 81] }, // Gmaj7
    { bass: 42, chord: [54, 57, 61, 64], piano: [57, 61, 64, 66], arp: [73, 76, 78, 81] }, // F#m7
  ];

  const melA = [
    [0.5, 1.4, 73], [2.0, 1.5, 74], [3.5, 0.8, 73],
    [4.5, 1.8, 71], [6.5, 1.4, 69],
    [8.0, 1.6, 66], [10.0, 1.2, 69], [11.5, 0.8, 71],
    [12.5, 2.5, 69],
  ];
  const melB = [
    [0.0, 1.4, 74], [1.5, 1.4, 76], [3.0, 1.3, 78],
    [4.5, 1.8, 76], [6.5, 1.4, 73],
    [8.0, 1.8, 74], [10.0, 1.3, 71], [11.5, 0.9, 69],
    [12.5, 2.8, 73],
  ];
  const melBridge = [
    [0.5, 1.8, 78], [2.5, 1.4, 76],
    [4.5, 1.8, 73], [6.5, 1.4, 76],
    [8.0, 1.6, 74], [10.0, 1.4, 71],
    [12.0, 2.8, 73],
  ];

  for (let b = 0; b < 48; b++) {
    const t0 = b * bar;
    const isIntro = b < 8;
    const isThemeA = b >= 8 && b < 16;
    const isThemeB = b >= 16 && b < 24;
    const isBridge = b >= 24 && b < 32;
    const isPeak = b >= 32 && b < 40;
    const isOutro = b >= 40;

    const p = (isThemeB || isPeak) ? progB[b % 4] : (isBridge ? progBridge[b % 4] : progA[b % 4]);

    // Velvet analog synth pads (whisper quiet in intro bars 0..3, lush in Peak!)
    const padG = isIntro && b < 4 ? 0.055 : isPeak ? 0.18 : isThemeB ? 0.15 : isOutro && b >= 44 ? 0.08 : 0.12;
    const padCut = isPeak ? 1550 : isThemeB ? 1280 : isBridge ? 1150 : 960;
    e.addPad(t0, bar + 0.55, isPeak ? [...p.chord, p.chord[0] + 12] : p.chord, padG, 340, padCut, 0.38, 0.95, 0.5 / bar);

    if (!isIntro || b >= 4) {
      e.addBass(t0, bar - 0.1, p.bass, isPeak ? 0.32 : isOutro && b >= 44 ? 0.18 : 0.27, 130, isPeak ? 320 : 260, 0.04, 0.22);
    }

    // Tight harp-brushed felt piano chords (exact 16th-note arpeggio in Bridge!)
    p.piano.forEach((n, idx) => {
      e.addFeltPiano(t0 + idx * (isBridge ? (beat * 0.25) : 0.018), bar * 0.88, n, isBridge ? 0.12 : 0.135, -0.22 + idx * 0.14);
    });
    if (!isBridge) {
      e.addFeltPiano(t0 + beat * 2.0, beat * 1.8, p.piano[2], 0.085, 0.12);
    }

    // Starry glass-pluck sparkles
    if (b >= 8 && !(isOutro && b >= 44)) {
      const steps = isPeak ? 8 : 4;
      for (let s = 0; s < steps; s++) {
        const note = p.arp[s % p.arp.length];
        const ts = isPeak ? (s * 0.5) * beat : (s * 1.0 + 0.5) * beat;
        e.addPluck(t0 + ts, note, isPeak ? 0.095 : isBridge ? 0.085 : 0.075, s % 2 === 0 ? -0.36 : 0.36, isPeak ? 2550 : 2150, 4.8);
      }
    }
  }

  // Felt piano melodies across the full arc
  for (const off of [0, 4, 8, 12, 40]) {
    const g = off === 0 ? 0.145 : off === 40 ? 0.14 : 0.165;
    for (const [bt, durB, n] of melA) e.addFeltPiano(off * bar + bt * beat, durB * beat, n, g, 0.08);
  }
  // Quiet closing phrase bars 44..47 anchored cleanly on strong beats
  for (const [bt, durB, n] of [[0.0, 1.8, 73], [2.0, 1.8, 74], [4.0, 2.6, 71], [8.0, 2.6, 69], [12.0, 3.5, 66]]) {
    e.addFeltPiano(44 * bar + bt * beat, durB * beat, n, 0.13, 0.05);
  }

  // Night Sky B (bars 16..23)
  for (const off of [16, 20]) {
    for (const [bt, durB, n] of melB) {
      e.addFeltPiano(off * bar + bt * beat, durB * beat, n, 0.17, 0.06);
      if (off === 20) e.addBell(off * bar + bt * beat, n + 12, 0.055, -0.24, 1.9);
    }
  }

  // Snowfall Bridge (bars 24..31)
  for (const off of [24, 28]) {
    for (const [bt, durB, n] of melBridge) {
      e.addFeltPiano(off * bar + bt * beat, durB * beat, n, 0.155, -0.05);
      e.addBell(off * bar + bt * beat, n + 12, 0.05, 0.25, 2.2);
    }
  }
  e.addSoftSwell(32 * bar, bar, 0.065, 1900);

  // Starlight Bloom Peak (bars 32..39): felt piano + singing warm analog synth lead!
  for (const off of [32, 36]) {
    for (const [bt, durB, n] of melB) {
      e.addFeltPiano(off * bar + bt * beat, durB * beat, n, 0.16, -0.08);
      e.addLead(off * bar + bt * beat, durB * beat, n, off === 36 ? 0.115 : 0.09, 0.10, 1450);
      if (off === 36) e.addBell(off * bar + bt * beat, n + 12, 0.065, -0.25, 2.0);
    }
  }

  return e.renderWav(0.39, 0.20, 0.0);
}

// =========================================================================
// 4. AURORA HORIZON (FULL) — 108 BPM · G major / E minor · 48 Bars · 1:46.7 (106.67s)
// Arc: Shimmer Intro (0-7) -> Drive A (8-15) -> Chorus B (16-23) -> Zero-G Bridge (24-31) -> Grand Finale (32-39) -> Calm Landing (40-47)
// =========================================================================
function buildFull4() {
  const bpm = 108, beat = 60 / bpm, bar = beat * 4;
  const e = createEngine(48 * bar, bpm, 0x4400d4);

  // Bright uplifting G major / E minor horizon key + rising octave-sparkle arp
  const progA = [
    { bass: 48, chord: [52, 55, 59, 62], arp: [60, 67, 71, 74, 76, 74, 71, 67] }, // Cmaj9
    { bass: 38, chord: [54, 57, 59, 62], arp: [62, 69, 71, 74, 78, 74, 71, 69] }, // D6
    { bass: 40, chord: [55, 59, 62, 66], arp: [64, 71, 74, 78, 79, 78, 74, 71] }, // Em9
    { bass: 43, chord: [54, 59, 62, 67], arp: [67, 71, 74, 78, 83, 78, 74, 71] }, // Gmaj7
  ];
  const progB = [
    { bass: 43, chord: [54, 59, 62, 67, 74], arp: [67, 71, 74, 79, 83, 79, 74, 71] }, // Gmaj7
    { bass: 38, chord: [54, 57, 62, 64, 69], arp: [66, 69, 74, 76, 81, 76, 74, 69] }, // Dadd9
    { bass: 40, chord: [55, 59, 62, 66, 71], arp: [64, 71, 74, 78, 79, 78, 74, 71] }, // Em9
    { bass: 48, chord: [52, 55, 59, 62, 67], arp: [60, 67, 71, 74, 79, 74, 71, 67] }, // Cmaj9
  ];
  const progBridge = [
    { bass: 45, chord: [52, 55, 59, 64], arp: [69, 72, 76, 79, 76, 72, 69, 72] }, // Am9
    { bass: 40, chord: [52, 55, 59, 62], arp: [67, 71, 74, 79, 74, 71, 67, 71] }, // Em7
    { bass: 48, chord: [52, 55, 59, 62], arp: [67, 71, 74, 79, 83, 79, 74, 71] }, // Cmaj9
    { bass: 38, chord: [55, 57, 62, 67], arp: [69, 74, 76, 79, 81, 79, 74, 69] }, // Dsus4
  ];

  const hookB = [
    [0.0, 0.9, 74], [1.0, 0.9, 78], [2.0, 1.8, 79],
    [4.0, 0.9, 78], [5.0, 0.9, 74], [6.0, 1.8, 76],
    [8.0, 0.9, 74], [9.0, 0.9, 76], [10.0, 1.8, 83],
    [12.0, 1.8, 81], [14.0, 1.8, 79],
  ];
  const hookFinale = [
    [0.0, 0.9, 79], [1.0, 0.9, 81], [2.0, 1.8, 83],
    [4.0, 0.9, 81], [5.0, 0.9, 78], [6.0, 1.8, 74],
    [8.0, 0.9, 76], [9.0, 0.9, 79], [10.0, 1.8, 86],
    [12.0, 1.8, 83], [14.0, 1.8, 79],
  ];

  for (let b = 0; b < 48; b++) {
    const t0 = b * bar;
    const isIntro = b < 8;
    const isDriveA = b >= 8 && b < 16;
    const isChorus = b >= 16 && b < 24;
    const isBridge = b >= 24 && b < 32;
    const isFinale = b >= 32 && b < 40;
    const isOutro = b >= 40;

    const p = (isChorus || isFinale) ? progB[b % 4] : (isBridge ? progBridge[b % 4] : progA[b % 4]);
    const lift = isFinale ? 1.22 : isChorus ? 1.14 : isBridge ? 0.94 : 1.0;

    // Intro opens airy & shimmering (sweeping aurora filter + full 8th arps + high bells, no bass until bar 4!)
    const cutMin = isIntro && b < 4 ? (340 + b * 120) : isFinale ? 950 : isChorus ? 820 : isBridge ? (420 + (b - 24) * 75) : 580;
    const cutMax = isIntro && b < 4 ? (1250 + b * 240) : isFinale ? 2650 : isChorus ? 2250 : isBridge ? (1250 + (b - 24) * 140) : 1650;
    e.addPad(t0, bar + 0.22, p.chord, (isIntro && b < 4 ? 0.13 : 0.175) * lift, cutMin, cutMax, isBridge ? 0.34 : 0.16, isBridge ? 0.65 : 0.40, 1 / bar);

    if (isBridge) {
      e.addBass(t0, bar - 0.08, p.bass, 0.32, 160, 360 + (b - 24) * 40, 0.04, 0.16);
    } else if (!(isIntro && b < 4)) {
      // Musical bass turnaround on beat 4: octave lift on low roots, warm fifth drop on C3 (48 -> 43)
      const bassTurn = b % 2 === 1 ? (p.bass >= 46 ? 43 : p.bass + 12) : p.bass;
      e.addBass(t0 + beat * 0.0, beat * 1.9, p.bass, 0.39, 230, isFinale ? 780 : 680, 0.012, 0.08);
      e.addBass(t0 + beat * 2.0, beat * 0.95, p.bass, 0.35, 230, 640, 0.012, 0.08);
      e.addBass(t0 + beat * 3.0, beat * 0.95, bassTurn, 0.34, 260, 740, 0.012, 0.08);
    }

    // Sparkling full 8th-note aurora arpeggio sweeps open right from 0:00 (balanced L/R in Outro!)
    const qOnly = isOutro && b >= 44;
    for (let s = 0; s < 8; s++) {
      if (qOnly && s % 2 === 1) continue;
      const pan = qOnly ? (((s >> 1) % 2 === 0) ? -0.32 : 0.32) : (s % 2 === 0 ? -0.36 : 0.36);
      const bright = isIntro && b < 4 ? (1500 + b * 360) : isFinale ? 3600 : isChorus ? 3200 : isBridge ? (1900 + (b - 24) * 180) : 2500;
      e.addPluck(t0 + s * (beat * 0.5), p.arp[s], 0.125 * (s % 2 === 0 ? 1.0 : 0.78) * lift, pan, bright, 6.8);
    }

    // Sparkling aurora horizon intro bells on bars 0..3 so 0:00 is unmistakable
    if (isIntro && b < 4) {
      e.addBell(t0, p.arp[4], 0.075, b % 2 === 0 ? -0.26 : 0.26, 1.9);
      e.addBell(t0 + beat * 2.0, p.arp[3], 0.065, b % 2 === 0 ? 0.26 : -0.26, 1.7);
    }

    // Restrained warm synthwave pulse (heartbeat kick in bars 0..3, full groove at bar 4!)
    if (!isBridge && !(isOutro && b >= 44)) {
      const kG = isIntro && b < 4 ? 0.26 : isIntro ? 0.36 : isFinale ? 0.48 : isChorus ? 0.45 : 0.39;
      for (let bt = 0; bt < 4; bt++) {
        e.addSoftKick(t0 + bt * beat, kG, isFinale ? 0.44 : isIntro ? 0.24 : 0.38);
        if (!isIntro || b >= 4) {
          if (bt === 1 || bt === 3) e.addSoftRim(t0 + bt * beat, isFinale ? 0.20 : 0.16, bt === 1 ? -0.08 : 0.08);
          e.addSoftHat(t0 + bt * beat + beat * 0.5, bt === 3, isFinale ? 0.072 : 0.052, bt % 2 === 0 ? 0.18 : -0.18);
        }
      }
      if (b === 3) {
        e.addSoftRim(t0 + beat * 3.0, 0.13, -0.06);
        e.addSoftRim(t0 + beat * 3.5, 0.16, 0.06);
      } else if (b === 7 || b === 15) {
        e.addSoftRim(t0 + beat * 3.5, 0.14, 0.06);
      }
    }
    if (b === 31) {
      e.addSoftRim(t0 + beat * 3.0, 0.16, -0.06);
      e.addSoftRim(t0 + beat * 3.5, 0.20, 0.08);
    }
  }

  // Chorus B melodic hook (bars 16..23)
  for (const off of [16, 20]) {
    for (const [bt, durB, n] of hookB) e.addLead(off * bar + bt * beat, durB * beat, n, off === 20 ? 0.14 : 0.115, 0.0, 2050);
  }
  // Zero-G Bridge bells + exact 4-beat riser swell into Grand Finale @ Bar 32
  for (const off of [24, 28]) {
    for (const [bt, n] of [[0, 79], [2, 83], [4, 78], [6, 74], [8, 79], [10, 83], [12, 81], [14, 79]]) {
      e.addBell(off * bar + bt * beat, n, 0.078, bt % 2 === 0 ? -0.25 : 0.25, 1.8);
    }
  }
  e.addSoftSwell(32 * bar, bar, 0.11, 3400);

  // Grand Finale (bars 32..35 hookB, bars 36..39 soaring hookFinale + octave bells!)
  for (const [bt, durB, n] of hookB) e.addLead(32 * bar + bt * beat, durB * beat, n, 0.145, -0.04, 2250);
  for (const [bt, durB, n] of hookFinale) {
    e.addLead(36 * bar + bt * beat, durB * beat, n, 0.155, 0.04, 2450);
    e.addBell(36 * bar + bt * beat, n, 0.075, -0.22, 1.5);
  }

  return e.renderWav(0.30, 0.22, 0.40);
}

mkdirSync(OUT_DIR, { recursive: true });
const tracks = [
  { file: '01-twilight-shrine-full.wav', label: 'Twilight Shrine (Full · 84 BPM · 48 Bars)', fn: buildFull1 },
  { file: '02-obsidian-pulse-full.wav',  label: 'Obsidian Pulse (Full · 96 BPM · 48 Bars)', fn: buildFull2 },
  { file: '03-starlight-embers-full.wav', label: 'Starlight Embers (Full · 76 BPM · 48 Bars)', fn: buildFull3 },
  { file: '04-aurora-horizon-full.wav',  label: 'Aurora Horizon (Full · 108 BPM · 48 Bars)', fn: buildFull4 },
];

for (const tr of tracks) {
  const t0 = Date.now();
  const wav = tr.fn();
  const p = join(OUT_DIR, tr.file);
  writeFileSync(p, wav);
  const sec = ((wav.length - 44) / (SR * 4));
  const mm = Math.floor(sec / 60);
  const ss = String(Math.floor(sec % 60)).padStart(2, '0');
  console.log(`Rendered ${tr.file} (${mm}:${ss}, ${(wav.length / 1024 / 1024).toFixed(1)} MB) in ${Date.now() - t0}ms — ${tr.label}`);
}
