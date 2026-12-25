#!/usr/bin/env python3
"""Makes the card scanner's prints of every printing in cards.json: assets/cards/prints.bin.

  python3 scripts/build_card_prints.py

A print is a 16x22 grid of what the picture looks like (~1 KB), the same as CardPrint.of in
game/CardMatcher.kt: keep the two in step, and raise FORMAT here and in data/CardPrints.kt when it changes.
Pictures the app ships are read from assets/cards. Other printings' (alternate arts, promos, signed) are
downloaded from OpenRift once, one at a time with a pause, and only their print is kept; later runs fetch
just the printings that have none yet. Printings that left the catalog are dropped.

Needs Pillow (pip install pillow). PRINT_PICTURES=<folder> (env) also keeps the downloads there.
"""
import io, json, math, os, struct, time, urllib.error
from pathlib import Path

from PIL import Image

from build_legend_assets import CARDS_OUT, get

PICTURE = "https://openrift.app/media/cards/{}-400w.webp"
PAUSE = 0.4  # seconds between downloads: OpenRift asks for light traffic
FORMAT = 1
GX, GY = 16, 22
WEIGHT = (1.0, 0.7, 0.7)
CUT = 2.5
OUT = CARDS_OUT / "prints.bin"


def card_print(im):
    im = im.convert("RGB")
    if im.width > im.height:
        im = im.transpose(Image.Transpose.ROTATE_270)  # a quarter clockwise, like Picture.turned
    cells = list(im.resize((GX, GY), Image.Resampling.BOX).tobytes())
    cells = list(zip(cells[0::3], cells[1::3], cells[2::3]))
    y = [0.299 * r + 0.587 * g + 0.114 * b for r, g, b in cells]
    channels = (y, [c[0] - l for c, l in zip(cells, y)], [c[2] - l for c, l in zip(cells, y)])
    out = []
    for v, weight in zip(channels, WEIGHT):
        mean = sum(v) / len(v)
        k = 1 / max(math.sqrt(sum((x - mean) ** 2 for x in v) / len(v)), 3)
        out += [round(max(-CUT, min(CUT, (x - mean) * k)) * weight * 50) for x in v]
    return struct.pack(f"{len(out)}b", *out)


def read():
    if not OUT.exists():
        return {}
    d = OUT.read_bytes()
    fmt, n = struct.unpack_from(">ii", d)
    if fmt != FORMAT:
        return {}
    at, prints, size = 8, {}, GX * GY * 3
    for _ in range(n):
        length, = struct.unpack_from(">H", d, at)
        key = d[at + 2:at + 2 + length].decode()
        at += 2 + length
        prints[key] = d[at:at + size]
        at += size
    return prints


def write(prints):
    data = [struct.pack(">ii", FORMAT, len(prints))]
    for key, p in sorted(prints.items()):
        data += [struct.pack(">H", len(key)), key.encode(), p]
    OUT.write_bytes(b"".join(data))


def main():
    had, prints, fetched, failed = read(), {}, 0, []
    keep = os.environ.get("PRINT_PICTURES")
    for card in json.loads((CARDS_OUT / "cards.json").read_text(encoding="utf-8")):
        if card["type"] == "other":
            continue
        for p in card["printings"]:
            key = p["imageId"]
            if key in had:
                prints[key] = had[key]
            elif key == card["imageId"] and card.get("image"):
                prints[key] = card_print(Image.open(CARDS_OUT / card["image"]))
            else:
                saved = Path(keep) / f"{key}.webp" if keep else None
                try:
                    if saved and saved.exists():
                        data = saved.read_bytes()
                    else:
                        time.sleep(PAUSE)
                        data = get(PICTURE.format(key), tries=2)
                        fetched += 1
                        if saved:
                            saved.write_bytes(data)
                    prints[key] = card_print(Image.open(io.BytesIO(data)))
                except (OSError, urllib.error.URLError) as e:
                    failed.append(f"{card['name']} {p['code']}: {e}")
                    if len(failed) > 20:
                        raise SystemExit("Too many downloads failed; stopping. " + "; ".join(failed[:3]))
    write(prints)
    print(f"{len(prints)} prints -> {OUT} ({OUT.stat().st_size // 1024} KB), {fetched} pictures downloaded, {len(failed)} failed")
    for f in failed:
        print("  ", f)


if __name__ == "__main__":
    main()
