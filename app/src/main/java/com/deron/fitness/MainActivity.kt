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
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Ink=Color(0xFF090D0B)
private val Panel=Color(0xFF151C18)
private val Lime=Color(0xFFB8F34A)
private val Muted=Color(0xFF9AA69D)
private val Line=Color(0xFF29332D)

data class Meal(val name:String,val calories:Int,val protein:Int,val carbs:Int,val fat:Int)
data class WorkoutSet(val exerciseName:String,val setNumber:Int,val reps:Int,val weightKg:Float)
data class WorkoutRecord(val id:Long,val title:String,val minutes:Int,val exerciseCount:Int,val date:Long,val totalSets:Int,val volumeKgReps:Double)

class FitnessDb(context:Context):SQLiteOpenHelper(context,"deron_fitness.db",null,4) {
 override fun onCreate(db:SQLiteDatabase) {
  db.execSQL("CREATE TABLE workouts(id INTEGER PRIMARY KEY AUTOINCREMENT,title TEXT NOT NULL,minutes INTEGER NOT NULL,exercise_count INTEGER NOT NULL DEFAULT 1,done_at INTEGER NOT NULL)")
  db.execSQL("CREATE TABLE workout_sets(id INTEGER PRIMARY KEY AUTOINCREMENT,workout_id INTEGER NOT NULL,exercise_name TEXT NOT NULL,set_number INTEGER NOT NULL,reps INTEGER NOT NULL,weight_kg REAL NOT NULL,logged_at INTEGER NOT NULL)")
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
  if(oldVersion<3) db.execSQL("ALTER TABLE workouts ADD COLUMN exercise_count INTEGER NOT NULL DEFAULT 1")
  if(oldVersion<4) db.execSQL("CREATE TABLE IF NOT EXISTS workout_sets(id INTEGER PRIMARY KEY AUTOINCREMENT,workout_id INTEGER NOT NULL,exercise_name TEXT NOT NULL,set_number INTEGER NOT NULL,reps INTEGER NOT NULL,weight_kg REAL NOT NULL,logged_at INTEGER NOT NULL)")
 }
 fun saveWorkout(title:String,minutes:Int,exerciseCount:Int,sets:List<WorkoutSet>) {
  val db=writableDatabase
  db.beginTransaction()
  try {
   val workoutId=db.insert("workouts",null,ContentValues().apply { put("title",title.take(220));put("minutes",minutes.coerceAtLeast(1));put("exercise_count",exerciseCount.coerceAtLeast(1));put("done_at",System.currentTimeMillis()) })
   sets.forEach { set -> db.insert("workout_sets",null,ContentValues().apply { put("workout_id",workoutId);put("exercise_name",set.exerciseName.take(180));put("set_number",set.setNumber.coerceIn(1,20));put("reps",set.reps.coerceIn(0,500));put("weight_kg",set.weightKg.coerceIn(0f,500f));put("logged_at",System.currentTimeMillis()) }) }
   db.setTransactionSuccessful()
  } finally { db.endTransaction() }
 }
 fun count():Int=scalar("SELECT COUNT(*) FROM workouts")
 fun minutes():Int=scalar("SELECT COALESCE(SUM(minutes),0) FROM workouts")
 fun weekCount():Int=scalar("SELECT COUNT(*) FROM workouts WHERE done_at>=?",arrayOf((System.currentTimeMillis()-7L*86400000L).toString()))
 fun workoutHistory():List<WorkoutRecord> = readableDatabase.rawQuery("SELECT w.id,w.title,w.minutes,w.exercise_count,w.done_at,(SELECT COUNT(*) FROM workout_sets s WHERE s.workout_id=w.id),(SELECT COALESCE(SUM(s.reps*s.weight_kg),0) FROM workout_sets s WHERE s.workout_id=w.id) FROM workouts w ORDER BY w.done_at DESC LIMIT 50",null).use { c->buildList { while(c.moveToNext()) add(WorkoutRecord(c.getLong(0),c.getString(1),c.getInt(2),c.getInt(3),c.getLong(4),c.getInt(5),c.getDouble(6))) } }
 fun saveWeight(v:Float) { writableDatabase.insert("weights",null,ContentValues().apply { put("kg",v);put("recorded_at",System.currentTimeMillis()) }) }
 fun latestWeight():String=readableDatabase.rawQuery("SELECT kg FROM weights ORDER BY recorded_at DESC LIMIT 1",null).use { if(it.moveToFirst()) it.getFloat(0).toString() else "" }
 fun weightHistory():List<Pair<Long,Float>> = readableDatabase.rawQuery("SELECT recorded_at,kg FROM weights ORDER BY recorded_at DESC LIMIT 12",null).use { c->buildList { while(c.moveToNext()) add(c.getLong(0) to c.getFloat(1)) } }
 fun saveMeasurement(kind:String,value:Float) { writableDatabase.insert("measurements",null,ContentValues().apply { put("kind",kind);put("value",value);put("created_at",System.currentTimeMillis()) }) }
 fun measurementHistory(kind:String):List<Pair<Long,Float>> = readableDatabase.rawQuery("SELECT created_at,value FROM measurements WHERE kind=? ORDER BY created_at DESC LIMIT 12",arrayOf(kind)).use { c->buildList { while(c.moveToNext()) add(c.getLong(0) to c.getFloat(1)) } }
 fun addMeal(m:Meal) { writableDatabase.insert("meals",null,ContentValues().apply { put("name",m.name);put("calories",m.calories);put("protein",m.protein);put("carbs",m.carbs);put("fat",m.fat);put("created_at",System.currentTimeMillis()) }) }
 fun todayMeals():List<Meal> = readableDatabase.rawQuery("SELECT name,calories,protein,carbs,fat FROM meals WHERE created_at>=? ORDER BY created_at DESC",arrayOf(dayStart().toString())).use { c->buildList { while(c.moveToNext()) add(Meal(c.getString(0),c.getInt(1),c.getInt(2),c.getInt(3),c.getInt(4))) } }
 fun addWater(ml:Int) { writableDatabase.insert("water",null,ContentValues().apply { put("ml",ml);put("created_at",System.currentTimeMillis()) }) }
 fun todayWater():Int=readableDatabase.rawQuery("SELECT COALESCE(SUM(ml),0) FROM water WHERE created_at>=?",arrayOf(dayStart().toString())).use { if(it.moveToFirst())it.getInt(0) else 0 }
 fun setting(k:String,d:String):String=readableDatabase.rawQuery("SELECT value FROM settings WHERE key=?",arrayOf(k)).use { if(it.moveToFirst())it.getString(0) else d }
 fun setSetting(k:String,v:String) { writableDatabase.insertWithOnConflict("settings",null,ContentValues().apply { put("key",k);put("value",v) },SQLiteDatabase.CONFLICT_REPLACE) }
 private fun scalar(sql:String,args:Array<String>?=null):Int=readableDatabase.rawQuery(sql,args).use { if(it.moveToFirst())it.getInt(0) else 0 }
 private fun dayStart():Long { val c=java.util.Calendar.getInstance();c.set(java.util.Calendar.HOUR_OF_DAY,0);c.set(java.util.Calendar.MINUTE,0);c.set(java.util.Calendar.SECOND,0);c.set(java.util.Calendar.MILLISECOND,0);return c.timeInMillis }
}

class MainActivity:ComponentActivity() {
 private lateinit var db:FitnessDb
 private val permission=registerForActivityResult(ActivityResultContracts.RequestPermission()) {}
 override fun onCreate(savedInstanceState:Bundle?) {
  super.onCreate(savedInstanceState);db=FitnessDb(this);WorkoutReminders.schedule(this)
  if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
  setContent { DeronApp(db) }
 }
}

@Composable fun DeronApp(db:FitnessDb) {
 val context=LocalContext.current
  val libraryState = remember { mutableStateOf(emptyList<Exercise>()) }
  LaunchedEffect(context) {
   val loaded = withContext(Dispatchers.IO) {
    runCatching { ExerciseLibrary.load(context) }.getOrDefault(emptyList())
   }
   libraryState.value = loaded
  }
  val library by libraryState
 var tab by remember{mutableStateOf("Home")}
 var selected by remember{mutableStateOf<Exercise?>(null)}
 var name by remember{mutableStateOf(db.setting("name","Athlete"))}
 var goal by remember{mutableStateOf(db.setting("goal","Build muscle"))}
 var planIds by remember{mutableStateOf(db.setting("plan","").split("|").filter{it.isNotBlank()})}
 val plan=remember(planIds,library){planIds.mapNotNull{id->library.firstOrNull{it.id==id}}}
 var activeSession by remember{mutableStateOf(false)}
 var sessionPlan by remember{mutableStateOf<List<Exercise>>(emptyList())}
 var elapsed by remember{mutableIntStateOf(0)}
 var running by remember{mutableStateOf(false)}
 var currentIndex by remember{mutableIntStateOf(0)}
 var completedSets by remember{mutableIntStateOf(0)}
 var pendingSets by remember{mutableStateOf<List<WorkoutSet>>(emptyList())}
 var restRemaining by remember{mutableIntStateOf(0)}
 var refresh by remember{mutableIntStateOf(0)}
 LaunchedEffect(running){while(running){delay(1000);elapsed++}}
 LaunchedEffect(restRemaining){if(restRemaining>0){delay(1000);restRemaining--}}
 fun updatePlan(ids:List<String>){planIds=ids.distinct();db.setSetting("plan",planIds.joinToString("|"))}
 fun beginSession(items:List<Exercise>){if(items.isNotEmpty()){sessionPlan=items;activeSession=true;elapsed=0;running=true;currentIndex=0;completedSets=0;pendingSets=emptyList();restRemaining=0;selected=null}}
 fun finishSession(){
  if(sessionPlan.isNotEmpty()){
   val title=if(sessionPlan.size==1) sessionPlan.first().name else sessionPlan.take(3).joinToString(" + "){it.name}+(if(sessionPlan.size>3) " + "+(sessionPlan.size-3)+" more" else "")
   db.saveWorkout(title,elapsedMinutes(elapsed),sessionPlan.size,pendingSets);refresh++
  }
  running=false;activeSession=false;restRemaining=0
 }
 DisposableEffect(activeSession){windowKeepScreenOn(context,activeSession);onDispose{if(!activeSession)windowKeepScreenOn(context,false)}}
 MaterialTheme(colorScheme=darkColorScheme(primary=Lime,background=Ink,surface=Panel,onPrimary=Ink,onBackground=Color.White,onSurface=Color.White)){
  Scaffold(containerColor=Ink,bottomBar={
   if(!activeSession&&selected==null) NavigationBar(containerColor=Panel){
    listOf("Home","Exercises","Plan","Nutrition","Progress","Profile").forEach{t->
     NavigationBarItem(selected=tab==t,onClick={tab=t},icon={Text(when(t){"Home"->"⌂";"Exercises"->"◉";"Plan"->"▣";"Nutrition"->"◈";"Progress"->"▥";else->"●"},fontSize=18.sp)},label={Text(t,fontSize=9.sp)},colors=NavigationBarItemDefaults.colors(selectedIconColor=Lime,selectedTextColor=Lime,indicatorColor=Color(0xFF29351E),unselectedTextColor=Muted))
    }
   }
  }){p->
   Column(Modifier.fillMaxSize().padding(p)){
    when{
     activeSession->{
      val current=sessionPlan.getOrNull(currentIndex)
      if(current!=null) SessionScreen(current,currentIndex,sessionPlan.size,elapsed,running,completedSets,restRemaining,{running=!running},
       {reps,load->pendingSets=pendingSets+WorkoutSet(current.name,completedSets+1,reps,load);completedSets++;restRemaining=60;if(completedSets>=current.sets.coerceIn(1,8)&&currentIndex<sessionPlan.lastIndex){currentIndex++;completedSets=0}},
       {restRemaining=0},{if(currentIndex<sessionPlan.lastIndex){currentIndex++;completedSets=0;restRemaining=0}else finishSession()},{finishSession()})
      else finishSession()
     }
     selected!=null->ExerciseDetailScreen(selected!!,planIds.contains(selected!!.id),{selected=null},
      {val id=selected!!.id;updatePlan(if(planIds.contains(id))planIds.filterNot{it==id}else planIds+id)},{beginSession(listOf(selected!!))})
     else->when(tab){
      "Home"->HomeScreen(name,goal,db,library.size,plan.size,{tab="Plan"},{tab="Exercises"})
      "Exercises"->ExerciseLibraryScreen(library,planIds,{selected=it},{id->updatePlan(planIds+id)})
      "Plan"->PlanScreen(plan,{tab="Exercises"},{id->updatePlan(planIds.filterNot{it==id})},{beginSession(plan)})
      "Nutrition"->NutritionScreen(db,refresh){refresh++}
      "Progress"->ProgressScreen(db,refresh,{refresh++})
      else->ProfileScreen(name,{name=it;db.setSetting("name",it)},goal,{goal=it;db.setSetting("goal",it)})
     }
    }
   }
  }
 }
}

private fun windowKeepScreenOn(context:Context,keep:Boolean){
 val activity=context as? ComponentActivity?:return
 if(keep)activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
}

@Composable fun ExercisePose(exercise:Exercise,modifier:Modifier=Modifier){
 val context=LocalContext.current
 val imageLoader=remember(context){ImageLoader.Builder(context).components{add(GifDecoder.Factory())}.crossfade(true).build()}
 var showPeak by remember(exercise.id){mutableStateOf(false)}
 LaunchedEffect(exercise.imageStartUrl,exercise.imagePeakUrl){
  if(exercise.imageStartUrl.isNotBlank()&&exercise.imagePeakUrl.isNotBlank()){
   while(true){delay(1000);showPeak=!showPeak}
  }
 }
 when{
  exercise.imageStartUrl.isNotBlank()&&exercise.imagePeakUrl.isNotBlank()->Crossfade(targetState=showPeak,animationSpec=tween(450),label="exercise-pose"){peak->
   AsyncImage(model=if(peak)exercise.imagePeakUrl else exercise.imageStartUrl,contentDescription=exercise.name,modifier=modifier,contentScale=ContentScale.Fit,imageLoader=imageLoader)
  }
  exercise.imageUrl.isNotBlank()->AsyncImage(model=exercise.imageUrl,contentDescription=exercise.name,modifier=modifier,contentScale=ContentScale.Fit,imageLoader=imageLoader)
  else->Box(modifier.background(Color(0xFF243127),RoundedCornerShape(12.dp)),contentAlignment=Alignment.Center){Text("✦",color=Lime,fontSize=20.sp)}
 }
}

@Composable fun Header(k:String,t:String,sub:String=""){
 Spacer(Modifier.height(18.dp));Text(k.uppercase(),color=Lime,fontSize=10.sp,fontWeight=FontWeight.Bold,letterSpacing=2.sp)
 Text(t,color=Color.White,fontSize=27.sp,fontWeight=FontWeight.ExtraBold)
 if(sub.isNotBlank())Text(sub,color=Muted,fontSize=12.sp)
 Spacer(Modifier.height(14.dp))
}
@Composable fun PanelCard(content:@Composable ColumnScope.()->Unit){
 Card(colors=CardDefaults.cardColors(containerColor=Panel),shape=RoundedCornerShape(22.dp),modifier=Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp),content=content)}
}
@Composable fun Stat(label:String,value:String,modifier:Modifier=Modifier){
 Card(colors=CardDefaults.cardColors(containerColor=Panel),shape=RoundedCornerShape(18.dp),modifier=modifier){Column(Modifier.padding(12.dp)){Text(label.uppercase(),color=Muted,fontSize=9.sp,fontWeight=FontWeight.Bold);Text(value,color=Lime,fontSize=22.sp,fontWeight=FontWeight.ExtraBold)}}
}
@Composable fun ActionButton(text:String,onClick:()->Unit,modifier:Modifier=Modifier,enabled:Boolean=true){
 Button(onClick=onClick,enabled=enabled,modifier=modifier.fillMaxWidth(),shape=RoundedCornerShape(14.dp),colors=ButtonDefaults.buttonColors(containerColor=Lime,contentColor=Ink,disabledContainerColor=Line,disabledContentColor=Muted)){Text(text,fontWeight=FontWeight.ExtraBold)}
}

@Composable fun HomeScreen(name:String,goal:String,db:FitnessDb,exerciseCount:Int,planCount:Int,openPlan:()->Unit,openLibrary:()->Unit){
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=16.dp)){
  Header("DERON • BODYBUILDING COACH","Welcome, $name","Your goal: $goal")
  PanelCard{
   Text("YOUR TRAINING PLAN",color=Lime,fontSize=10.sp,fontWeight=FontWeight.Bold)
   Text(if(planCount==0)"Build your first workout" else "$planCount exercises ready",fontSize=22.sp,fontWeight=FontWeight.ExtraBold)
   Text("Choose exercises, build your routine and start a guided session.",color=Muted,fontSize=12.sp)
   Spacer(Modifier.height(12.dp));ActionButton(if(planCount==0)"BUILD MY WORKOUT" else "OPEN WORKOUT PLAN",openPlan)
   TextButton(onClick=openLibrary,modifier=Modifier.fillMaxWidth()){Text("Explore "+exerciseCount+" exercises",color=Lime)}
  }
  Spacer(Modifier.height(12.dp))
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){Stat("Workouts",db.count().toString(),Modifier.weight(1f));Stat("This week",db.weekCount().toString(),Modifier.weight(1f));Stat("Minutes",db.minutes().toString(),Modifier.weight(1f))}
  Spacer(Modifier.height(12.dp))
  PanelCard{Text("DAILY COACHING",color=Lime,fontSize=10.sp,fontWeight=FontWeight.Bold);Text("Warm up for 5–10 minutes. Use controlled reps, keep good form and increase difficulty gradually.",fontSize=14.sp);Text("Stop if you feel sharp pain, dizziness or unusual shortness of breath.",color=Muted,fontSize=12.sp,modifier=Modifier.padding(top=8.dp))}
  Spacer(Modifier.height(12.dp))
  PanelCard{Text("DAILY REMINDER",color=Lime,fontSize=10.sp,fontWeight=FontWeight.Bold);Text("06:00 AM",fontSize=23.sp,fontWeight=FontWeight.ExtraBold);Text("DERON will remind you to train each morning. Allow notifications in Android settings.",color=Muted,fontSize=12.sp)}
  Spacer(Modifier.height(100.dp))
 }
}

@Composable fun ExerciseLibraryScreen(library:List<Exercise>,planIds:List<String>,open:(Exercise)->Unit,add:(String)->Unit){
 var search by remember{mutableStateOf("")};var filter by remember{mutableStateOf("All")}
 val filters=listOf("All","Chest","Back","Shoulders","Arms","Legs","Waist","Cardio")
 val filtered=remember(library,search,filter){library.filter{e->
  (search.isBlank()||e.name.contains(search,true)||e.muscle.contains(search,true)||e.equipment.contains(search,true))&&
  (filter=="All"||e.muscle.contains(filter,true)||(filter=="Arms"&&(e.muscle.contains("arm",true)||e.muscle.contains("bicep",true)||e.muscle.contains("tricep",true))))
 }}
 Column(Modifier.fillMaxSize().padding(horizontal=16.dp)){
  Header("TRAIN SMART","Exercise library",library.size.toString()+" exercises to explore")
  OutlinedTextField(value=search,onValueChange={search=it},modifier=Modifier.fillMaxWidth(),singleLine=true,label={Text("Search exercises or equipment")})
  Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical=10.dp),horizontalArrangement=Arrangement.spacedBy(7.dp)){
   filters.forEach{f->FilterChip(selected=filter==f,onClick={filter=f},label={Text(f)},colors=FilterChipDefaults.filterChipColors(selectedContainerColor=Lime,selectedLabelColor=Ink))}
  }
  Text(filtered.size.toString()+" exercises",color=Muted,fontSize=11.sp,modifier=Modifier.padding(bottom=6.dp))
  LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=90.dp)){
   items(filtered,key={it.id}){e->ExerciseRow(e,planIds.contains(e.id),{open(e)},{add(e.id)})}
  }
 }
}
@Composable fun ExerciseRow(exercise:Exercise,inPlan:Boolean,onOpen:()->Unit,onAdd:()->Unit){
 Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Panel).clickable(onClick=onOpen).padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
  ExercisePose(exercise,Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF243127)))
  Column(Modifier.weight(1f)){Text(exercise.name,color=Color.White,fontWeight=FontWeight.Bold,fontSize=14.sp,maxLines=1);Text(exercise.muscle+" • "+exercise.equipment,color=Muted,fontSize=10.sp,maxLines=1)}
  TextButton(onClick=onAdd){Text(if(inPlan)"ADDED" else "+ ADD",color=if(inPlan)Lime else Color.White,fontSize=10.sp)}
 }
}

@Composable fun ExerciseDetailScreen(exercise:Exercise,inPlan:Boolean,onBack:()->Unit,onAdd:()->Unit,onStart:()->Unit){
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=16.dp)){
  Text("‹  BACK TO LIBRARY",color=Lime,fontWeight=FontWeight.Bold,modifier=Modifier.clickable(onClick=onBack).padding(vertical=16.dp))
  Text(exercise.name,color=Color.White,fontSize=27.sp,fontWeight=FontWeight.ExtraBold)
  Text(exercise.muscle+" • "+exercise.equipment,color=Muted,fontSize=12.sp,modifier=Modifier.padding(top=4.dp,bottom=12.dp))
  ExercisePose(exercise,Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(22.dp)))
  Spacer(Modifier.height(14.dp))
  PanelCard{Text("HOW TO PERFORM",color=Lime,fontWeight=FontWeight.Bold,fontSize=10.sp);Text(exercise.instructions,color=Color.White,fontSize=14.sp,lineHeight=21.sp,modifier=Modifier.padding(top=8.dp))}
  Spacer(Modifier.height(10.dp))
  PanelCard{Text("TRAINING GUIDANCE",color=Lime,fontWeight=FontWeight.Bold,fontSize=10.sp);Text("Start with a manageable load. Keep every repetition controlled. Rest between sets and stop if your form breaks down.",color=Color.White,fontSize=13.sp,modifier=Modifier.padding(top=8.dp))}
  Spacer(Modifier.height(12.dp));ActionButton(if(inPlan)"REMOVE FROM PLAN" else "ADD TO WORKOUT PLAN",onAdd)
  Spacer(Modifier.height(8.dp));ActionButton("START THIS EXERCISE",onStart)
  Text("Illustrations load from a pinned CDN. Internet is needed for images. Some movements animate between two licensed poses.",color=Muted,fontSize=10.sp,modifier=Modifier.padding(vertical=12.dp))
  Spacer(Modifier.height(80.dp))
 }
}

@Composable fun PlanScreen(plan:List<Exercise>,browse:()->Unit,remove:(String)->Unit,start:()->Unit){
 Column(Modifier.fillMaxSize().padding(horizontal=16.dp)){
  Header("BUILD YOUR ROUTINE","Workout builder","Choose the exercises you want to train")
  if(plan.isEmpty())PanelCard{Text("YOUR PLAN IS EMPTY",color=Lime,fontWeight=FontWeight.Bold);Text("Open the exercise library and add movements to your personal workout.",color=Muted,fontSize=12.sp,modifier=Modifier.padding(vertical=8.dp));ActionButton("BROWSE EXERCISES",browse)}
  else{
   Text(plan.size.toString()+" exercises • "+plan.sumOf{it.sets}+" total sets",color=Muted,fontSize=12.sp)
   LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(vertical=10.dp)){
    items(plan,key={it.id}){e->Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(Panel).padding(12.dp),verticalAlignment=Alignment.CenterVertically){
     Column(Modifier.weight(1f)){Text(e.name,fontWeight=FontWeight.Bold);Text(e.muscle+" • 3 sets • 8–12 reps",color=Muted,fontSize=11.sp)}
     TextButton(onClick={remove(e.id)}){Text("REMOVE",color=Color(0xFFFF8B80),fontSize=10.sp)}
    }}
   }
   ActionButton("START GUIDED WORKOUT",start);TextButton(onClick=browse,modifier=Modifier.fillMaxWidth()){Text("ADD MORE EXERCISES",color=Lime)}
  }
  Spacer(Modifier.height(90.dp))
 }
}

@Composable fun SessionScreen(exercise:Exercise,index:Int,total:Int,elapsed:Int,running:Boolean,doneSets:Int,rest:Int,onToggle:()->Unit,onSetDone:(Int,Float)->Unit,onSkipRest:()->Unit,onNext:()->Unit,onFinish:()->Unit){
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),horizontalAlignment=Alignment.CenterHorizontally){
  Text("DERON • FOCUS SESSION",color=Lime,fontSize=10.sp,fontWeight=FontWeight.Bold,letterSpacing=2.sp)
  Text("Exercise "+(index+1)+" of "+total,color=Muted,fontSize=12.sp,modifier=Modifier.padding(top=8.dp))
  Text(exercise.name,color=Color.White,fontSize=25.sp,fontWeight=FontWeight.ExtraBold,modifier=Modifier.padding(vertical=14.dp))
  ExercisePose(exercise,Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(18.dp)))
  Text(formatClock(elapsed),color=Lime,fontSize=44.sp,fontWeight=FontWeight.ExtraBold)
  Text(if(running)"SESSION RUNNING" else "SESSION PAUSED",color=Muted,fontSize=10.sp)
  Spacer(Modifier.height(18.dp))
  var repsInput by remember(exercise.id,index){mutableStateOf(exercise.reps.substringBefore("–").filter{it.isDigit()}.ifBlank{"10"})}
  var weightInput by remember(exercise.id,index){mutableStateOf("0")}
  PanelCard{
   Text("SETS",color=Lime,fontWeight=FontWeight.Bold,fontSize=10.sp)
   Text(doneSets.toString()+" / "+exercise.sets.coerceIn(1,8)+" completed",fontSize=22.sp,fontWeight=FontWeight.Bold)
   LinearProgressIndicator(progress={doneSets.toFloat()/exercise.sets.coerceIn(1,8).toFloat()},modifier=Modifier.fillMaxWidth().padding(top=8.dp),color=Lime,trackColor=Line)
   Text("Target: "+exercise.reps,color=Muted,fontSize=12.sp,modifier=Modifier.padding(top=8.dp))
   Row(horizontalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.padding(top=8.dp)){
    OutlinedTextField(value=repsInput,onValueChange={repsInput=it.filter{ch->ch.isDigit()}.take(3)},modifier=Modifier.weight(1f),label={Text("Reps / sec")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
    OutlinedTextField(value=weightInput,onValueChange={weightInput=it.filter{ch->ch.isDigit()||ch=='.'}.take(6)},modifier=Modifier.weight(1f),label={Text("Load kg")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal))
   }
  }
  if(rest>0){Spacer(Modifier.height(12.dp));PanelCard{Text("REST TIMER",color=Lime,fontWeight=FontWeight.Bold,fontSize=10.sp);Text(rest.toString()+"s remaining",fontSize=22.sp,fontWeight=FontWeight.Bold);TextButton(onClick=onSkipRest){Text("SKIP REST",color=Lime)}}}
  Spacer(Modifier.height(12.dp));ActionButton("MARK SET COMPLETE",{onSetDone(repsInput.toIntOrNull()?.coerceIn(0,500)?:0,weightInput.toFloatOrNull()?.coerceIn(0f,500f)?:0f)},enabled=rest==0)
  Spacer(Modifier.height(8.dp));OutlinedButton(onClick=onToggle,modifier=Modifier.fillMaxWidth()){Text(if(running)"PAUSE TIMER" else "RESUME TIMER")}
  Spacer(Modifier.height(8.dp));OutlinedButton(onClick=onNext,modifier=Modifier.fillMaxWidth()){Text(if(index<total-1)"NEXT EXERCISE" else "FINISH SESSION")}
  TextButton(onClick=onFinish){Text("END WORKOUT",color=Color(0xFFFF8B80))}
  Text("Focus mode keeps the screen awake. Android does not let a normal app block access to other apps.",color=Muted,fontSize=10.sp)
 }
}

@Composable fun NutritionScreen(db:FitnessDb,refresh:Int,changed:()->Unit){
 var meal by remember{mutableStateOf("")};var calories by remember{mutableStateOf("")};var protein by remember{mutableStateOf("")};var carbs by remember{mutableStateOf("")};var fat by remember{mutableStateOf("")}
 val meals=remember(refresh){db.todayMeals()};val totals=totalMacros(meals)
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=16.dp)){
  Header("FUEL YOUR BODY","Nutrition tracker","Record meals and track daily macros")
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){Stat("Calories",totals.calories.toString(),Modifier.weight(1f));Stat("Protein",totals.protein.toString()+" g",Modifier.weight(1f))}
  Spacer(Modifier.height(10.dp))
  PanelCard{
   Text("ADD A MEAL",color=Lime,fontWeight=FontWeight.Bold,fontSize=10.sp)
   OutlinedTextField(value=meal,onValueChange={meal=it},modifier=Modifier.fillMaxWidth(),label={Text("Meal name")},singleLine=true)
   Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){NutrientField("Calories",calories,{calories=it},Modifier.weight(1f));NutrientField("Protein g",protein,{protein=it},Modifier.weight(1f))}
   Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){NutrientField("Carbs g",carbs,{carbs=it},Modifier.weight(1f));NutrientField("Fat g",fat,{fat=it},Modifier.weight(1f))}
   Spacer(Modifier.height(8.dp))
   ActionButton("SAVE MEAL",{if(meal.isNotBlank()){db.addMeal(Meal(meal.trim(),calories.toIntOrNull()?.coerceAtLeast(0)?:0,protein.toIntOrNull()?.coerceAtLeast(0)?:0,carbs.toIntOrNull()?.coerceAtLeast(0)?:0,fat.toIntOrNull()?.coerceAtLeast(0)?:0));meal="";calories="";protein="";carbs="";fat="";changed()}})
  }
  Spacer(Modifier.height(10.dp))
  PanelCard{Text("WATER INTAKE",color=Lime,fontWeight=FontWeight.Bold,fontSize=10.sp);Text(db.todayWater().toString()+" ml today",fontSize=24.sp,fontWeight=FontWeight.ExtraBold);Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){Button(onClick={db.addWater(250);changed()},modifier=Modifier.weight(1f)){Text("+250 ml")};Button(onClick={db.addWater(500);changed()},modifier=Modifier.weight(1f)){Text("+500 ml")}}}
  Header("TODAY'S FOOD","Meal history")
  if(meals.isEmpty())Text("No meals recorded today. Add your first meal above.",color=Muted)
  meals.forEach{m->PanelCard{Text(m.name,fontWeight=FontWeight.Bold);Text(m.calories.toString()+" kcal • P "+m.protein+"g • C "+m.carbs+"g • F "+m.fat+"g",color=Muted,fontSize=12.sp)}}
  Spacer(Modifier.height(90.dp))
 }
}
@Composable fun NutrientField(label:String,value:String,onChange:(String)->Unit,modifier:Modifier=Modifier){
 OutlinedTextField(value=value,onValueChange=onChange,modifier=modifier,label={Text(label,fontSize=10.sp)},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
}

@Composable fun ProgressScreen(db:FitnessDb,refresh:Int,changed:()->Unit){
 var bodyWeight by remember{mutableStateOf(db.latestWeight())};var waist by remember{mutableStateOf("")}
 val history=remember(refresh){db.workoutHistory()}
 val weightHistory=remember(refresh){db.weightHistory()}
 val waistHistory=remember(refresh){db.measurementHistory("Waist")}
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=16.dp)){
  Header("MEASURE WHAT MATTERS","Your progress","Your records stay on this phone")
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){Stat("Workouts",db.count().toString(),Modifier.weight(1f));Stat("Training time",db.minutes().toString()+" min",Modifier.weight(1f))}
  Spacer(Modifier.height(10.dp))
  PanelCard{
   Text("BODY WEIGHT",color=Lime,fontWeight=FontWeight.Bold,fontSize=10.sp)
   OutlinedTextField(value=bodyWeight,onValueChange={bodyWeight=it},modifier=Modifier.fillMaxWidth(),label={Text("Weight in kg")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal))
   Spacer(Modifier.height(8.dp));ActionButton("SAVE WEIGHT",{bodyWeight.toFloatOrNull()?.takeIf{it in 20f..500f}?.let{db.saveWeight(it);changed()}})
   weightHistory.take(5).forEach{r->Text(SimpleDateFormat("dd MMM yyyy",Locale.getDefault()).format(Date(r.first))+"   "+r.second+" kg",color=Muted,fontSize=11.sp,modifier=Modifier.padding(top=7.dp))}
  }
  Spacer(Modifier.height(10.dp))
  PanelCard{
   Text("BODY MEASUREMENTS",color=Lime,fontWeight=FontWeight.Bold,fontSize=10.sp)
   OutlinedTextField(value=waist,onValueChange={waist=it},modifier=Modifier.fillMaxWidth(),label={Text("Waist in cm")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal))
   Spacer(Modifier.height(8.dp));ActionButton("SAVE WAIST",{waist.toFloatOrNull()?.takeIf{it in 20f..250f}?.let{db.saveMeasurement("Waist",it);waist="";changed()}})
   waistHistory.take(5).forEach{r->Text(SimpleDateFormat("dd MMM yyyy",Locale.getDefault()).format(Date(r.first))+"   "+r.second+" cm",color=Muted,fontSize=11.sp,modifier=Modifier.padding(top=7.dp))}
  }
  Header("YOUR TRAINING","Workout history")
  if(history.isEmpty())Text("Your completed workouts will appear here.",color=Muted)
  history.forEach{w->PanelCard{Text(w.title,color=Color.White,fontWeight=FontWeight.Bold);Text(w.minutes.toString()+" min • "+w.exerciseCount+" exercises • "+w.totalSets+" sets • "+w.volumeKgReps.toInt()+" kg-reps",color=Lime,fontSize=11.sp,modifier=Modifier.padding(top=4.dp));Text(SimpleDateFormat("dd MMM yyyy, HH:mm",Locale.getDefault()).format(Date(w.date)),color=Muted,fontSize=10.sp,modifier=Modifier.padding(top=3.dp))}}
  Spacer(Modifier.height(90.dp))
 }
}

@Composable fun ProfileScreen(name:String,onName:(String)->Unit,goal:String,onGoal:(String)->Unit){
 val context=LocalContext.current
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=16.dp)){
  Header("YOUR DERON PROFILE","Athlete settings","Personalise your training experience")
  PanelCard{
   Text("DISPLAY NAME",color=Lime,fontWeight=FontWeight.Bold,fontSize=10.sp)
   OutlinedTextField(value=name,onValueChange=onName,modifier=Modifier.fillMaxWidth(),singleLine=true,label={Text("Your name")})
   Spacer(Modifier.height(12.dp));Text("PRIMARY GOAL",color=Lime,fontWeight=FontWeight.Bold,fontSize=10.sp)
   listOf("Build muscle","Lose body fat","Get stronger","Improve fitness","Stay active").forEach{g->Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.fillMaxWidth().clickable{onGoal(g)}.padding(vertical=3.dp)){RadioButton(selected=goal==g,onClick={onGoal(g)});Text(g)}}
  }
  Spacer(Modifier.height(12.dp))
  PanelCard{Text("DAILY REMINDER",color=Lime,fontWeight=FontWeight.Bold,fontSize=10.sp);Text("06:00 AM every day",fontSize=19.sp,fontWeight=FontWeight.Bold);Text("Allow notifications in Android settings. Battery controls may delay reminders.",color=Muted,fontSize=12.sp,modifier=Modifier.padding(top=5.dp))}
  Spacer(Modifier.height(12.dp))
  PanelCard{Text("PRIVACY & STORAGE",color=Lime,fontWeight=FontWeight.Bold,fontSize=10.sp);Text("Your profile, workout history, meals and progress stay on this phone. Exercise illustrations load from the internet when opened.",fontSize=12.sp,color=Muted);Text("DERON BODYBUILDING COACH • Version 2.0",color=Muted,modifier=Modifier.padding(top=12.dp),fontSize=10.sp);TextButton(onClick={context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://repdb.co")))}){Text("Exercise data by RepDB (repdb.co)",color=Lime,fontSize=11.sp)}}
  Spacer(Modifier.height(90.dp))
 }
}
