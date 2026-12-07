# PLAYTEST_CHECKLIST.md — THE FRONTIER SMP (`frontier-core`)

> Kịch bản kiểm thử nhanh (**1–2 phút/lượt**) dành cho **Java PC** và **Bedrock (Geyser/Floodgate)** trước khi mở khóa các Phase tiếp theo.

---

## Phase 0 — Stop Gate 1 Verification (`< 2 phút`)

### Mục tiêu
Xác nhận `frontier-core.jar` khởi động sạch (không cần Discord token thật hay các soft-depend chưa cài), nạp đúng `curated-seed.json`, ghi đúng Faceland PDC, cộng/trừ `Xu` an toàn trên main thread, và hiển thị resource pack trên cả Java + Bedrock.

### Điều kiện chuẩn bị
- Copy `build/libs/frontier-core.jar` vào thư mục `plugins/` của Paper `1.21.4`.
- *(Tùy chọn test crossplay)* Cài `Geyser-Spigot` + `Floodgate` và nạp `tools/pack-builder/frontier-pack.zip` (Java) + `tools/pack-builder/geyser_custom_items.json` (Geyser).
- Để trống `DISCORD_TOKEN` trong `config.yml`/`.env` để kiểm tra chế độ `dry-run`.

### Các bước thực hiện (60–90 giây)
1. **Kiểm tra Boot & Dry-Run (Console):**
   - Khởi động server Paper `1.21.4`.
   - **Kỳ vọng:** Log xuất hiện `[DISCORD-DRY-RUN] Token is blank or placeholder...`, `ItemRegistry loaded 31 items (15 culinary, 8 gems, 8 extraction) and 28 contracts.`, và `FrontierCore enabled | Center=(0.0, 0.0) Radii=(350/900/1600) | Discord=DRY-RUN | SoftDepends=[...]`. Không có stacktrace lỗi.
2. **Kiểm tra Seed & Soft-Depends (Java hoặc Bedrock OP):**
   - Chạy `/frontier debug seed`
   - **Kỳ vọng:** Chat hiện `[Frontier] Curated Seed loaded: 31 items, 28 contracts. SoftDepends: ...`.
3. **Kiểm tra Item & Faceland PDC + Resource Pack (Java + Bedrock):**
   - Chạy `/frontier debug item gem_ruby` và `/frontier debug item brew_barley_ale` và `/frontier debug item relic_t4_mythic 4`.
   - **Kỳ vọng:**
     - Người chơi nhận đủ 3 vật phẩm với tên màu theo tier (`Bậc 2/3/4`), lore trọng lượng, và icon custom model data hiển thị đúng trên cả Java PC và Bedrock (nếu đã gắn Geyser pack).
     - Dùng `/data get entity @s SelectedItem` (Java) kiểm tra `minecraft:custom_data` / `PublicBukkitValues` chỉ chứa đúng `frontier:item_id` và `frontier:tier` (không nhồi JSON/chỉ số dài).
4. **Kiểm tra Tài khoản & SQLite Persistence:**
   - Chạy `/frontier debug account <tên_người_chơi>` → kiểm tra số dư mặc định (`Xu: 500 | Glory: 0`).
   - Chạy `/frontier debug account <tên_người_chơi> addxu 250` → **Kỳ vọng:** `Xu: 750 | Glory: 0`.
   - Restart server (`/stop` rồi bật lại) và chạy lại `/frontier debug account <tên_người_chơi>` → **Kỳ vọng:** Vẫn giữ `Xu: 750`.
5. **Kiểm tra Discord Dry-Run Ping:**
   - Chạy `/frontier debug discord`
   - **Kỳ vọng:** Chat báo `Discord Bot mode: DRY-RUN (ping logged/sent).` và console in `[DISCORD-DRY-RUN] Feed | Phase 0 Debug Ping -> Triggered by ...`.
