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
