# Efficiency handoff (scripts / workflows / termux)

## Files changed (ownership: `scripts/**`, `.github/workflows/**`, `termux/**`)
- `scripts/deploy-phone.ps1` — rewritten fast deploy (single SSH connection, hash-gated jar/CoreProxy, parallel port wait, error summary, `-DryRun`).
- `scripts/hot-reload-dungeon.ps1` — thin wrapper around `deploy-phone.ps1 -Mode dungeon`.
- `termux/start.sh`, `termux/restart-role.sh`, `termux/stop.sh`, `termux/run-game-inside.sh` — faster wait/stop, optional `JAVA_FAST_START=1`.
- `termux/README.md` — usage notes.
- `.github/workflows/ci.yml` — Gradle cache, narrower Gradle tasks, cached third-party runtime files, faster 7z, no artifact recompression.
- Audited but intentionally unchanged: `scripts/verify.ps1`, `scripts/check-phone-logs.ps1`, `scripts/start-all.ps1`, `scripts/stage-runtime.sh`, `termux/status.sh`. No blocking flaws found there.

## Phone deploy (`scripts/deploy-phone.ps1`)
```powershell
.\scripts\deploy-phone.ps1                       # full: build + sync + restart all
.\scripts\deploy-phone.ps1 -Mode dungeon          # build + sync + restart dungeon only
.\scripts\deploy-phone.ps1 -Mode hot -NoBuild     # fastest: jar-only reload (scripts must be synced once)
.\scripts\deploy-phone.ps1 -Mode full -DryRun     # local-only plan, no network/phone changes
```
Switches: `-NoBuild`, `-Force` (always send jar/CoreProxy), `-SkipProxy` (full mode: don't build/sync CoreProxy), `-DryRun`, `-PhoneHost`, `-Port`, `-KeyPath`, `-WaitSeconds` (full mode, default 180).

How it works / interfaces:
- One SSH connection does everything: local staging dir → `tar.exe -cf payload.tar` → `ssh -T` stdin tar stream → remote command extracts to `~/.deploy-stage` → runs `.deploy/run.sh` (mode-specific) → remote helper applies files, restarts, waits ports, prints ping + error summary, cleans stage via EXIT trap.
- Remote helper is self-contained (no repo changes needed on phone beyond `~/justenoughhypixel/termux` scripts, which it creates/copies itself).
- Jar/CoreProxy skipping state: `%LOCALAPPDATA%\JustEnoughHypixel\deploy-state.json` (`phone`, `port`, `jar`, `proxy`, `updatedAt`). It is written only after a successful deploy. First run (or new phone/port / `-Force`) sends the jar once.
- Safety: remote helper always verifies remote sha256 of jar/proxy against expected local hash before applying anything. If the phone drifted (exit code 3 `MISMATCH:...`), it touches nothing; PS automatically retries once with full jar+proxy upload. A stage-path hash mismatch (`STAGE_HASH_MISMATCH`) or missing payload exits 11.
- Full mode builds `:server:shadowJar :core-proxy:shadowJar` (unless `-SkipProxy`) and atomically `mv`s `.jar` from stage to `AscentRuntime/jars/` / `plugins/`. Under `-NoBuild`, CoreProxy is only synced if newer than all proxy-related `src/` dirs (otherwise skipped as stale with a warning).
- `hot` mode sends only the server jar (if changed) + helper, assuming scripts were synced by a prior `full`/`dungeon` run; if remote `restart-role.sh` is missing it exits 11 with a clear message.
- Port wait in full mode polls `6379 25565 25566 25567 25568 25569 25570` every 0.25s, fails fast on `ERROR:` from `start.sh`, and on timeout tails only the logs of the missing ports. Ping wait polls `ascent:servers:*` every 0.5s (max 8s, same cap as before).
- Assets (`maps`, `configuration`, `skyblock.dungeon/akyblockResources`, ~361 MB, 902 files) are never uploaded by the deploy script; they still come from the nightly runtime bundle. If an asset changes on the repo and must reach the phone without waiting for nightly, sync it manually (or ask main agent to decide on an asset-sync mode).

Expected savings (measured: phone SSH setup ≈18s per connection, phone jar SHA matched local at audit time):
- Old flow: 2–3 SSH/SCP connections + always transfer 58 MB jar.
- New flow: 1 connection; unchanged jar = ~10 KB payload. Roughly ~35–70s saved per deploy when unchanged (2 fewer handshakes + no 58 MB transfer); even when changed, one handshake instead of 3.
- `hot-reload-dungeon.ps1` inherits all of the above (and gains jar skip + summary).

## Termux scripts
- `start.sh`: Redis first (still must be up), then Velocity proxy and all 5 backends in parallel; one readiness loop polls 25565 + 5 backend ports every 0.25s, fails fast on dead PID or timeout, prints only the failed role's last log. Removed serialized proxy wait/backend loop (saves proxy boot time). Heaps, offline mode, SQLite/Redis settings unchanged.
- `restart-role.sh`: TERM grace up to 1s (0.1s polling), KILL fallback, then waits up to 3s for port release before `exec start.sh` (replaces two fixed `sleep 1`s; avoids old race where `start.sh` skipped a role whose port was still held). Alias `hub` → PID name `skyblock`/port 25566 handled.
- `stop.sh`: TERM all recorded PIDs at once, single 0.6s grace loop, KILL leftovers, pkill escaped children, wait up to 3s for known ports to close (deploy no longer needs fixed sleep 2).
- `run-game-inside.sh`: accepts 6th arg fast-start flag; **opt-in** `JAVA_FAST_START=1 bash termux/start.sh` adds `-XX:TieredStopAtLevel=1` (C1-only JIT) to proxy/backends. Default off = full tiered JIT untouched (safe for gameplay throughput). Easily reverted per start by unsetting the env var. Not profiled on phone; expected ~20–40% faster cold boot but lower peak JIT performance — test before relying on it.
- Syntax checked: `bash -n` passes on `termux/{start,restart-role,stop,run-game-inside}.sh` and `scripts/stage-runtime.sh` (Git Bash). Local temp-HOME simulation of generated `run.sh` verified mismatch exit 3 (old jar untouched) and successful apply/atomic move/script copy/stage cleanup. Read-only phone probe verified Termux has `bash`/`tar`/`sha256sum` (aarch64), phone jar sha matched local, and a binary tar streamed via `Start-Process -RedirectStandardInput` → `ssh -T ... sha256sum` matched the local sha256 exactly (single-connection tar upload path validated end-to-end without writing to phone).

## GitHub workflow (`.github/workflows/ci.yml`)
- `actions/setup-java@v5`: added `cache: gradle` (caches Gradle dependency + wrapper downloads across runs).
- Build step: `chmod +x gradlew && ./gradlew :server:shadowJar :core-proxy:shadowJar --no-daemon --parallel --stacktrace` instead of `./gradlew build` (skips ~10 unused subproject `shadowJar` tasks: loader, core-lobby, services, skyblock.*, core-skyblock, discord-sync; no `src/test` exists in repo). Dry-run locally confirms `:server:shadowJar` builds only server + its project jars and `:core-proxy:shadowJar` builds proxy + service/discord-sync jars — same two jars `stage-runtime.sh` consumes.
- Third-party downloads (Redis zip + ViaVersion/ViaBackwards/ViaRewind jars) cached in `~/.cache/jeh-runtime-downloads` via `actions/cache@v4` keyed by versions; curl uses `--retry 3`, temp+mv to avoid partial cache files.
- 7z: flags changed from `-mx=9 -mfb=273 -md=64m -mqs=on` to `-mx=5 -mfb=64 -md=32m -mmt=on -mqs=on`; installs p7zip only if `7z` is missing. Same `.7z` format/name/contents, slightly larger archive, much faster on a 4-core runner.
- `upload-artifact@v4`: `compression-level: 0` (7z is already compressed; avoids re-deflating ~hundreds of MB) and `retention-days: 1` for both artifacts (nightly release keeps the files). Names unchanged: `justenoughhypixel-runtime` (`dist/justenoughhypixel-runtime.7z`) and `jeh-discord-bot` (`jeh-discord-bot.exe`).
- Release job unchanged: still downloads both artifacts and updates `nightly` with `justenoughhypixel-runtime.7z` + `jeh-discord-bot.exe`. `concurrency: cancel-in-progress: true` was already present and kept.
- Rust job unchanged apart from artifact retention: already runs in parallel with Java and uses `Swatinem/rust-cache@v2`; slow part is `lto=true`/`codegen-units=1` release profile in `discord-bot/Cargo.toml` (outside ownership — changing it would touch bot perf, left alone).

## Risks / needs main-agent action
1. No real phone deploy was executed from this task (per "don't touch phone state"): only `-DryRun`, a read-only remote probe, local tar/run.sh simulation, and syntax checks. The first actual run will upload the 58 MB jar once (no state file yet) and then record state; if phone jar drifted vs state, remote auto-retry handles it.
2. `-Mode full` now builds `:core-proxy:shadowJar` too. If core-proxy compilation is broken by concurrent work, full deploy stops before uploading (use `-SkipProxy` to bypass). New proxy jar (~built from current sources) may differ in size from the 53 MB one currently on phone; it will be uploaded once and applied atomically before proxy restart.
3. CI workflow YAML was reviewed by indentation/heredoc inspection and shell logic checked; no YAML parser or Actions run was available locally. Before relying on it, the main agent should push and confirm the `build` workflow + nightly release produce the same asset names.
4. 7z `-mx=5` trades a slightly larger nightly download for speed; bump to `-mx=7` in `ci.yml` if archive size matters more.
5. `JAVA_FAST_START=1` is opt-in and untested on the phone; revert by omitting the env var.
6. Keep `scripts/deploy-phone.ps1`'s local state file per PC/user; deploy from another PC sends the jar once (safe).
