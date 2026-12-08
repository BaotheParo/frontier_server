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
| **M0** | **Foundation, Data Pipeline & DAO Architecture:** `PROJECT_BRIEF.md`, aligned `CONTEXT.md` & `planning.md`, Python extractor + `curated-seed.json` + pack pipeline, `ItemRegistry` (Faceland PDC), `StorageProvider` / `StorageDialect` / `AccountDao` / `SqliteAccountDao`, `AccountService` (`long` Xu/Glory + `ConcurrentHashMap`), `ZoneCalculator`, `EmbeddedJdaBot` dry-run, `/frontier debug`. | `./gradlew clean test` & `./gradlew build` green; 0 `java.sql.*` in `economy/`; GPT-Luna audit pass. `[x] APPROVED` |
| **M0.5** | **Local Crossplay Harness, Vietnamese Localization & Pack Builder:** `src/main/resources/messages_vi.yml`, `com.frontier.core.config.MessageService` (MiniMessage UTF-8), `tools/pack-builder/build_pack.py` (PNG compression, `< 35MB` cap, outputs `frontier-pack.zip` + SHA-1), `infra/local-server/` (Paper 1.21.4 + Geyser + Floodgate + ViaVersion + GrimAC + SimpleVoiceChat + MythicMobs Free + Datapack Dungeons and Taverns; `.gitignore` `.jar` & `world/`). | Local server boots; Java PC + Bedrock Mobile join same map, download 31-item pack `< 35MB`, `/frontier debug item` renders icons on both devices. |
| **M1 (M1.1–M1.4)** | **Vertical Slice Prototype:** `M1.1` (`zone/`: `ZoneManager`, `ZoneCalculator`, `FrontierFinalDeathEvent`, `DeathPenalty`, `VanillaNerfs`), `M1.2` (`trait/`: `TraitType`, `TraitDao`, `SqliteTraitDao`, `TraitManager`, Chest GUI `<= 54` slots + Floodgate Form), `M1.3` (`extraction/`: `RelicWeightManager`, `EscapeStoneHandler`, `DownedManager`, `RefineryGacha`), `M1.4` (`economy/`, `combat/`, `infra/mythicmobs/`: `VaultProvider`, `OrderDao`, `OrderBoard` `/orders` Escrow, prototype *Kobold Trapmaster* or *Mimic* `dnd_mimic_trap`). | 15-min hunt on Java PC + Bedrock Mobile; Downed/Revive, Escape Stone, Refinery Gacha, `/orders` verified with 0 UI breaks, 0 packet lag, 0 `Xu` dupe. |
| **M2 (M2.1–M2.3)** | **Full Internal Gameplay:** `M2.1` (`social/`: `FishingManager`, `CulinaryStation`, `WishingWell`, `CheerEmote`, `SecretContractManager`), `M2.2` (`economy/`, `casino/`: `BlackMarketAuction`, `ReforgeStation`, `TaiXiuTable`, `XiDachGame`, `CoinflipManager`, `SafetyNet`), `M2.3` (`combat/`, `director/`, `voice/`, `discord/`: `WeaponUtility`, 4 D&D entities including `Gelatinous Cube` `dnd_engulf`, `Beholder` `Antimagic Cone`, `Lich & Phylactery`, `AgonyManager`, `TownBeacon`, `EventDirector`, `MeteorSpawner`, `TerrainSnapshotRollback` `recoverPendingSnapshots()`, `SvcVoiceAggroHook`, live `EmbeddedJdaBot`). | 2-week Season 0 (10–20 players, de-OP'd Admins); Sink/Faucet `0.75–0.95` + Monte Carlo; `kill -9` Meteor & Auction with 0 `Xu` loss & 0 terrain scars. |
| **M3** | **Clean-Room Swap, Hardening & DB Migration:** 100% clean-room `<35MB` CDN resource pack (Cloudflare R2 + Geyser mapping), Stranger Onboarding at Green Hub Dock (Compass + starter quest), `SafetyNet`/`SecretContractManager` playtime & IP rate-limit locks, Green Land Claim + CoreProtect + GrimAC tuning, `MariaDbStorageProvider` / `PostgresStorageProvider` implementing M0 DAO interfaces. | Zero third-party modpack assets remaining; MariaDB/PostgreSQL integration tests green; blind stranger playtest & Red-Team pass. |
| **M4** | **Commercial Integration:** Public Web Store, `StoreBridge` idempotent webhook + UUID ledger + chargeback revocation, `Cosmetic Wardrobe` (Java GUI + Bedrock Floodgate Form), Season Pass, Velocity Proxy & LiveOps Dashboard. | Idempotent webhook, rename survival, and chargeback revocation verified; EULA audit pass. |
| **M5** | **Stress Test, Open Beta & Season 1 Launch:** Load/concurrency stress testing, economy sink/faucet telemetry tuning, Open Beta soak, Season 1 commercial launch. | All 5 Quality & Testing Axes green under load. |

---

## 3A. Target Module & Package Tree (`M0.5` → `M3`)

```text
frontier-core/
├── infra/
│   ├── local-server/                # (M0.5) Paper 1.21.4 + Geyser + Floodgate + ViaVersion + GrimAC + SVC + MythicMobs Free + Datapack (.gitignore .jar & world/)
│   └── mythicmobs/                  # (M1.4+) Mob configs (dnd_mimic_trap, dnd_engulf, Beholder, Lich)
├── tools/
│   ├── extractor/                   # (M0) Read-only modpack audit -> raw-audit.json, curated-seed.json
│   └── pack-builder/
│       └── build_pack.py            # (M0.5) PNG compression, <35MB cap, frontier-pack.zip + SHA-1
├── src/main/resources/
│   ├── config.yml
│   ├── messages_vi.yml              # (M0.5) Vietnamese MiniMessage localization
│   └── data/curated-seed.json       # (M0) 31 curated items + 28 contracts
└── src/main/java/com/frontier/core/
    ├── config/                      # FrontierConfig, EnvLoader, MessageService (M0.5)
    ├── persistence/                 # (M0) StorageDialect, StorageProvider, SqliteStorageProvider, StorageFactory, AccountDao, SqliteAccountDao
    │   └── dialect/                 # (M3) MariaDbStorageProvider, PostgresStorageProvider
    ├── item/                        # (M0) ItemRegistry, CuratedSeed, FrontierItem, ContractEntry
    ├── zone/                        # (M0/M1.1) ZoneCalculator, ZoneManager, FrontierFinalDeathEvent, DeathPenalty, VanillaNerfs
    ├── trait/                       # (M1.2) TraitType, TraitDao, SqliteTraitDao, TraitManager (Chest GUI <=54 + Floodgate Form)
    ├── extraction/                  # (M1.3) RelicWeightManager, EscapeStoneHandler, DownedManager, RefineryGacha
    ├── economy/                     # (M0/M1.4/M2.2) AccountService, AccountLedger, PlayerAccount, VaultProvider, OrderDao, OrderBoard, BlackMarketAuction, ReforgeStation
    ├── social/                      # (M2.1) FishingManager, CulinaryStation, WishingWell, CheerEmote, SecretContractManager
    ├── casino/                      # (M2.2) TaiXiuTable, XiDachGame, CoinflipManager, SafetyNet
    ├── combat/                      # (M1.4/M2.3) WeaponUtility, AgonyManager, D&D Custom Mechanics
    ├── director/                    # (M2.3) TownBeacon, EventDirector, MeteorSpawner, TerrainSnapshotRollback
    ├── voice/                       # (M2.3) SvcVoiceAggroHook
    └── discord/                     # (M0/M2.3) EmbeddedJdaBot (Dry-Run -> Live)
```

---

## 4. 5 Quality & Testing Axes (Pass/Fail Gates)

1. **Performance & Threading:** TPS `>= 19.5`, MSPT `< 35ms`, `0` main-thread DB/HTTP/JDA calls, `0` memory leaks.
2. **Economy Integrity & Crash Safety:** `0` duplication or race conditions, `kill -9` crash conservation of total `Xu`, `100%` Meteor `TerrainSnapshotRollback` recovery on restart.
3. **Java-Bedrock Crossplay Parity:** Resource pack `< 35MB`, `100%` touch-operable UI/skills, `0` invisible mobs/items, `0` GrimAC false bans on Bedrock clients.
4. **Commercial Security & Anti-Abuse:** Idempotent `StoreBridge` webhooks, UUID rename survival, automatic chargeback revocation, alt-account farming prevention, `100%` Mojang EULA compliance.
5. **Stranger UX & Economy Balance:** Blind stranger onboarding playtest pass; Sink/Faucet ratio `0.75–0.95` verified via telemetry/simulation.
