# Changes touched outside mining/hotm ownership
- `core-skyblock/src/main/java/fun/ascent/skyblock/cmds/CommandCatalog.java`: +1 line `commands.add(new CommissionsCommand());` to register `/commissions` alias alongside existing `/hotm` (no other edits).
- No edits to `SkyblockPlayer`, `ProfilePlayer`, `ItemRegistry`, `ItemCatalog`, `Main`, `EventCatalog`, build files, or scripts. HOTM/Commissions persistence uses existing `SkyblockDataHandler.Data.HOTM` Gson datapoint and `HotmData` fields only.
