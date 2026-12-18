package ua.deyelive;
import android.content.*;
import android.net.*;
import java.text.SimpleDateFormat;
import java.util.*;
final class Store {
    static final int LOCAL=0, DEYE=1, AUTO=2, SOLARMAN=3;
    private static String failedNetwork="";private static long retryLocalAt=0;
    static SharedPreferences prefs(Context c) {return c.getSharedPreferences("deye",Context.MODE_PRIVATE);}
    static int mode(Context c){SharedPreferences p=prefs(c);return p.getInt("mode",p.getBoolean("cloud",false)?SOLARMAN:LOCAL);}
    static boolean localConfigured(Context c){return !prefs(c).getString("ip","").isEmpty()&&prefs(c).getLong("serial",0)>0;}
    static boolean configured(Context c){switch(mode(c)){case DEYE:return DeyeCloud.configured(c);case AUTO:return DeyeCloud.configured(c)&&localConfigured(c);case SOLARMAN:return Cloud.configured(c);default:return localConfigured(c);}}
    static boolean cloudReading(Context c){return !"local".equals(prefs(c).getString("source",mode(c)==LOCAL?"local":"cloud"));}
    static long freshness(Context c){return cloudReading(c)?900000L:120000L;}
    static boolean voltageFresh(Context c){
        SharedPreferences p=prefs(c);long now=System.currentTimeMillis(),t=p.getLong("voltage_time",p.getLong("time",0));
        return p.getLong("time",0)>0&&p.contains("volts")&&p.getString("error","").isEmpty()&&t>0&&t<=now+300000L&&now-t<(cloudReading(c)?420000L:120000L);
    }
    static synchronized void mode(Context c,int mode){
        if(mode(c)!=mode)prefs(c).edit().putInt("mode",mode).putBoolean("cloud",mode==SOLARMAN).remove("time").remove("volts").remove("voltage_time").remove("source").remove("error").apply();
        else prefs(c).edit().putInt("mode",mode).apply();
    }
    static synchronized void saveCloud(Context c,int mode,String email,String id,String secret,String password,long station,String device)throws Exception{
        if(mode==SOLARMAN)Cloud.save(c,email,id,secret,password,station);else DeyeCloud.save(c,email,id,secret,password,station,device);
        prefs(c).edit().remove("time").remove("volts").remove("voltage_time").remove("source").remove("error").apply();
    }
    static synchronized void selectCloud(Context c,int mode,long station,String device){
        SharedPreferences cloud=mode==SOLARMAN?Cloud.prefs(c):DeyeCloud.prefs(c);
        boolean change=station>0&&station!=cloud.getLong("station",0)||mode!=SOLARMAN&&!device.isEmpty()&&!device.equals(cloud.getString("device",""));
        if(!change)return;
        SharedPreferences.Editor edit=cloud.edit().remove("attempt").remove("last_error").remove("sample_time").remove("discovered_device").remove("device_attempt").remove("volts").remove("voltage_time");
        if(station>0)edit.putLong("station",station);if(mode!=SOLARMAN&&!device.isEmpty())edit.putString("device",device);else if(mode!=SOLARMAN&&station>0)edit.remove("device");
        edit.apply();prefs(c).edit().remove("time").remove("volts").remove("voltage_time").remove("source").remove("error").apply();
    }
    static synchronized void saveConfig(Context c,String ip,int port,long serial,int unit) {
        prefs(c).edit().remove("time").remove("volts").remove("voltage_time").remove("source").remove("error").putString("ip",ip).putInt("port",port).putLong("serial",serial).putInt("unit",unit).apply();
        failedNetwork="";retryLocalAt=0;
    }
    static String wifi(Context c){
        try{ConnectivityManager m=c.getSystemService(ConnectivityManager.class);Network net=m.getActiveNetwork();NetworkCapabilities caps=m.getNetworkCapabilities(net);
            return caps!=null&&(caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)||caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))?net.toString():"";
        }catch(Exception e){return "";}
    }
    static boolean local(SharedPreferences p)throws Exception{
        int[] r=Solarman.read(p.getString("ip",""),p.getInt("port",8899),p.getLong("serial",0),p.getInt("unit",1),150,42);
        Solarman.Reading d=Solarman.single(r);
        p.edit().putInt("soc",d.soc).putInt("pv",d.pv).putInt("load",d.load).putInt("grid",d.grid).putInt("battery",d.battery).putFloat("volts",(float)d.volts).putLong("voltage_time",d.time).putLong("time",d.time).putString("source","local").remove("error").apply();return true;
    }
    static boolean refresh(Context c){return refresh(c,false);}
    static synchronized boolean refresh(Context c,boolean force) {
        SharedPreferences p=prefs(c);int mode=mode(c);
        if(!configured(c))return false;
        long now=System.currentTimeMillis();
        if(!force&&p.getLong("time",0)>now-2000&&p.getString("error","").isEmpty()&&mode!=AUTO)return true;
        try {
            if(mode==LOCAL)return local(p);
            if(mode==SOLARMAN)return Cloud.refresh(c,p);
            if(mode==AUTO){
                String wifi=wifi(c);
                if(!wifi.isEmpty()&&(force||!wifi.equals(failedNetwork)||now>=retryLocalAt)){
                    try{boolean ok=local(p);failedNetwork="";retryLocalAt=0;return ok;}
                    catch(Exception e){failedNetwork=wifi;retryLocalAt=System.currentTimeMillis()+60000L;}
                }
            }
            return DeyeCloud.refresh(c,p,force);
        }catch(Exception e){
            String message=e.getMessage();p.edit().putString("error",message==null?e.getClass().getSimpleName():message).apply();return false;
        }
    }
    static String watts(int v) {return v==Cloud.MISSING?"—":v+" Вт";}
    static String signed(int v) {return v==Cloud.MISSING?"—":(v>0?"+":"")+v+" Вт";}
    static String status(Context c) {
        SharedPreferences p=prefs(c);if(!configured(c))return "Откройте настройки";
        long t=p.getLong("time",0);String e=p.getString("error","");
        String stamp=t==0?"нет данных":new SimpleDateFormat("HH:mm:ss",Locale.getDefault()).format(new Date(t));
        String source=p.getString("source","");String connection=source.equals("local")?"Wi-Fi":source.equals("deye")?"Deye Cloud":source.equals("solarman")?"SOLARMAN":mode(c)==AUTO?"Авто":mode(c)==LOCAL?"Wi-Fi":mode(c)==DEYE?"Deye Cloud":"SOLARMAN";
        return connection+" · "+(!e.isEmpty()?"нет связи · "+stamp:t==0?"Ожидание данных":(System.currentTimeMillis()-t>freshness(c)?"устарело · ":"")+stamp);
    }
}