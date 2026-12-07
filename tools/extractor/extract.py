#!/usr/bin/env python3
"""
Frontier Core Read-Only Extractor & Resource Pack Pipeline (Phase 0).

Reads Homestead 2.0.1 and Otherworld v8 HF2 modpacks strictly in read-only mode
and generates:
  1. tools/extractor/output/raw-audit.json
  2. src/main/resources/data/curated-seed.json
  3. tools/pack-builder/assets/ (textures, 1.21.4 item_model JSONs, pack.mcmeta)
     + tools/pack-builder/geyser_custom_items.json
     + tools/pack-builder/frontier-pack.zip (verified < 35 MB)
"""

from __future__ import annotations

import json
import re
import shutil
import zipfile
from pathlib import Path
from typing import Any

REPO_ROOT = Path(__file__).resolve().parents[2]
HOMESTEAD_ROOT = Path(
    r"d:\Minecraft\minecraft\game\home\NeoForge-1.21\mods\Instances\Homestead - A Cozy Survival Experience"
)
OTHERWORLD_ROOT = Path(
    r"d:\Minecraft\minecraft\game\home\NeoForge-1.21\mods\Instances\Otherworld [Dungeons & Dragons]"
)

RAW_AUDIT_PATH = REPO_ROOT / "tools" / "extractor" / "output" / "raw-audit.json"
CURATED_SEED_PATH = REPO_ROOT / "src" / "main" / "resources" / "data" / "curated-seed.json"
PACK_ASSETS_DIR = REPO_ROOT / "tools" / "pack-builder" / "assets"
GEYSER_MAPPING_PATH = REPO_ROOT / "tools" / "pack-builder" / "geyser_custom_items.json"
PACK_ZIP_PATH = REPO_ROOT / "tools" / "pack-builder" / "frontier-pack.zip"

MAX_PACK_BYTES = 35 * 1024 * 1024  # 35 MB hard ceiling


def strip_json5_comments(text: str) -> str:
    """Remove // and /* */ comments and trailing commas for simple JSON5 files."""
    text = re.sub(r"/\*.*?\*/", "", text, flags=re.DOTALL)
    lines = []
    for line in text.splitlines():
        # Strip // comments outside quoted strings
        in_str = False
        esc = False
        out_chars = []
        i = 0
        while i < len(line):
            ch = line[i]
            if esc:
                out_chars.append(ch)
                esc = False
            elif ch == "\\":
                out_chars.append(ch)
                esc = True
            elif ch == '"':
                in_str = not in_str
                out_chars.append(ch)
            elif not in_str and ch == "/" and i + 1 < len(line) and line[i + 1] == "/":
                break
            else:
                out_chars.append(ch)
            i += 1
        lines.append("".join(out_chars))
    cleaned = "\n".join(lines)
    cleaned = re.sub(r",(\s*[}\]])", r"\1", cleaned)
    return cleaned


def load_json_relaxed(path: Path) -> Any:
    if not path.exists():
        return None
    raw = path.read_text(encoding="utf-8", errors="replace")
    return json.loads(strip_json5_comments(raw))


def parse_snbt_quests(chapters_dir: Path) -> list[dict[str, Any]]:
    chapters: list[dict[str, Any]] = []
    if not chapters_dir.exists():
        return chapters
    for snbt_file in sorted(chapters_dir.glob("*.snbt")):
        text = snbt_file.read_text(encoding="utf-8", errors="replace")
        quest_ids = re.findall(r'\bid:\s*"([0-9A-F]{16})"', text)
        task_items = re.findall(r'item:\s*"([^"]+)"', text)
        task_entities = re.findall(r'entity:\s*"([^"]+)"', text)
        task_types = re.findall(r'type:\s*"([^"]+)"', text)
        chapters.append(
            {
                "chapter": snbt_file.stem,
                "quest_count": max(0, len(quest_ids) - 1),
                "sample_items": sorted(set(task_items))[:30],
                "sample_entities": sorted(set(task_entities))[:20],
                "task_types": sorted(set(task_types)),
            }
        )
    return chapters


def scan_jar_items_and_lang(jar_path: Path) -> dict[str, Any]:
    result = {"jar": jar_path.name, "textures": [], "lang": {}}
    if not jar_path.exists():
        return result
    with zipfile.ZipFile(jar_path, "r") as zf:
        for name in zf.namelist():
            if name.endswith(".png") and "/textures/item/" in name:
                result["textures"].append(name)
            elif name.endswith("/lang/en_us.json"):
                try:
                    result["lang"] = json.loads(zf.read(name).decode("utf-8", errors="replace"))
                except Exception:
                    pass
    result["textures"].sort()
    return result


def diff_client_vs_server(root: Path) -> dict[str, Any]:
    client_mods = sorted(p.name for p in (root / "mods").glob("*.jar")) if (root / "mods").exists() else []
    server_dir = root / "serverpack" / "mods"
    server_mods = sorted(p.name for p in server_dir.glob("*.jar")) if server_dir.exists() else []
    client_set = set(client_mods)
    server_set = set(server_mods)
    return {
        "client_count": len(client_mods),
        "serverpack_count": len(server_mods),
        "client_only_discarded": sorted(client_set - server_set),
        "server_only": sorted(server_set - client_set),
    }


def extract_png(jar_path: Path, internal_path: str, dest_path: Path) -> int:
    with zipfile.ZipFile(jar_path, "r") as zf:
        data = zf.read(internal_path)
    dest_path.parent.mkdir(parents=True, exist_ok=True)
    dest_path.write_bytes(data)
    return len(data)


def main() -> None:
    if not HOMESTEAD_ROOT.exists() or not OTHERWORLD_ROOT.exists():
        raise FileNotFoundError("One or both modpack directories were not found.")

    # 1. Raw Audit Extraction (read-only)
    homestead_diff = diff_client_vs_server(HOMESTEAD_ROOT)
    otherworld_diff = diff_client_vs_server(OTHERWORLD_ROOT)

    item_obliterator = load_json_relaxed(HOMESTEAD_ROOT / "config" / "item_obliterator.json5") or {}
    mythic_cfg = load_json_relaxed(HOMESTEAD_ROOT / "config" / "mythicupgrades-config.json5") or {}
    bountiful_objs = load_json_relaxed(OTHERWORLD_ROOT / "config" / "bountiful" / "bounty_pools" / "guild_objs.json") or {}
    bountiful_rews = load_json_relaxed(OTHERWORLD_ROOT / "config" / "bountiful" / "bounty_pools" / "_all_rews.json") or {}
    numismatic_cfg = load_json_relaxed(OTHERWORLD_ROOT / "config" / "numismatic-overhaul.json5") or {}
    otherworld_cfg = load_json_relaxed(OTHERWORLD_ROOT / "config" / "otherworld.json5") or {}

    homestead_quests = parse_snbt_quests(HOMESTEAD_ROOT / "config" / "ftbquests" / "quests" / "chapters")
    otherworld_quests = parse_snbt_quests(OTHERWORLD_ROOT / "config" / "ftbquests" / "quests" / "chapters")

    letsdo_jars = {
        "brewery": HOMESTEAD_ROOT / "mods" / "letsdo-brewery-fabric-2.0.6.jar",
        "herbalbrews": HOMESTEAD_ROOT / "mods" / "letsdo-herbalbrews-fabric-1.0.12.jar",
        "farm_and_charm": HOMESTEAD_ROOT / "mods" / "letsdo-farm_and_charm-fabric-1.0.14.jar",
        "candlelight": HOMESTEAD_ROOT / "mods" / "letsdo-candlelight-fabric-2.0.5.jar",
        "bakery": HOMESTEAD_ROOT / "mods" / "letsdo-bakery-fabric-2.0.6.jar",
    }
    mythic_jar = HOMESTEAD_ROOT / "mods" / "mythicupgrades-fabric-1.20.1-5.1.1.jar"
    otherworld_jar = OTHERWORLD_ROOT / "mods" / "otherworld-0.8.5+1.20.1.jar"

    jar_catalog = {k: scan_jar_items_and_lang(v) for k, v in letsdo_jars.items()}
    jar_catalog["mythicupgrades"] = scan_jar_items_and_lang(mythic_jar)
    jar_catalog["otherworld"] = scan_jar_items_and_lang(otherworld_jar)

    raw_audit = {
        "sources": {
            "homestead": str(HOMESTEAD_ROOT),
            "otherworld": str(OTHERWORLD_ROOT),
        },
        "mod_diff": {
            "homestead": homestead_diff,
            "otherworld": otherworld_diff,
        },
        "glue": {
            "item_obliterator_blacklist": item_obliterator.get("blacklisted_items", []),
            "mythicupgrades_config": mythic_cfg,
            "numismatic_overhaul": numismatic_cfg,
            "otherworld_config": otherworld_cfg,
            "bountiful_guild_objs": bountiful_objs.get("content", {}),
            "bountiful_rewards": bountiful_rews.get("content", {}),
        },
        "ftbquests_summary": {
            "homestead_chapters": homestead_quests,
            "otherworld_chapters": otherworld_quests,
        },
        "jar_catalog_counts": {
            k: {"texture_count": len(v["textures"]), "lang_keys": len(v["lang"])}
            for k, v in jar_catalog.items()
        },
    }

    RAW_AUDIT_PATH.parent.mkdir(parents=True, exist_ok=True)
    RAW_AUDIT_PATH.write_text(json.dumps(raw_audit, indent=2, ensure_ascii=False), encoding="utf-8")

    # 2. Curated Seed (Hard Content Budget: <=15 culinary, 8 gems, 25-30 vanilla-safe contracts)
    culinary_specs = [
        # (id, display, source_mod, jar_tex, base_mat, cmd, tier, nutrition, sat, buff_effect, buff_sec, buff_amp, order_xu, lore)
        ("brew_barley_ale", "Bia Lúa Mạch Green Circle", "brewery", "assets/brewery/textures/item/beer_barley.png", "HONEY_BOTTLE", 1001, 1, 4, 4.0, "REGENERATION", 25, 0, 45, "Hồi máu nhẹ trong Agony Mode & giải khát."),
        ("brew_hops_ipa", "Bia Hoa Bia Đắng", "brewery", "assets/brewery/textures/item/beer_hops.png", "HONEY_BOTTLE", 1002, 2, 4, 4.5, "HASTE", 120, 0, 65, "Tăng tốc đào khi khai thác ở Vòng Vàng."),
        ("brew_dark_stout", "Rượu Đen Vùng Biên", "brewery", "assets/brewery/textures/item/dark_brew.png", "HONEY_BOTTLE", 1003, 3, 5, 6.0, "RESISTANCE", 90, 0, 110, "Giảm sát thương nhận vào khi công Boss Vòng Đỏ."),
        ("tea_green", "Trà Xanh Thanh Tâm", "herbalbrews", "assets/herbalbrews/textures/item/green_tea.png", "HONEY_BOTTLE", 1004, 1, 3, 3.5, "SPEED", 90, 0, 40, "Tăng tốc độ di chuyển nhẹ cho chuyến trinh sát."),
        ("tea_black", "Hồng Trà Tỉnh Táo", "herbalbrews", "assets/herbalbrews/textures/item/black_tea.png", "HONEY_BOTTLE", 1005, 1, 3, 3.5, "NIGHT_VISION", 180, 0, 50, "Nhìn rõ trong hầm ngục tối & hang Vòng Vàng."),
        ("tea_oolong", "Trà Ô Long Hộ Thể", "herbalbrews", "assets/herbalbrews/textures/item/oolong_tea.png", "HONEY_BOTTLE", 1006, 2, 4, 4.5, "ABSORPTION", 90, 0, 75, "Tạo lá chắn máu tạm thời trước khi mở rương Mimic."),
        ("tea_lavender", "Trà Oải Hương An Thần", "herbalbrews", "assets/herbalbrews/textures/item/lavender_tea.png", "HONEY_BOTTLE", 1007, 2, 4, 4.0, "REGENERATION", 40, 1, 80, "Nguồn hồi máu chủ lực khi bật Agony Mode."),
        ("tea_hibiscus", "Trà Dâm Bụt Bền Bỉ", "herbalbrews", "assets/herbalbrews/textures/item/hibiscus_tea.png", "HONEY_BOTTLE", 1008, 2, 4, 4.0, "FIRE_RESISTANCE", 180, 0, 85, "Kháng lửa khi tiến vào Nether hoặc khu vực Thiên Thạch."),
        ("coffee_espresso", "Cà Phê Đen Khởi Hành", "herbalbrews", "assets/herbalbrews/textures/item/coffee.png", "HONEY_BOTTLE", 1009, 2, 3, 3.0, "HASTE", 180, 1, 70, "Tăng tốc độ vung tay & đào đá nhanh hơn."),
        ("meal_bacon_eggs", "Trứng Ốp Thịt Xông Khói", "farm_and_charm", "assets/farm_and_charm/textures/item/bacon_with_eggs.png", "COOKED_BEEF", 1010, 1, 8, 9.6, "SATURATION", 20, 0, 55, "Bữa sáng chắc bụng trước khi xuống thuyền ra đảo."),
        ("meal_lamb_ham", "Đùi Cừu Nướng Thảo Mộc", "farm_and_charm", "assets/farm_and_charm/textures/item/baked_lamb_ham.png", "COOKED_MUTTON", 1011, 2, 10, 12.0, "REGENERATION", 35, 0, 95, "Hồi sức ổn định cho tuyến đầu Tanker."),
        ("meal_barley_soup", "Súp Lúa Mạch Ấm Áp", "farm_and_charm", "assets/farm_and_charm/textures/item/barley_soup.png", "MUSHROOM_STEW", 1012, 1, 7, 8.0, "HEALTH_BOOST", 120, 0, 60, "Tăng nhẹ giới hạn máu tối đa trong 2 phút."),
        ("meal_beef_veggies", "Bò Hầm Rau Củ", "farm_and_charm", "assets/farm_and_charm/textures/item/beef_patty_with_vegetables.png", "COOKED_BEEF", 1013, 3, 12, 14.4, "STRENGTH", 90, 0, 130, "Món ăn Raid cao cấp giúp hạ Boss nhanh gọn."),
        ("meal_beef_tartare", "Bò Tartare Quán Rượu", "candlelight", "assets/candlelight/textures/item/beef_tartare.png", "COOKED_BEEF", 1014, 3, 10, 11.0, "LUCK", 180, 0, 140, "Tăng nhẹ vận may khi mở rương & câu cá."),
        ("meal_apple_pie", "Bánh Táo Giòn Bến Cảng", "bakery", "assets/bakery/textures/item/apple_pie_piece.png", "PUMPKIN_PIE", 1015, 1, 6, 7.2, "SPEED", 120, 0, 50, "Món tráng miệng được ưa chuộng trên /orders."),
    ]
    assert len(culinary_specs) <= 15

    # 8 Gem Relics pulling exact numeric hints from mythicupgrades-config.json5
    aq = mythic_cfg.get("aquamarineConfig", {})
    pe = mythic_cfg.get("peridotConfig", {})
    ru = mythic_cfg.get("rubyConfig", {})
    sa = mythic_cfg.get("sapphireConfig", {})
    to = mythic_cfg.get("topazConfig", {})
    am = mythic_cfg.get("ametrineConfig", {})
    ja = mythic_cfg.get("jadeConfig", {})

    gem_specs = [
        ("gem_ruby", "Ngọc Ruby Hút Sinh Lực", "assets/mythicupgrades/textures/item/ruby.png", 2001, 2, "LIFESTEAL", {"haste_amp": ru.get("tools_haste_amplifier", 0), "heal_percent": 6.0, "cooldown_sec": 4.0}),
        ("gem_topaz", "Ngọc Topaz Sóng Xung Kích", "assets/mythicupgrades/textures/item/topaz.png", 2002, 2, "SHOCKWAVE", {"fire_sec": to.get("topaz_tools_fire_seconds", 10.0), "knockback_radius": 3.5, "cooldown_sec": 6.0}),
        ("gem_peridot", "Ngọc Peridot Độc Bùng Nổ", "assets/mythicupgrades/textures/item/peridot.png", 2003, 2, "POISON_BURST", {"poison_sec": pe.get("tools_poison_duration", 1.5), "poison_amp": pe.get("tools_poison_amplifier", 2), "cooldown_sec": 6.0}),
        ("gem_jade", "Ngọc Jade Lướt Gió", "assets/mythicupgrades/textures/item/jade.png", 2004, 2, "WIND_STEP", {"speed_amp": ja.get("speed_amplifier", 2), "jump_amp": ja.get("jump_boost_amplifier", 2), "duration_sec": ja.get("tools_bouncer_duration", 2.0)}),
        ("gem_aquamarine", "Ngọc Aquamarine Băng Giá", "assets/mythicupgrades/textures/item/aquamarine.png", 2005, 2, "FROST_SHIELD", {"freeze_sec": aq.get("tools_freeze_duration", 0.5), "shield_sec": aq.get("ice_shield_duration", 1.0), "shield_amp": aq.get("ice_shield_amplifier", 2)}),
        ("gem_citrine", "Ngọc Citrine Sét Liên Hoàn", "assets/mythicupgrades/textures/item/citrine.png", 2006, 3, "CHAIN_LIGHTNING", {"max_targets": 3, "range_blocks": 5.0, "cooldown_sec": 8.0}),
        ("gem_sapphire", "Ngọc Sapphire Phản Đòn", "assets/mythicupgrades/textures/item/sapphire.png", 2007, 3, "DAMAGE_REFLECT", {"reflect_percent": sa.get("tools_percentage_damage_percent", 5.0), "deflect_amp": sa.get("damage_deflection_amplifier", 2)}),
        ("gem_ametrine", "Ngọc Ametrine Trọng Lực", "assets/mythicupgrades/textures/item/ametrine.png", 2008, 3, "LEVITATION_PULSE", {"levitation_sec": am.get("tools_levitation_duration", 0.75), "levitation_amp": am.get("tools_levitation_amplifier", 4), "cooldown_sec": 8.0}),
    ]
    assert len(gem_specs) == 8

    # Core Extraction & Utility items (using verified Otherworld textures)
    extraction_specs = [
        ("escape_stone", "Đá Thoát Hiểm", "otherworld", "assets/otherworld/textures/item/death_stone.png", "ECHO_SHARD", 3001, 2, 0.0, "Giữ chuột phải 3.0s đứng im để về Vòng Xanh (rơi 50% Relic)."),
        ("relic_t1_common", "Cổ Vật Phủ Bụi (Bậc 1)", "otherworld", "assets/otherworld/textures/item/earth_stone.png", "RAW_COPPER", 3002, 1, 1.0, "Mang về Đài Giám Định Vòng Xanh để mở khóa Xu & vật phẩm."),
        ("relic_t2_uncommon", "Cổ Vật Chạm Khắc (Bậc 2)", "otherworld", "assets/otherworld/textures/item/ice_stone.png", "LAPIS_LAZULI", 3003, 2, 2.0, "Mang về Đài Giám Định Vòng Xanh để mở khóa Xu & Ngọc."),
        ("relic_t3_rare", "Cổ Vật Cổ Đại (Bậc 3)", "otherworld", "assets/otherworld/textures/item/lightning_stone.png", "AMETHYST_SHARD", 3004, 3, 3.5, "Kích hoạt Lời Nguyền Vòng Đỏ. Cấm TP & Water MLG >6 block."),
        ("relic_t4_mythic", "Thánh Tích Thần Thoại (Bậc 4)", "otherworld", "assets/otherworld/textures/item/celestial_essence.png", "NETHER_STAR", 3005, 4, 5.0, "Khóa tay phụ & kích hoạt Lời Nguyền Vòng Đỏ. Giá trị cực cao."),
        ("scroll_recall", "Cuộn Phép Hồi Thành", "otherworld", "assets/otherworld/textures/item/valkyrie_essence.png", "PAPER", 3006, 2, 0.0, "Dùng 1 lần: đưa về Vòng Xanh khi không mang Relic bậc 3-4."),
        ("scroll_revivify", "Cuộn Phép Cải Tử Hoàn Sinh", "otherworld", "assets/otherworld/textures/item/life_stone.png", "PAPER", 3007, 3, 0.0, "Dùng 1 lần: cứu đồng đội đang Downed ngay lập tức."),
        ("scroll_smoke_veil", "Cuộn Phép Màn Khói", "otherworld", "assets/otherworld/textures/item/blighted_essence.png", "PAPER", 3008, 2, 0.0, "Dùng 1 lần: tung mù quái trong 6m để rút lui."),
    ]

    # 28 Curated Vanilla/Paper-Safe Contracts & Bounties (budget: 25-30)
    bounty_raw = bountiful_objs.get("content", {})
    contracts: list[dict[str, Any]] = []
    for key, obj in sorted(bounty_raw.items()):
        ent = str(obj.get("content", ""))
        if ent.startswith("minecraft:"):
            target_ent = ent.split(":", 1)[1].upper()
            worth = int(obj.get("unitWorth", 25))
            contracts.append(
                {
                    "id": f"bounty_{target_ent.lower()}",
                    "title": f"Săn {target_ent.replace('_', ' ').title()}",
                    "category": "HUNT",
                    "source": "otherworld:bountiful",
                    "target_type": "ENTITY_KILL",
                    "target": target_ent,
                    "amount_min": int(obj.get("amount", {}).get("min", 2)),
                    "amount_max": int(obj.get("amount", {}).get("max", 5)),
                    "xu_per_unit": worth,
                    "glory_reward": max(5, worth // 5),
                }
            )

    extra_contracts = [
        ("contract_brew_ale", "Giao Bia Lúa Mạch Quán Rượu", "CULINARY", "homestead:brewery", "DELIVER_FRONTIER_ITEM", "brew_barley_ale", 2, 4, 55, 10),
        ("contract_tea_green", "Tiếp Tế Trà Xanh Bến Cảng", "CULINARY", "homestead:herbalbrews", "DELIVER_FRONTIER_ITEM", "tea_green", 2, 4, 50, 10),
        ("contract_tea_lavender", "Pha Trà An Thần Cho Đội Agony", "CULINARY", "homestead:herbalbrews", "DELIVER_FRONTIER_ITEM", "tea_lavender", 1, 3, 95, 20),
        ("contract_meal_beef", "Chuẩn Bị Bò Hầm Cho Chuyến Raid", "CULINARY", "homestead:farm_and_charm", "DELIVER_FRONTIER_ITEM", "meal_beef_veggies", 1, 2, 145, 30),
        ("contract_apple_pie", "Nướng Bánh Táo Hội Chợ", "CULINARY", "homestead:bakery", "DELIVER_FRONTIER_ITEM", "meal_apple_pie", 2, 5, 55, 12),
        ("contract_fish_cod", "Thu Hoạch Cá Tuyết Bến Cảng", "SOCIAL", "homestead:fish", "DELIVER_VANILLA_ITEM", "COD", 6, 12, 15, 8),
        ("contract_fish_salmon", "Thu Hoạch Cá Hồi Bến Cảng", "SOCIAL", "homestead:fish", "DELIVER_VANILLA_ITEM", "SALMON", 4, 8, 22, 10),
        ("contract_cheer_allies", "Hô Hào Cổ Vũ Đồng Đội", "SOCIAL", "frontier:social", "CHEER_ALLY", "ANY_ALLY", 2, 4, 40, 15),
        ("contract_revive_ally", "Cứu Đồng Đội Đang Gục Ngã", "SOCIAL", "frontier:extraction", "REVIVE_DOWNED", "ANY_ALLY", 1, 2, 120, 40),
        ("contract_refine_relic", "Giám Định Cổ Vật Tại Quảng Trường", "EXTRACTION", "frontier:extraction", "REFINE_RELIC", "ANY_RELIC", 2, 4, 70, 20),
        ("contract_wishing_well", "Gieo Xu Cầu May Ở Giếng Ước", "SOCIAL", "frontier:social", "WISHING_WELL_USE", "WELL", 1, 1, 80, 15),
        ("contract_extract_rim", "Sống Sót Mang Relic Từ Vòng Đỏ", "FRONTIER_RIM", "frontier:zone", "EXTRACT_FROM_RED", "ANY_RELIC", 1, 2, 180, 50),
        ("contract_hunt_blaze", "Diệt Quỷ Lửa Vùng Nether/Vòng Đỏ", "FRONTIER_RIM", "otherworld:ftbquests", "ENTITY_KILL", "BLAZE", 3, 6, 60, 20),
        ("contract_hunt_enderman", "Thu Thập Tinh Thể Enderman", "FRONTIER_RIM", "otherworld:ftbquests", "ENTITY_KILL", "ENDERMAN", 2, 4, 75, 25),
        ("contract_hunt_ravager", "Hạ Quái Thú Đột Kích (Ravager)", "FRONTIER_RIM", "otherworld:ftbquests", "ENTITY_KILL", "RAVAGER", 1, 1, 250, 60),
        ("contract_hunt_kobold", "Dọn Ổ Kobold Trapmaster", "HUNT", "frontier:mythic", "MYTHIC_KILL", "kobold_trapmaster", 2, 4, 90, 30),
        ("contract_hunt_mimic", "Phá Bẫy Rương Giả Mimic", "HUNT", "frontier:mythic", "MYTHIC_KILL", "mimic", 1, 2, 160, 45),
        ("contract_gather_amethyst", "Khai Thác Mảnh Thạch Anh Vòng Vàng", "GATHER", "homestead:mining", "DELIVER_VANILLA_ITEM", "AMETHYST_SHARD", 4, 8, 25, 10),
        ("contract_gather_glowstone", "Thu Thập Bụi Đá Phát Sáng", "GATHER", "homestead:alchemy", "DELIVER_VANILLA_ITEM", "GLOWSTONE_DUST", 8, 16, 12, 10),
    ]
    for cid, title, cat, src, ttype, targ, amin, amax, xpu, glory in extra_contracts:
        contracts.append(
            {
                "id": cid,
                "title": title,
                "category": cat,
                "source": src,
                "target_type": ttype,
                "target": targ,
                "amount_min": amin,
                "amount_max": amax,
                "xu_per_unit": xpu,
                "glory_reward": glory,
            }
        )

    assert 25 <= len(contracts) <= 30, f"Contract budget out of range: {len(contracts)}"

    curated_seed = {
        "schema_version": 1,
        "generated_from": ["Homestead 2.0.1", "Otherworld v8 HF2"],
        "budget": {
            "culinary_count": len(culinary_specs),
            "culinary_max": 15,
            "gem_count": len(gem_specs),
            "gem_exact": 8,
            "contract_count": len(contracts),
            "contract_range": "25-30",
        },
        "culinary_buffs": [
            {
                "id": sid,
                "display_name": disp,
                "source_mod": mod,
                "base_material": mat,
                "custom_model_data": cmd,
                "tier": tier,
                "weight": 0.25,
                "nutrition": nut,
                "saturation": sat,
                "buff_effect": eff,
                "buff_duration_sec": sec,
                "buff_amplifier": amp,
                "order_base_xu": oxu,
                "lore": lore,
                "texture_key": f"frontier:item/{sid}",
            }
            for sid, disp, mod, _, mat, cmd, tier, nut, sat, eff, sec, amp, oxu, lore in culinary_specs
        ],
        "gem_relics": [
            {
                "id": gid,
                "display_name": disp,
                "source_mod": "mythicupgrades",
                "base_material": "EMERALD",
                "custom_model_data": cmd,
                "tier": tier,
                "weight": 0.5,
                "effect_type": etype,
                "params": params,
                "texture_key": f"frontier:item/{gid}",
            }
            for gid, disp, _, cmd, tier, etype, params in gem_specs
        ],
        "extraction_items": [
            {
                "id": eid,
                "display_name": disp,
                "source_mod": src,
                "base_material": mat,
                "custom_model_data": cmd,
                "tier": tier,
                "weight": wt,
                "lore": lore,
                "texture_key": f"frontier:item/{eid}",
            }
            for eid, disp, src, _, mat, cmd, tier, wt, lore in extraction_specs
        ],
        "contracts_and_bounties": contracts,
    }

    CURATED_SEED_PATH.parent.mkdir(parents=True, exist_ok=True)
    CURATED_SEED_PATH.write_text(json.dumps(curated_seed, indent=2, ensure_ascii=False), encoding="utf-8")

    # 3. Resource Pack Pipeline (extract 2D PNGs + 1.21.4 item_model + Geyser mapping)
    if PACK_ASSETS_DIR.exists():
        shutil.rmtree(PACK_ASSETS_DIR)
    PACK_ASSETS_DIR.mkdir(parents=True, exist_ok=True)

    (PACK_ASSETS_DIR / "pack.mcmeta").write_text(
        json.dumps(
            {
                "pack": {
                    "pack_format": 46,
                    "description": "The Frontier SMP Crossplay Resource Pack (MC 1.21.4)",
                }
            },
            indent=2,
        ),
        encoding="utf-8",
    )

    geyser_items: dict[str, list[dict[str, Any]]] = {}
    extracted_textures = 0
    total_texture_bytes = 0

    all_pack_items: list[tuple[str, Path, str, str, int]] = []
    for sid, _, mod, tex, mat, cmd, *_ in culinary_specs:
        all_pack_items.append((sid, letsdo_jars[mod], tex, mat, cmd))
    for gid, _, tex, cmd, *_ in gem_specs:
        all_pack_items.append((gid, mythic_jar, tex, "EMERALD", cmd))
    for eid, _, _, tex, mat, cmd, *_ in extraction_specs:
        all_pack_items.append((eid, otherworld_jar, tex, mat, cmd))

    for item_id, jar_path, tex_path, base_mat, cmd in all_pack_items:
        dest_png = PACK_ASSETS_DIR / "assets" / "frontier" / "textures" / "item" / f"{item_id}.png"
        total_texture_bytes += extract_png(jar_path, tex_path, dest_png)
        extracted_textures += 1

        # 1.21.4 item_model definition: assets/frontier/items/<id>.json
        item_def = PACK_ASSETS_DIR / "assets" / "frontier" / "items" / f"{item_id}.json"
        item_def.parent.mkdir(parents=True, exist_ok=True)
        item_def.write_text(
            json.dumps(
                {
                    "model": {
                        "type": "minecraft:model",
                        "model": f"frontier:item/{item_id}",
                    }
                },
                indent=2,
            ),
            encoding="utf-8",
        )

        # Model JSON: assets/frontier/models/item/<id>.json
        model_def = PACK_ASSETS_DIR / "assets" / "frontier" / "models" / "item" / f"{item_id}.json"
        model_def.parent.mkdir(parents=True, exist_ok=True)
        model_def.write_text(
            json.dumps(
                {
                    "parent": "minecraft:item/generated",
                    "textures": {
                        "layer0": f"frontier:item/{item_id}",
                    },
                },
                indent=2,
            ),
            encoding="utf-8",
        )

        vanilla_key = f"minecraft:{base_mat.lower()}"
        geyser_items.setdefault(vanilla_key, []).append(
            {
                "name": f"frontier_{item_id}",
                "custom_model_data": cmd,
                "display_name": item_id,
                "icon": f"frontier:item/{item_id}",
            }
        )

    GEYSER_MAPPING_PATH.parent.mkdir(parents=True, exist_ok=True)
    GEYSER_MAPPING_PATH.write_text(
        json.dumps({"format_version": "2", "items": geyser_items}, indent=2),
        encoding="utf-8",
    )

    with zipfile.ZipFile(PACK_ZIP_PATH, "w", compression=zipfile.ZIP_DEFLATED) as pz:
        for file in sorted(PACK_ASSETS_DIR.rglob("*")):
            if file.is_file():
                pz.write(file, file.relative_to(PACK_ASSETS_DIR))

    zip_size = PACK_ZIP_PATH.stat().st_size
    if zip_size >= MAX_PACK_BYTES:
        raise RuntimeError(f"Resource pack exceeded 35MB budget: {zip_size} bytes")

    print(
        json.dumps(
            {
                "raw_audit": str(RAW_AUDIT_PATH),
                "curated_seed": str(CURATED_SEED_PATH),
                "budgets": curated_seed["budget"],
                "extracted_textures": extracted_textures,
                "raw_texture_bytes": total_texture_bytes,
                "pack_zip": str(PACK_ZIP_PATH),
                "pack_zip_bytes": zip_size,
                "pack_under_35mb": zip_size < MAX_PACK_BYTES,
                "geyser_mapping": str(GEYSER_MAPPING_PATH),
            },
            indent=2,
        )
    )


if __name__ == "__main__":
    main()
