package com.autosync.autocarehub.data.assistant

import android.content.Context
import org.json.JSONObject

/**
 * Local, rule-based "AI-style" assistant (demo). It is NOT connected to any AI model.
 *
 * How it works:
 * 1. The knowledge base (topics, keywords, answers) is read from assets/assistant_knowledge.json.
 * 2. Each topic gets a score = number of its keywords found in the question
 *    (multi-word keywords count more because they are more specific).
 * 3. The best-scoring topic's answer is returned; serious topics get a safety note.
 */
class AssistantEngine(context: Context) {

    private data class Topic(val keywords: List<Keyword>, val answer: String, val serious: Boolean)

    /**
     * Short keywords ("ac", "hi") must match a whole word; longer ones may match the
     * start of a word, so "brake" also matches "brakes" and "overheat" matches "overheating".
     */
    private class Keyword(text: String) {
        val weight = text.split(" ").size
        private val pattern = Regex(if (text.length <= 3) "\\b${Regex.escape(text)}\\b" else "\\b${Regex.escape(text)}")
        fun foundIn(question: String) = pattern.containsMatchIn(question)
    }

    val intro: String
    private val fallback: String
    private val safetyNote: String
    private val topics: List<Topic>

    init {
        val json = context.assets.open(KNOWLEDGE_FILE).bufferedReader().use { it.readText() }
        val root = JSONObject(json)
        intro = root.getString("intro")
        fallback = root.getString("fallback")
        safetyNote = root.getString("safetyNote")
        val array = root.getJSONArray("topics")
        topics = (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            val words = item.getJSONArray("keywords")
            Topic(
                keywords = (0 until words.length()).map { Keyword(words.getString(it).lowercase()) },
                answer = item.getString("answer"),
                serious = item.optBoolean("serious", false)
            )
        }
    }

    fun reply(question: String): String {
        val text = question.lowercase()
        var bestTopic: Topic? = null
        var bestScore = 0
        for (topic in topics) {
            val score = topic.keywords.sumOf { keyword -> if (keyword.foundIn(text)) keyword.weight else 0 }
            if (score > bestScore) {
                bestScore = score
                bestTopic = topic
            }
        }
        val topic = bestTopic ?: return fallback
        return if (topic.serious) "${topic.answer}\n\n$safetyNote" else topic.answer
    }

    companion object {
        private const val KNOWLEDGE_FILE = "assistant_knowledge.json"
    }
}
