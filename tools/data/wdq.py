"""Run a SPARQL query against the QLever Wikidata endpoint and save CSV.

usage: python3 -I wdq.py <query-file> <out.csv>

QLever gives each client a budget of query time, 600 seconds an hour when this
was written, and answers 429 with a Retry-After header once it's spent. This
waits as long as it's told to, then tries again, for up to MAX_WAIT in all.
Nothing is written unless the whole result arrives.
"""
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

PREFIXES = """PREFIX wd: <http://www.wikidata.org/entity/>
PREFIX wdt: <http://www.wikidata.org/prop/direct/>
PREFIX p: <http://www.wikidata.org/prop/>
PREFIX ps: <http://www.wikidata.org/prop/statement/>
PREFIX pq: <http://www.wikidata.org/prop/qualifier/>
PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
PREFIX schema: <http://schema.org/>
"""
DEFAULT_WAIT = 120     # seconds, when a 429 has no usable Retry-After
MAX_WAIT = 2 * 3600    # seconds in all before giving up


def retry_after(error):
    """The wait a 429 asks for, in seconds, and a little over."""
    value = error.headers.get("Retry-After") or ""
    return (int(value) if value.isdigit() else DEFAULT_WAIT) + 5


def run(query):
    req = urllib.request.Request(
        "https://qlever.dev/api/wikidata",
        data=urllib.parse.urlencode({"query": PREFIXES + query}).encode(),
        headers={"Accept": "text/csv", "User-Agent": "faux-person-data-builder/0.1"},
    )
    waited = 0
    while True:
        try:
            with urllib.request.urlopen(req, timeout=300) as r:
                return r.read()
        except urllib.error.HTTPError as e:
            if e.code != 429:
                sys.exit(f"HTTP {e.code}: {e.read(2000).decode('utf-8', 'replace')}")
            wait = retry_after(e)
            if waited + wait > MAX_WAIT:
                sys.exit(f"still rate-limited after {waited} s; it asks for {wait} s more")
            print("429, retrying in", wait, "s", file=sys.stderr, flush=True)
            time.sleep(wait)
            waited += wait


if __name__ == "__main__":
    with open(sys.argv[1], encoding="utf-8") as f:
        body = run(f.read())
    with open(sys.argv[2], "wb") as f:
        f.write(body)
    print(sys.argv[2], body.count(b"\n"), "lines")
