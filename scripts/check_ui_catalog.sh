#!/usr/bin/env bash
# docs/UI_CATALOG.md に載っているパーツが、コードに実在するかを照合する。
#
# 使い方：./scripts/check_ui_catalog.sh   （リポジトリのどこから実行してもよい）
# 終了コード：0 = 一致 / 1 = ずれあり
#
# 見る場所は「パーツ一覧」の表と、本文の「実装の場所：」の行だけ。
# 廃止した要素や経緯の文章は、過去の名前を含むので対象にしない。
#   1. そこに書かれたファイルが存在する。
#   2. そこに書かれた識別子（`Name`）が、同じ行のファイルにある（行に :shared があれば shared も見る）。
#   3. 表の各パーツに「### パーツ名」の節がある。
#   4. 表の各パーツは、パーツ名と同じ Composable があるか、行に実在する識別子が書かれている。
set -euo pipefail

cd "$(dirname "$0")/.."

exec python3 -I - "docs/UI_CATALOG.md" <<'PY'
import fnmatch
import os
import re
import sys

catalog = sys.argv[1]
SOURCE_ROOTS = ["mobile/src/main", "wear/src/main", "shared/src/main", "watchface/src/main"]

files = []
for root in SOURCE_ROOTS:
    for folder, _, names in os.walk(root):
        files.extend(os.path.join(folder, n) for n in names)


def resolve(token):
    """`mobile/.../ui/X.kt` のような省略表記を、実在するファイルに変える。"""
    if "/" not in token:
        return [f for f in files if os.path.basename(f) == token]
    if ".../" in token:
        pattern = token.replace(".../", "*")
        return [f for f in files if fnmatch.fnmatch(f, pattern)]
    if os.path.isfile(token):
        return [token]
    if os.path.isdir(token):
        return [os.path.join(token, n) for n in os.listdir(token)]
    return []


def read(path):
    try:
        with open(path, encoding="utf-8") as handle:
            return handle.read()
    except (UnicodeDecodeError, OSError):
        return ""


def contains(paths, name):
    word = re.compile(r"(?<![A-Za-z0-9_])" + re.escape(name) + r"(?![A-Za-z0-9_])")
    return any(word.search(read(p)) for p in paths)


def split_tokens(line):
    paths, names = [], []
    for token in re.findall(r"`([^`]+)`", line):
        if token.startswith(":"):
            continue
        if "/" in token or token.endswith((".kt", ".xml")):
            paths.append(token)
        elif re.fullmatch(r"[A-Za-z_][A-Za-z0-9_]*", token):
            names.append(token)
    return paths, names


lines = read(catalog).splitlines()
errors = []
headings = {line[4:].strip() for line in lines if line.startswith("### ")}
parts = 0
checked = 0
section = ""

for number, line in enumerate(lines, 1):
    if line.startswith("## "):
        section = line[3:].strip()
    is_row = section.startswith("パーツ一覧") and line.startswith("| ")
    is_location = "実装の場所：" in line
    if not (is_row or is_location):
        continue

    cells = [c.strip() for c in line.strip().strip("|").split("|")] if is_row else []
    if is_row and (cells[0] in ("パーツ名", "---") or set(cells[0]) <= {"-", " "}):
        continue

    paths, names = split_tokens(cells[2] if is_row else line)
    cited = []
    for path in paths:
        found = resolve(path)
        if not found:
            errors.append(f"{catalog}:{number}: ファイルがありません: {path}")
        cited.extend(found)
    scope = list(cited)
    if ":shared" in line:
        scope += [f for f in files if f.startswith("shared/")]
    for name in names:
        checked += 1
        if scope and not contains(scope, name):
            errors.append(f"{catalog}:{number}: 識別子が指定のファイルにありません: {name}")

    if is_row:
        parts += 1
        part = cells[0]
        if part not in headings:
            errors.append(f"{catalog}:{number}: 本文に「### {part}」の節がありません")
        composable = re.compile(r"\bfun\s+" + re.escape(part) + r"\s*\(")
        if not any(composable.search(read(p)) for p in cited) and not names:
            errors.append(
                f"{catalog}:{number}: {part} という Composable がありません。"
                "実際の識別子を「正本の場所」に `バッククォート` で書いてください"
            )

if parts == 0:
    errors.append(f"{catalog}: 「パーツ一覧」の表が読み取れません")

for error in errors:
    print(error)
if errors:
    print(f"NG: {len(errors)} 件のずれがあります")
    sys.exit(1)
print(f"OK: パーツ {parts} 件と識別子 {checked} 件がコードと一致しました")
PY
