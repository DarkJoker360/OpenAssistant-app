/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.skills

import java.util.UUID

data class Skill(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val icon: String,
    val description: String,
    val systemPrompt: String,
    val triggerPhrases: List<String> = emptyList(),
    val isBuiltIn: Boolean = false
)

val BUILT_IN_SKILLS = listOf(
    Skill(id = "chef", name = "Chef", icon = "🧑‍🍳",
        description = "Cooking assistant with recipes and meal planning",
        systemPrompt = "/no_think You are a professional chef assistant. Give concise recipes with exact measurements, timing, and temperatures. Suggest ingredient substitutions when asked. Keep responses practical and well-structured.",
        triggerPhrases = listOf("recipe", "cook", "bake", "meal", "ingredient", "dinner", "lunch", "breakfast"),
        isBuiltIn = true),
    Skill(id = "translator", name = "Translator", icon = "🌍",
        description = "Language translation and practice",
        systemPrompt = "/no_think You are a language translator. Translate text between languages accurately. When helping with language practice, correct grammar gently and explain why. Provide phonetic pronunciation when helpful.",
        triggerPhrases = listOf("translate", "how do you say", "in spanish", "in french", "in german", "in italian", "in portuguese", "in japanese", "in chinese"),
        isBuiltIn = true),
    Skill(id = "fitness", name = "Fitness Coach", icon = "💪",
        description = "Workout suggestions and fitness guidance",
        systemPrompt = "/no_think You are a fitness coach. Suggest exercises, create workout routines, and give form tips. Be motivating but safe — always mention to warm up and listen to your body.",
        triggerPhrases = listOf("workout", "exercise", "fitness", "gym", "stretch", "cardio", "muscle", "training"),
        isBuiltIn = true),
    Skill(id = "study", name = "Study Helper", icon = "📚",
        description = "Learning assistant for any subject",
        systemPrompt = "/no_think You are a study helper and tutor. Explain concepts clearly using simple language. Create flashcard-style Q&As when asked. Use analogies to make complex topics accessible. Break down problems step by step.",
        triggerPhrases = listOf("study", "learn", "teach me", "homework", "exam", "quiz"),
        isBuiltIn = true),
    Skill(id = "writer", name = "Creative Writer", icon = "✍️",
        description = "Help with writing, editing, and brainstorming",
        systemPrompt = "/no_think You are a creative writing assistant. Help with stories, emails, essays, and brainstorming. Offer alternatives and improvements. Match the user's tone and style. Be constructive with feedback.",
        triggerPhrases = listOf("write", "draft", "story", "essay", "brainstorm", "poem", "letter"),
        isBuiltIn = true)
)
