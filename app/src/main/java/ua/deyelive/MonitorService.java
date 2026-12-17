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
        return new Notification.Builder(this,"deye_live")
            .setSmallIcon(android.R.drawable.stat_notify_sync).setContentTitle("Deye Live · мониторинг")
            .setContentText(message).setOnlyAlertOnce(true).setOngoing(true)
            .setContentIntent(PendingIntent.getActivity(this,0,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT))
            .addAction(new Notification.Action.Builder(null,"Остановить",PendingIntent.getService(this,1,stop,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT)).build()).build();
    }
    @Override public int onStartCommand(Intent intent,int flags,int id){
        if(intent!=null && "stop".equals(intent.getAction())){stopSelf();return START_NOT_STICKY;}
        NotificationManager m=getSystemService(NotificationManager.class);
        m.createNotificationChannel(new NotificationChannel("deye_live","Обновление виджета",NotificationManager.IMPORTANCE_LOW));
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