#!/usr/bin/env python3
"""文字盤の切り絵の色違いを、Wear の `paper_backdrop.xml` と同じ形から PNG に書き出す。

使い方：python3 scripts/watchface_paper.py   （Pillow が必要。リポジトリのどこから実行してもよい）

Watch Face Format はパスも色の差し替えも扱えないため、ペットの色ごとに1枚ずつ用意する。
深呼吸中は Wear の `paper_mist.xml` をそのまま使う。
色を変えるときは PALETTES を直して実行し、プレビュー（`watchface_preview.xml`）の写しもそろえる。
"""
import re
import xml.etree.ElementTree as ET
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
WEAR = ROOT / "wear/src/main/res/drawable"
OUT = ROOT / "watchface/src/main/res/drawable"
ANDROID = "{http://schemas.android.com/apk/res/android}"
SIZE = (600, 232)
SUPERSAMPLE = 4

# paper_backdrop.xml のパスと同じ順：
# 縁、外の空、中の空、内の空、光、月と星、奥の山、手前の山、葉、小さな葉、地面
# 光はペットの体より暗くし、同じ色みの背景にペットを沈ませない。
PALETTES = {
    "paper_green": "#1C3A34 #234C42 #2C6152 #387863 #46907A #FFF2CD #2A5C4E #1F443B #CDEBD2 #7DBFA3 #16302C",
    "paper_yellow": "#40351D #57471F #705B26 #8A702F #A5873B #FFF2CD #6A5524 #4A3C1D #F3E6B5 #CDB56C #352B18",
    "paper_red": "#4A2029 #642B35 #823842 #A04650 #B85A60 #FFF2CD #77333E #55252F #F7CDC4 #DB8F8D #3A1A24",
    "paper_purple": "#30234F #413069 #553F87 #6A50A3 #7F66B8 #FFF2CD #4E3A7C #38295C #DCCDF3 #A78FD6 #261C40",
    "paper_gray": "#2A2D37 #343843 #404551 #4C525F #59606E #DADDE0 #3B404B #2F333D #B9BFC8 #868E9B #22242D",
}


def flatten(data, scale):
    """pathData（M L C Z の絶対座標だけ）を多角形の並びに変える。"""
    polygons, points, command = [], [], None
    tokens = re.findall(r"[A-Za-z]|-?\d*\.?\d+", data)
    index = 0

    def take(count):
        nonlocal index
        values = [float(t) * scale for t in tokens[index:index + count]]
        index += count
        return list(zip(values[::2], values[1::2]))

    while index < len(tokens):
        if tokens[index].isalpha():
            command = tokens[index]
            index += 1
        if command == "Z":
            polygons.append(points)
            points, command = [], None
        elif command in ("M", "L"):
            points = points + take(2)
        elif command == "C":
            start = points[-1]
            c1, c2, end = take(6)
            for step in range(1, 33):
                t = step / 32
                u = 1 - t
                points.append(tuple(
                    u ** 3 * a + 3 * u * u * t * b + 3 * u * t * t * c + t ** 3 * d
                    for a, b, c, d in zip(start, c1, c2, end)
                ))
        else:
            raise ValueError(f"未対応のパス命令: {command}")
    return polygons


def render(source, colors=None):
    paths = ET.parse(source).getroot().findall("path")
    colors = colors or [path.get(ANDROID + "fillColor") for path in paths]
    if len(colors) != len(paths):
        raise ValueError(f"{source.name} のパスは {len(paths)} 本、色は {len(colors)} 個")
    big = tuple(side * SUPERSAMPLE for side in SIZE)
    image = Image.new("RGBA", SIZE)
    for path, color in zip(paths, colors):
        mask = Image.new("L", big)
        draw = ImageDraw.Draw(mask)
        for polygon in flatten(path.get(ANDROID + "pathData"), big[0] / 300):
            draw.polygon(polygon, fill=255)
        layer = Image.new("RGBA", SIZE, color)
        layer.putalpha(mask.resize(SIZE, Image.Resampling.BOX))
        image.alpha_composite(layer)
    return image


def main():
    for name, colors in PALETTES.items():
        render(WEAR / "paper_backdrop.xml", colors.split()).save(OUT / f"{name}.png", optimize=True)
    render(WEAR / "paper_mist.xml").save(OUT / "paper_mist.png", optimize=True)


if __name__ == "__main__":
    main()
