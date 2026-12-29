#!/usr/bin/env python3
"""
Builds app/src/main/assets/study/aquifer_articles.tsv (#613): which of Tyndale's 124 profiles and
299 themes each of Aquifer's is. Run by hand, only when Aquifer or Tyndale publishes new articles.

    python .github/scripts/build_study_article_table.py study-notes-v1.sqlite Profiles-English-json.zip Themes-English-json.zip > app/src/main/assets/study/aquifer_articles.tsv

Aquifer Open Study Notes (docs/study-notes.md) are Tyndale's notes in other languages, but their
files don't say which verses an article is set on or which books its further-study list names. The
app's Tyndale file does, so the app gives Aquifer's article the same id, place and books. That also
lets a theme with no translation open in English.

The table holds numbers only, none of either work's text. A line per article, tab-separated:

    Aquifer's reference_id (the same in every language)
    Aquifer's content_id for the English article (untranslated links use it)
    the app's article id, as in Tyndale's file
    book.chapter.verse.chapter.verse, the article's place
    every book it belongs to, comma-separated
"""

import json
import re
import sqlite3
import sys
import zipfile

# Titles Aquifer changed, matched by hand (2026-12-29).
RENAMED = {
    "Ancestors of Jesus": "Genealogy of Jesus",
    "The Ascension of Jesus": "Jesus’ Ascension",
    "Bribery and Gifts": "Bribes",
    "The Church as a Living, Active Body": "The Church as a Dynamic Body",
    "David's Response to Unfriendly Leaders": "Hostile Authority: David’s Response",
    "God's Rule and Power Over All Nations": "God’s Sovereignty over All Nations",
    "God's Word at the Center": "The Centrality of God’s Word",
    "Human Confusion and God’s Purpose": "Human Perplexity and God’s Purpose",
    "Jews and Gentiles (Non-Jews)": "Jews and Gentiles",
    "Kingship": "Monarchy",
    "Life After Death": "The Afterlife",
    "The Mystery of the Good News": "The Secret of the Good News",
    "Passing On Authority and Responsibility to a New Leader": "The Mantle of Leadership",
    "Paul’s Role as an Apostle": "Paul’s Apostolic Service",
    "Remove the Evil": "Purge the Evil",
    "Sin Enters the World": "The Fall",
    "Suffering in Following God": "Hardship in Following God",
    "Temple Design as a Picture of God's Truth": "Temple Architecture as Theology",
}


def key(title):
    return re.sub(r"[^a-z]", "", title.lower())


def main(tyndale_path, profiles_path, themes_path):
    db = sqlite3.connect(tyndale_path)
    rows = []
    for kind, path in (("profile", profiles_path), ("theme", themes_path)):
        tyndale = {key(title): (article, place) for article, title, *place in db.execute(
            "SELECT id, title, book, start_chapter, start_verse, end_chapter, end_verse FROM articles WHERE kind = ?", (kind,))}
        with zipfile.ZipFile(path) as archive:
            for name in archive.namelist():
                if not name.endswith(".content.json"):
                    continue
                for item in json.loads(archive.read(name)):
                    title = RENAMED.get(item["title"], item["title"])
                    article, place = tyndale.pop(key(title))
                    books = [str(b) for (b,) in db.execute("SELECT book FROM article_books WHERE article = ? ORDER BY book", (article,))]
                    rows.append((article, item["reference_id"], item["content_id"], ".".join(map(str, place)), ",".join(books)))
        if tyndale:
            raise SystemExit(f"no Aquifer article for {sorted(tyndale)}")
    for article, reference, content, place, books in sorted(rows):
        sys.stdout.write(f"{reference}\t{content}\t{article}\t{place}\t{books}\n")


if __name__ == "__main__":
    if len(sys.argv) != 4:
        raise SystemExit(__doc__)
    main(*sys.argv[1:])
