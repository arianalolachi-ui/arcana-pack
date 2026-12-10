#!/usr/bin/env python3
"""Unpack Noita's data.wak (and copy its modding docs) into a local reference folder.

Read-only on the game install: nothing in the Noita folder is changed and the game is not run.
The output is for reading only and must never be committed or shipped (see SKILL.md, "Rules").

Usage:
    python -I unpack_noita.py                     # auto-detect Noita, unpack to the default folder
    python -I unpack_noita.py --noita "C:/.../Noita" --dest "F:/Games/Noita Reference"
    python -I unpack_noita.py --check             # only report whether the reference is up to date

Default destination: the NOITA_REF environment variable if set, else "Noita Reference" in your home folder.
(Not inside the repo, and preferably not on an exFAT drive: ~15,000 small files cost 1 MB each there.)

data.wak layout (little-endian uint32s):
    header : 0, file_count, data_start, 0
    entry  : offset, size, name_length, name bytes   (repeated file_count times, starting at byte 16)
"""
import argparse
import os
import re
import shutil
import struct
import sys
from pathlib import Path, PurePosixPath

DEFAULT_DEST = Path(os.environ.get("NOITA_REF", Path.home() / "Noita Reference"))

# Loose files and folders next to data.wak that are worth having in the reference.
# Audio, video and fonts are left out (large, and not useful for reading game logic).
LOOSE_DIRS = ["data/translations", "data/schemas"]
DOC_GLOBS = ["tools_modding/*.txt", "tools_modding/*.html"]
EXAMPLE_MODS = ["mods/example", "mods/nightmare", "mods/starting_loadouts", "mods/daily_practice"]
VERSION_FILES = ["_version_hash.txt", "_branch.txt", "_release_notes.txt"]


def steam_library_roots():
    roots = []
    for base in [
        os.environ.get("STEAM_DIR"),
        r"C:\Program Files (x86)\Steam",
        r"C:\Program Files\Steam",
        os.path.expanduser("~/.steam/steam"),
        os.path.expanduser("~/Library/Application Support/Steam"),
    ]:
        if not base:
            continue
        vdf = Path(base) / "steamapps" / "libraryfolders.vdf"
        if vdf.is_file():
            roots.append(Path(base))
            for m in re.finditer(r'"path"\s+"([^"]+)"', vdf.read_text(encoding="utf-8", errors="replace")):
                roots.append(Path(m.group(1).replace("\\\\", "\\")))
    seen, out = set(), []
    for r in roots:
        key = str(r).lower()
        if key not in seen:
            seen.add(key)
            out.append(r)
    return out


def find_noita():
    env = os.environ.get("NOITA_DIR")
    if env and (Path(env) / "data" / "data.wak").is_file():
        return Path(env)
    for root in steam_library_roots():
        cand = root / "steamapps" / "common" / "Noita"
        if (cand / "data" / "data.wak").is_file():
            return cand
    return None


def safe_rel(name: str) -> PurePosixPath:
    p = PurePosixPath(name.replace("\\", "/"))
    if p.is_absolute() or ".." in p.parts or not p.parts:
        raise ValueError(f"unsafe path in archive: {name!r}")
    return p


def read_wak(path: Path):
    blob = path.read_bytes()
    zero_a, count, data_start, zero_b = struct.unpack_from("<4I", blob, 0)
    if zero_a != 0 or count == 0 or data_start > len(blob):
        raise ValueError("not a Noita data.wak (unexpected header)")
    pos, entries = 16, []
    for _ in range(count):
        offset, size, name_len = struct.unpack_from("<3I", blob, pos)
        pos += 12
        name = blob[pos:pos + name_len].decode("utf-8")
        pos += name_len
        if offset + size > len(blob):
            raise ValueError(f"entry {name} runs past the end of the archive")
        entries.append((safe_rel(name), offset, size))
    return blob, entries


def version_of(noita: Path) -> str:
    f = noita / "_version_hash.txt"
    return f.read_text(encoding="utf-8").strip() if f.is_file() else "unknown"


def manifest_version(dest: Path) -> str | None:
    m = dest / "MANIFEST.txt"
    if not m.is_file():
        return None
    for line in m.read_text(encoding="utf-8").splitlines():
        if line.startswith("noita_version_hash="):
            return line.split("=", 1)[1].strip()
    return None


def copy_tree(src: Path, dst: Path):
    if src.is_dir():
        shutil.copytree(src, dst, dirs_exist_ok=True)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--noita", type=Path, help="Noita install folder (auto-detected from Steam if omitted)")
    ap.add_argument("--dest", type=Path, default=DEFAULT_DEST, help=f"output folder (default: {DEFAULT_DEST})")
    ap.add_argument("--check", action="store_true", help="only report whether the reference matches the install")
    args = ap.parse_args()

    noita = args.noita or find_noita()
    if not noita or not (noita / "data" / "data.wak").is_file():
        sys.exit("Noita install not found. Pass --noita <folder> or set NOITA_DIR.")
    dest = args.dest.resolve()
    installed, unpacked = version_of(noita), manifest_version(dest)

    if args.check:
        state = "missing" if unpacked is None else ("up to date" if unpacked == installed else "OUT OF DATE")
        print(f"Noita install : {noita}\nInstalled ver : {installed}\nReference     : {dest}\n"
              f"Reference ver : {unpacked}\nState         : {state}")
        sys.exit(0 if state == "up to date" else 1)

    if (dest / "data").exists() and unpacked != installed:
        # Remove the old unpacked data only (never anything else the user put in the folder).
        shutil.rmtree(dest / "data")

    blob, entries = read_wak(noita / "data" / "data.wak")
    for rel, offset, size in entries:
        out = dest.joinpath(*rel.parts)
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_bytes(blob[offset:offset + size])

    for d in LOOSE_DIRS + EXAMPLE_MODS:
        copy_tree(noita / d, dest / d)
    for pattern in DOC_GLOBS:
        for f in noita.glob(pattern):
            (dest / "tools_modding").mkdir(parents=True, exist_ok=True)
            shutil.copy2(f, dest / "tools_modding" / f.name)
    for name in VERSION_FILES:
        if (noita / name).is_file():
            shutil.copy2(noita / name, dest / name)

    (dest / "MANIFEST.txt").write_text(
        "Unpacked Noita game data, for reading only. Do not commit, upload or redistribute.\n"
        f"noita_install={noita}\nnoita_version_hash={installed}\nwak_files={len(entries)}\n",
        encoding="utf-8",
    )
    print(f"Unpacked {len(entries)} files from data.wak into {dest}")
    print(f"Copied modding docs, translations, schemas and example mods. Noita version {installed}.")


if __name__ == "__main__":
    main()
