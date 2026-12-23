package com.deron.fitness

import android.content.Context
import org.json.JSONArray
import java.util.Locale

data class Exercise(
    val id:String,
    val name:String,
    val muscle:String,
    val equipment:String,
    val instructions:String,
    val mediaId:String,
    val sets:Int=3,
    val reps:String="8–12"
) {
    val imageUrl:String
        get()=if(mediaId.isBlank()) "" else "https://cdn.jsdelivr.net/gh/andresmonc/LogWell@0ba87a3bd5006b1b08fe03e69782fb858def6445/assets/exercise-gif/"+mediaId+".gif"
}

object ExerciseLibrary {
    fun load(context:Context):List<Exercise> {
        val files=context.assets.list("exercise_data")?.filter{it.endsWith(".json")}?.sorted().orEmpty()
        require(files.isNotEmpty()){"Exercise dataset is missing"}
        val all=ArrayList<Exercise>(1342)
        files.forEach{file->
            val raw=context.assets.open("exercise_data/"+file).bufferedReader().use{it.readText()}
            val array=JSONArray(raw)
            for(i in 0 until array.length()){
                val item=array.optJSONObject(i)?:continue
                val instructions=item.optJSONObject("instructions")
                val english=instructions?.optString("en").orEmpty()
                val fallback=instructions?.optString("it").orEmpty()
                val bodyPart=item.optString("body_part",item.optString("category","Full body"))
                all+=Exercise(
                    id=item.optString("id","exercise-"+all.size),
                    name=item.optString("name","Exercise").trim(),
                    muscle=bodyPart.replace('_',' ').replaceFirstChar{it.uppercase(Locale.getDefault())},
                    equipment=item.optString("equipment","Body weight").replace('_',' '),
                    instructions=english.ifBlank{fallback}.ifBlank{"Use controlled movement and stop if you feel pain."},
                    mediaId=item.optString("media_id","")
                )
            }
        }
        return all.distinctBy{it.id}.sortedBy{it.name.lowercase(Locale.getDefault())}
    }
}
