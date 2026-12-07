# AGENTS.md — FRONTIER-CORE MULTI-AGENT CONSTITUTION

## 1. WORKSPACE & SOURCE OF TRUTH
- **Root Repository (Read/Write):** `d:\Minecraft\frontier-core\`
- **Source of Truth:** `docs/CONTEXT.md` and `docs/planning.md` (must be read before touching any files).
- **Original Modpack Directory (STRICT READ-ONLY):** Absolutely NO writing, modifying, or deleting any files within the Homestead or Otherworld installation directories. All extracted data must be output exclusively to `tools/extractor/output/` and `src/main/resources/data/`.

## 2. HARD TECHNICAL CONSTRAINTS (VIOLATION = IMMEDIATE REJECTION)
1. **Target Stack:** PaperMC `1.21.4` LTS, Java `21`, Gradle Kotlin DSL (`build.gradle.kts`).
2. **Modern Paper API Only:** Use `net.kyori.adventure.text.Component` and `MiniMessage`. The use of `org.bukkit.ChatColor` or deprecated legacy Spigot APIs is PROHIBITED. Use `ItemDisplay`/`TextDisplay` instead of invisible ArmorStands.
3. **Faceland Packet Optimization:** Storing heavy data or long JSON strings within the NBT/PDC of an `ItemStack` is PROHIBITED. Store only the `frontier:item_id` (short String) and `frontier:tier` (Byte) in the `PersistentDataContainer`; all other attributes must be retrieved from the `ItemRegistry` in RAM.
4. **Thread Safety & Anti-Dupe:** All transactions involving `Xu`/`Glory` (e.g., `AccountService`, `OrderBoard` Escrow, `BlackMarketAuction`, `TavernCasino`) must verify balances and update the cache synchronously on the **Primary Server Thread**, followed by an asynchronous flush to SQLite. DO NOT perform SQLite I/O or HTTP/JDA operations on the main thread.
5. **100% Bedrock Parity (Geyser/Floodgate):** Do not rely on specific keybinds (R/X/C); avoid UIs exceeding 54 slots or those requiring custom fonts. Skill interactions must use Right-Click, `Shift + Right-Click`, or `Shift + F`. The total compressed Resource Pack size must be under `35MB`.
6. **Soft-Dependency Isolation:** All integrations with `Vault`, `Floodgate`, `Simple Voice Chat`, or `MythicMobs` must be encapsulated in separate adapters, guarded by `PluginManager.isPluginEnabled(...)`. `EmbeddedJdaBot` must support a `dry-run` mode (`[DISCORD-DRY-RUN]`) if a token is missing.
7. **Event Decoupling & Crash Safety:** `DeathPenalty` must listen for `FrontierFinalDeathEvent` (do not rely solely on `PlayerDeathEvent`, leaving that for `DownedManager`). `TerrainSnapshotRollback` must save compressed snapshots to disk/SQLite and invoke `recoverPendingSnapshots()` during `onEnable()`.
8. **Zero Stubs & Fast Verification:** NO `// TODO` comments, placeholders, or stubbed code. Every new module must include unit tests (JUnit 5) for core logic, and a `/frontier debug <module>` command that completes verification in under 60 seconds.

## 3. 3-AGENT AIR-GAPPED CEO LOOP & ANTI-LOOP LAW
- **Lineup:**
  1. `Gemini Ultra` (**Air-Gapped CEO**): zero filesystem access; orchestrates via `DISPATCH PACKET` and maintains `[LIVE STATE BOARD]`.
  2. `Antigravity Pro` (**Scout & Lead IDE Coder**): runs `SCOUT_ONLY` (read-only repo/modpack inspection) or `BUILD` (writes production code, Python tools, baseline tests, compiles locally). Never marks tasks `[x]` in `docs/planning.md`.
  3. `GPT Luna` (**Adversarial Reviewer, Edge-Case QA, Test Gatekeeper & Docs**): audits diffs, writes hostile tests in `src/test/`, executes real `./gradlew test build` / Python verification commands, and updates `docs/planning.md` + `docs/PLAYTEST_CHECKLIST.md` ONLY on `APPROVED`. Never edits `src/main/`.
- **Max Fix Cycles:** `2` cycles per task between `Antigravity Pro` and `GPT Luna`. If cycle `2/2` fails, halt and escalate to Operator.