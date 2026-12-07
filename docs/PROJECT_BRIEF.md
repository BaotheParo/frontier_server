# PROJECT_BRIEF.md — THE FRONTIER SMP (`frontier-core`)

> **Master Product & Technical Brief** (Source of Truth for Scope, EULA Compliance, 4-Layer Architecture, and M0–M5 Exit Gates)
> **Technical Spec:** [CONTEXT.md](file:///d:/Minecraft/frontier-core/docs/CONTEXT.md) | **Execution Roadmap:** [planning.md](file:///d:/Minecraft/frontier-core/docs/planning.md)

---

## 1. Product Positioning & EULA-Compliant Monetization

- **Product Identity:** Crossplay Modded-Feel Extraction SMP (`frontier-core` on PaperMC 1.21.4 LTS + Vanilla Datapacks + MythicMobs) supporting **Java PC** and **Bedrock Mobile/Console** via **100% vanilla clients** (zero client mods, zero custom keybinds, zero mandatory client shaders).
- **Target Audience:** Private social core (10–20 acquaintances) scaling to an EULA-compliant public freemium server.
- **Monetization Model (Freemium Model A — Strictly Non-P2W):**
  - **Allowed SKUs:**
    - Cosmetic Season Pass (visual tracks, titles, emotes, display cosmetics).
    - Supporter Social/Cosmetic Perks (non-combat flair, profile badges, wardrobe slots).
    - Server-Wide Celebration / Wishing Well Sponsor (global non-competitive celebration effects benefiting all online players equally).
  - **Strict Prohibitions (Hard Red Lines):**
    - **Zero Pay-to-Win (P2W):** No paid combat stats, gear, relics, drop-rate boosts, or progression skips.
    - **Zero Capes:** Strictly prohibited per Minecraft EULA.
    - **Zero Real-Money `Xu` / Casino Purchases:** Purchasing in-game `Xu` or Tavern Casino chips/credits with real money is strictly forbidden.
    - **Clean-Room Asset Swap Gate:** 100% of third-party modpack textures/assets used during internal prototyping must be replaced with clean-room, commercially licensed or original assets before any commercial/public launch (M3).

---

## 2. 4-Layer Required Server Content

### Layer 1: Core & Retention
- **Concentric Archipelago 3-Zone World:** Single world (`WorldBorder` 1600m) centered dynamically at `(cx, cz)` via `d = Math.hypot(x - cx, z - cz)`:
  - **Green Zone (`0–350m`):** Safe hub, PvP disabled, land-claim protected, no rare relics.
  - **Yellow Zone (`350–900m`):** Elite D&D mobs, hidden chests, mid-tier dungeons; PvP disabled; drops only Unidentified Relics on final death (+20% gear durability penalty).
  - **Red Zone (`900–1600m` & Nether):** Meteorites, World Bosses, Tier 3–4 Relics, Voice-Aggro, Curse of Extraction (Water MLG disabled >6 blocks); drops all relics + 50% consumables (+40% gear durability penalty).
- **6 Passive Utility Traits:** Non-combat, non-scaling utility roles (*Delver*, *Artisan*, *Field Medic*, *Wayfarer*, *Angler*, *Broker*) with a 7-day free swap cooldown or early reset via `Xu` sink.
- **Extraction Loop:** Relic Weight encumbrance (up to -30% speed, off-hand lock at Tier 4), Escape Stone (3.0s stationary channel, drops 50% carried relics), Downed State (90s downed / 5s teammate revive; final death converts run stats to `Glory`), Refinery Gacha (`ItemDisplay` 3s animation).
- **Curated Content Budget (`curated-seed.json`):** Max 15 Raid foods, 8 Gem utility effects, 3x3 utility tools, 25–30 pure vanilla/Paper Contracts, and 5 D&D-inspired Entities with `1.2s–1.8s` telegraphs (*Kobold Trapmaster*, *Mimic*, *Gelatinous Cube*, *Beholder*, *Lich & Phylactery*).
- **Seasonal Goal:** Town Beacon collective `Xu`/Relic sink, Lich defeat, Hall of Fame (`TextDisplay`), and opt-in **Agony Mode** (no natural regen, +40% Relic / +50% Glory bonuses, 24h cooldown).

### Layer 2: Hardened Social & Economy
- **Social Hub:** Harbor Dock Fishing (auto-event at >=3 players), Wishing Well (server-wide 30m buffs), Culinary Station (15 Raid dishes), `Shift + F` DRG Cheer emote.
- **Hard Economy Guardrails:** Villager Trading Hall lock (no infinite Emerald loops or rare enchanted books), `/sell` ban on automated farm outputs, `/orders` Escrow (main-thread atomic lock), Live Black Market Auction (120s + 15s Anti-Snipe), Reforging sink.
- **Physical Tavern Casino (In-Game `Xu` Only):** Accessible only inside the Green Zone Tavern: Group Sic Bo (`TaiXiuTable` with 3 `ItemDisplay` dice), Vietnamese Blackjack (`XiDachGame` via Chest GUI + `TextDisplay`), 1v1 Coinflip (`5%` fee).
- **Anti-Abuse Hardening:** Playtime thresholds and IP/account rate-limits on `SafetyNet` (`[Dead Broke]` relief) and `SecretContract` payouts to prevent alt-account farming.

### Layer 3: Commercial Layer
- **Public Web Store:** Transparent SKU pricing, item descriptions, and explicit Mojang non-affiliation disclaimer.
- **`StoreBridge` (UUID Ledger):** Idempotent webhook delivery, UUID-bound entitlements (survives player name changes), immutable payment ledger as source of truth, automatic revocation on expiry or chargeback.
- **`Cosmetic Wardrobe`:** Dual UI supporting Java (<=54-slot Chest GUI) and Bedrock (Floodgate Form API). Strictly isolated from `AccountService` (`Xu` and `Glory` balances).

### Layer 4: Ops & Onboarding
- **Automated Stranger Onboarding:** Guided arrival flow at the Green Hub Dock.
- **Protection & Anti-Bot:** Green Zone Land Claiming, CoreProtect logging, GrimAC (with Floodgate Bedrock exemptions), Velocity/Anti-Bot proxy layer.
- **DAO / Storage Abstraction:** `StorageProvider` + `StorageDialect` + `AccountDao` architecture: `SQLite` (HikariCP + WAL) for `M0–M2`, cleanly swappable to `MariaDB` / `PostgreSQL` in `M3` without modifying service-layer business logic.
- **Crash-Safe World & Infra:** Disk/DB-persisted `TerrainSnapshotRollback` (`recoverPendingSnapshots()` on `onEnable()`), Simple Voice Chat + HTTPS Web Client for Bedrock, embedded JDA Discord Bot (with `dry-run` mode), automated backups.

---

## 3. M0–M5 Milestone & Deliverable Roadmap

| Milestone | Scope & Deliverables | Exit Gate |
| :--- | :--- | :--- |
| **M0** | **Foundation, Data Pipeline & DAO Architecture:** `PROJECT_BRIEF.md`, aligned `CONTEXT.md` & `planning.md`, Python extractor + `curated-seed.json` + pack pipeline, `ItemRegistry` (Faceland PDC), `StorageProvider` / `StorageDialect` / `AccountDao` / `SqliteAccountDao`, `AccountService` (`long` Xu/Glory + `ConcurrentHashMap`), `ZoneCalculator`, `EmbeddedJdaBot` dry-run, `/frontier debug`. | `./gradlew clean test` & `./gradlew build` green; 0 `java.sql.*` in `economy/`; GPT-Luna audit pass. |
| **M1** | **Vertical Slice Prototype:** `ZoneManager` + BossBar HUD, `FrontierFinalDeathEvent` + `DeathPenalty`, `VanillaNerfs`, `TraitManager` (6 traits), Extraction loop (`RelicWeight`, `EscapeStone`, `DownedManager`, `RefineryGacha`), `VaultProvider` + `/orders` Escrow, and 1 D&D mob (*Kobold Trapmaster* or *Mimic*). | End-to-end extraction + `/orders` + mob telegraph verified on both Java & Bedrock. |
| **M2** | **Full Internal Gameplay:** Social Hub (`FishingManager`, `CulinaryStation`, `WishingWell`, `CheerEmote`, `SecretContract`), Tavern Casino (`TaiXiuTable`, `XiDachGame`, `Coinflip`, `SafetyNet`), Combat (`WeaponUtility`, `AgonyManager`, all 5 D&D Entities, `TownBeacon`), `EventDirector` + `TerrainSnapshotRollback`, `SvcVoiceAggroHook`, live `EmbeddedJdaBot`. | Full gameplay loop playtested; `kill -9` Meteor rollback & `Xu` conservation verified. |
| **M3** | **Clean-Room Swap, Hardening & DB Migration:** 100% clean-room `<35MB` CDN resource pack, Stranger Onboarding at Green Hub Dock, `SafetyNet`/Contract alt-farm hardening, Green Land Claim + CoreProtect + GrimAC tuning, `MariaDB` / `PostgreSQL` `StorageProvider` & DAO implementation. | Zero third-party modpack assets remaining; MariaDB/PostgreSQL integration tests green; blind stranger playtest pass. |
| **M4** | **Commercial Integration:** Public Web Store, `StoreBridge` idempotent webhook + UUID ledger + chargeback revocation, `Cosmetic Wardrobe` (Java GUI + Bedrock Floodgate Form), Season Pass, Velocity Proxy & LiveOps Dashboard. | Idempotent webhook, rename survival, and chargeback revocation verified; EULA audit pass. |
| **M5** | **Stress Test, Open Beta & Season 1 Launch:** Load/concurrency stress testing, economy sink/faucet telemetry tuning, Open Beta soak, Season 1 commercial launch. | All 5 Quality & Testing Axes green under load. |

---

## 4. 5 Quality & Testing Axes (Pass/Fail Gates)

1. **Performance & Threading:** TPS `>= 19.5`, MSPT `< 35ms`, `0` main-thread DB/HTTP/JDA calls, `0` memory leaks.
2. **Economy Integrity & Crash Safety:** `0` duplication or race conditions, `kill -9` crash conservation of total `Xu`, `100%` Meteor `TerrainSnapshotRollback` recovery on restart.
3. **Java-Bedrock Crossplay Parity:** Resource pack `< 35MB`, `100%` touch-operable UI/skills, `0` invisible mobs/items, `0` GrimAC false bans on Bedrock clients.
4. **Commercial Security & Anti-Abuse:** Idempotent `StoreBridge` webhooks, UUID rename survival, automatic chargeback revocation, alt-account farming prevention, `100%` Mojang EULA compliance.
5. **Stranger UX & Economy Balance:** Blind stranger onboarding playtest pass; Sink/Faucet ratio `0.75–0.95` verified via telemetry/simulation.
