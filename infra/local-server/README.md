# Local Crossplay Harness (`infra/local-server/`)

Reproducible local test server setup for **THE FRONTIER SMP (`frontier-core`)** on **PaperMC 1.21.4 LTS** with **Java PC + Bedrock Mobile/Console** crossplay.

> **Important:** Never commit downloaded `.jar` binaries, `world/` directories, `logs/`, `.env`, or `infra/local-server/runtime/` to Git.

## 1. Required Plugins & Datapacks

See [plugins-manifest.json](file:///d:/Minecraft/frontier-core/infra/local-server/plugins-manifest.json) for pinned roles and official download URLs:
- **Server Core:** PaperMC `1.21.4` LTS (Java 21)
- **Crossplay:** `Geyser-Spigot` + `Floodgate` (Bedrock prefix `.`) + `ViaVersion`
- **Anti-Cheat:** `GrimAC` (configured with Floodgate Bedrock exemptions)
- **Voice Chat:** `Simple Voice Chat 2.6.0+` + `SimpleVoice-Geyser` (HTTPS reverse proxy web client for Bedrock)
- **Mobs & World:** `MythicMobs` (Free v5.14+) + `Dungeons and Taverns` datapack (`world/datapacks/`, `pack_format` 1.21.4)

## 2. Setup Steps

1. Create `infra/local-server/runtime/` and place the Paper `1.21.4` server JAR + downloaded plugin JARs into `runtime/plugins/`.
2. Copy `server.properties.template` -> `runtime/server.properties` and `paper-world-defaults.template.yml` -> `runtime/config/paper-world-defaults.yml`.
3. Build the resource pack (`< 35MB`):
   ```powershell
   python tools/pack-builder/build_pack.py
   ```
   Copy `build/resourcepack/frontier-pack.zip` to your local HTTP host or Geyser `packs/` folder, and set `resource-pack=` and `resource-pack-sha1=` in `runtime/server.properties` from `build/resourcepack/frontier-pack.sha1`.
   Copy `build/resourcepack/geyser_custom_items.json` to `runtime/plugins/Geyser-Spigot/custom_mappings/`.
4. Deploy `frontier-core.jar` using:
   ```powershell
   .\infra\local-server\deploy-local.ps1 -Build
   ```
5. **Bedrock Mobile & Voice Notes:**
   - Open UDP port `19132` (Geyser) and TCP port `25565` (Paper) on your LAN/firewall.
   - For Bedrock Voice Chat, run `SimpleVoice-Geyser` behind a local HTTPS reverse proxy (e.g., Caddy/Nginx) so mobile browsers allow microphone access.
