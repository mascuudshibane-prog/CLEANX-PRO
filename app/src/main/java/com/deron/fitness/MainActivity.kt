package com.deron.fitness

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import org.json.JSONObject
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Ink = Color(0xFF090D0B)
private val Panel = Color(0xFF151C18)
private val Lime = Color(0xFFB8F34A)
private val Muted = Color(0xFF9AA69D)
private val Line = Color(0xFF29332D)

data class Exercise(val name:String,val muscle:String,val level:String,val sets:Int,val reps:String,val tip:String,val icon:String,val imageUrl:String?=null,val equipment:String="Bodyweight",val instructions:List<String> = emptyList(),val met:Double=0.0,val imageStartUrl:String?=null,val imagePeakUrl:String?=null)
private val exercises = listOf(
 Exercise("Push-ups","Chest • Triceps","Beginner",3,"8–12","Keep your body straight. Lower with control.","💪"),
 Exercise("Incline push-ups","Chest • Shoulders","Beginner",3,"10–15","Use a stable raised surface.","🏋️"),
 Exercise("Diamond push-ups","Triceps • Chest","Advanced",3,"6–10","Keep hands close and elbows controlled.","🔥"),
 Exercise("Bodyweight squats","Quads • Glutes","Beginner",3,"12–15","Keep heels down and knees aligned.","🦵"),
 Exercise("Reverse lunges","Quads • Glutes","Beginner",3,"8 each leg","Step back carefully and stay balanced.","🚶"),
 Exercise("Glute bridge","Glutes • Core","Beginner",3,"12–15","Lift hips without arching your back.","⚡"),
 Exercise("Calf raises","Calves","Beginner",3,"15–20","Pause at the top of every repetition.","👟"),
 Exercise("Forearm plank","Core • Abs","Beginner",3,"20–40 sec","Keep hips level and breathe normally.","🔥"),
 Exercise("Dead bug","Core","Beginner",3,"10 each side","Move slowly and keep your lower back steady.","🧘"),
 Exercise("Mountain climbers","Full body","Intermediate",3,"20 total","Keep shoulders over hands.","🏃"),
 Exercise("Bird dog","Back • Core","Beginner",2,"10 each side","Avoid twisting your hips.","🐕"),
 Exercise("Pike push-ups","Shoulders • Triceps","Intermediate",3,"6–10","Keep your head movement controlled.","💪"),
 Exercise("Superman hold","Back","Beginner",3,"15–25 sec","Lift gently. Do not force your lower back.","🦸"),
 Exercise("Wall sit","Quads","Beginner",3,"20–45 sec","Keep knees comfortable and aligned.","🧱"),
 Exercise("High knees","Cardio","Beginner",3,"30 sec","Choose a pace you can control.","🏃")
)
data class Meal(val name:String,val calories:Int,val protein:Int,val carbs:Int,val fat:Int)
data class WorkoutRecord(val id:Long,val title:String,val minutes:Int,val doneAt:Long,val sets:Int,val reps:Int,val weightKg:Float)


private const val REPDB_ASSET_BASE = "https://cdn.jsdelivr.net/gh/RepDB/exercise-dataset@240f80216db18050f19d9cd8402ca126476d2b96/"
private fun muscleGroup(bodyPart:String, target:String):String {
 val b=bodyPart.lowercase().replace("_"," ")
 val t=target.lowercase()
 return when {
  "glute" in t || "glute" in b -> "Glutes"
  "chest" in b -> "Chest"
  "back" in b -> "Back"
  "shoulder" in b || "neck" in b -> "Shoulders"
  "arm" in b -> "Arms"
  "leg" in b -> "Legs"
  "cardio" in b -> "Cardio"
  "waist" in b || "core" in b -> "Core"
  else -> "Core"
 }
}
private fun loadRepDbExercises(context:Context):List<Exercise> = try {
 val root=JSONObject(context.assets.open("exercises.json").bufferedReader().use{it.readText()})
 val array=root.getJSONArray("exercises")
 buildList {
  for(i in 0 until array.length()) {
   val o=array.getJSONObject(i)
   val name=o.optString("name_en","").trim()
   if(name.isBlank()) continue
   val body=o.optString("body_part","")
   val primary=o.optJSONArray("primary_muscles")
   val target=if(primary!=null && primary.length()>0) primary.optString(0) else body
   val muscle=muscleGroup(body,target)
   val flat=o.optJSONObject("images")?.optJSONObject("flat")
   val startPath=flat?.optString("start")?.takeIf{!it.isNullOrBlank() && it!="null"}
   val peakPath=flat?.optString("peak")?.takeIf{!it.isNullOrBlank() && it!="null"}
   val mainPath=flat?.optString("main")?.takeIf{!it.isNullOrBlank() && it!="null"}
   val imagePath=peakPath ?: startPath ?: mainPath
   val steps=o.optJSONArray("instructions_en")
   val instructions=if(steps==null) emptyList() else buildList { for(j in 0 until steps.length()) add(steps.optString(j)) }
   val tips=o.optJSONArray("tips_en")
   val tip=if(tips!=null && tips.length()>0) tips.optString(0) else o.optString("description_en","Move slowly and keep good form.")
   val category=o.optString("category","strength")
   val difficulty=o.optString("difficulty","beginner").replaceFirstChar{it.uppercase()}
   val equip=o.optString("equipment","Bodyweight").takeIf{it.isNotBlank() && it!="null"} ?: "Bodyweight"
   val icon=when(muscle){"Chest"->"💪";"Back"->"🏋️";"Legs"->"🦵";"Shoulders"->"🔥";"Arms"->"💪";"Glutes"->"⚡";"Cardio"->"🏃";else->"🧘"}
   add(Exercise(name,muscle,difficulty,3,if(category=="stretching" || o.optString("force_type")=="static") "20–30 sec" else "8–12",tip,icon,imagePath?.let{REPDB_ASSET_BASE+it},equip,instructions,o.optDouble("met",0.0),startPath?.let{REPDB_ASSET_BASE+it},peakPath?.let{REPDB_ASSET_BASE+it}))
  }
 }
} catch (_:Exception) { emptyList() }

private fun loadExtendedExercises(context:Context):List<Exercise> = try {
 val array=org.json.JSONArray(context.assets.open("exercises_extended.json").bufferedReader().use{it.readText()})
 buildList {
  for(i in 0 until array.length()) {
   val o=array.getJSONObject(i)
   val name=o.optString("name","").trim()
   if(name.isBlank()) continue
   val body=o.optString("body_part",o.optString("category",""))
   val target=o.optString("target",o.optString("muscle_group",body))
   val muscle=muscleGroup(body,target)
   val equipment=o.optString("equipment","body weight").replace("body weight","Bodyweight",true)
   val steps=o.optJSONObject("instruction_steps")?.optJSONArray("en")
   val instructionText=o.optJSONObject("instructions")?.optString("en","") ?: ""
   val instructions=if(steps!=null) buildList { for(j in 0 until steps.length()) add(steps.optString(j)) } else if(instructionText.isNotBlank()) listOf(instructionText) else emptyList()
   val category=o.optString("category","strength")
   val reps=if(category=="stretching") "20–30 sec" else "8–12"
   val level=if(equipment.equals("Bodyweight",true)) "Beginner" else "Intermediate"
   val icon=when(muscle){"Chest"->"💪";"Back"->"🏋️";"Legs"->"🦵";"Shoulders"->"🔥";"Arms"->"💪";"Glutes"->"⚡";"Cardio"->"🏃";else->"🧘"}
   add(Exercise(name,muscle,level,3,reps,instructions.firstOrNull() ?: "Use a controlled range of motion.",icon,null,equipment,instructions,0.0))
  }
 }
} catch (_:Exception) { emptyList() }


class FitnessDb(context:Context):SQLiteOpenHelper(context,"deron_fitness.db",null,3) {
 override fun onCreate(db:SQLiteDatabase) {
  db.execSQL("CREATE TABLE workouts(id INTEGER PRIMARY KEY AUTOINCREMENT,title TEXT NOT NULL,minutes INTEGER NOT NULL,done_at INTEGER NOT NULL,sets_done INTEGER NOT NULL DEFAULT 1,reps INTEGER NOT NULL DEFAULT 0,weight_kg REAL NOT NULL DEFAULT 0)")
  db.execSQL("CREATE TABLE weights(id INTEGER PRIMARY KEY AUTOINCREMENT,kg REAL NOT NULL,recorded_at INTEGER NOT NULL)")
  db.execSQL("CREATE TABLE settings(key TEXT PRIMARY KEY,value TEXT NOT NULL)")
  db.execSQL("CREATE TABLE meals(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL,calories INTEGER NOT NULL,protein INTEGER NOT NULL,carbs INTEGER NOT NULL,fat INTEGER NOT NULL,created_at INTEGER NOT NULL)")
  db.execSQL("CREATE TABLE water(id INTEGER PRIMARY KEY AUTOINCREMENT,ml INTEGER NOT NULL,created_at INTEGER NOT NULL)")
  db.execSQL("CREATE TABLE measurements(id INTEGER PRIMARY KEY AUTOINCREMENT,kind TEXT NOT NULL,value REAL NOT NULL,created_at INTEGER NOT NULL)")
 }
 override fun onUpgrade(db:SQLiteDatabase,oldVersion:Int,newVersion:Int) {
  if(oldVersion<2) {
   db.execSQL("CREATE TABLE IF NOT EXISTS meals(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL,calories INTEGER NOT NULL,protein INTEGER NOT NULL,carbs INTEGER NOT NULL,fat INTEGER NOT NULL,created_at INTEGER NOT NULL)")
   db.execSQL("CREATE TABLE IF NOT EXISTS water(id INTEGER PRIMARY KEY AUTOINCREMENT,ml INTEGER NOT NULL,created_at INTEGER NOT NULL)")
   db.execSQL("CREATE TABLE IF NOT EXISTS measurements(id INTEGER PRIMARY KEY AUTOINCREMENT,kind TEXT NOT NULL,value REAL NOT NULL,created_at INTEGER NOT NULL)")
  }
  if(oldVersion<3) {
   db.execSQL("ALTER TABLE workouts ADD COLUMN sets_done INTEGER NOT NULL DEFAULT 1")
   db.execSQL("ALTER TABLE workouts ADD COLUMN reps INTEGER NOT NULL DEFAULT 0")
   db.execSQL("ALTER TABLE workouts ADD COLUMN weight_kg REAL NOT NULL DEFAULT 0")
  }
 }
 fun saveWorkout(title:String,minutes:Int,sets:Int,reps:Int,weightKg:Float) { writableDatabase.insert("workouts",null,ContentValues().apply { put("title",title);put("minutes",minutes.coerceAtLeast(1));put("done_at",System.currentTimeMillis());put("sets_done",sets.coerceIn(1,20));put("reps",reps.coerceIn(0,500));put("weight_kg",weightKg.coerceIn(0f,500f)) }) }
 fun count():Int=scalar("SELECT COUNT(*) FROM workouts")
 fun minutes():Int=scalar("SELECT COALESCE(SUM(minutes),0) FROM workouts")
 fun weekCount():Int=scalar("SELECT COUNT(*) FROM workouts WHERE done_at>=?",arrayOf((System.currentTimeMillis()-7L*86400000L).toString()))
 fun saveWeight(v:Float) { writableDatabase.insert("weights",null,ContentValues().apply { put("kg",v);put("recorded_at",System.currentTimeMillis()) }) }
 fun latestWeight():String=readableDatabase.rawQuery("SELECT kg FROM weights ORDER BY recorded_at DESC LIMIT 1",null).use { if(it.moveToFirst()) it.getFloat(0).toString() else "" }
 fun weightHistory():List<Pair<Long,Float>> = readableDatabase.rawQuery("SELECT recorded_at,kg FROM weights ORDER BY recorded_at DESC LIMIT 12",null).use { c->buildList { while(c.moveToNext()) add(c.getLong(0) to c.getFloat(1)) } }
 fun recentWorkouts():List<WorkoutRecord> = readableDatabase.rawQuery("SELECT id,title,minutes,done_at,sets_done,reps,weight_kg FROM workouts ORDER BY done_at DESC LIMIT 30",null).use { c->buildList { while(c.moveToNext()) add(WorkoutRecord(c.getLong(0),c.getString(1),c.getInt(2),c.getLong(3),c.getInt(4),c.getInt(5),c.getFloat(6))) } }
 fun deleteWorkout(id:Long) { writableDatabase.delete("workouts","id=?",arrayOf(id.toString())) }
 fun addMeal(m:Meal) { writableDatabase.insert("meals",null,ContentValues().apply { put("name",m.name);put("calories",m.calories);put("protein",m.protein);put("carbs",m.carbs);put("fat",m.fat);put("created_at",System.currentTimeMillis()) }) }
 fun todayMeals():List<Meal> = readableDatabase.rawQuery("SELECT name,calories,protein,carbs,fat FROM meals WHERE created_at>=? ORDER BY created_at DESC",arrayOf(dayStart().toString())).use { c->buildList { while(c.moveToNext()) add(Meal(c.getString(0),c.getInt(1),c.getInt(2),c.getInt(3),c.getInt(4))) } }
 fun addWater(ml:Int) { writableDatabase.insert("water",null,ContentValues().apply { put("ml",ml);put("created_at",System.currentTimeMillis()) }) }
 fun todayWater():Int=readableDatabase.rawQuery("SELECT COALESCE(SUM(ml),0) FROM water WHERE created_at>=?",arrayOf(dayStart().toString())).use { if(it.moveToFirst())it.getInt(0) else 0 }
 fun saveMeasurement(kind:String,value:Float) { writableDatabase.insert("measurements",null,ContentValues().apply { put("kind",kind);put("value",value);put("created_at",System.currentTimeMillis()) }) }
 fun setting(k:String,d:String):String=readableDatabase.rawQuery("SELECT value FROM settings WHERE key=?",arrayOf(k)).use { if(it.moveToFirst())it.getString(0) else d }
 fun setSetting(k:String,v:String) { writableDatabase.insertWithOnConflict("settings",null,ContentValues().apply { put("key",k);put("value",v) },SQLiteDatabase.CONFLICT_REPLACE) }
 private fun scalar(sql:String,args:Array<String>?=null):Int=readableDatabase.rawQuery(sql,args).use { if(it.moveToFirst())it.getInt(0) else 0 }
 private fun dayStart():Long { val c=java.util.Calendar.getInstance();c.set(java.util.Calendar.HOUR_OF_DAY,0);c.set(java.util.Calendar.MINUTE,0);c.set(java.util.Calendar.SECOND,0);c.set(java.util.Calendar.MILLISECOND,0);return c.timeInMillis }
}

class MainActivity:ComponentActivity() {
 private lateinit var db:FitnessDb
 private val permission=registerForActivityResult(ActivityResultContracts.RequestPermission()) {}
 override fun onCreate(savedInstanceState:Bundle?) {
  super.onCreate(savedInstanceState)
  db=FitnessDb(this)
  WorkoutReminders.schedule(this)
  if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
  setContent { DeronApp(db) }
 }
}

@Composable fun DeronApp(db:FitnessDb) {
 var tab by remember { mutableStateOf("Home") }
 var refresh by remember { mutableIntStateOf(0) }
 var name by remember { mutableStateOf(db.setting("name","Athlete")) }
 var goal by remember { mutableStateOf(db.setting("goal","Build muscle")) }
 var activeExercise by remember { mutableStateOf<Exercise?>(null) }
 var elapsed by remember { mutableIntStateOf(0) }
 var running by remember { mutableStateOf(false) }
 LaunchedEffect(running) { while(running) { delay(1000); elapsed++ } }
 MaterialTheme(colorScheme=darkColorScheme(primary=Lime,background=Ink,surface=Panel,onPrimary=Ink,onBackground=Color.White,onSurface=Color.White)) {
  Scaffold(containerColor=Ink,bottomBar={
   NavigationBar(containerColor=Panel) {
    listOf("Home","Plan","Exercises","Nutrition","Progress","Profile").forEach { t ->
     NavigationBarItem(selected=tab==t,onClick={tab=t},icon={Text(when(t){"Home"->"⌂";"Plan"->"▣";"Exercises"->"◉";"Nutrition"->"◈";"Progress"->"▥";else->"●"},fontSize=18.sp)},label={Text(t,fontSize=9.sp)},colors=NavigationBarItemDefaults.colors(selectedIconColor=Lime,selectedTextColor=Lime,indicatorColor=Color(0xFF29351E),unselectedTextColor=Muted))
    }
   }
  }) { p ->
   Column(Modifier.fillMaxSize().padding(p).padding(horizontal=16.dp)) {
    if(activeExercise!=null) {
     SessionScreen(activeExercise!!,elapsed,running,{running=!running},{running=false;elapsed=0},{sets,reps,load -> db.saveWorkout(activeExercise!!.name,(elapsed/60).coerceAtLeast(1),sets,reps,load);activeExercise=null;running=false;elapsed=0;refresh++})
    } else when(tab) {
     "Home"->HomeScreen(name,goal,db,refresh,{tab="Plan"},{tab="Exercises"})
     "Plan"->PlanScreen({activeExercise=it;elapsed=0;running=false})
     "Exercises"->ExerciseScreen({activeExercise=it;elapsed=0;running=false})
     "Nutrition"->NutritionScreen(db,refresh,{refresh++})
     "Progress"->ProgressScreen(db,refresh,{refresh++})
     else->ProfileScreen(name,{name=it;db.setSetting("name",it)},goal,{goal=it;db.setSetting("goal",it)},db)
    }
   }
  }
 }
}

@Composable fun Header(k:String,t:String,sub:String="") {
 Spacer(Modifier.height(18.dp));Text(k.uppercase(),color=Lime,fontSize=10.sp,fontWeight=FontWeight.Bold,letterSpacing=2.sp)
 Text(t,color=Color.White,fontSize=27.sp,fontWeight=FontWeight.ExtraBold)
 if(sub.isNotBlank()) Text(sub,color=Muted,fontSize=12.sp)
 Spacer(Modifier.height(14.dp))
}
@Composable fun PanelCard(content:@Composable ColumnScope.()->Unit) {
 Card(colors=CardDefaults.cardColors(containerColor=Panel),shape=RoundedCornerShape(22.dp),modifier=Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp),content=content) }
}
@Composable fun Stat(label:String,value:String,modifier:Modifier=Modifier) {
 PanelCard { Text(label.uppercase(),color=Muted,fontSize=9.sp,fontWeight=FontWeight.Bold);Text(value,color=Lime,fontSize=25.sp,fontWeight=FontWeight.ExtraBold) }
}
@Composable fun ActionButton(text:String,onClick:()->Unit,modifier:Modifier=Modifier) {
 Button(onClick=onClick,modifier=modifier.fillMaxWidth(),shape=RoundedCornerShape(14.dp),colors=ButtonDefaults.buttonColors(containerColor=Lime,contentColor=Ink)) { Text(text,fontWeight=FontWeight.ExtraBold) }
}

@Composable fun HomeScreen(name:String,goal:String,db:FitnessDb,refresh:Int,plan:()->Unit,library:()->Unit) {
 Header("DERON • YOUR FITNESS SYSTEM","Let's get stronger, $name","Your goal: $goal")
 PanelCard {
  Text("TODAY'S TRAINING",color=Lime,fontSize=10.sp,fontWeight=FontWeight.Bold)
  Text("Full Body Foundation",fontSize=22.sp,fontWeight=FontWeight.ExtraBold)
  Text("20–30 min • Beginner friendly • Home or gym",color=Muted,fontSize=12.sp)
  Spacer(Modifier.height(14.dp));ActionButton("VIEW TODAY'S PLAN",plan)
 }
 Spacer(Modifier.height(12.dp))
 Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
  Box(Modifier.weight(1f)){Stat("Workouts",db.count().toString())}
  Box(Modifier.weight(1f)){Stat("This week",db.weekCount().toString())}
  Box(Modifier.weight(1f)){Stat("Minutes",db.minutes().toString())}
 }
 Header("QUICK ACCESS","Your training tools")
 PanelCard {
  Text("Exercise library",fontWeight=FontWeight.Bold,fontSize=17.sp);Text("Browse movements by muscle group and level.",color=Muted,fontSize=12.sp)
  Spacer(Modifier.height(10.dp));ActionButton("EXPLORE EXERCISES",library)
 }
 Spacer(Modifier.height(12.dp))
 PanelCard {
  Text("DAILY COACH NOTE",color=Lime,fontWeight=FontWeight.Bold,fontSize=10.sp)
  Text("Warm up before training. Use a controlled range of motion. Rest when needed and build your workload gradually.",fontSize=14.sp)
 }
}

@Composable fun PlanScreen(start:(Exercise)->Unit) {
 Header("YOUR PROGRAM","Weekly workout plan","A balanced starter plan. Adjust the difficulty to your current ability.")
 val days=listOf("MONDAY • FULL BODY" to listOf(0,3,7,10),"TUESDAY • ACTIVE RECOVERY" to listOf(13,14),"WEDNESDAY • UPPER BODY" to listOf(0,1,2,11),"THURSDAY • REST" to emptyList(),"FRIDAY • LOWER BODY" to listOf(3,4,5,6),"SATURDAY • CORE & CARDIO" to listOf(7,8,9,13),"SUNDAY • REST" to emptyList())
 LazyColumn(verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(bottom=18.dp)) {
  items(days) { day ->
   PanelCard {
    Text(day.first,color=Lime,fontSize=10.sp,fontWeight=FontWeight.Bold)
    if(day.second.isEmpty()) Text("Recovery, mobility and gentle walking.",color=Muted)
    else day.second.forEach { idx -> val e=exercises[idx];Row(verticalAlignment=Alignment.CenterVertically){Text(e.icon,fontSize=22.sp);Spacer(Modifier.width(8.dp));Column(Modifier.weight(1f)){Text(e.name,fontWeight=FontWeight.SemiBold);Text("${e.sets} sets • ${e.reps}",color=Muted,fontSize=11.sp)};TextButton(onClick={start(e)}){Text("START",color=Lime)}} }
   }
  }
 }
}

@Composable fun ExerciseScreen(start:(Exercise)->Unit) {
 val context=LocalContext.current
 val catalog=remember(context){loadRepDbExercises(context)}
 val extended=remember(context){loadExtendedExercises(context)}
 val library=remember(catalog,extended){(catalog+extended+exercises).distinctBy{it.name.lowercase()}}
 var query by remember { mutableStateOf("") }
 var muscle by remember { mutableStateOf("All") }
 val groups=listOf("All","Chest","Legs","Core","Back","Shoulders","Arms","Glutes","Cardio")
 val filtered=library.filter { (it.name+" "+it.muscle+" "+it.equipment).contains(query,true) && (muscle=="All" || it.muscle.contains(muscle,true)) }
 Header("MOVE WITH PURPOSE","Exercise library","${library.size} exercises • ${catalog.size} illustrated • ${filtered.size} results")
 OutlinedTextField(value=query,onValueChange={query=it},modifier=Modifier.fillMaxWidth(),singleLine=true,label={Text("Search exercise or equipment")},shape=RoundedCornerShape(14.dp))
 Spacer(Modifier.height(8.dp))
 Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) { groups.take(5).forEach { g->FilterChip(selected=muscle==g,onClick={muscle=g},label={Text(g,fontSize=10.sp)}) } }
 Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) { groups.drop(5).forEach { g->FilterChip(selected=muscle==g,onClick={muscle=g},label={Text(g,fontSize=10.sp)}) } }
 if(catalog.isEmpty() && extended.isEmpty()) Text("Exercise catalog could not load. Showing built-in exercises.",color=Muted,fontSize=11.sp)
 LazyColumn(verticalArrangement=Arrangement.spacedBy(9.dp),contentPadding=PaddingValues(top=10.dp,bottom=18.dp)) {
  items(filtered) { e ->
   PanelCard {
    Row(verticalAlignment=Alignment.CenterVertically) {
     if(!e.imageUrl.isNullOrBlank()) AsyncImage(model=e.imageUrl,contentDescription=e.name,modifier=Modifier.size(76.dp).background(Color(0xFF263322),RoundedCornerShape(12.dp)),contentScale=ContentScale.Crop)
     else Box(Modifier.size(76.dp).background(Color(0xFF263322),RoundedCornerShape(12.dp)),contentAlignment=Alignment.Center){Text(e.icon,fontSize=27.sp)}
     Spacer(Modifier.width(10.dp));Column(Modifier.weight(1f)){Text(e.name,fontWeight=FontWeight.Bold,fontSize=15.sp);Text(e.muscle+" • "+e.equipment,color=Muted,fontSize=11.sp);Text("${e.level} • ${e.sets} sets • ${e.reps}",color=Lime,fontSize=10.sp)}
    }
    Spacer(Modifier.height(8.dp));Text(e.tip,color=Muted,fontSize=12.sp,maxLines=3)
    TextButton(onClick={start(e)}){Text("VIEW & START  →",color=Lime,fontWeight=FontWeight.Bold)}
   }
  }
 }
}

@Composable fun SessionScreen(e:Exercise,elapsed:Int,running:Boolean,toggle:()->Unit,reset:()->Unit,finish:(Int,Int,Float)->Unit) {
 var showPeak by remember(e.name) { mutableStateOf(false) }
 var setInput by remember(e.name) { mutableStateOf(e.sets.toString()) }
 var repInput by remember(e.name) { mutableStateOf(e.reps.substringBefore("–").filter{it.isDigit()}.ifBlank{"12"}) }
 var loadInput by remember(e.name) { mutableStateOf("0") }
 LaunchedEffect(e.imageStartUrl,e.imagePeakUrl) {
  if(!e.imageStartUrl.isNullOrBlank() && !e.imagePeakUrl.isNullOrBlank()) {
   while(true) { delay(950); showPeak=!showPeak }
  }
 }
 Header("DERON FOCUS SESSION","Stay controlled","One movement at a time. Quality before speed.")
 PanelCard {
  if(!e.imageStartUrl.isNullOrBlank() && !e.imagePeakUrl.isNullOrBlank()) {
   Crossfade(targetState=showPeak,animationSpec=tween(500),label="exercise-pose") { peak ->
    AsyncImage(model=if(peak)e.imagePeakUrl else e.imageStartUrl,contentDescription=e.name,modifier=Modifier.fillMaxWidth().height(190.dp).background(Color(0xFF263322),RoundedCornerShape(16.dp)),contentScale=ContentScale.Fit)
   }
  } else if(!e.imageUrl.isNullOrBlank()) AsyncImage(model=e.imageUrl,contentDescription=e.name,modifier=Modifier.fillMaxWidth().height(190.dp).background(Color(0xFF263322),RoundedCornerShape(16.dp)),contentScale=ContentScale.Fit)
  else Text(e.icon,fontSize=42.sp)
  Text(e.name,fontSize=24.sp,fontWeight=FontWeight.ExtraBold)
  Text(e.muscle+" • "+e.equipment,color=Lime,fontWeight=FontWeight.Bold)
  Text("${e.sets} sets • ${e.reps}",color=Muted)
  Spacer(Modifier.height(12.dp));Text(e.tip,fontSize=13.sp)
  e.instructions.take(6).forEachIndexed { index,step -> Text("${index+1}. $step",fontSize=12.sp,color=Muted,modifier=Modifier.padding(top=6.dp)) }
  Spacer(Modifier.height(14.dp))
  Text("LOG YOUR SETS",color=Lime,fontWeight=FontWeight.Bold,fontSize=10.sp)
  Row(horizontalArrangement=Arrangement.spacedBy(7.dp)) {
   OutlinedTextField(value=setInput,onValueChange={setInput=it.filter{ch->ch.isDigit()}.take(2)},modifier=Modifier.weight(1f),label={Text("Sets")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
   OutlinedTextField(value=repInput,onValueChange={repInput=it.filter{ch->ch.isDigit()}.take(3)},modifier=Modifier.weight(1f),label={Text("Reps/sec")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
   OutlinedTextField(value=loadInput,onValueChange={loadInput=it.filter{ch->ch.isDigit()||ch=='.'}.take(6)},modifier=Modifier.weight(1f),label={Text("Load kg")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal))
  }
  Spacer(Modifier.height(18.dp));Text(String.format(Locale.getDefault(),"%02d:%02d",elapsed/60,elapsed%60),fontSize=48.sp,fontWeight=FontWeight.ExtraBold,color=Lime)
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
   Button(onClick=toggle,modifier=Modifier.weight(1f)){Text(if(running)"PAUSE" else "START TIMER")}
   OutlinedButton(onClick=reset){Text("RESET")}
  }
  Spacer(Modifier.height(8.dp));ActionButton("SAVE WORKOUT",{finish(setInput.toIntOrNull()?.coerceIn(1,20)?:1,repInput.toIntOrNull()?.coerceIn(0,500)?:0,loadInput.toFloatOrNull()?.coerceIn(0f,500f)?:0f)})
 }
 Spacer(Modifier.height(12.dp));Text("Stop if you feel pain, dizziness or unusual shortness of breath. Rest between sets.",color=Muted,fontSize=12.sp)
}

@Composable fun NutritionScreen(db:FitnessDb,refresh:Int,changed:()->Unit) {
 var meal by remember { mutableStateOf("") };var calories by remember { mutableStateOf("") };var protein by remember { mutableStateOf("") };var carbs by remember { mutableStateOf("") };var fat by remember { mutableStateOf("") }
 val meals=remember(refresh){db.todayMeals()};val cal=meals.sumOf{it.calories};val pro=meals.sumOf{it.protein}
 Header("FUEL YOUR BODY","Nutrition tracker","Record meals and track your daily intake")
 Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){Box(Modifier.weight(1f)){Stat("Calories",cal.toString())};Box(Modifier.weight(1f)){Stat("Protein",pro.toString()+" g")}}
 Spacer(Modifier.height(12.dp))
 PanelCard {
  Text("ADD A MEAL",color=Lime,fontWeight=FontWeight.Bold,fontSize=10.sp)
  OutlinedTextField(value=meal,onValueChange={meal=it},modifier=Modifier.fillMaxWidth(),label={Text("Meal name")},singleLine=true)
  Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){NutrientField("Calories",calories,{calories=it},Modifier.weight(1f));NutrientField("Protein g",protein,{protein=it},Modifier.weight(1f))}
  Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){NutrientField("Carbs g",carbs,{carbs=it},Modifier.weight(1f));NutrientField("Fat g",fat,{fat=it},Modifier.weight(1f))}
  Spacer(Modifier.height(8.dp));ActionButton("SAVE MEAL",{if(meal.isNotBlank()){db.addMeal(Meal(meal,calories.toIntOrNull()?:0,protein.toIntOrNull()?:0,carbs.toIntOrNull()?:0,fat.toIntOrNull()?:0));meal="";calories="";protein="";carbs="";fat="";changed()}})
 }
 Spacer(Modifier.height(12.dp))
 PanelCard {
  Text("WATER INTAKE",color=Lime,fontWeight=FontWeight.Bold,fontSize=10.sp);Text("${db.todayWater()} ml today",fontSize=22.sp,fontWeight=FontWeight.Bold)
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){Button(onClick={db.addWater(250);changed()}){Text("+250 ml")};Button(onClick={db.addWater(500);changed()}){Text("+500 ml")}}
 }
 Header("TODAY'S FOOD","Meal history")
 if(meals.isEmpty()) Text("No meals recorded today. Add your first meal above.",color=Muted)
 meals.forEach { PanelCard { Text(it.name,fontWeight=FontWeight.Bold);Text("${it.calories} kcal • P ${it.protein}g • C ${it.carbs}g • F ${it.fat}g",color=Muted,fontSize=12.sp) } }
}
@Composable fun NutrientField(label:String,value:String,onChange:(String)->Unit,modifier:Modifier=Modifier) {
 OutlinedTextField(value=value,onValueChange=onChange,modifier=modifier,label={Text(label,fontSize=10.sp)},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
}

@Composable fun ProgressScreen(db:FitnessDb,refresh:Int,changed:()->Unit) {
 var bodyWeight by remember { mutableStateOf(db.latestWeight()) };var waist by remember { mutableStateOf("") }
 Header("MEASURE WHAT MATTERS","Your progress","Your saved records stay on this device")
 Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){Box(Modifier.weight(1f)){Stat("Workouts",db.count().toString())};Box(Modifier.weight(1f)){Stat("Training time",db.minutes().toString()+" min")}}
 Spacer(Modifier.height(12.dp))
 PanelCard {
  val completed=db.weekCount()
  Text("WEEKLY WORKOUT TARGET",color=Lime,fontWeight=FontWeight.Bold,fontSize=10.sp)
  Text("${completed.coerceAtMost(5)} / 5 sessions",fontSize=22.sp,fontWeight=FontWeight.ExtraBold)
  Box(Modifier.fillMaxWidth().height(9.dp).background(Line,RoundedCornerShape(10.dp))) {
   Box(Modifier.fillMaxWidth(FitnessMath.weeklyGoalProgress(completed)).fillMaxHeight().background(Lime,RoundedCornerShape(10.dp)))
  }
  Text("A steady routine matters more than rushing. Take recovery days.",color=Muted,fontSize=11.sp,modifier=Modifier.padding(top=8.dp))
 }
 Spacer(Modifier.height(12.dp))
 PanelCard {
  Text("BODY WEIGHT",color=Lime,fontWeight=FontWeight.Bold,fontSize=10.sp)
  OutlinedTextField(value=bodyWeight,onValueChange={bodyWeight=it},modifier=Modifier.fillMaxWidth(),label={Text("Weight in kg")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal))
  Spacer(Modifier.height(8.dp));ActionButton("SAVE WEIGHT",{bodyWeight.toFloatOrNull()?.takeIf{it in 20f..500f}?.let{db.saveWeight(it);changed()}})
 }
 Spacer(Modifier.height(10.dp))
 PanelCard {
  Text("BODY MEASUREMENTS",color=Lime,fontWeight=FontWeight.Bold,fontSize=10.sp)
  OutlinedTextField(value=waist,onValueChange={waist=it},modifier=Modifier.fillMaxWidth(),label={Text("Waist measurement in cm")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal))
  Spacer(Modifier.height(8.dp));ActionButton("SAVE WAIST",{waist.toFloatOrNull()?.takeIf{it in 20f..250f}?.let{db.saveMeasurement("Waist",it);waist="";changed()}})
 }
 Header("RECENT RECORDS","Weight history")
 remember(refresh){db.weightHistory()}.forEach { rec -> Text("${SimpleDateFormat("dd MMM yyyy",Locale.getDefault()).format(Date(rec.first))}     ${rec.second} kg",color=Color.White,modifier=Modifier.padding(vertical=6.dp)) }
 Header("TRAINING LOG","Recent workouts","Your last 30 saved sessions")
 val history=remember(refresh){db.recentWorkouts()}
 if(history.isEmpty()) Text("No workouts saved yet. Complete a session to build your history.",color=Muted,fontSize=12.sp)
 history.forEach { record ->
  PanelCard {
   Text(record.title,fontWeight=FontWeight.Bold)
   Text("${SimpleDateFormat("dd MMM yyyy • HH:mm",Locale.getDefault()).format(Date(record.doneAt))}  •  ${record.minutes} min",color=Muted,fontSize=11.sp)
   Text("${record.sets} sets × ${record.reps} reps • ${record.weightKg} kg",color=Lime,fontSize=11.sp)
  }
 }
}

@Composable fun ProfileScreen(name:String,onName:(String)->Unit,goal:String,onGoal:(String)->Unit,db:FitnessDb) {
 val context=LocalContext.current
 Header("YOUR DERON PROFILE","Athlete settings","Personalise your training experience")
 PanelCard {
  Text("DISPLAY NAME",color=Lime,fontWeight=FontWeight.Bold,fontSize=10.sp)
  OutlinedTextField(value=name,onValueChange=onName,modifier=Modifier.fillMaxWidth(),singleLine=true,label={Text("Your name")})
  Spacer(Modifier.height(12.dp));Text("PRIMARY GOAL",color=Lime,fontWeight=FontWeight.Bold,fontSize=10.sp)
  listOf("Build muscle","Lose body fat","Get stronger","Improve fitness","Stay active").forEach { g->Row(verticalAlignment=Alignment.CenterVertically){RadioButton(selected=goal==g,onClick={onGoal(g)});Text(g)} }
 }
 Spacer(Modifier.height(12.dp))
 PanelCard {
  Text("DAILY REMINDER",color=Lime,fontWeight=FontWeight.Bold,fontSize=10.sp)
  Text("06:00 AM every day",fontSize=18.sp,fontWeight=FontWeight.Bold)
  Text("Allow notifications in Android settings so your reminder can appear.",color=Muted,fontSize=12.sp)
 }
 Spacer(Modifier.height(12.dp))
 PanelCard {
  Text("PRIVACY & STORAGE",color=Lime,fontWeight=FontWeight.Bold,fontSize=10.sp)
  Text("Your profile, workout records, meals and progress are stored locally on this phone. No account or cloud service is required.",fontSize=12.sp,color=Muted)
  Text("DERON FITNESS • Version 2.0",color=Muted,modifier=Modifier.padding(top=12.dp))
  TextButton(onClick={context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://repdb.co")))}) { Text("Exercise data by RepDB (repdb.co)",color=Lime,fontSize=11.sp) }
 }
}
