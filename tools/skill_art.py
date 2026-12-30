"""Rasterize pinned Lorc art and verify the distributed Fabric JAR."""
import hashlib
import pathlib
import struct
import sys
import zipfile

ROOT = pathlib.Path(__file__).resolve().parents[1]
VENDOR = ROOT / "vendor/icons"
DEST = ROOT / "client/src/main/resources"
PREFIX = "assets/jsp_rpg/textures/skills/"
CREDIT = "assets/jsp_rpg/SKILL-CREDITS.txt"
REV = "82d948812bfe3f269ef8f731dcdb07b08160edc4"
SOURCES = {
    "warrior": ["sword-spin","groundbreaker","dervish-swords"],
    "mage": ["fireball","ice-bomb","burning-meteor"],
    "archer": ["energy-arrow","arrow-cluster","lightning-bow"],
    "assassin": ["backstab","poison-gas","thrown-daggers"],
    "paladin": ["shining-sword","winged-shield","sunbeams"],
    "necromancer": ["skull-bolt","death-zone","triple-skulls"],
    "lancer": ["thrown-spear","spears","lightning-helix"],
    "monk": ["punch","punch-blast","fulguro-punch"],
}
COLORS = ["#ff9967", "#91d9ff", "#ffd575"]


def entries():
    for job, names in SOURCES.items():
        for slot, svg, tint in zip([0, 1, 3], names, COLORS):
            yield f"{job}_{slot}", svg, tint
    yield "contract_scroll", "scroll-unfurled", "#efca82"
    yield "route_compass", "compass", "#efca82"
    yield "route_map", "treasure-map", "#e3c89e"
    yield "route_tower", "stone-tower", "#c4d9ee"
    yield "gear_sword", "broadsword", "#f5c580"
    yield "gear_shield", "checked-shield", "#9bcce9"
    yield "gear_target", "archery-target", "#f8da7f"
    yield "gear_jewel", "gem-pendant", "#dda5ff"
    yield "gear_crest", "battle-gear", "#dfbe7b"
    yield "gear_helm", "visored-helm", "#ebd5a4"
    yield "hud_heart", "heart-organ", "#ff8078"
    yield "hud_mana", "crystal-cluster", "#90d9ff"
    yield "hud_dealt", "sword-clash", "#ffdc91"
    yield "hud_taken", "broken-shield", "#ff998e"
    yield "forge_anvil", "anvil", "#f4cd80"
    yield "forge_weapon", "crossed-swords", "#f4cd80"
    yield "forge_armor", "swords-emblem", "#d9e5ef"
    yield "dodge", "dodging", "#86ebc6"


def generate():
    import cairosvg
    art = DEST / PREFIX
    art.mkdir(parents=True, exist_ok=True)
    lines = ["Skill, route, equipment, HUD and forge icons by Lorc (http://lorcblog.blogspot.com), Game-icons.net",
             "CC BY 3.0 https://creativecommons.org/licenses/by/3.0/",
             "Recolored, background removed and rasterized to 48px for JSP-RPG.",
             f"https://github.com/game-icons/icons/tree/{REV}/lorc", ""]
    for key, source, tint in entries():
        svg = (VENDOR / "lorc" / (source + ".svg")).read_text(encoding="utf-8")
        background = '<path d="M0 0h512v512H0z"/>'
        if background not in svg or "#fff" not in svg:
            raise ValueError(f"Unexpected SVG layout: {source}")
        svg = svg.replace(background, "").replace('fill="#fff"', f'fill="{tint}"')
        png = cairosvg.svg2png(bytestring=svg.encode(), output_width=48, output_height=48)
        (art / (key + ".png")).write_bytes(png)
        lines.append(f"{key}.png <- lorc/{source}.svg")
    (DEST / CREDIT).write_text("\n".join(lines) + "\n", encoding="utf-8")


def verify(jar):
    with zipfile.ZipFile(jar) as archive:
        credits = archive.read(CREDIT).decode()
        hashes = set()
        for key, source, _ in entries():
            png = archive.read(PREFIX + key + ".png")
            if not png.startswith(b"\x89PNG\r\n\x1a\n") or struct.unpack(">II", png[16:24]) != (48, 48):
                raise ValueError(key)
            if f"{key}.png <- lorc/{source}.svg" not in credits or REV not in credits:
                raise ValueError("Missing attribution: " + key)
            hashes.add(hashlib.sha256(png).digest())
        if len(hashes) != 42:
            raise ValueError("Expected 42 distinct textures")
        print("Verified Fabric JAR: 42 distinct 48px textures (25 skills, 3 forge, 4 HUD, 6 gear, 3 route, 1 contract) and Lorc credits")


if __name__ == "__main__":
    if len(sys.argv) == 1:
        generate()
    else:
        verify(sys.argv[1])
