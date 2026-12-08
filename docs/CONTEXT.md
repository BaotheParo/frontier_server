# CONTEXT.md — PROJECT: THE FRONTIER SMP (FRONTIER-CORE)

> **Master Product & Commercial Brief:** [PROJECT_BRIEF.md](file:///d:/Minecraft/frontier-core/docs/PROJECT_BRIEF.md) | **Roadmap:** [planning.md](file:///d:/Minecraft/frontier-core/docs/planning.md)
>
> **4-Layer Architecture Mapping:**
> - **Layer 1 (Core & Retention):** Concentric 3-Zone World (`zone/`), 6 Passive Traits (`trait/`), Extraction Loop (`extraction/`), Curated Content & Faceland `ItemRegistry` (`item/`), Seasonal Beacon & Agony (`combat/`, `director/`).
> - **Layer 2 (Hardened Social & Economy):** Social Hub (`social/`), Vault/Orders/Black Market (`economy/`), Physical Tavern Casino (`casino/`), EventDirector/Voice/Discord (`director/`, `voice/`, `discord/`).
> - **Layer 3 (Commercial Layer — M4):** `StoreBridge` UUID ledger & `Cosmetic Wardrobe` (`store/`, `cosmetic/` — strictly isolated from `AccountService` `Xu`/`Glory`).
> - **Layer 4 (Ops & Onboarding — M0–M3):** `StorageProvider` + `StorageDialect` + DAO abstraction (`persistence/`: SQLite M0–M2 -> MariaDB/PostgreSQL M3), Stranger Onboarding, Green Land Claim/CoreProtect/GrimAC, Crash-Safe `TerrainSnapshotRollback`, automated backups.

## 1. PROJECT IDENTITY & CORE PHILOSOPHY
- **Project Type:** Private Crossplay Minecraft Server (10–20 acquaintances; supports Java PC + Bedrock Mobile/Console).
- **Design Goals:** Maximize social connection and collective sentiment through 3D Voice Chat and short-term dopamine loops; **eliminate linear RPG-style grinding (No Vertical Power Creep)** and ensure **100% automation (Zero-Admin)**.
- **4 Hard Constraints:**
1. **Zero Client Mods:** Java and Bedrock players connect directly using vanilla clients. No reliance on custom keybinds (e.g., R/X/C) or custom UI shaders. 
2. **100% Bedrock Parity:** All mobs, items, telegraphing particles, and UI elements must be clearly visible and function smoothly on mobile devices via Geyser/Floodgate. 
3. **Zero Vertical Grind:** No character leveling systems (Level/XP) or locked classes. A player with 100 hours of playtime is not five times more powerful than a newcomer with 2 hours; the difference lies solely in tactical utility and team synergy. 
4. **Zero-Admin Operation:** No administrative intervention required for map resets, manual event hosting, or player guidance. The game’s pacing is managed entirely by the `EventDirector` system and a JDA-based Discord bot.

---

## 2. TECH STACK & ENGINEERING STANDARDS
- **Server Core:** PaperMC 1.21.4 LTS (Java 21, Gradle Kotlin DSL).
- **Crossplay:** Geyser-Spigot + Floodgate (Bedrock prefix set to `.`; Floodgate configured at the backend to ensure compatibility with anti-cheat systems). - **Voice Chat:** Simple Voice Chat (2.6.0+) + SimpleVoice-Geyser (Web client via HTTPS Reverse Proxy for Bedrock).
- **Anti-Cheat:** GrimAC (Java) + Paper Anti-Xray Mode 2.
- **External Content Base:** `MythicMobs` (Free v5.14+), `Dungeons and Taverns` (vanilla-style structure datapack), `FreeMinecraftModels` (FMM — optional, phase 2, for `.bbmodel` files converted from GeckoLib).
- **Database & Bot:** `StorageProvider` + `StorageDialect` + DAO abstraction (`persistence/`): `SQLite` (HikariCP + WAL, async write executor, RAM caching via `ConcurrentHashMap`) for `M0–M2`, cleanly swappable to `MariaDB` / `PostgreSQL` in `M3` via `StorageFactory` without changing service-layer code; plus JDA (Java Discord API) embedded directly within `frontier-core.jar`.
- **Commercial Isolation Rule (Layer 3):** `StoreBridge` entitlements (idempotent webhook delivery, UUID ledger, chargeback revocation) and `Cosmetic Wardrobe` (Java <=54-slot GUI / Bedrock Floodgate Form) are bound strictly to `UUID` and completely decoupled from `AccountService` (`Xu` and `Glory`). Purchasing `Xu` or Casino credits with real money is strictly prohibited.
- **Packet Optimization Rule (Faceland Pattern):** Storing heavy data (history, extensive stat tables, bloated metadata) within the NBT/PDC of equipped `ItemStack` objects is PROHIBITED to prevent network packet bloat for Bedrock clients. Only a single `frontier:item_id` (short String) and `frontier:tier` (Byte) may be stored in the `PersistentDataContainer`; all other stats and logic are retrieved from the `ItemRegistry` held in the server's RAM.

---

## 3. WORLD ARCHITECTURE: CONCENTRIC ARCHIPELAGO (SINGLE WORLD)
- **WorldBorder:** A radius of `1600` blocks centered at `(0, 0)`. No separate worlds for minigames. An archipelago-style seed is recommended (with a central island serving as the town, surrounded by the sea and satellite islands to encourage travel by boat or land).
- **Real-time Zoning via `d = Math.hypot(x, z)` (Displayed continuously on a dynamic BossBar):**

| Zone | Radius `d` | Survival & PvP Rules | Death Penalty | |---|---|---|---|
| **Green Zone (Sanctuary Hub)** | `0` – `350` | Completely safe; PvP disabled; land-claim protection against griefing. No rare ores or relics. | Retain 100% of your items and currency. |
| **Yellow Zone (Wilds)** | `350` – `900` | Features elite D&D mobs, hidden chests, and mid-tier dungeon structures. PvP disabled. | **Retain equipped armor & weapons** (with a 20% durability penalty). Only **Unidentified Relics** held in your inventory are dropped upon death. |
| **Red Zone (Frontier Rim & Nether)** | `900` – `1600` | Contains meteorites, D&D bosses, and Tier 3–4 relics. **Voice-Aggro** and the **Curse of Retreat** are active. | Drop all relics + 50% of your consumable items; equipped gear loses 40% durability (you will not lose your entire armor set unless a specific, high-risk mode is active). |

- **Hard Vanilla Nerfs (Essential for economic stability and heightened intensity):**
1. **Villager Trading Hall Restrictions:** Villagers are strictly prohibited from selling rare enchanted books (e.g., `Mending`, `Protection IV`, `Sharpness V`, `Unbreaking III`, `Fortune III`) or engaging in infinite Emerald trading. High-tier books and gear can only be obtained by exchanging mob components at the Town, the Relic Appraisal Station, or through the Auction House. 2. **Teleport Lock while Carrying a Relic:** Any player holding an `Unidentified Relic` in their inventory while in the Yellow or Red Zones is restricted from using `/home`, `/spawn`, `/tp`, or long-range Ender Pearl throws (limited to a short radius).
3. **Curse of the Red Zone (Curse of Extraction):** While holding a Tier 3–4 Relic in the Red Zone, "Water Bucket MLG" maneuvers are disabled (water will not negate fall damage from heights greater than 6 blocks). Additionally, a heartbeat sound will play, accelerating in tempo as the player moves closer to the Blue Zone.

---

## 4. CORE GAMEPLAY LOOPS

### A. Hunting & Extraction Loop
1. **Teaming Up & Entering the Zones:** Travel from the Blue Zone harbor to the islands in the Yellow or Red Zones via boat or land routes.
2. **Greed-Induced Encumbrance:** Each `Unidentified Relic` carries a `weight` attribute. Exceeding a certain total weight threshold reduces `GENERIC_MOVEMENT_SPEED` (up to a maximum penalty of 30%) and locks the off-hand slot when carrying a Tier 4 Relic—necessitating an escort from teammates.
3. **Escape Stone (Telos Realms Pattern):** Available for purchase or carry by all players. Holding the right-click button for `3.0 seconds` (while remaining stationary—any damage taken will cancel the action) triggers an emergency teleport back to the Blue Zone. This can be used **even while carrying a Relic**, but the cost is that the player **automatically drops** the item ...50% of the Relics you were carrying remain at the spot where you fell.
4. **Downed State & Glory Points:**
- When your HP reaches zero, you don’t die immediately; instead, you enter a "downed" state for `90s` (you can still communicate via Voice Chat). Teammates can revive you by holding the right-click button for `5s`. 
- If you die completely, the system converts your damage dealt and survival duration during that run into **Glory Points (`glory_points`)**. These can be used in the Town to purchase Pets, Titles, Cosmetics, and Gacha tickets—ensuring progress even after death and discouraging "Alt+F4" rage-quitting.
5. **Refinery Pedestal (Gacha Station):** Located in the "Blue Circle" (Vòng Xanh) plaza. Right-click to submit an `Unidentified Relic`—triggering an `ItemDisplay` animation that spins for `3s`. As the pitch of the sound rises and particles converge, a "firework" effect occurs, yielding Coins, valuable Relics, rare Enchantment Books, or one-time-use Spell Scrolls. Obtaining a Mythical-tier item triggers a server-wide announcement and a notification on Discord.

### B. Chill Loop & Social Hub
- **Harbor Fishing (FishOnMC-style):** A fishing area in the "Blue Circle" featuring a custom fish rarity table (Common → Legendary). A 15-minute mini-fishing event triggers automatically whenever 3 or more players are fishing simultaneously. Rare fish can be sold directly via `/orders` or exchanged for Coins.
- **Wishing Well (Gambling/Luck Mechanic):** Players can toss a specific amount of Coins into the well at the center of the village to trigger a random **Area-wide or Server-wide Buff** lasting 30 minutes (e.g., increased rare fish spawn rates, Haste II within the "Blue Circle," a +15% boost to Relic value, or harmless, humorous effects). - **DRG Cheer (`Shift + F`):** While crouching, switch hands to blow a horn—accompanied by a particle effect. Teammates within a `15m` radius who respond within `4s` receive a `+5% Speed/Haste` buff for `2 minutes` (cooldown: `3 minutes`).
- **Secret Contracts:** Every day (or every 3 hours of playtime), a random mission card is issued—either a "Social" contract (encouraging player interaction) or a "High-Stakes" contract (set in the "Red Zone"). Completing these grants Coins and Town Points.

---

## 5. CLASS-LESS COMBAT & D&D REAL-TIME ECOSYSTEM

### A. Weapon-Based Roles (Class-less Loadout Utility)
- No fixed classes. Skills are activated via **Right-Click** or **Shift + Right-Click** while holding an item (fully compatible with Bedrock touch controls):
- **Tank (Heavy Shield / Hammer):** Perform a "Taunt" to draw aggro from mobs within `8m` and gain temporary bonus health (shield). 
- **Support (Lantern / Banner):** Illuminate areas to dispel "Darkness" effects; deploy zones that provide healing or speed buffs within a `6m` radius. 
- **Scout (Crossbow / Smoke Bomb):** Throw smoke bombs to blind mobs; fire flares to mark Bosses or Mimics.

### B. D&D-to-Minecraft Real-Time Conversion Rules (Open5e SRD)
- Source of Truth: JSON data from the Open5e API (`srd-2024`). **The d20 system and turn-based mechanics are entirely removed.**
- **Anti-"Bullet Sponge" Policy:** Avoids arbitrary, meaningless increases to mob health or damage output. All powerful abilities must feature a **1.2s–1.8s telegraph** (a particle circle on the ground accompanied by an audio cue) to allow for dodging via player skills.
- **MVP Modeling:** Utilize vanilla entities with `GENERIC_SCALE` and custom armor/head components, integrated via `MythicMobs` (ensuring 100% compatibility with Bedrock Edition). Phase 2 upgrades are implemented using `FreeMinecraftModels` (`.bbmodel` files).
- **5 D&D-Inspired Entities (Designed for Co-op Play):**
1. **Kobold Trapmaster** (Baby Zombie/Villager, `scale: 0.7`): Features "Pack Tactics" (+20% damage for each nearby ally); deploys spike or smoke traps and retreats when low on health to lure players into an ambush. 
2. **Mimic** (Dungeon-dwelling disguised chest): Opening the chest triggers an "Adhesive" effect (4s duration) that roots the player and drains health; teammates must strike the Mimic or use fire to force it to release the victim. 
3. **Gelatinous Cube** (Enlarged Slime): Engulfs any player who touches its center (`dnd_engulf`), dealing acid damage and reducing the victim's outgoing damage by 50%; teammates outside the cube must break it open to rescue the trapped player. 
4. **Beholder** (Elder Guardian/Ghast-based boss): Projects an "Antimagic Cone" in front of itself, disabling all active buffs and skills—requiring one player to keep the boss’s attention (facing away from the team) while others attack from behind. Secondary eye rays apply knockback or a 2-second "petrification" (immobilization) effect. 
5. **Lich & Phylactery** (Seasonal Skeleton Boss): Upon reaching zero health, the Lich does not die immediately; the team must locate and destroy its **Phylactery** (a glowing object within the room) within 15 seconds, or the boss will regenerate 70% of its health. ### C. Classification of Loot Items (Economic Drivers)
1. **Monster Trophies:** D&D-style monster parts → sell via `/orders` or exchange for Enchantment Tomes at Town NPCs.
2. **Art Objects & Relics:** Items with weight/mass → deposit at the Appraisal Station in exchange for *Xu* (Coins).
3. **D&D Magic Scrolls (Single-use):** *Scroll of Recall*, *Scroll of Revivify* (instant revival), *Smoke Veil*, etc. → key commodities on the Black Market Auction House.

---

## 6. ECONOMY, MARKETS & TAVERN CASINO
- **Currency:** *Xu* (stored as `long` integers to avoid floating-point precision errors) + *Glory* (non-tradable prestige points). Integrated via the `Vault API`.
- **Faucet vs. Sink Balance:**
- *Faucets (Currency Inflow):* Relic Appraisal, Secret Contracts, Meteorites, Rare Fish. **PROHIBITED:** Selling items derived from automated farms (Iron, Melon, Sugarcane, Mob Farms) via `/sell`.
- *Sinks (Currency Outflow):* 5% tax on Casino & Coinflip games, Black Market Auction House, Wishing Well, repair costs for specialized gear, and fueling Town Landmarks.
- **`/orders` System (DonutSMP Buy Orders):** Players can create buy orders for raw materials, Trophies, or fish. Funds are placed into **Escrow** immediately upon order creation on the main thread (to prevent race conditions/duplication exploits). The seller receives payment instantly upon fulfillment. ...even if the original lister is offline.
- **Live Black Market Auction:** Automatically triggered by the `EventDirector` when there are 5 or more players online (or during the "golden hour" at 21:30). Items include rare spell scrolls, exclusive decorations, or **relics left behind in the Red Zone** earlier that day. A 120-second countdown is displayed via a BossBar. An **Anti-Snipe** mechanic is in place: if a player places a bid (`/bid`) with less than 15 seconds remaining, the timer resets to 15 seconds.
- **Physical Casino at the Green Zone Tavern (Remote command usage is prohibited—players must be physically present inside the tavern area):**
1. **Group Sic Bo (Big/Small):** A 45-second round begins automatically once a bet is placed (Big: 11–17; Small: 4–10; Triple: three matching dice). Three `ItemDisplay` dice spin on a table in the center of the tavern. A 5% house edge applies: 50% of the collected fees are removed from the economy (burned), and the other 50% is added to the **Jackpot pool**. 
2. **Vietnamese-Style Blackjack:** Uses a Chest GUI combined with `TextDisplay` to show cards openly on the table, allowing others to cheer on the players. Rules include: **"Xi Bang"** (a pair of Aces, 2.5x payout), **"Xi Dach"** (an Ace plus a 10-value card, 2x payout), **"Ngu Linh"** (five cards totaling ≤ 21, 2x payout), **"Underage"** (hands < 16 cannot "stand"), and **"Bust"** (total > 21). 
3. **1v1 Coinflip (`/cf <amount>`):** A head-to-head wager between two players. A GUI displays a coin-flipping animation lasting 3 seconds. A 5% platform fee is deducted and added to the Town Treasury. - **"Anti-Ragequit" Safety Valve:** Betting equipment is strictly prohibited. If your balance falls below `500 Coins` following a gambling loss, you will automatically be assigned the temporary title `[Dead Broke]` (Chúa Chổm), unlocking a short-term **Relief Contract** at the Tavern to help you recover your starting capital of `2,000 Coins`.

---

## 7. SEASONAL PROGRESSION & AGONY MODE
- **Seasonal Cycle:** Lasts **2–4 weeks** and features a clear conclusion—once the **Town Beacon** is upgraded to its maximum level and the Lich Boss in the Red Zone is defeated, fireworks will be launched, and the team’s name will be immortalized in the Hall of Fame via a `TextDisplay`.
- **Town Beacon Sink:** The entire server contributes Relics/Coins to maintain the Beacon’s energy on a weekly basis. This provides buffs (such as *Haste II* within the Green Zone) and slightly increases Relic drop rates in the Red Zone. Energy levels decay over time, encouraging ongoing collective effort.
- **Agony Challenge Mode (Opt-In Toggle):** Players seeking a higher difficulty level can toggle this mode on or off at the Memorial Monument (subject to a `24-hour` cooldown):
- *Drawbacks:* Natural health regeneration from the hunger bar is disabled; health can only be restored by defeating monsters, consuming specific potions or food items, or receiving healing support from teammates. 
- *Rewards:* A `+40%` boost to Relic value/drop rates, `+50%` more Honor Points, the glowing `[Agony]` title, and access to exclusive seasonal weapons and cosmetic items. ---

## 8. ZERO-ADMIN AUTOMATION (DIRECTOR & DISCORD)
- **AI Event Director (Scheduler checks every 10 minutes based on the number of online players `N`):**
- `N = 1–2`: Spawns hidden chests within the Golden Zone + activates individual contracts. 
- `N = 3–6`: Automatically triggers a **Meteor Drop** at a random coordinate within the Red Zone every `45 minutes`. A **Block Snapshot** is saved to RAM before the impact; the terrain is then automatically **rolled back to its original state after 30 minutes** (eliminating the need for map resets). 
- `N >= 7`: Automatically triggers events such as the Black Market Auction, Blood Moon, or World Boss (with boss HP scaling based on the number of players within a `100m` radius).
- **Voice-Hook (Simple Voice Chat API):** Active only within the **Red Zone**. It measures the decibel (dB) level of players speaking via microphone and triggers an event that executes `Mob.setTarget()`—drawing mobs toward the player based on the volume of their voice. Players who are fully dead are muted to those still alive until they respawn in the Green Zone.
- **Embedded JDA Discord Bot:**
- `/join <username> <java|bedrock>`: Automatically adds the user to the whitelist (applying the `Floodgate` prefix for Bedrock players) and stores the mapping between their `discord_id` and `uuid`. 
- **Auto-FOMO Webhook/Channel Feed:** Automatically posts embeds for events such as Meteor Drops, players discovering Mythical-tier items at the Appraisal Station, big wins in the "Storm" gambling mini-game, a player dropping a Relic near the edge of the Green Zone, and a daily summary report at 23:30. ---

## 9. MODULAR ARCHITECTURE & ADE CODING DIRECTIVES

### Standard package structure (`frontier-core`)
```text
src/main/java/com/frontier/core/
├── FrontierPlugin.java // Bootstrap, DI wiring, lifecycle
├── config/ // Typed config loaders (records)
├── persistence/ // StorageProvider, StorageDialect, StorageFactory, DAOs (Account, Order, Stats, Season) — SQLite M0-M2 -> MariaDB/PostgreSQL M3
├── store/ // (M4 Layer 3) StoreBridge UUID ledger, idempotent webhook, chargeback revocation (isolated from AccountService)
├── cosmetic/ // (M4 Layer 3) Cosmetic Wardrobe (Java GUI + Bedrock Floodgate Form)
├── zone/ // ZoneManager, BossBar HUD, DeathPenalty, VanillaNerfs
├── extraction/ // RelicWeight, EscapeStone, DownedManager, RefineryGacha
├── social/ // FishingManager, WishingWell, CheerEmote, SecretContract
├── economy/ // VaultProvider, OrderBoard (Escrow), BlackMarketAuction
├── casino/ // TaiXiuTable (ItemDisplay), XiDachGame, Coinflip, SafetyNet
├── combat/ // WeaponUtility, AgonyManager, MythicMobsCustomMechanics
├── director/ // EventDirector, MeteorSpawner, TerrainSnapshotRollback
├── voice/ // SvcVoiceAggroHook (soft-depend Simple Voice Chat)
└── discord/ // EmbeddedJdaBot (Self-Whitelist, Auto-FOMO Feed)
```

### Mandatory rules for ADE when generating code
1. **Modern API Paper:** Use `net.kyori.adventure.text.Component` and `MiniMessage` (Use of old Spigot's deprecated `ChatColor` is PROHIBITED). Use Bukkit 1.21+'s `ItemDisplay` / `TextDisplay` instead of the invisible ArmorStand.
2. **Safety & Anti-Dupe:** All balance adjustments (additions/subtractions) in systems such as `OrderBoard`, `TavernCasino`, or `BlackMarketAuction` must be validated and synchronized within the cache on the **Primary Server Thread** before being asynchronously flushed to the SQLite database. Blocking the main thread via I/O, HTTP, or JDA calls is strictly prohibited.
3. **Bedrock-Safe UI:** All interactive menus must utilize Inventory GUIs with a maximum of 54 slots (ensuring no dependency on mandatory custom font resource packs) or provide support for the Floodgate Form API whenever `FloodgateApi.getInstance().isFloodgatePlayer(uuid)` returns true.
4. **Soft-Dependency Isolation:** Any class referencing `Simple Voice Chat`, `MythicMobs`, `Floodgate`, or `Vault` must be encapsulated within a dedicated module or adapter. Furthermore, `PluginManager.isPluginEnabled(...)` must be checked prior to registration to ensure the plugin does not crash when tested in an isolated local environment.
5. **No Stubs / No Hallucinated APIs:** The inclusion of `// TODO` comments or the invocation of non-existent functions (relative to the Paper 1.21.4 API) is forbidden. Every new feature must include at least one debug command—`/frontier debug <subcommand>`—to facilitate rapid testing within 60 seconds.

---

## 10. LOCKED DESIGN & BALANCING CONSTANTS (`M1`–`M3`)

| System | Parameter | Locked Value |
| :--- | :--- | :--- |
| **Zones (`zone/`)** | Radii (`d = Math.hypot(x - cx, z - cz)`) | Green `0–350`, Yellow `350–900`, Red `900–1600` (& Nether) |
| **Death Penalty (`DeathPenalty`)** | Green / Yellow / Red | Green: keep `100%`; Yellow: `-20%` durability + drop Relics; Red: `-40%` durability + drop all Relics & `50%` consumables |
| **Survival Locks (`VanillaNerfs`)** | Villagers, Teleports, MLG | Rare enchanted books locked on Villagers; `/tp`, `/home`, `/spawn` & long-range Ender Pearls blocked while holding Relic; Water MLG disabled `> 6` blocks in Red Zone |
| **Traits (`trait/`)** | Pool, Cooldown, Early Reset | `6` traits (*Delver*, *Artisan*, *Field Medic*, *Wayfarer*, *Angler*, *Broker*); `7`-day cooldown; early swap via `Xu` (`AccountService`) |
| **Extraction (`extraction/`)** | Weight, Escape Stone, Downed, Gacha | Relic speed penalty up to `-30%`, off-hand locked at Tier 4; Escape Stone `3.0s` right-click (damage cancels) -> Green Zone + drops `50%` Relics; Downed `90s`, revive `5s`, final death fires `FrontierFinalDeathEvent` + `Glory`; Refinery Gacha `ItemDisplay` `3s` spin |
| **Social (`social/`)** | Fishing, Dishes, Wishing Well, Contracts | Dock fishing auto-event `15m` at `>= 3` players; `15` curated dishes (`curated-seed.json`); Wishing Well `30m` buff; `28` Secret Contracts |
| **Economy & Casino (`economy/`, `casino/`)** | Black Market, Tai Xiu, SafetyNet | Black Market `120s` + `15s` Anti-Snipe (opens `>= 5` players or `21:30`); Tai Xiu `5%` fee split `50%` burned / `50%` Storm Jackpot; `[Chúa Chổm]` `< 500 Xu` -> `2,000 Xu` relief |
| **Agony & LiveOps (`combat/`, `discord/`)** | Agony Bonuses, Discord Summary, Economy | Natural regen OFF, `+40%` Relic, `+50%` Glory; Discord daily summary `23:30`; Sink/Faucet target `0.75–0.95` |