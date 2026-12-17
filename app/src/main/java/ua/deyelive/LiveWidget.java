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
        for(int id:ids) {
            RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget);
            int soc=p.getInt("soc",0);
            v.setTextViewText(R.id.soc,has?soc+"%":"—%");
            v.setTextColor(R.id.soc,has&&soc<=20?0xffffaa80:0xff5be4a2);
            v.setProgressBar(R.id.bar,100,has?soc:0,false);
            v.setTextViewText(R.id.bat,has?"АКБ · "+Store.signed(p.getInt("battery",0)):"АКБ · —");
            v.setTextViewText(R.id.pv,"СОЛНЦЕ\n"+(has?Store.watts(p.getInt("pv",0)):"—"));
            v.setTextViewText(R.id.load,"ДОМ\n"+(has?Store.watts(p.getInt("load",0)):"—"));
            v.setTextViewText(R.id.grid,"СЕТЬ\n"+(has?Math.round(p.getFloat("volts",0))+" В":"—"));
            v.setTextViewText(R.id.status,Store.status(c));
            Intent open=new Intent(c,MainActivity.class);open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
            v.setOnClickPendingIntent(R.id.root,PendingIntent.getActivity(c,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
            v.setOnClickPendingIntent(R.id.refresh,PendingIntent.getBroadcast(c,id,new Intent(c,LiveWidget.class).setAction(REFRESH),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
            m.updateAppWidget(id,v);
        }
    }
    private void updateAsync(Context c) {
        Context app=c.getApplicationContext();PendingResult result=goAsync();
        worker.execute(()->{try{Store.refresh(app);render(app);}finally{if(result!=null)result.finish();}});
    }
    @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){render(c);updateAsync(c);}
    @Override public void onReceive(Context c,Intent i){if(REFRESH.equals(i.getAction())){updateAsync(c);}else super.onReceive(c,i);}
}