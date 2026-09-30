## Summary

Brief description of what changes this PR introduces.

## Target Environment

- [ ] Modern Multi-Loader (`stonecutter/`) — Fabric & NeoForge
- [ ] Legacy Forge 1.8.9 (`forge/1.8.9/`)
- [ ] Build tooling / CI / Workflows

## Verification & Testing

- [ ] Modern matrix build passes: `./gradlew chiseledBuildAndCollect`
- [ ] Legacy 1.8.9 build passes: `./gradlew build --no-daemon`
- [ ] Verified in-game client run
- [ ] Stonecutter conditional comments (`//? if ...`) preserved across all target versions
- [ ] Zero game-loop tick latency or performance degradation introduced

## Checklist

- [ ] Follows conventions in `AGENTS.md` and `CONTRIBUTING.md`
- [ ] No hardcoded personal or machine-specific filesystem paths
