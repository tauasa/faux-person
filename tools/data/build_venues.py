"""Build venues.txt: event venues in the Americas, Europe and Asia, from Wikidata.

usage:
  python3 -I build_venues.py ids       <work-dir>
  python3 -I build_venues.py countries <work-dir>
  python3 -I build_venues.py fetch     <work-dir>
  python3 -I build_venues.py labels    <work-dir>
  python3 -I build_venues.py build     <work-dir> <geonames cities1000.txt> <countryInfo.txt> \\
                                       <admin1CodesASCII.txt> <out-dir> <limit>

ids: asks the Wikidata Query Service for every item that is an instance (P31)
of one of the venue classes in CLASSES and has coordinates, one file per class
(<work-dir>/ids/<class>.csv). Only this short query: the service runs out of
memory on one that joins the details in too.

countries: the same items' countries (P17), one file per class
(<work-dir>/countries/<class>.csv), and every country's ISO 3166-1 code
(<work-dir>/countries/iso.csv).

fetch: reads each item through the Wikidata API, 50 at a time, and writes one
JSON line per item to <work-dir>/venues.jsonl: its English (or "mul") label and
description, coordinates, street address, postal code, website, capacity,
classes, whether it's dissolved (P576) or closed (P3999), and how many
Wikipedia language editions have an article on it. No phone numbers or email
addresses are fetched. It picks up where it left off when run again.

labels: for items with no English label, every label they have, to
<work-dir>/labels.json, so a venue in Asia can keep its name in its own
language.

build: one line per venue, up to <limit>:

  name|kind|street|city|state|postalCode|country|latitude|longitude|website|capacity|description

Kept: venues with exactly one current Wikidata country (one GeoNames lists), that aren't dissolved or
closed and whose English description doesn't call them former, demolished,
defunct, destroyed, burned, closed, proposed, planned, under construction,
unbuilt or ruins, with a name, in a country GeoNames puts in Europe, Asia,
North America or South America, less XK (Kosovo), which isn't an ISO 3166-1
code. The name is the English label, or else the "mul" one; for a venue in
Asia without either, its label in one of its country's languages as GeoNames
lists them. A venue with no name in any of these is left out. The kind comes
from what Wikidata says the item is (P31) and nothing else, so a museum or a
garden Wikidata also calls an event venue is kept as one.

Kind: the venue's most event-like class: convention center, event venue,
multi-purpose hall, venue and banquet hall first; then arena, indoor arena,
performing arts center, concert hall, auditorium, cultural center and music
venue; then theatre. Stadium isn't a class here, but a stadium Wikidata also
calls a venue or a hall is kept under that kind. Venues are ordered by kind,
then by how many Wikipedia language editions have an article on them, so
<limit> keeps the best-known purpose-built venues first. Where two have the
same name, city and country, the first in that order is kept.

Country: Wikidata's, or a territory GeoNames codes apart that Wikidata counts
as part of it (HK and MO in CN, PR in US; see TERRITORIES), when the nearby
place is there: the territory of the nearest place decides. City: Wikidata seldom gives a venue's city, so it's a nearby
GeoNames place of a thousand people or more in that country, judged from the
coordinates: of the places within 60 km, the one scoring highest on
log10(population + 10) - 2 * log10(km + 0.5), so a city a few km away beats a
village next door, and a venue in a suburb can be given the city. Sections of
a city (PPLX) and historical places are left out. State: the GeoNames
first-level division's code in the US (NY), and empty elsewhere, as in the
other files.

Street: the first part of Wikidata's street address, up to its first comma
(with the next part when the first is only a house number). Postal code,
website, capacity and the English description as Wikidata has them, or
empty: a capacity field is empty where Wikidata has none, and the library
reads it as 0. The build prints how many venues it left out and why, and the
counts by continent, country and US.
"""
import csv
import json
import math
import os
import re
import sys
import time
import unicodedata
import urllib.error
import urllib.parse
import urllib.request

UA = {"User-Agent": "faux-person-data-builder/0.1"}

# Wikidata class -> (kind, tier). Lower tiers come first.
CLASSES = {
    "Q1378975": ("convention center", 1), "Q18674739": ("event venue", 1),
    "Q1763828": ("multi-purpose hall", 1), "Q17350442": ("venue", 1), "Q85833489": ("banquet hall", 1),
    "Q641226": ("arena", 2), "Q27951514": ("indoor arena", 2), "Q3469910": ("performing arts center", 2),
    "Q1060829": ("concert hall", 2), "Q230752": ("auditorium", 2), "Q1329623": ("cultural center", 2),
    "Q8719053": ("music venue", 2),
    "Q24354": ("theatre", 3),
}
CONTINENTS = {"EU", "AS", "NA", "SA"}
# Places GeoNames gives a code of their own that Wikidata counts as part of another country.
TERRITORIES = {
    "CN": {"HK", "MO"}, "US": {"PR", "GU", "VI", "AS", "MP"}, "GB": {"GG", "JE", "IM", "GI", "BM", "KY"},
    "FR": {"GP", "MQ", "RE", "GF", "YT", "PM", "BL", "MF", "NC", "PF"}, "NL": {"AW", "CW", "SX", "BQ"},
    "DK": {"GL", "FO"}, "FI": {"AX"}, "NO": {"SJ"},
}
# An English description saying the venue isn't open, or isn't there.
NOT_OPEN = re.compile(r"\b(former|formerly|demolished|defunct|destroyed|burned|burnt|closed|proposed|planned|"
                      r"under construction|unbuilt|never built|ruins?)\b", re.I)
SKIP_FEATURES = {"PPLX", "PPLH", "PPLQ", "PPLW", "PPLCH"}


def get(url, data=None, accept="application/json"):
    req = urllib.request.Request(url, data=data, headers={**UA, "Accept": accept})
    for wait in (10, 30, 90, 180, None):
        try:
            with urllib.request.urlopen(req, timeout=90) as r:
                return r.read()
        except (urllib.error.URLError, TimeoutError) as e:
            if wait is None:
                raise
            # Wikidata says how long to wait after a 429; wait at least that.
            after = getattr(e, "headers", None) and e.headers.get("Retry-After")
            wait = max(wait, int(after)) if after and after.isdigit() else wait
            print("retrying in", wait, "s:", e, file=sys.stderr)
            time.sleep(wait)


def ids(work):
    os.makedirs(f"{work}/ids", exist_ok=True)
    for q in CLASSES:
        query = f"SELECT ?x WHERE {{ ?x <http://www.wikidata.org/prop/direct/P31> " \
                f"<http://www.wikidata.org/entity/{q}>; <http://www.wikidata.org/prop/direct/P625> []. }}"
        body = get("https://query.wikidata.org/sparql", urllib.parse.urlencode({"query": query}).encode(),
                   "text/csv")
        open(f"{work}/ids/{q}.csv", "wb").write(body)
        print(q, body.count(b"\n") - 1, "items", file=sys.stderr)
        time.sleep(1)


def countries_step(work):
    """Each item's countries (P17), one file per class, and every country's ISO code (P297)."""
    os.makedirs(f"{work}/countries", exist_ok=True)
    p = "<http://www.wikidata.org/prop/direct/"
    for q in CLASSES:
        query = f"SELECT ?x ?c WHERE {{ ?x {p}P31> <http://www.wikidata.org/entity/{q}>; {p}P625> []; {p}P17> ?c. }}"
        body = get("https://query.wikidata.org/sparql", urllib.parse.urlencode({"query": query}).encode(),
                   "text/csv")
        open(f"{work}/countries/{q}.csv", "wb").write(body)
        print(q, body.count(b"\n") - 1, "countries", file=sys.stderr)
        time.sleep(1)
    body = get("https://query.wikidata.org/sparql",
               urllib.parse.urlencode({"query": f"SELECT ?c ?iso WHERE {{ ?c {p}P297> ?iso. }}"}).encode(),
               "text/csv")
    open(f"{work}/countries/iso.csv", "wb").write(body)


def all_ids(work):
    out = []
    for q in CLASSES:
        for line in open(f"{work}/ids/{q}.csv", encoding="utf-8"):
            if line.startswith("http"):
                out.append(line.strip().rsplit("/", 1)[1])
    return list(dict.fromkeys(out))


def entities(qids, props, languages=None):
    params = {"action": "wbgetentities", "ids": "|".join(qids), "format": "json", "props": props}
    if languages:
        params["languages"] = languages
    return json.loads(get("https://www.wikidata.org/w/api.php?" + urllib.parse.urlencode(params)))["entities"]


def values(claims, p):
    return [c["mainsnak"]["datavalue"]["value"] for c in claims.get(p, []) if "datavalue" in c.get("mainsnak", {})]


def fetch(work):
    out = f"{work}/venues.jsonl"
    done = set()
    if os.path.exists(out):
        done = {json.loads(line)["id"] for line in open(out, encoding="utf-8")}
    todo = [q for q in all_ids(work) if q not in done]
    print(len(todo), "to fetch", file=sys.stderr)
    with open(out, "a", encoding="utf-8") as fo:
        for i in range(0, len(todo), 50):
            for q, e in entities(todo[i:i + 50], "labels|descriptions|claims|sitelinks", "en|mul").items():
                if "missing" in e:
                    continue
                cl, lab = e.get("claims", {}), e.get("labels", {})
                coord = values(cl, "P625")
                fo.write(json.dumps({
                    "id": q,
                    "name": (lab.get("en") or lab.get("mul") or {}).get("value"),
                    "desc": e.get("descriptions", {}).get("en", {}).get("value"),
                    "lat": coord[0]["latitude"] if coord else None,
                    "lon": coord[0]["longitude"] if coord else None,
                    "street": [v.get("text") for v in values(cl, "P6375")][:1],
                    "postal": values(cl, "P281")[:1], "website": values(cl, "P856")[:1],
                    "capacity": [v.get("amount") for v in values(cl, "P1083")][:1],
                    "classes": [v["id"] for v in values(cl, "P31")],
                    "dissolved": bool(cl.get("P576")) or bool(cl.get("P3999")),
                    "sitelinks": len(e.get("sitelinks", {})),
                }, ensure_ascii=False) + "\n")
            fo.flush()
            if i % 2500 == 0:
                print(i, file=sys.stderr)
            time.sleep(1)


def labels(work):
    unnamed = [r["id"] for r in map(json.loads, open(f"{work}/venues.jsonl", encoding="utf-8"))
               if not r["name"]]
    out = {}
    for i in range(0, len(unnamed), 50):
        for q, e in entities(unnamed[i:i + 50], "labels").items():
            out[q] = {k: v["value"] for k, v in e.get("labels", {}).items()}
        time.sleep(0.3)
    json.dump(out, open(f"{work}/labels.json", "w", encoding="utf-8"), ensure_ascii=False)
    print(len(out), "items' labels", file=sys.stderr)


def clean(s):
    """One line of NFC text with no | and no control or format characters."""
    s = unicodedata.normalize("NFC", s or "")
    s = "".join(" " if unicodedata.category(c) in ("Cc", "Zl", "Zp") else c
                for c in s if unicodedata.category(c) != "Cf")
    return re.sub(r"\s+", " ", s.replace("|", "/")).strip()


def street_of(raw):
    parts = [p.strip() for p in clean(raw).split(",")]
    if not parts or not parts[0]:
        return ""
    if re.fullmatch(r"\d+[a-zA-Z]?", parts[0]) and len(parts) > 1:
        return parts[0] + ", " + parts[1]
    return parts[0]


def build(work, cities_path, country_path, admin1_path, out_dir, limit):
    limit = int(limit)
    countries = {}
    for line in open(country_path, encoding="utf-8"):
        if not line.startswith("#"):
            p = line.rstrip("\n").split("\t")
            countries[p[0]] = (p[8], [x.lower() for x in p[15].split(",") if x])
    admin1 = {}
    for line in open(admin1_path, encoding="utf-8"):
        p = line.rstrip("\n").split("\t")
        admin1[p[0]] = p[1]
    grid = {}
    for line in open(cities_path, encoding="utf-8"):
        p = line.rstrip("\n").split("\t")
        if p[7] in SKIP_FEATURES:
            continue
        lat, lon = float(p[4]), float(p[5])
        grid.setdefault((int(lat), int(lon)), []).append((lat, lon, p[1], p[8], p[10], int(p[14] or 0)))
    local = json.load(open(f"{work}/labels.json", encoding="utf-8")) if os.path.exists(f"{work}/labels.json") else {}
    iso_of = {}
    for line in open(f"{work}/countries/iso.csv", encoding="utf-8"):
        if line.startswith("http"):
            c, iso = line.strip().split(",", 1)
            iso_of[c] = iso
    wd_country = {}
    for q in CLASSES:
        for line in open(f"{work}/countries/{q}.csv", encoding="utf-8"):
            if line.startswith("http"):
                item, c = line.strip().split(",", 1)
                # A country with no ISO code (a former state) counts as one too, so it isn't taken for none.
                wd_country.setdefault(item.rsplit("/", 1)[1], set()).add(iso_of.get(c, c))

    def place(lat, lon, allowed):
        near = []
        for dy in (-1, 0, 1):
            for dx in (-1, 0, 1):
                for c in grid.get((int(lat) + dy, int(lon) + dx), []):
                    if c[3] not in allowed:
                        continue
                    km = 111.2 * math.hypot(c[0] - lat, (c[1] - lon) * math.cos(math.radians(lat)))
                    if km <= 60:
                        near.append((km, c))
        if not near:
            return None
        # The territory is the nearest place's (Hong Kong, not Shenzhen, for a venue Wikidata puts in
        # China), then the place is the best-scoring one in it.
        territory = min(near, key=lambda kc: kc[0])[1][3]
        return max((kc for kc in near if kc[1][3] == territory),
                   key=lambda kc: math.log10(kc[1][5] + 10) - 2 * math.log10(kc[0] + 0.5))[1]

    def local_name(qid, langs):
        have = local.get(qid, {})
        for lang in langs:
            for key in (lang, lang.split("-")[0]):
                if key in have:
                    return have[key]
        return None

    rows, seen_ids = [], set()
    stats = {"no country": 0, "not open": 0, "no place": 0}
    for r in map(json.loads, open(f"{work}/venues.jsonl", encoding="utf-8")):
        if r["id"] in seen_ids or r["dissolved"] or r["lat"] is None:
            continue
        seen_ids.add(r["id"])
        kinds = [CLASSES[c] for c in r["classes"] if c in CLASSES]
        if not kinds:
            continue
        kind, tier = min(kinds, key=lambda k: k[1])
        if NOT_OPEN.search(r["desc"] or ""):
            stats["not open"] += 1
            continue
        # The country is Wikidata's; GeoNames only names the city, from places in that country.
        # Former states (the USSR, Yugoslavia) have no current code, so a venue that lists one beside
        # today's country keeps today's.
        isos = {i for i in wd_country.get(r["id"], set()) if i in countries}
        if len(isos) != 1:
            stats["no country"] += 1
            continue
        iso = next(iter(isos))
        c = place(r["lat"], r["lon"], {iso} | TERRITORIES.get(iso, set()))
        if c is None:
            stats["no place"] += 1
            continue
        _, _, city, cc, a1, _ = c
        continent, langs = countries.get(cc, ("", []))
        # XK (Kosovo) isn't an ISO 3166-1 code, so it's left out, as in intl_companies_domains.txt.
        if continent not in CONTINENTS or cc == "XK":
            continue
        name = r["name"] or (local_name(r["id"], langs) if continent == "AS" else None)
        name = clean(name)
        if not name:
            continue
        website = clean(r["website"][0]) if r["website"] else ""
        if not re.match(r"https?://", website, re.I):
            website = ""
        cap = 0
        if r["capacity"]:
            try:
                cap = round(float(r["capacity"][0]))
            except ValueError:
                cap = 0
            if not 0 < cap < 1_000_000:
                cap = 0
        line = "|".join([
            name, kind, street_of(r["street"][0]) if r["street"] else "", clean(city),
            admin1.get(f"US.{a1}", "") and a1 if cc == "US" else "",
            clean(r["postal"][0]) if r["postal"] else "", cc,
            f"{r['lat']:.5f}", f"{r['lon']:.5f}", website, str(cap) if cap else "", clean(r["desc"])])
        rows.append((tier, -r["sitelinks"], int(r["id"][1:]), (name.casefold(), city, cc), line, continent))
    rows.sort()
    # One line per name, city and country: the best-known of any duplicates, since they're sorted first.
    kept, seen = [], set()
    for row in rows:
        if row[3] not in seen:
            seen.add(row[3])
            kept.append(row)
    rows = kept[:limit]
    header = ("# name|kind|street|city|state|postalCode|country|latitude|longitude|website|capacity|description; "
              "Wikidata (CC0) event venues in the Americas, Europe and Asia, placed with GeoNames (CC BY 4.0), "
              f"see NOTICE; built {time.strftime('%Y-%m-%d')}")
    with open(f"{out_dir}/venues.txt", "w", encoding="utf-8", newline="\n") as f:
        f.write(header + "\n")
        for row in rows:
            f.write(row[4] + "\n")
    print(len(rows), "venues; left out:", stats, file=sys.stderr)
    by_continent = {}
    for row in rows:
        by_continent[row[5]] = by_continent.get(row[5], 0) + 1
    print("by continent:", by_continent, "countries:", len({row[3][2] for row in rows}), file=sys.stderr)
    print("US:", sum(1 for row in rows if row[3][2] == "US"), file=sys.stderr)
    print("named in their own language (Asia):",
          sum(1 for row in rows if row[5] == "AS" and re.search(r"[^\x00-\u024f\u1e00-\u1eff]", row[3][0])),
          file=sys.stderr)


if __name__ == "__main__":
    {"ids": ids, "countries": countries_step, "fetch": fetch, "labels": labels, "build": build}[sys.argv[1]](*sys.argv[2:])
