# Vermeil Companion — Lobby Soundtrack License & Provenance

The four original lobby soundtrack tracks bundled with **Vermeil Companion** are dedicated to the public domain under **CC0 1.0 Universal**, separate from the mod's **GPL-3.0-or-later** Java source code.

## License Summary

- **Audio License:** [CC0 1.0 Universal (Public Domain Dedication)](https://creativecommons.org/publicdomain/zero/1.0/)
- **Code License:** GNU General Public License v3.0 or later ([LICENSE](./LICENSE))
- **GPL Separation:** The audio files are procedurally rendered output and standalone data assets; they are **not** subject to the GPL-3.0 copyleft requirements that apply to the mod's Java source code.
- **Origin & Method:** Procedurally synthesized for **Vermeil Launcher & Vermeil Companion** (`VermeilDev`, 2026) using deterministic Node.js DSP code (`scripts/gen-lobby-music.mjs`) written with AI assistance under human direction and curation. Uses **zero third-party audio samples** and **zero neural/diffusion audio models**.

## Streamers, YouTubers & Content Creators (DMCA-Free FAQ)

- **Can I stream or record Minecraft videos with Vermeil's lobby music playing?**  
  Yes — freely, including monetized YouTube videos, Twitch streams, and VODs, with **no attribution required** and **no DMCA claims from VermeilDev**.
- **Are these tracks registered with YouTube Content ID or any rights agency?**  
  **No.** VermeilDev will never register these tracks with Content ID, AdRev, TuneCore, DistroKid Content ID, or any collecting society.
- **What if an automated third-party troll falsely claims a track?**  
  Dispute the claim citing this repository, the public release tag, the reproducible generator script (`scripts/gen-lobby-music.mjs`), and the SHA-256 master hashes below.

## Tracklist & Reproducible Provenance (Node.js v24.18.0 · 48 kHz Stereo)

| # | Title | Key | BPM | Length | 48 kHz Master WAV SHA-256 | Bundled Ogg Vorbis (`q4`) SHA-256 |
| :-: | :--- | :--- | :-: | :-: | :--- | :--- |
| 1 | **Twilight Shrine** | F# minor | 84 | 2:17 | `5527a44f7d8025a9696cffb6f103c92240df2ac47065d08241afd548cd415210` | `37101c6aa36a71b2acd7b2aa7d5da613bc2d5bd421c7b32f51e1999d88ce1d44` |
| 2 | **Obsidian Pulse** | D minor | 96 | 2:00 | `5be88e7b8e655982dc247772518732c3652ee6e8fb10b22d75c3eb86a8da6348` | `62fdfb6d6cf5062374918a536188461e57ca9d6f5587e8673d9a443bbfac9ee6` |
| 3 | **Starlight Embers** | B minor | 76 | 2:31 | `d4419aa42be9a03e8d5b856538dd137ef7351cbcfbfab62cdad5785fa02ea17b` | `f29f2cc8ad8135e4158624adc1bc60e8bd22dd1b26aa31a6e787cbfb9c3f791f` |
| 4 | **Aurora Horizon** | G major / E minor | 108 | 1:46 | `fc8353de0d28e1e5f4906f25d45e20a5ef8a3963e36522ffa0676f570ac41d74` | `b1fb0f57bd81f83365300fbd896f531f96fa9663bcd4c45d0cfe2f23860bf500` |

### Regenerating the Masters Locally

```bash
node scripts/gen-lobby-music.mjs ./out-lobby-music
```

The script uses only Node.js built-in modules (`node:fs`, `node:path`) with fixed PRNG seeds (`0x1100a1`, `0x2200b2`, `0x3300c3`, `0x4400d4`) and zero external dependencies.
