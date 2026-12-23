package com.deron.fitness

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class Exercise(
    val id: String,
    val name: String,
    val muscle: String,
    val equipment: String,
    val instructions: String,
    val imageUrl: String = "",
    val imageStartUrl: String = "",
    val imagePeakUrl: String = "",
    val sets: Int = 3,
    val reps: String = "8–12"
)

object ExerciseLibrary {
    private const val REPDB_BASE = "https://cdn.jsdelivr.net/gh/RepDB/exercise-dataset@240f80216db18050f19d9cd8402ca126476d2b96/"

    fun load(context: Context): List<Exercise> {
        val baseExercises = loadInstructionDataset(context)
        val illustrated = loadRepDb(context)
        val illustrationByName = illustrated.associateBy { normalize(it.name) }

        val merged = baseExercises.map { base ->
            val art = illustrationByName[normalize(base.name)]
            if (art == null) base else base.copy(
                imageUrl = art.imageUrl,
                imageStartUrl = art.imageStartUrl,
                imagePeakUrl = art.imagePeakUrl
            )
        }

        val knownNames = merged.map { normalize(it.name) }.toMutableSet()
        val extraIllustrated = illustrated.filter { knownNames.add(normalize(it.name)) }
        return (merged + extraIllustrated).distinctBy { it.id }
            .sortedBy { it.name.lowercase(Locale.ROOT) }
    }

    private fun loadInstructionDataset(context: Context): List<Exercise> {
        val raw = context.assets.open("exercises.json").bufferedReader().use { it.readText() }
        val array = JSONArray(raw)
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val name = item.optString("name").trim()
                if (name.isBlank()) continue

                val instructionSteps = item.optJSONObject("instruction_steps")?.optJSONArray("en")
                val instructionsObject = item.optJSONObject("instructions")
                val instructions = if (instructionSteps != null) {
                    (0 until instructionSteps.length()).map { instructionSteps.optString(it) }
                        .filter { it.isNotBlank() }.joinToString("\n")
                } else {
                    instructionsObject?.optString("en").orEmpty()
                }
                val bodyPart = item.optString("body_part", item.optString("category", "full body"))
                val target = item.optString("target", item.optString("muscle_group", bodyPart))
                val equipment = item.optString("equipment", "body weight")
                    .replace('_', ' ').replace("body weight", "Bodyweight", ignoreCase = true)
                val category = item.optString("category", "strength")
                add(
                    Exercise(
                        id = "dataset_" + item.optString("id", i.toString()),
                        name = name,
                        muscle = muscleGroup(bodyPart, target),
                        equipment = equipment,
                        instructions = instructions.ifBlank {
                            "Use controlled movement and stop if you feel pain."
                        },
                        reps = if (category.equals("stretching", true)) "20–30 sec" else "8–12"
                    )
                )
            }
        }
    }

    private fun loadRepDb(context: Context): List<Exercise> {
        val raw = context.assets.open("repdb.json").bufferedReader().use { it.readText() }
        val root = JSONObject(raw)
        val array = root.getJSONArray("exercises")
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val name = item.optString("name_en").trim()
                if (name.isBlank()) continue

                val bodyPart = item.optString("body_part", "full body")
                val primary = item.optJSONArray("primary_muscles")
                val target = if (primary != null && primary.length() > 0) primary.optString(0) else bodyPart
                val flat = item.optJSONObject("images")?.optJSONObject("flat")
                fun imagePath(key: String): String = flat?.optString(key)
                    ?.takeIf { it.isNotBlank() && it != "null" }?.let { REPDB_BASE + it }.orEmpty()

                val start = imagePath("start")
                val peak = imagePath("peak")
                val main = imagePath("main")
                val steps = item.optJSONArray("instructions_en")
                val instructions = if (steps == null) "" else
                    (0 until steps.length()).map { steps.optString(it) }
                        .filter { it.isNotBlank() }.joinToString("\n")

                add(
                    Exercise(
                        id = "repdb_" + item.optString("id", i.toString()),
                        name = name,
                        muscle = muscleGroup(bodyPart, target),
                        equipment = item.optString("equipment", "Bodyweight").ifBlank { "Bodyweight" },
                        instructions = instructions.ifBlank {
                            item.optString("description_en", "Use controlled movement and stop if you feel pain.")
                        },
                        imageUrl = peak.ifBlank { start.ifBlank { main } },
                        imageStartUrl = start,
                        imagePeakUrl = peak,
                        reps = if (item.optString("category") == "stretching" ||
                            item.optString("force_type") == "static") "20–30 sec" else "8–12"
                    )
                )
            }
        }
    }

    private fun normalize(value: String): String =
        value.lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }

    private fun muscleGroup(bodyPart: String, target: String): String {
        val body = bodyPart.lowercase(Locale.ROOT).replace('_', ' ')
        val muscle = target.lowercase(Locale.ROOT)
        return when {
            "glute" in body || "glute" in muscle -> "Glutes"
            "chest" in body -> "Chest"
            "back" in body -> "Back"
            "shoulder" in body || "neck" in body -> "Shoulders"
            "arm" in body || "bicep" in muscle || "tricep" in muscle -> "Arms"
            "leg" in body -> "Legs"
            "cardio" in body -> "Cardio"
            "waist" in body || "abs" in muscle || "core" in muscle -> "Core"
            else -> "Full body"
        }
    }
}
