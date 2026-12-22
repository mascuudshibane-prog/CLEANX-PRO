package com.deron.fitness

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private val Ink = Color(0xFF090D0B)
private val Panel = Color(0xFF151C18)
private val Lime = Color(0xFFB8F34A)
private val Muted = Color(0xFF9AA69D)
data class Exercise(val name:String,val muscle:String,val sets:String,val reps:String,val tip:String,val icon:String)
private val exercises = listOf(
 Exercise("Push-ups","Chest • Triceps","3 sets","8–12 reps","Keep your body straight and lower with control.","💪"),
 Exercise("Bodyweight squats","Legs • Glutes","3 sets","12–15 reps","Keep heels down and knees aligned.","🦵"),
 Exercise("Forearm plank","Core • Abs","3 sets","20–40 sec","Keep hips level and breathe normally.","🔥"),
 Exercise("Reverse lunges","Legs • Glutes","3 sets","8 each leg","Step back carefully and keep your torso steady.","🏃"),
 Exercise("Glute bridge","Glutes • Core","3 sets","12 reps","Lift hips without arching your lower back.","⚡"),
 Exercise("Bird dog","Back • Core","2 sets","10 each side","Move slowly and avoid twisting your hips.","🧘"),
 Exercise("Mountain climbers","Full body","3 sets","20 total","Keep shoulders over hands and move at your pace.","🏋️"),
 Exercise("Calf raises","Calves","3 sets","15 reps","Pause briefly at the top of each repetition.","👟")
)
class FitnessDb(context:Context):SQLiteOpenHelper(context,"deron_fitness.db",null,1) {
 override fun onCreate(db:SQLiteDatabase) {
  db.execSQL("CREATE TABLE workouts(id INTEGER PRIMARY KEY AUTOINCREMENT,title TEXT NOT NULL,minutes INTEGER NOT NULL,done_at INTEGER NOT NULL)")
  db.execSQL("CREATE TABLE weights(id INTEGER PRIMARY KEY AUTOINCREMENT,kg REAL NOT NULL,recorded_at INTEGER NOT NULL)")
  db.execSQL("CREATE TABLE settings(key TEXT PRIMARY KEY,value TEXT NOT NULL)")
 }
 override fun onUpgrade(db:SQLiteDatabase,oldVersion:Int,newVersion:Int) {}
 fun saveWorkout() { writableDatabase.insert("workouts",null,ContentValues().apply { put("title","Home strength");put("minutes",20);put("done_at",System.currentTimeMillis()) }) }
 fun count():Int=readableDatabase.rawQuery("SELECT COUNT(*) FROM workouts",null).use { if(it.moveToFirst()) it.getInt(0) else 0 }
 fun minutes():Int=readableDatabase.rawQuery("SELECT COALESCE(SUM(minutes),0) FROM workouts",null).use { if(it.moveToFirst()) it.getInt(0) else 0 }
 fun saveWeight(v:Float) { writableDatabase.insert("weights",null,ContentValues().apply { put("kg",v);put("recorded_at",System.currentTimeMillis()) }) }
 fun latestWeight():String=readableDatabase.rawQuery("SELECT kg FROM weights ORDER BY recorded_at DESC LIMIT 1",null).use { if(it.moveToFirst()) it.getFloat(0).toString() else "" }
 fun setting(k:String,d:String):String=readableDatabase.rawQuery("SELECT value FROM settings WHERE key=?",arrayOf(k)).use { if(it.moveToFirst()) it.getString(0) else d }
 fun setSetting(k:String,v:String) { writableDatabase.insertWithOnConflict("settings",null,ContentValues().apply { put("key",k);put("value",v) },SQLiteDatabase.CONFLICT_REPLACE) }
}
class MainActivity:ComponentActivity() {
 private lateinit var db:FitnessDb
 private val permission=registerForActivityResult(ActivityResultContracts.RequestPermission()) {}
 override fun onCreate(savedInstanceState:Bundle?) {
  super.onCreate(savedInstanceState); db=FitnessDb(this); WorkoutReminders.schedule(this)
  if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
  setContent { DeronApp(db) }
 }
}
@Composable fun DeronApp(db:FitnessDb) {
 var tab by remember { mutableStateOf("Home") }; var count by remember { mutableIntStateOf(db.count()) }
 var weight by remember { mutableStateOf(db.latestWeight()) }; var name by remember { mutableStateOf(db.setting("name","Athlete")) }
 var active by remember { mutableStateOf(false) }; var running by remember { mutableStateOf(false) }; var seconds by remember { mutableIntStateOf(30) }
 LaunchedEffect(running) { while(running && seconds>0) { delay(1000); seconds-- }; if(seconds==0) running=false }
 MaterialTheme(colorScheme=darkColorScheme(primary=Lime,background=Ink,surface=Panel,onPrimary=Ink,onBackground=Color.White,onSurface=Color.White)) {
  Scaffold(containerColor=Ink,bottomBar={
   NavigationBar(containerColor=Panel) {
    listOf("Home","Workouts","Progress","Profile").forEach { t ->
     NavigationBarItem(selected=tab==t,onClick={tab=t;active=false},icon={Text(when(t){"Home"->"⌂";"Workouts"->"◉";"Progress"->"▥";else->"●"})},label={Text(t)},colors=NavigationBarItemDefaults.colors(selectedIconColor=Lime,selectedTextColor=Lime,indicatorColor=Color(0xFF29351E),unselectedTextColor=Muted))
    }
   }
  }) { p ->
   Column(Modifier.fillMaxSize().padding(p).padding(horizontal=18.dp)) {
    if(active) Session(seconds,running,{running=!running},{running=false;seconds=30},{db.saveWorkout();count=db.count();active=false;running=false;seconds=30})
    else when(tab) {
     "Home"->Home(name,count,db.minutes(),{active=true})
     "Workouts"->Library({active=true})
     "Progress"->Progress(weight,{value->weight=value},{weight.toFloatOrNull()?.takeIf { it > 0f }?.let { kg->db.saveWeight(kg);weight=kg.toString() }},count,db.minutes())
     else->Profile(name,{name=it;db.setSetting("name",it)})
    }
   }
  }
 }
}
@Composable fun Header(k:String,t:String) { Spacer(Modifier.height(20.dp));Text(k.uppercase(),color=Lime,fontSize=11.sp,fontWeight=FontWeight.Bold,letterSpacing=2.sp);Text(t,color=Color.White,fontSize=28.sp,fontWeight=FontWeight.ExtraBold);Spacer(Modifier.height(16.dp)) }
@Composable fun Stat(label:String,value:String,modifier:Modifier=Modifier) { Card(modifier,colors=CardDefaults.cardColors(containerColor=Panel),shape=RoundedCornerShape(18.dp)){Column(Modifier.padding(16.dp)){Text(label,color=Muted,fontSize=10.sp);Text(value,color=Lime,fontSize=27.sp,fontWeight=FontWeight.Bold)}} }
@Composable fun Home(name:String,count:Int,minutes:Int,start:()->Unit) {
 Header("DERON FITNESS • HOME TRAINING","Build your strength, $name")
 Card(colors=CardDefaults.cardColors(containerColor=Panel),shape=RoundedCornerShape(24.dp)) { Column(Modifier.fillMaxWidth().padding(20.dp)) {
  Text("TODAY'S PLAN",color=Lime,fontSize=11.sp,fontWeight=FontWeight.Bold);Text("Full Body Starter",fontSize=23.sp,fontWeight=FontWeight.Bold)
  Text("20 min • Beginner friendly • No equipment",color=Muted);Spacer(Modifier.height(16.dp))
  Button(onClick=start,modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=Lime,contentColor=Ink)){Text("START WORKOUT",fontWeight=FontWeight.ExtraBold)}
 } }
 Spacer(Modifier.height(16.dp));Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){Stat("WORKOUTS",count.toString(),Modifier.weight(1f));Stat("MINUTES",minutes.toString(),Modifier.weight(1f))}
 Header("YOUR DAILY ROUTINE","Train at home");Text("Warm up for 5 minutes. Move with control and rest when needed.",color=Muted)
 exercises.take(3).forEach { ExerciseRow(it) }
}
@Composable fun ExerciseRow(e:Exercise) { Row(Modifier.fillMaxWidth().padding(vertical=7.dp),verticalAlignment=Alignment.CenterVertically){Text(e.icon,fontSize=24.sp);Spacer(Modifier.width(12.dp));Column{Text(e.name,fontWeight=FontWeight.SemiBold);Text(e.sets+" • "+e.reps,color=Muted,fontSize=12.sp)}} }
@Composable fun Library(start:()->Unit) {
 Header("TRAIN ANYWHERE","Exercise library")
 LazyColumn(verticalArrangement=Arrangement.spacedBy(10.dp)) {
  item { Text("Choose a movement and follow the form guidance.",color=Muted) }
  items(exercises) { e->Card(colors=CardDefaults.cardColors(containerColor=Panel),shape=RoundedCornerShape(18.dp)){Column(Modifier.fillMaxWidth().padding(15.dp)){
   Row(verticalAlignment=Alignment.CenterVertically){Text(e.icon,fontSize=27.sp);Spacer(Modifier.width(12.dp));Column(Modifier.weight(1f)){Text(e.name,fontWeight=FontWeight.Bold,fontSize=17.sp);Text(e.muscle,color=Muted,fontSize=12.sp)};Text(e.sets,color=Lime,fontSize=12.sp)}
   Text(e.reps+" • "+e.tip,color=Muted,fontSize=12.sp)
  }} }
  item { Button(onClick=start,modifier=Modifier.fillMaxWidth()){Text("START WORKOUT TIMER")} }
 }
}
@Composable fun Session(seconds:Int,running:Boolean,toggle:()->Unit,reset:()->Unit,finish:()->Unit) {
 Header("DERON FOCUS SESSION","Your workout")
 Card(colors=CardDefaults.cardColors(containerColor=Panel),shape=RoundedCornerShape(24.dp)){Column(Modifier.fillMaxWidth().padding(22.dp),horizontalAlignment=Alignment.CenterHorizontally){
  Text("REST / EXERCISE TIMER",color=Lime,fontSize=11.sp,fontWeight=FontWeight.Bold);Text("00:"+seconds.toString().padStart(2,'0'),fontSize=58.sp,fontWeight=FontWeight.ExtraBold)
  Text(if(running)"Session in progress" else "Ready when you are",color=Muted);Spacer(Modifier.height(18.dp))
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){Button(onClick=toggle){Text(if(running)"PAUSE" else "START")};OutlinedButton(onClick=reset){Text("RESET")}}
  TextButton(onClick=finish){Text("FINISH WORKOUT",color=Lime)}
 } }
 Spacer(Modifier.height(16.dp));Text("Warm up first. Use controlled movement. Stop if you feel pain, dizziness or unusual shortness of breath.",color=Muted)
}
@Composable fun Progress(weight:String,onWeight:(String)->Unit,save:()->Unit,count:Int,minutes:Int) {
 Header("YOUR JOURNEY","Progress tracker");Stat("COMPLETED WORKOUTS",count.toString(),Modifier.fillMaxWidth());Spacer(Modifier.height(10.dp));Stat("TOTAL TRAINING MINUTES",minutes.toString(),Modifier.fillMaxWidth())
 Spacer(Modifier.height(18.dp));Text("Current weight (kg)",fontWeight=FontWeight.Bold)
 OutlinedTextField(value=weight,onValueChange=onWeight,label={Text("Example: 65.5")},singleLine=true)
 Button(onClick=save,modifier=Modifier.padding(top=10.dp)){Text("SAVE WEIGHT")}
 Text("Record your weight under similar conditions. Progress is about consistency, not daily changes.",color=Muted,modifier=Modifier.padding(top=16.dp))
}
@Composable fun Profile(name:String,onName:(String)->Unit) {
 Header("YOUR ACCOUNT","Profile & settings");Text("Display name",color=Muted)
 OutlinedTextField(value=name,onValueChange=onName,singleLine=true,label={Text("Your name")})
 Spacer(Modifier.height(16.dp));Card(colors=CardDefaults.cardColors(containerColor=Panel),shape=RoundedCornerShape(18.dp)){Column(Modifier.padding(16.dp)){
  Text("DAILY REMINDER",color=Lime,fontWeight=FontWeight.Bold);Text("Every day at 06:00 AM");Text("Notification delivery depends on Android permission and battery settings.",color=Muted,fontSize=12.sp)
 }}
 Text("DERON FITNESS • Version 1.0.0",color=Muted,modifier=Modifier.padding(top=24.dp))
}
