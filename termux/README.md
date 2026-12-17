# JustEnoughHypixel on Termux (Android)

Runs the Ascent-based JustEnoughHypixel runtime on a phone (Termux + Ubuntu proot).

## Phone requirements

- Termux packages: `openjdk-25 redis zstd tar curl proot-distro aria2`
- Ubuntu proot rootfs: `proot-distro install ubuntu`
- Linux arm64 JDK 25 in `~/tools/jdk25` (game roles run inside proot because
  Polar worlds / zstd-jni need glibc)
- Runtime extracted to `~/AscentRuntime` (from the `nightly` release:
  `justenoughhypixel-runtime.7z`)

## Start / stop / status

```bash
bash termux/start.sh
bash termux/status.sh
bash termux/stop.sh
```

Ports: Velocity `25565`, Lobby `25567`, SkyBlock Hub `25566`, Island `25568`,
Dungeon Hub `25569`, Dungeon `25570`, Redis `6379` (all backend ports stay
loopback-only; only 25565 is needed by clients).

Memory defaults: `PROXY_HEAP=256`, `LOBBY_HEAP=256`, `HUB_HEAP=576`,
`ISLAND_HEAP=1024`, `DUNGEON_HUB_HEAP=320`, `DUNGEON_HEAP=640` (override any
via environment variable).

Data: SQLite at `~/AscentRuntime/data/justenoughhypixel.db`, logs in
`~/AscentRuntime/logs/`.

## Fast deploys from the PC

`scripts/deploy-phone.ps1` syncs the server jar (and optionally `CoreProxy.jar` /
termux scripts) over a single SSH connection using a tar stream, skipping the jar
when its hash matches the last deployed state.

```powershell
.\scripts\deploy-phone.ps1 -Mode full       # build + sync changed files + restart all
.\scripts\deploy-phone.ps1 -Mode dungeon    # rebuild + restart dungeon only
.\scripts\deploy-phone.ps1 -Mode hot        # jar-only fast reload (scripts already synced)
```

## Optional fast JIT boot

`JAVA_FAST_START=1 bash termux/start.sh` (or `restart-role.sh dungeon`) adds
`-XX:TieredStopAtLevel=1` to the proxy/backends for a faster cold boot on phone
CPU. It lowers steady-state throughput, so it is opt-in and off by default;
restart without the variable to fall back to full tiered JIT. Heaps, offline
mode, SQLite and Redis settings are unchanged.
