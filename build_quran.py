import json
import xml.etree.ElementTree as ET
from pathlib import Path

base = Path("app/src/main/assets/quran")
text_file = base / "quran-uthmani-full.txt"
xml_file = base / "quran-data.xml"
output = base / "quran.json"

verses = [
    line.strip()
    for line in text_file.read_text(encoding="utf-8").splitlines()
    if line.strip() and not line.startswith("#")
]

root = ET.parse(xml_file).getroot()

suras = []
for s in root.findall(".//suras/sura"):
    suras.append({
        "number": int(s.attrib["index"]),
        "name": s.attrib["name"],
        "english": s.attrib.get("ename", ""),
        "type": s.attrib.get("type", ""),
        "ayahCount": int(s.attrib["ayas"]),
        "start": int(s.attrib["start"])
    })

juzs = [
    {
        "number": int(j.attrib["index"]),
        "sura": int(j.attrib["sura"]),
        "ayah": int(j.attrib["aya"])
    }
    for j in root.findall(".//juzs/juz")
]

pages = [
    {
        "number": int(p.attrib["index"]),
        "sura": int(p.attrib["sura"]),
        "ayah": int(p.attrib["aya"])
    }
    for p in root.iter()
    if p.tag.split("}")[-1] == "page"
]

if len(pages) != 604:
    raise SystemExit(f"خطأ: عدد الصفحات {len(pages)} وليس 604")

if len(suras) != 114:
    raise SystemExit(f"خطأ: عدد السور {len(suras)} وليس 114")

if len(juzs) != 30:
    raise SystemExit(f"خطأ: عدد الأجزاء {len(juzs)} وليس 30")

expected = sum(s["ayahCount"] for s in suras)
if len(verses) != expected:
    raise SystemExit(
        f"خطأ: عدد الآيات {len(verses)}، والمتوقع {expected}"
    )

ayahs = []
for sura in suras:
    start = sura["start"]
    for i in range(sura["ayahCount"]):
        ayahs.append({
            "sura": sura["number"],
            "ayah": i + 1,
            "text": verses[start + i]
        })

data = {
    "source": "Tanzil",
    "suras": suras,
    "juzs": juzs,
    "pages": pages,
    "ayahs": ayahs
}

output.write_text(
    json.dumps(data, ensure_ascii=False, separators=(",", ":")),
    encoding="utf-8"
)

print("تم إنشاء ملف المصحف بنجاح")
print("عدد السور:", len(suras))
print("عدد الأجزاء:", len(juzs))
print("عدد الصفحات:", len(pages))
print("عدد الآيات:", len(ayahs))
print("حجم الملف:", round(output.stat().st_size / 1024), "KB")
print("آخر آية:", ayahs[-1]["text"])
