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
            v.setTextViewText(R.id.soc,has&&soc>=0&&soc<=100?inlineUnit(Integer.toString(soc),"%",false):"—");
            v.setTextColor(R.id.soc,has&&soc>=0&&soc<=20?0xffffaa80:0xffa9ebcb);
            metric(v,R.id.pv,has?p.getInt("pv",Cloud.MISSING):Cloud.MISSING,false);
            metric(v,R.id.load,has?p.getInt("load",Cloud.MISSING):Cloud.MISSING,false);
            metric(v,R.id.grid,has?p.getInt("grid",Cloud.MISSING):Cloud.MISSING,true);
            long updated=p.getLong("time",0);
            boolean stale=has&&(!p.getString("error","").isEmpty()||System.currentTimeMillis()-updated>(Store.cloud(c)?900000L:120000L));
            String stamp=has?new java.text.SimpleDateFormat("HH:mm",java.util.Locale.getDefault()).format(new java.util.Date(updated)):"";
            String notice=RefreshJob.notice(c);
            boolean pending=RefreshJob.pending(c);
            v.setTextViewText(R.id.status,pending?"Обновление…":!notice.isEmpty()?notice:!has?"Нет данных":(stale?"Данные устарели · ":"Обновлено · ")+stamp);
            v.setTextColor(R.id.status,pending?0xffc3e3fa:stale||!notice.isEmpty()?Outages.YELLOW:0xffe0e9f4);
            v.setTextViewText(R.id.actual,actual);v.setTextColor(R.id.actual,actualColor==Outages.GREEN?0xffa9ebcb:actualColor==Outages.RED?0xffffad98:0xffd5dfeb);
            v.setTextViewText(R.id.voltage,!Store.cloud(c)&&fresh&&p.contains("volts")?Math.round(p.getFloat("volts",0))+" В":"Напряжение —");
            boolean known=actualColor!=Outages.GRAY;boolean on=actualColor==Outages.GREEN;
            v.setImageViewResource(R.id.plug,!known?R.drawable.plug_unknown:on?R.drawable.plug_on:R.drawable.plug_off);
            String plan=schedule.line.replace("По графику: ","График: ").replace("возможно свет","возможен свет");
            v.setTextViewText(R.id.schedule_state,plan);v.setTextColor(R.id.schedule_state,schedule.color==Outages.GREEN?0xffa9ebcb:schedule.color==Outages.RED?0xffffad98:schedule.color==Outages.YELLOW?0xfff6d99c:0xffd5dfeb);
            EventLabel event=EventLabel.from(schedule.next);
            v.setTextViewText(R.id.event_time,event.time);
            v.setTextViewText(R.id.schedule_next,event.label);
            v.setTextViewText(R.id.countdown,event.countdown(java.time.ZonedDateTime.now(Outages.KYIV)));
            v.setTextColor(R.id.event_time,event.label.startsWith("Отключение")?0xffffad98:event.label.startsWith("Включение")?0xffa9ebcb:event.label.startsWith("Возможен")?0xfff6d99c:0xfff2f7ff);
            Intent open=new Intent(c,MainActivity.class);open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent settings=PendingIntent.getActivity(c,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
            v.setOnClickPendingIntent(R.id.metrics_panel,settings);
            v.setOnClickPendingIntent(R.id.schedule_panel,settings);
            Intent refresh=new Intent(c,LiveWidget.class).setAction(REFRESH);
            PendingIntent reload=PendingIntent.getBroadcast(c,id,refresh,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
            v.setOnClickPendingIntent(R.id.refresh_panel,reload);
            v.setOnClickPendingIntent(R.id.status,reload);
            v.setOnClickPendingIntent(R.id.refresh,reload);
            m.updateAppWidget(id,v);
        }
    }
    static CharSequence inlineUnit(String number,String unit,boolean separate){
        if(unit.isEmpty())return number;
        String gap=separate?"\u202F":"";
        android.text.SpannableString s=new android.text.SpannableString(number+gap+unit);
        int start=number.length(),end=s.length();
        s.setSpan(new android.text.style.RelativeSizeSpan(0.54f),start,end,android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        s.setSpan(new android.text.style.TypefaceSpan("sans-serif"),start,end,android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return s;
    }
    static void metric(RemoteViews v,int valueId,int n,boolean signed){
        String s=compact(n,signed);int space=s.lastIndexOf(' ');
        v.setTextViewText(valueId,space<0?s:inlineUnit(s.substring(0,space),s.substring(space+1),true));
    }
    static String compact(int n,boolean signed){if(n==Cloud.MISSING)return "—";if(Math.abs((long)n)>=1000)return String.format(java.util.Locale.ROOT,"%s%.2f кВт",signed&&n>0?"+":"",n/1000.0).replace('.',',');return (signed&&n>0?"+":"")+n+" Вт";}
    private void updateAsync(Context c) {
        Context app=c.getApplicationContext();PendingResult result=goAsync();
        worker.execute(()->{try{Store.refresh(app);render(app);}finally{if(result!=null)result.finish();}});
    }
    @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){render(c);if(!Store.cloud(c))updateAsync(c);}
    @Override public void onReceive(Context c,Intent i){if(REFRESH.equals(i.getAction())){RefreshJob.request(c);}else super.onReceive(c,i);}
}