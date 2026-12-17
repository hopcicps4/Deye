package ua.deyelive;
import android.app.*;
import android.content.*;
import android.os.IBinder;
import java.util.concurrent.*;
public class MonitorService extends Service {
    static volatile boolean running=false;
    ScheduledExecutorService scheduler, schedules;
    private static final int NOTIFICATION=77;
    private Notification notification(String message){
        Intent open=new Intent(this,MainActivity.class);
        Intent stop=new Intent(this,MonitorService.class).setAction("stop");
        boolean card=Store.prefs(this).getBoolean("lock_card",false);
        android.content.SharedPreferences p=Store.prefs(this);boolean has=p.getLong("time",0)>0;int soc=p.getInt("soc",Cloud.MISSING);
        String metrics=has?"АКБ "+(soc>=0&&soc<=100?soc+"%":"—")+" · Дом "+LiveWidget.compact(p.getInt("load",Cloud.MISSING),false):"Нет данных";
        Outages.View schedule=Outages.view(this);
        boolean fresh=has&&!Store.cloud(this)&&p.contains("volts")&&p.getString("error","").isEmpty()&&System.currentTimeMillis()-p.getLong("time",0)<120000;
        String actual=fresh?(p.getFloat("volts",0)>=100?"Сеть: есть":"Сеть: нет"):"Сеть: не подтверждена";
        Notification.Builder builder=new Notification.Builder(this,"deye_live_silent")
            .setSmallIcon(android.R.drawable.stat_notify_sync).setContentTitle(card?"Deye Live · "+metrics:"Deye Live · мониторинг")
            .setContentText(card?actual+" · "+schedule.next:message).setOnlyAlertOnce(true).setOngoing(true).setShowWhen(false).setVisibility(card?Notification.VISIBILITY_PUBLIC:Notification.VISIBILITY_SECRET).setSound(null).setVibrate(null)
            .setContentIntent(PendingIntent.getActivity(this,0,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT))
            .addAction(new Notification.Action.Builder(null,"Остановить",PendingIntent.getService(this,1,stop,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT)).build());
        if(card)builder.setStyle(new Notification.BigTextStyle().bigText(actual+"\n"+schedule.line+" · "+schedule.next+"\nСолнце "+(has?LiveWidget.compact(p.getInt("pv",Cloud.MISSING),false):"—")+" · Сеть "+(has?LiveWidget.compact(p.getInt("grid",Cloud.MISSING),true):"—")+"\n"+message));
        return builder.build();
    }
    @Override public int onStartCommand(Intent intent,int flags,int id){
        if(intent!=null && "stop".equals(intent.getAction())){stopSelf();return START_NOT_STICKY;}
        NotificationManager m=getSystemService(NotificationManager.class);
        NotificationChannel channel=new NotificationChannel("deye_live_silent","Мониторинг без звука",NotificationManager.IMPORTANCE_LOW);
        channel.setSound(null,null);channel.enableVibration(false);channel.enableLights(false);channel.setShowBadge(false);channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);m.createNotificationChannel(channel);
        startForeground(NOTIFICATION,notification("Wi-Fi 30 сек · облако 5 мин"));running=true;
        if(scheduler==null){scheduler=Executors.newSingleThreadScheduledExecutor();scheduler.scheduleWithFixedDelay(()->{
            Store.refresh(this);LiveWidget.render(this);m.notify(NOTIFICATION,notification(Store.status(this)));
        },0,30,TimeUnit.SECONDS);}
        if(schedules==null){schedules=Executors.newSingleThreadScheduledExecutor();schedules.scheduleWithFixedDelay(()->{Outages.refresh(this);LiveWidget.render(this);},0,300,TimeUnit.SECONDS);}
        return START_NOT_STICKY;
    }
    @Override public void onDestroy(){running=false;if(scheduler!=null)scheduler.shutdownNow();if(schedules!=null)schedules.shutdownNow();stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
    @Override public IBinder onBind(Intent i){return null;}
}