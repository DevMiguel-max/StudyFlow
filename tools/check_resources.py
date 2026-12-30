"""Decode the actual resources, including density, length and headers."""
import json
import tomllib
from pathlib import Path
from xml.etree import ElementTree
from PIL import Image

res = Path("app/src/main/res")
for d, size in zip(["mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi"], [48, 72, 96, 144, 192]):
    for suffix in ["", "_round"]:
        path = res / f"mipmap-{d}/ic_launcher{suffix}.webp"
        data = path.read_bytes()
        assert data[:4] == b"RIFF" and data[8:12] == b"WEBP"
        assert int.from_bytes(data[4:8], "little") + 8 == len(data)
        with Image.open(path) as img:
            img.load()
            assert img.format == "WEBP" and img.size == (size, size)
            if suffix:
                assert img.convert("RGBA").getpixel((0, 0))[3] == 0
        print(path, size, len(data))
png = Path("app/src/test/screenshots/greeting.png")
assert png.read_bytes().startswith(b"\x89PNG\r\n\x1a\n")
for path in [png, *res.rglob("*.jpg")]:
    with Image.open(path) as img:
        img.verify()
    with Image.open(path) as img:
        img.load()
        print(path, img.format, img.size)
for xml in Path("app/src").rglob("*.xml"):
    ElementTree.parse(xml)
for folder in ["app/schemas", "app/src"]:
    for schema in Path(folder).rglob("*.json"):
        if schema.name != "google-services.json":
            json.loads(schema.read_text())
tomllib.loads(Path("gradle/libs.versions.toml").read_text())
print("OK")
