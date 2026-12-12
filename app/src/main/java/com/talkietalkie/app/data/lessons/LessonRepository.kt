package com.talkietalkie.app.data.lessons

import android.content.Context
import kotlinx.serialization.json.Json

class LessonRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var cachedCatalog: LessonsCatalog? = null

    @Volatile
    private var cachedGuidedCatalog: GuidedLessonsCatalog? = null

    fun loadAll(): List<LessonItem> {
        val catalog = cachedCatalog ?: runCatching {
            val text = context.assets.open("lessons.json").bufferedReader().use { it.readText() }
            json.decodeFromString<LessonsCatalog>(text)
        }.getOrDefault(LessonsCatalog()).also { cachedCatalog = it }
        return catalog.lessons
    }

    fun loadGuidedLessons(): List<GuidedLesson> {
        val catalog = cachedGuidedCatalog ?: runCatching {
            val text = context.assets.open("guided_lessons.json").bufferedReader().use { it.readText() }
            json.decodeFromString<GuidedLessonsCatalog>(text)
        }.getOrDefault(GuidedLessonsCatalog()).also { cachedGuidedCatalog = it }
        return catalog.lessons
    }

    fun getLessons(): List<LessonItem> = loadAll().filter { it.section == "lesson" }

    fun getRoleplays(): List<LessonItem> = loadAll().filter { it.section == "roleplay" }

    fun findById(id: String): LessonItem? = loadAll().firstOrNull { it.id == id }
}
