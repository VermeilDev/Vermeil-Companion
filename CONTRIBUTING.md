# Contributing to Vermeil Companion

Vermeil Companion is an open-source project guided by its creator and project lead. The source code is publicly accessible for auditability, privacy verification, and personal forks.

---

## 🚫 Closed Contribution Policy

To maintain architectural cohesion across loaders and keep maintenance sustainable, Vermeil Companion does not accept external code contributions:

- **No Pull Requests**: Unsolicited PRs, automated dependency bumps, or refactors will be closed without review.
- **No External Commits**: All codebase changes are directed and maintained by the creator and project lead.

If you wish to make custom changes, add new features, or experiment with the code, you are encouraged to **fork the repository** under the terms of the [GNU General Public License v3.0](LICENSE).

---

## 💬 How to Participate

Community participation is welcomed in non-code formats:

- **Bug Reports**: Open an issue on GitHub detailing the observed behavior, reproduction steps, Minecraft release, loader (Fabric, NeoForge, Forge 1.8.9), and relevant crash/client logs.
- **Feature Suggestions**: Open an issue describing what you would like to see and how it aligns with Vermeil's client integration design.

All participants in GitHub Issues and discussions are expected to adhere to our [Community Code of Conduct](CODE_OF_CONDUCT.md).

---

## 🛠️ Architecture & Building from Source

If you want to build and run the companion mod locally for your own personal use or fork:

### Modern Multi-Loader Matrix (`stonecutter/`)
- Compiles across **Fabric** and **NeoForge** for Minecraft releases `1.21.11`, `26.1`, `26.2`, `26.3`.
- Requires **JDK 25** (Adoptium Temurin).
- Build all jars:
  ```bash
  cd stonecutter
  ./gradlew chiseledBuildAndCollect
  ```
  Artifacts will be emitted to `stonecutter/build/libs/`.

### Legacy PvP Forge 1.8.9 (`forge/1.8.9/`)
- Classic **ForgeGradle 2** on **Gradle 3.1**, running on **JDK 8**.
- Build jar:
  ```bash
  cd forge/1.8.9
  ./gradlew setupDecompWorkspace --no-daemon
  ./gradlew build --no-daemon
  ```
