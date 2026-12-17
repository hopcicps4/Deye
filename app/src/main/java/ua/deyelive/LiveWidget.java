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
        Outages.View schedule=Outages.view(c);
        boolean fresh=has&&p.getString("error","").isEmpty()&&System.currentTimeMillis()-p.getLong("time",0)<120000;
        String actual=!Store.cloud(c)&&fresh&&p.contains("volts")?(p.getFloat("volts",0)>=100?"Сеть: есть":"Сеть: нет"):"Сеть: —";
        int actualColor=!Store.cloud(c)&&fresh&&p.contains("volts")?(p.getFloat("volts",0)>=100?Outages.GREEN:Outages.RED):Outages.GRAY;
        for(int id:ids) {
            RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget);
            int soc=p.getInt("soc",0);
            v.setTextViewText(R.id.soc,has&&soc>=0&&soc<=100?soc+"%":"—");
            v.setTextColor(R.id.soc,has&&soc>=0&&soc<=20?0xffffaa80:0xff5be4a2);
            v.setTextViewText(R.id.pv,has?compact(p.getInt("pv",Cloud.MISSING),false):"—");
            v.setTextViewText(R.id.load,has?compact(p.getInt("load",Cloud.MISSING),false):"—");
            v.setTextViewText(R.id.grid,has?compact(p.getInt("grid",Cloud.MISSING),true):"—");
            v.setTextViewText(R.id.status,Store.status(c));
            v.setTextViewText(R.id.actual,actual);v.setTextColor(R.id.actual,actualColor);
            boolean known=actualColor!=Outages.GRAY;boolean on=actualColor==Outages.GREEN;
            v.setInt(R.id.state_panel,"setBackgroundResource",!known?R.drawable.premium_unknown:on?R.drawable.premium_on:R.drawable.premium_off);
            v.setImageViewResource(R.id.plug,!known?R.drawable.plug_unknown:on?R.drawable.plug_on:R.drawable.plug_off);
            String plan=schedule.line.replace("По графику: ","График: ").replace("возможно свет","возможен свет");
            v.setTextViewText(R.id.schedule_state,plan);v.setTextColor(R.id.schedule_state,schedule.color);
            EventLabel event=EventLabel.from(schedule.next);
            v.setTextViewText(R.id.event_time,event.time);
            v.setTextViewText(R.id.schedule_next,event.label);
            v.setTextViewText(R.id.schedule_info,schedule.info);
            Intent open=new Intent(c,MainActivity.class);open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
            v.setOnClickPendingIntent(R.id.root,PendingIntent.getActivity(c,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
            v.setOnClickPendingIntent(R.id.refresh,Store.cloud(c)?PendingIntent.getActivity(c,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE):PendingIntent.getBroadcast(c,id,new Intent(c,LiveWidget.class).setAction(REFRESH),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
            m.updateAppWidget(id,v);
        }
    }
    static String compact(int n,boolean signed){if(n==Cloud.MISSING)return "—";if(Math.abs((long)n)>=1000)return String.format(java.util.Locale.ROOT,"%s%.2f кВт",signed&&n>0?"+":"",n/1000.0).replace('.',',');return (signed&&n>0?"+":"")+n+" Вт";}
    private void updateAsync(Context c) {
        Context app=c.getApplicationContext();PendingResult result=goAsync();
        worker.execute(()->{try{Store.refresh(app);render(app);}finally{if(result!=null)result.finish();}});
    }
    @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){render(c);if(!Store.cloud(c))updateAsync(c);}
    @Override public void onReceive(Context c,Intent i){if(REFRESH.equals(i.getAction())){updateAsync(c);}else super.onReceive(c,i);}
}