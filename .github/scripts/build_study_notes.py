#!/usr/bin/env python3
"""
Builds the app's study notes file (#487) from Tyndale Open Study Notes.

Run by hand, never in CI. The output is NOT committed: it goes up as an asset on the
`study-notes-v1` GitHub Release, and the app downloads it from there once. See
docs/study-notes.md for the source, the license (CC BY-SA 4.0) and how to publish a new file.

    python .github/scripts/build_study_notes.py tyndale_open-studynotes.zip out/study-notes-v1.sqlite.gz

The input is the official zip from https://tyndaleopenresources.com/ (unchanged). The output is
one gzipped SQLite file:

    meta(key, value)         format, source release, credit
    notes(id, book, start_chapter, start_verse, end_chapter, end_verse, body)
    intros(book, title, summary, body)
    articles(id, kind, name, title, book, start_chapter, start_verse, end_chapter, end_verse, body)
    article_books(article, book, anchored)   the article's own book (anchored = 1), plus the
                                             books its "for further study" list names

Books are the app's ids 1-66 (Genesis-Revelation). Chapter and verse numbers are English
numbering, as in the source. A body is a small, safe markup the app parses itself:
<p>, <h> (a subhead) and <li> blocks, holding text, <b>, <i> and <a href="...">, with &amp;,
&lt;, &gt; and &quot; escaped. Links are rewritten for the app:

    ref:B.C.V | ref:B.C   a Bible reference (its first verse)
    note:ID               another study note
    article:ID            a profile or theme article
    intro:B               a book's introduction

A link the app can't follow (a book outside the 66, an item that isn't in the download) keeps
its text and loses the link. The text itself is not changed: small caps are set as capitals,
which is how the app shows them.
"""

import gzip
import hashlib
import html
import os
import re
import sqlite3
import sys
import tempfile
import xml.etree.ElementTree as ET
import zipfile

FORMAT = "1"

# Tyndale's book codes, in the app's order: the position is the book id (1-66).
BOOKS = [
    "Gen", "Exod", "Lev", "Num", "Deut", "Josh", "Judg", "Ruth", "1Sam", "2Sam",
    "1Kgs", "2Kgs", "1Chr", "2Chr", "Ezra", "Neh", "Esth", "Job", "Ps", "Pr",
    "Eccl", "Song", "Isa", "Jer", "Lam", "Ezek", "Dan", "Hos", "Joel", "Amos",
    "Obad", "Jon", "Mic", "Nah", "Hab", "Zeph", "Hagg", "Zech", "Mal",
    "Matt", "Mark", "Luke", "John", "Acts", "Rom", "1Cor", "2Cor", "Gal", "Eph",
    "Phil", "Col", "1Thes", "2Thes", "1Tim", "2Tim", "Titus", "Phlm", "Heb", "Jas",
    "1Pet", "2Pet", "1Jn", "2Jn", "3Jn", "Jude", "Rev",
]
BOOK_IDS = {code: index + 1 for index, code in enumerate(BOOKS)}

# A whole item's range: Gen.1.1, Gen.1.1-3, Gen.1.1-2.3.
RANGE = re.compile(r"^([1-3]?[A-Za-z]+)\.(\d+)\.(\d+)(?:-(?:(\d+)\.)?(\d+))?$")
# The start of a reference link: Gen.1.22-25 -> Gen 1:22; Ps.23 -> Psalm 23.
REF_START = re.compile(r"^([1-3]?[A-Za-z]+)\.(\d+)(?:\.(\d+))?")
# ?item=<name>_<type>_<edition>
ITEM_LINK = re.compile(r"^\?item=(.+)_(StudyNote|ThemeNote|Profile|BookIntro)_[A-Za-z]+$")

BLOCK_KINDS = {
    "h": {"intro-h1", "profile-h1", "theme-h2", "intro-sidebar-h1", "profile-refs-title", "theme-refs-title"},
    "li": {"sn-list-1", "sn-list-2", "sn-list-3", "intro-list", "intro-list-sp", "theme-list", "theme-list-sp"},
    # The item's own title paragraph: the app shows the title itself.
    None: {"intro-title", "profile-title", "theme-title"},
}

BOLD = {"sn-ref", "sn-excerpt", "sn-excerpt-divine-name", "bold", "bold-sc", "bold-era", "intro-h2", "ital-bold"}
ITALIC = {"ital", "ital-bold", "hebrew", "greek", "aramaic", "latin", "divine-name-ital"}
CAPITALS = {"sc", "sn-sc", "sn-ref-sc", "sn-excerpt-sc", "sn-excerpt-divine-name", "divine-name",
            "divine-name-ital", "era", "bold-sc", "bold-era", "intro-h2-sc", "intro-h2-era", "sc-ital"}


def parse_range(text):
    match = RANGE.match(text.strip())
    if not match:
        raise ValueError(f"unexpected range {text!r}")
    code, chapter, verse, end_chapter, end_verse = match.groups()
    book = BOOK_IDS[code]
    start = (int(chapter), int(verse))
    if end_verse is None:
        end = start
    else:
        end = (int(end_chapter) if end_chapter else start[0], int(end_verse))
    if end < start:
        end = start
    return book, start, end


def intro_book(name):
    """GenIntro, Gen, ITim, IIPet, 2Cor, IIIJn -> the book id, or None."""
    name = name.removesuffix("Intro")
    roman = re.match(r"^(III|II|I)(?=[A-Z])", name)
    if roman:
        name = str(len(roman.group(1))) + name[len(roman.group(1)):]
    return BOOK_IDS.get(name)


class Converter:
    def __init__(self):
        self.note_ids = {}       # item name -> note id
        self.article_ids = {}    # (kind, item name) -> article id
        self.intro_books = set()
        self.dropped_links = 0

    def href(self, raw):
        if raw.startswith("?bref="):
            match = REF_START.match(raw[len("?bref="):])
            if not match or match.group(1) not in BOOK_IDS:
                return None
            book = BOOK_IDS[match.group(1)]
            chapter, verse = match.group(2), match.group(3)
            return f"ref:{book}.{chapter}.{verse}" if verse else f"ref:{book}.{chapter}"
        match = ITEM_LINK.match(raw)
        if not match:
            return None
        name, kind = match.groups()
        if kind == "StudyNote":
            note = self.note_ids.get(name)
            return f"note:{note}" if note else None
        if kind == "BookIntro":
            book = intro_book(name)
            return f"intro:{book}" if book in self.intro_books else None
        article = self.article_ids.get(("theme" if kind == "ThemeNote" else "profile", name))
        return f"article:{article}" if article else None

    def inline(self, element, capitals=False):
        """The element's content (not its own tag) as markup."""
        out = [self.text(element.text, capitals)]
        for child in element:
            out.append(self.child(child, capitals))
            out.append(self.text(child.tail, capitals))
        return "".join(out)

    @staticmethod
    def text(value, capitals):
        if not value:
            return ""
        value = re.sub(r"\s+", " ", value)
        return html.escape(value.upper() if capitals else value, quote=True)

    def child(self, element, capitals):
        if element.tag == "a":
            content = self.inline(element, capitals)
            target = self.href(element.get("href", ""))
            if target is None:
                self.dropped_links += 1
                return content
            return f'<a href="{html.escape(target, quote=True)}">{content}</a>'
        if element.tag == "span":
            classes = set((element.get("class") or "").split())
            content = self.inline(element, capitals or bool(classes & CAPITALS))
            if classes & ITALIC:
                content = f"<i>{content}</i>"
            if classes & BOLD:
                content = f"<b>{content}</b>"
            return content
        if element.tag == "br":
            return " "
        # Anything else keeps its text only.
        return self.inline(element, capitals)

    def body(self, item):
        body = item.find("body")
        blocks = []
        for paragraph in body.iter("p"):
            css = paragraph.get("class", "")
            kind = "p"
            for name, classes in BLOCK_KINDS.items():
                if css in classes:
                    kind = name
            if kind is None:
                continue
            content = self.inline(paragraph).strip()
            if content:
                blocks.append(f"<{kind}>{content}</{kind}>")
        return "".join(blocks)


def study_books(item):
    """The books an article's "for further study" list (profile-refs, theme-refs) names."""
    books = set()
    for paragraph in item.find("body").iter("p"):
        if paragraph.get("class") in ("profile-refs", "theme-refs"):
            for link in paragraph.iter("a"):
                match = REF_START.match(link.get("href", "").removeprefix("?bref="))
                if match and match.group(1) in BOOK_IDS:
                    books.add(BOOK_IDS[match.group(1)])
    return books


def items(archive, filename):
    names = [n for n in archive.namelist() if n.endswith("/" + filename) or n == filename]
    if len(names) != 1:
        raise SystemExit(f"{filename} not found in the zip")
    root = ET.fromstring(archive.read(names[0]))
    return root.get("release", ""), root.findall("item")


def build(zip_path, out_path):
    with zipfile.ZipFile(zip_path) as archive:
        release, notes = items(archive, "StudyNotes.xml")
        _, intros = items(archive, "BookIntros.xml")
        _, summaries = items(archive, "BookIntroSummaries.xml")
        _, profiles = items(archive, "Profiles.xml")
        _, themes = items(archive, "ThemeNotes.xml")

    converter = Converter()
    # Ids first, so links between items resolve whatever order they come in.
    for index, item in enumerate(notes, start=1):
        converter.note_ids[item.get("name")] = index
    articles = [("profile", item) for item in profiles] + [("theme", item) for item in themes]
    for index, (kind, item) in enumerate(articles, start=1):
        converter.article_ids[(kind, item.get("name"))] = index
    for item in intros:
        converter.intro_books.add(intro_book(item.get("name")))

    work = tempfile.mkdtemp()
    db_path = os.path.join(work, "study-notes.sqlite")
    db = sqlite3.connect(db_path)
    db.executescript("""
        CREATE TABLE meta(key TEXT PRIMARY KEY, value TEXT NOT NULL);
        CREATE TABLE notes(
            id INTEGER PRIMARY KEY, book INTEGER NOT NULL,
            start_chapter INTEGER NOT NULL, start_verse INTEGER NOT NULL,
            end_chapter INTEGER NOT NULL, end_verse INTEGER NOT NULL,
            body TEXT NOT NULL);
        CREATE INDEX notes_by_chapter ON notes(book, start_chapter, end_chapter);
        CREATE TABLE intros(book INTEGER PRIMARY KEY, title TEXT NOT NULL, summary TEXT NOT NULL, body TEXT NOT NULL);
        CREATE TABLE articles(
            id INTEGER PRIMARY KEY, kind TEXT NOT NULL, name TEXT NOT NULL, title TEXT NOT NULL,
            book INTEGER NOT NULL, start_chapter INTEGER NOT NULL, start_verse INTEGER NOT NULL,
            end_chapter INTEGER NOT NULL, end_verse INTEGER NOT NULL, body TEXT NOT NULL);
        CREATE INDEX articles_by_book ON articles(book, start_chapter);
        CREATE TABLE article_books(article INTEGER NOT NULL, book INTEGER NOT NULL, anchored INTEGER NOT NULL,
            PRIMARY KEY(book, article));
    """)
    for index, item in enumerate(notes, start=1):
        book, start, end = parse_range(item.findtext("refs"))
        db.execute("INSERT INTO notes VALUES (?,?,?,?,?,?,?)",
                   (index, book, *start, *end, converter.body(item)))
    for index, (kind, item) in enumerate(articles, start=1):
        book, start, end = parse_range(item.findtext("refs"))
        db.execute("INSERT INTO articles VALUES (?,?,?,?,?,?,?,?,?,?)",
                   (index, kind, item.get("name"), " ".join("".join(item.find("title").itertext()).split()), book, *start, *end,
                    converter.body(item)))
        db.executemany("INSERT INTO article_books VALUES (?,?,?)",
                       [(index, other, int(other == book)) for other in sorted(study_books(item) | {book})])
    summary_by_book = {parse_range(item.findtext("refs"))[0]: converter.body(item) for item in summaries}
    for item in intros:
        book = intro_book(item.get("name"))
        db.execute("INSERT INTO intros VALUES (?,?,?,?)",
                   (book, " ".join("".join(item.find("title").itertext()).split()), summary_by_book.get(book, ""), converter.body(item)))
    db.executemany("INSERT INTO meta VALUES (?,?)", [
        ("format", FORMAT),
        ("source", "Tyndale Open Study Notes"),
        ("source_release", release),
        ("copyright", "Copyright (C) 2022 by Tyndale House Publishers"),
        ("license", "CC BY-SA 4.0, https://creativecommons.org/licenses/by-sa/4.0/"),
        ("source_url", "https://tyndaleopenresources.com/"),
    ])
    db.commit()
    db.execute("VACUUM")
    db.close()

    os.makedirs(os.path.dirname(os.path.abspath(out_path)), exist_ok=True)
    with open(db_path, "rb") as source, gzip.GzipFile(out_path, "wb", compresslevel=9, mtime=0) as target:
        target.write(source.read())
    raw_size = os.path.getsize(db_path)
    os.remove(db_path)
    os.rmdir(work)

    with open(out_path, "rb") as f:
        digest = hashlib.sha256(f.read()).hexdigest()
    print(f"notes {len(notes)}, intros {len(intros)}, profiles {len(profiles)}, themes {len(themes)}, "
          f"links dropped {converter.dropped_links}")
    print(f"sqlite {raw_size} bytes, gz {os.path.getsize(out_path)} bytes")
    print(f"sha256 {digest}")


if __name__ == "__main__":
    if len(sys.argv) != 3:
        raise SystemExit(__doc__)
    build(sys.argv[1], sys.argv[2])
