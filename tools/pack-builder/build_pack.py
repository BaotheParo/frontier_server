#!/usr/bin/env python3
"""Deterministic Minecraft 1.21.4 + Geyser Resource Pack builder for frontier-core."""

import argparse
import hashlib
import json
import struct
import sys
import zipfile
import zlib
from pathlib import Path

PACK_FORMAT_1_21_4 = 46
MAX_PACK_BYTES = 35 * 1024 * 1024


def make_png_16x16(item_id: str) -> bytes:
    """Deterministically creates a valid 16x16 RGBA PNG from an item_id hash."""
    digest = hashlib.sha256(item_id.encode("utf-8")).digest()
    r, g, b = digest[0], digest[1], digest[2]
    r2, g2, b2 = digest[3], digest[4], digest[5]

    raw_rows = bytearray()
    for y in range(16):
        raw_rows.append(0)  # filter type 0
        for x in range(16):
            border = x in (0, 15) or y in (0, 15)
            pr, pg, pb = (r2, g2, b2) if border else (r, g, b)
            raw_rows.extend((pr, pg, pb, 255))

    def chunk(tag: bytes, data: bytes) -> bytes:
        crc = zlib.crc32(tag + data) & 0xFFFFFFFF
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", crc)

    ihdr = struct.pack(">IIBBBBB", 16, 16, 8, 6, 0, 0, 0)
    idat = zlib.compress(bytes(raw_rows), level=9)
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", idat) + chunk(b"IEND", b"")


def collect_items(seed: dict) -> list[dict]:
    items: list[dict] = []
    for section in ("culinary_buffs", "gem_relics", "extraction_items"):
        entries = seed.get(section, [])
        if isinstance(entries, list):
            items.extend(entries)
    return items


def main() -> int:
    repo_root = Path(__file__).resolve().parents[2]
    parser = argparse.ArgumentParser(description="Build frontier-pack.zip and Geyser mappings.")
    parser.add_argument(
        "--seed",
        type=Path,
        default=repo_root / "src" / "main" / "resources" / "data" / "curated-seed.json",
    )
    parser.add_argument(
        "--textures-dir",
        type=Path,
        default=Path(__file__).resolve().parent / "assets" / "frontier" / "textures" / "item",
    )
    parser.add_argument(
        "--output-dir",
        type=Path,
        default=repo_root / "build" / "resourcepack",
    )
    args = parser.parse_args()

    if not args.seed.is_file():
        print(f"ERROR: Seed file not found: {args.seed}", file=sys.stderr)
        return 1

    seed_data = json.loads(args.seed.read_text(encoding="utf-8"))
    items = collect_items(seed_data)
    if not items:
        print("ERROR: No items found in curated-seed.json", file=sys.stderr)
        return 1

    args.output_dir.mkdir(parents=True, exist_ok=True)
    zip_path = args.output_dir / "frontier-pack.zip"
    sha1_path = args.output_dir / "frontier-pack.sha1"
    geyser_path = args.output_dir / "geyser_custom_items.json"
    provenance_path = args.output_dir / "asset-provenance.json"

    pack_mcmeta = {
        "pack": {
            "pack_format": PACK_FORMAT_1_21_4,
            "description": "THE FRONTIER SMP Resource Pack (1.21.4 + Geyser)",
        }
    }

    geyser_items: dict[str, list[dict]] = {}
    provenance_entries: list[dict] = []

    with zipfile.ZipFile(zip_path, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=9) as zf:
        def write_zip_json(arcname: str, payload: dict) -> None:
            info = zipfile.ZipInfo(arcname, date_time=(2026, 1, 1, 0, 0, 0))
            info.compress_type = zipfile.ZIP_DEFLATED
            zf.writestr(info, json.dumps(payload, indent=2, ensure_ascii=False).encode("utf-8"))

        def write_zip_bytes(arcname: str, data: bytes) -> None:
            info = zipfile.ZipInfo(arcname, date_time=(2026, 1, 1, 0, 0, 0))
            info.compress_type = zipfile.ZIP_DEFLATED
            zf.writestr(info, data)

        write_zip_json("pack.mcmeta", pack_mcmeta)

        for item in items:
            item_id = item["id"]
            base_mat = f"minecraft:{str(item['base_material']).lower()}"
            cmd = int(item["custom_model_data"])
            texture_key = item.get("texture_key", f"frontier:item/{item_id}")

            # 1.21.4 item_model definition
            write_zip_json(
                f"assets/frontier/items/{item_id}.json",
                {"model": {"type": "minecraft:model", "model": texture_key}},
            )
            # Item model
            write_zip_json(
                f"assets/frontier/models/item/{item_id}.json",
                {"parent": "minecraft:item/generated", "textures": {"layer0": texture_key}},
            )

            local_png = args.textures_dir / f"{item_id}.png"
            if local_png.is_file():
                png_bytes = local_png.read_bytes()
                status = "LOCAL_TEXTURE"
            else:
                png_bytes = make_png_16x16(item_id)
                status = "PLACEHOLDER_M3_SWAP_REQUIRED"

            write_zip_bytes(f"assets/frontier/textures/item/{item_id}.png", png_bytes)

            geyser_items.setdefault(base_mat, []).append(
                {
                    "name": f"frontier_{item_id}",
                    "custom_model_data": cmd,
                    "display_name": item.get("display_name", item_id),
                    "icon": texture_key,
                }
            )
            provenance_entries.append(
                {
                    "id": item_id,
                    "base_material": base_mat,
                    "custom_model_data": cmd,
                    "status": status,
                }
            )

    zip_bytes = zip_path.read_bytes()
    zip_size = len(zip_bytes)
    if zip_size >= MAX_PACK_BYTES:
        print(
            f"ERROR: Pack size {zip_size} bytes exceeds limit {MAX_PACK_BYTES} bytes",
            file=sys.stderr,
        )
        return 2

    sha1_hex = hashlib.sha1(zip_bytes).hexdigest().lower()
    sha1_path.write_text(sha1_hex + "\n", encoding="utf-8")

    geyser_payload = {"format_version": "2", "items": geyser_items}
    geyser_path.write_text(json.dumps(geyser_payload, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")

    provenance_payload = {
        "pack_format": PACK_FORMAT_1_21_4,
        "item_count": len(items),
        "zip_size_bytes": zip_size,
        "max_size_bytes": MAX_PACK_BYTES,
        "sha1": sha1_hex,
        "items": provenance_entries,
    }
    provenance_path.write_text(
        json.dumps(provenance_payload, indent=2, ensure_ascii=False) + "\n", encoding="utf-8"
    )

    print(
        f"PACK_OK items={len(items)} zip_size={zip_size} sha1={sha1_hex} out={args.output_dir}"
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
