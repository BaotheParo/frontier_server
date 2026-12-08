# PLAYTEST_CHECKLIST.md — THE FRONTIER SMP (`frontier-core`)

> Kịch bản kiểm thử thực chiến cho **Java PC** và **Bedrock (Geyser/Floodgate)** qua 5 cột mốc: **Phase 0 (M0)**, **Gate M0.5**, **Gate M1**, **Gate M2**, và **Gate M3**.

---

## Phase 0 (M0) — Foundation Smoke Check (`< 2 phút`)

### Mục tiêu
Xác nhận `frontier-core.jar` khởi động sạch (không cần Discord token thật hay soft-depend chưa cài), nạp đúng `curated-seed.json`, ghi đúng Faceland PDC (`frontier:item_id` + `frontier:tier`), cộng/trừ `Xu` an toàn trên main thread qua `AccountDao`, và log `[DISCORD-DRY-RUN]`.

### Các bước thực hiện
1. **Boot & Dry-Run (Console):** Khởi động Paper `1.21.4` với `build/libs/frontier-core.jar` → log `[DISCORD-DRY-RUN]`, `ItemRegistry loaded 31 items (15 culinary, 8 gems, 8 extraction) and 28 contracts.`, `FrontierCore enabled`. Không stacktrace.
2. **Seed & Soft-Depends:** Chạy `/frontier debug seed` → `[Frontier] Curated Seed loaded: 31 items, 28 contracts.`
3. **Item & Faceland PDC:** Chạy `/frontier debug item gem_ruby`, `brew_barley_ale`, `relic_t4_mythic 4` → `/data get entity @s SelectedItem` chỉ chứa `frontier:item_id` và `frontier:tier`.
4. **Account & SQLite Persistence:** `/frontier debug account <player>` (`Xu: 500 | Glory: 0`) → `addxu 250` (`Xu: 750`) → `/stop` & restart → vẫn giữ `Xu: 750`.
5. **Discord Dry-Run Ping:** `/frontier debug discord` → `[DISCORD-DRY-RUN] Feed | Phase 0 Debug Ping`.

---

## Gate M0.5 — Local Crossplay Harness & Resource Pack

- [ ] **Local Server Boot:** `infra/local-server/` khởi động sạch Paper `1.21.4` + Geyser + Floodgate + ViaVersion + GrimAC + Simple Voice Chat + MythicMobs Free + Datapack *Dungeons and Taverns* với 0 lỗi startup.
- [ ] **Crossplay Join:** Java PC và Bedrock Mobile (prefix `.`) join cùng một thế giới thành công; GrimAC không kick/false-ban client Bedrock.
- [ ] **Resource Pack `< 35MB`:** `tools/pack-builder/build_pack.py` xuất `frontier-pack.zip` (`< 35MB`) kèm SHA-1; cả Java và Bedrock tự tải pack khi vào server.
- [ ] **31-Item Parity:** Chạy `/frontier debug item <id>` cho các món ăn, gem và relic → icon hiển thị đúng trên cả Java PC và Bedrock Mobile.
- [ ] **Localization:** `messages_vi.yml` qua `MessageService` hiển thị tiếng Việt có dấu UTF-8 chuẩn qua MiniMessage trên cả 2 nền tảng.

---

## Gate M1 — Vertical Slice Prototype (15-Minute Crossplay Hunt)

- [ ] **Dual-Client 15-Minute Hunt:** 1 Java PC + 1 Bedrock Mobile cùng xuất phát từ Green Hub sang Yellow/Red Zone; BossBar cập nhật realtime theo `ZoneCalculator`.
- [ ] **Trait & VanillaNerfs:** Chọn/đổi Trait qua Chest GUI (`<= 54` slot) trên Java và Floodgate Form trên Bedrock; xác nhận Villager khóa sách hiếm, chặn `/tp`/`/home`/`/spawn` khi ôm Relic, và tắt Water MLG `> 6` block ở Red Zone.
- [ ] **Prototype D&D Mob (`Kobold Trapmaster` / `Mimic`):** Telegraph `1.2s–1.8s` hiển thị rõ trên cả PC và Mobile; không lag packet.
- [ ] **Downed / Revive & Extraction:** Test gục `90s` + đồng đội giữ chuột phải `5s` cứu; test Đá Thoát Hiểm (`3.0s` channel, trúng đòn hủy, về Green Zone rớt `50%` Relic); test Đài Giám Định `ItemDisplay` `3s`.
- [ ] **`/orders` Escrow Integrity:** Đặt lệnh mua & bán trên `/orders` → xác nhận trừ/cộng `Xu` qua `AccountService` không dupe, không race condition, không vỡ UI.

---

## Gate M2 — Internal Season 0 (2 Weeks, 10–20 Players)

- [ ] **Zero-Admin Operation:** Toàn bộ Admin tháo quyền `OP` trong suốt 2 tuần Season 0; `EventDirector`, `EmbeddedJdaBot` Live (`/join`, Auto-FOMO, tổng kết `23:30`) và `SvcVoiceAggroHook` tự vận hành 100%.
- [ ] **Full Content Verification:** Test đủ Social Hub (Hồ câu `>= 3` người, 15 món ăn, Giếng ước `30m`, `Shift+F` Cheer, 28 Hợp đồng), Tavern Casino (`TaiXiuTable`, `XiDachGame`, `CoinflipManager`, `[Chúa Chổm]` `< 500 Xu` + cứu trợ `2,000 Xu`), 5 D&D Entities, `AgonyManager` (`+40%` Relic / `+50%` Glory), và `TownBeacon`.
- [ ] **Economy Balance:** Chạy mô phỏng Monte Carlo Python + đo telemetry thực tế xác nhận tỷ lệ **Sink/Faucet đạt `0.75–0.95`**.
- [ ] **Crash Safety (`kill -9`):** Giết tiến trình server đột ngột (`kill -9`) ngay giữa lúc **Thiên Thạch (`MeteorSpawner`)** đang rơi và **Đấu giá Chợ Đen (`BlackMarketAuction`)** đang chạy → khởi động lại xác nhận:
  - Tổng `Xu` toàn server được bảo toàn (0 mất mát, 0 nhân đôi).
  - `TerrainSnapshotRollback.recoverPendingSnapshots()` khôi phục địa hình `100%` không để lại hố sẹo.

---

## Gate M3 — Public Readiness (Clean-Room, Blind UX & Red-Team)

- [ ] **100% Copyright Clean-Room Audit:** Xác nhận 0 asset từ modpack bên thứ ba còn sót lại trong resource pack CDN (`Cloudflare R2` + Geyser mapping, `< 35MB`).
- [ ] **MariaDB / PostgreSQL Migration:** `StorageFactory` chuyển `storage.dialect` sang `mariadb` / `postgresql` mượt mà; toàn bộ DAO integration tests xanh.
- [ ] **Blind Stranger Playtest:** 2–3 người chơi lạ (chưa từng nghe giải thích) tự vào Green Hub Dock, dùng La Bàn Onboarding + quest mẫu và chơi thông suốt đến Red Zone mà không cần hướng dẫn miệng.
- [ ] **Internal Red-Team:** Đội kiểm thử nội bộ chủ động tấn công phá hoại Green Zone (Land Claim + CoreProtect), test bypass GrimAC, và thử bào `Xu` từ `SafetyNet` / `SecretContractManager` bằng acc clone/IP trùng → bị chặn `100%`.
