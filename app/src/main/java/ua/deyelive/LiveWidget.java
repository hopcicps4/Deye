package ua.deyelive;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.widget.RemoteViews;
import java.util.concurrent.*;
public class LiveWidget extends AppWidgetProvider {
    static final String REFRESH="ua.deyelive.REFRESH";
    private static final ExecutorService worker=Executors.newSingleThreadExecutor();
    static void render(Context c) {
        AppWidgetManager m=AppWidgetManager.getInstance(c);int[] ids=m.getAppWidgetIds(new ComponentName(c,LiveWidget.class));
        SharedPreferences p=Store.prefs(c);boolean has=p.getLong("time",0)>0;
        Outages.View schedule=Outages.view(c);android.graphics.Bitmap bar=Outages.bar(schedule);
        boolean fresh=has&&p.getString("error","").isEmpty()&&System.currentTimeMillis()-p.getLong("time",0)<120000;
        String actual=!Store.cloud(c)&&fresh&&p.contains("volts")?(p.getFloat("volts",0)>=100?"Сеть: есть":"Сеть: нет"):"Сеть: не подтверждена";
        int actualColor=!Store.cloud(c)&&fresh&&p.contains("volts")?(p.getFloat("volts",0)>=100?Outages.GREEN:Outages.RED):Outages.GRAY;
        for(int id:ids) {
            RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget);
            int soc=p.getInt("soc",0);
            v.setTextViewText(R.id.soc,has&&soc>=0&&soc<=100?soc+"%":"—");
            v.setTextColor(R.id.soc,has&&soc>=0&&soc<=20?0xffffaa80:0xff5be4a2);
            v.setTextViewText(R.id.pv,has?Store.watts(p.getInt("pv",Cloud.MISSING)):"—");
            v.setTextViewText(R.id.load,has?Store.watts(p.getInt("load",Cloud.MISSING)):"—");
            v.setTextViewText(R.id.grid,has?Store.signed(p.getInt("grid",Cloud.MISSING)):"—");
            v.setTextViewText(R.id.status,Store.status(c));
            v.setTextViewText(R.id.actual,actual);v.setTextColor(R.id.actual,actualColor);
            v.setTextViewText(R.id.schedule_state,schedule.line);v.setTextColor(R.id.schedule_state,schedule.color);
            v.setTextViewText(R.id.schedule_next,schedule.next);
            v.setTextViewText(R.id.schedule_info,schedule.info);
            v.setImageViewBitmap(R.id.schedule_bar,bar);
            Intent open=new Intent(c,MainActivity.class);open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
            v.setOnClickPendingIntent(R.id.root,PendingIntent.getActivity(c,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
            v.setOnClickPendingIntent(R.id.refresh,Store.cloud(c)?PendingIntent.getActivity(c,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE):PendingIntent.getBroadcast(c,id,new Intent(c,LiveWidget.class).setAction(REFRESH),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
            m.updateAppWidget(id,v);
        }
    }
    private void updateAsync(Context c) {
        Context app=c.getApplicationContext();PendingResult result=goAsync();
        worker.execute(()->{try{Store.refresh(app);render(app);}finally{if(result!=null)result.finish();}});
    }
    @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){render(c);if(!Store.cloud(c))updateAsync(c);}
    @Override public void onReceive(Context c,Intent i){if(REFRESH.equals(i.getAction())){updateAsync(c);}else super.onReceive(c,i);}
}