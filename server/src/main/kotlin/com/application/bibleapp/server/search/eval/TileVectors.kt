package com.application.bibleapp.server.search.eval

import com.application.bibleapp.server.ai.TopicRouter
import com.application.bibleapp.server.ai.TopicVectors
import com.application.bibleapp.server.search.TopicTiles
import com.application.bibleapp.server.search.VerseSearch
import java.io.File
import kotlin.system.exitProcess

/**
 * `./gradlew :server:tileVectors` (#647): copies the topic tiles' query vectors from the evaluation's
 * cache to `resources/ai/tile_vectors.tsv`, which the server reads. No network and no neurons: run
 * `semanticSearchEval -PqueriesFile=docs/semantic_search_eval_tiles.md` first when a tile is reworded.
 */
fun main(args: Array<String>) {
    require(args.size == 3) { "Usage: TileVectors <tiles.md> <cache folder> <tile_vectors.tsv>" }
    val model = VerseSearch.MODEL
    val queries = SearchEvalQueries.parse(File(args[0]).readText())
    val cached = QueryVectorCache(File(args[1], QueryVectorCache.fileName(model)), model).load()
    val missing = queries.filter { it.query !in cached }
    if (missing.isNotEmpty()) {
        System.err.println("No cached vector for ${missing.joinToString(", ") { it.id }}: run :server:semanticSearchEval first.")
        exitProcess(1)
    }
    val phrases = queries.map {
        TopicVectors.Phrase(TopicTiles.GUIDES.getValue(it.group), it.query, TopicRouter.normalized(cached.getValue(it.query)))
    }
    val header = "# The bge-m3 vector of every topic tile's search, with its guide (#647). Made by\n# ./gradlew :server:tileVectors; don't edit by hand."
    File(args[2]).writeText(TopicVectors.format(model, phrases, header))
    println("${phrases.size} tile searches: ${args[2]}")
}
