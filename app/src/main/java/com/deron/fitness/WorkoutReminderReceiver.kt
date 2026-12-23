package com.deron.fitness

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.util.Calendar

object WorkoutReminders {
 private const val CHANNEL="deron_workout"
 fun schedule(context:Context) {
  val alarm=context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
  val intent=Intent(context,WorkoutReminderReceiver::class.java)
  val pending=PendingIntent.getBroadcast(context,600,intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
  val next=Calendar.getInstance().apply {
   set(Calendar.HOUR_OF_DAY,6);set(Calendar.MINUTE,0);set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0)
   if(timeInMillis<=System.currentTimeMillis())add(Calendar.DAY_OF_YEAR,1)
  }
  alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next.timeInMillis,pending)
 }
 fun notify(context:Context) {
  if(Build.VERSION.SDK_INT>=33 && ContextCompat.checkSelfPermission(context,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return
  val manager=context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
  if(Build.VERSION.SDK_INT>=26)manager.createNotificationChannel(NotificationChannel(CHANNEL,"Workout reminders",NotificationManager.IMPORTANCE_HIGH))
  val open=PendingIntent.getActivity(context,601,Intent(context,MainActivity::class.java),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
  val n=NotificationCompat.Builder(context,CHANNEL).setSmallIcon(android.R.drawable.ic_media_play)
   .setContentTitle("DERON • Waqtigii jimicsiga")
   .setContentText("Subax wanaagsan! Bilow tababarkaaga maanta.")
   .setStyle(NotificationCompat.BigTextStyle().bigText("Waa 06:00 AM. Samee warm-up, bilow si tartiib ah, una shaqee yoolkaaga."))
   .setContentIntent(open).setAutoCancel(true).setPriority(NotificationCompat.PRIORITY_HIGH).build()
  manager.notify(600,n)
 }
}
class WorkoutReminderReceiver:BroadcastReceiver(){
 override fun onReceive(context:Context,intent:Intent?){WorkoutReminders.notify(context);WorkoutReminders.schedule(context)}
}
class BootReceiver:BroadcastReceiver(){
 override fun onReceive(context:Context,intent:Intent?){if(intent?.action==Intent.ACTION_BOOT_COMPLETED)WorkoutReminders.schedule(context)}
}
