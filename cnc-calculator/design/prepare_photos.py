"""Build app photos from the original client ZIP files. Requires Pillow.
Usage: python design/prepare_photos.py /path/to/original-zips
"""
from io import BytesIO
from pathlib import Path
from zipfile import ZipFile
import sys

from PIL import Image, ImageOps

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "app/src/main/res/drawable-nodpi"
PHOTOS = {
    "hero": "lathe_banner_4k.png", "speed": "g50_chuck_speed_4k.png",
    "threads": "thread_card_foreground_4k.png", "knurl": "knurling_diamond_straight_4k.png",
    "mass": "mass_card_220kg_4k.png", "tolerance": "tolerances_card_blueprint_4k.png",
    "material": "materials_card_4k.png", "quick": "quick_calculations_card_formula_4k.png",
    "haas": "haas_st10_2012_card_4k.png",
}
ICONS = {
    "speed": "rpm_g50.png", "threads": "thread.png", "knurl": "knurling.png",
    "mass": "mass.png", "tolerance": "tolerances.png", "material": "materials.png",
    "quick": "quick_calculations.png", "haas": "haas_st10.png",
}
METALS = {
    "carbon": ("Резьба1.zip", "1.png"), "alloy": ("Резьба1.zip", "2.png"),
    "stainless": ("Резьба1.zip", "3.png"), "aluminium": ("Резьба2.zip", "4.png"),
    "copper": ("Резьба2.zip", "5.png"), "cast": ("Резьба2.zip", "6.png"),
    "titanium": ("Резьба2.zip", "7.png"),
}

def read(archives, filename):
    for path in archives:
        with ZipFile(path) as archive:
            if filename in archive.namelist():
                with Image.open(BytesIO(archive.read(filename))) as source:
                    return source.copy()
    raise FileNotFoundError(filename)

def resize(source, max_width):
    if source.width <= max_width:
        return source
    return source.resize((max_width, round(source.height * max_width / source.width)),
                         Image.Resampling.LANCZOS)

def export(source, name, quality=95):
    source.save(OUT / (name + ".webp"), "WEBP", quality=quality, method=6)

def main(folder):
    for name, filename in PHOTOS.items():
        source = read((folder / "Masterskay1.zip", folder / "Masterskay2.zip"), filename)
        if name == "speed":
            source = ImageOps.mirror(source)
        export(resize(source.convert("RGB"), 2160 if name == "hero" else 1728),
               "workshop_photo_" + name)
    for name, (archive, member) in METALS.items():
        export(resize(read([folder / archive], member).convert("RGB"), 1920), "metal_" + name)
    for name, filename in ICONS.items():
        image = read([folder / "workshop_tile_icons.zip"], filename).convert("RGBA")
        channel = image.getchannel("A")
        left, top, right, bottom = channel.point(lambda alpha: 255 if alpha >= 24 else 0).getbbox()
        image = image.crop((max(0, left-3), max(0, top-3), min(image.width, right+3), min(image.height, bottom+3)))
        image.thumbnail((576, 576), Image.Resampling.LANCZOS)
        image.save(OUT / ("workshop_tile_" + name + ".webp"), "WEBP", lossless=True, method=6)

if __name__ == "__main__":
    main(Path(sys.argv[1]))
