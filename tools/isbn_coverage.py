"""Compare la couverture d'Open Library et de la BnF sur des ISBN de mangas (et romans) français.

Échantillon 1 : ISBN tirés du catalogue BnF  -> présents dans Open Library ?
Échantillon 2 : ISBN tirés d'Open Library   -> présents à la BnF ?
"""
import json
import re
import time
import urllib.parse
import urllib.request

UA = {"User-Agent": "bookshelving-coverage-test/1.0"}


def get(url, timeout=25):
    req = urllib.request.Request(url, headers=UA)
    try:
        with urllib.request.urlopen(req, timeout=timeout) as r:
            return r.status, r.read().decode("utf-8", "replace")
    except urllib.error.HTTPError as e:
        return e.code, ""
    except Exception as e:
        return -1, str(e)


def bnf_sample(title, publisher, n=3):
    q = f'bib.title all "{title}" and bib.publisher all "{publisher}" and bib.doctype any "a"'
    st, body = get("https://catalogue.bnf.fr/api/SRU?version=1.2&operation=searchRetrieve&query="
                   + urllib.parse.quote(q) + "&recordSchema=dublincore&maximumRecords=30")
    out = []
    for rec in re.findall(r"<oai_dc:dc.*?</oai_dc:dc>", body, re.S):
        isbn = re.search(r"<dc:identifier>ISBN (97[89]\d{10})", rec)
        t = re.search(r"<dc:title>(.*?)</dc:title>", rec, re.S)
        if isbn:
            out.append((isbn.group(1), t.group(1).strip() if t else ""))
    # étale l'échantillon (vieux et récents tomes)
    step = max(1, len(out) // n)
    return out[::step][:n]


def ol_sample(title, n=3):
    st, body = get("https://openlibrary.org/search.json?" + urllib.parse.urlencode(
        {"title": title, "language": "fre", "fields": "title,isbn", "limit": 10}))
    out = []
    if st == 200:
        for doc in json.loads(body).get("docs", []):
            isb = [i for i in doc.get("isbn", []) if i.startswith("9782")]
            if isb:
                out.append((isb[0], doc.get("title", "")))
    return out[:n]


def in_openlibrary(isbn):
    st, body = get(f"https://openlibrary.org/isbn/{isbn}.json")
    return st == 200


def in_bnf(isbn):
    q = urllib.parse.quote(f'bib.isbn all "{isbn}"')
    st, body = get("https://catalogue.bnf.fr/api/SRU?version=1.2&operation=searchRetrieve"
                   f"&query={q}&recordSchema=dublincore&maximumRecords=1")
    return st == 200 and bool(re.search(r"<srw:numberOfRecords>\s*[1-9]", body))


MANGAS = [("One Piece", "Glenat"), ("Naruto", "Kana"), ("Attaque des titans", "Pika"), ("Blue lock", "Pika"),
          ("Dragon ball", "Glenat"), ("Chainsaw man", "Kaze"), ("My hero academia", "Ki-oon"),
          ("Spy x family", "Kurokawa"), ("Demon slayer", "Panini"), ("Jujutsu kaisen", "Ki-oon")]
ROMANS = [("Les misérables", "Gallimard"), ("Vérité sur l'affaire Harry Quebert", "Fallois"),
          ("Pars vite et reviens tard", "Viviane Hamy")]

stats = {}


def check(kind, source, samples):
    for isbn, title in samples:
        ol, bnf = in_openlibrary(isbn), in_bnf(isbn)
        for name, ok in (("OpenLibrary", ol), ("BnF", bnf)):
            s = stats.setdefault((kind, source, name), [0, 0])
            s[0] += ok
            s[1] += 1
        print(f"[{kind}/{source}] {isbn} {title[:45]:<45} OL:{'OK' if ol else '--'} BnF:{'OK' if bnf else '--'}")
        time.sleep(0.3)


for t, p in MANGAS:
    check("manga", "ech.BnF", bnf_sample(t, p))
    check("manga", "ech.OL", ol_sample(t))
for t, p in ROMANS:
    check("roman", "ech.BnF", bnf_sample(t, p))

print("\n=== Couverture (trouvés / testés) ===")
for (kind, source, name), (ok, n) in sorted(stats.items()):
    print(f"{kind:<6} {source:<8} {name:<12} {ok}/{n}")
