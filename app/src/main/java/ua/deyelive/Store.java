package ua.deyelive;
import android.content.*;
import java.text.SimpleDateFormat;
import java.util.*;
final class Store {
    static SharedPreferences prefs(Context c) {return c.getSharedPreferences("deye",Context.MODE_PRIVATE);}
    static boolean cloud(Context c){return prefs(c).getBoolean("cloud",false);}
    static boolean configured(Context c) {return cloud(c)?Cloud.configured(c):!prefs(c).getString("ip","").isEmpty();}
    static synchronized void mode(Context c,boolean cloud){if(cloud(c)!=cloud){prefs(c).edit().putBoolean("cloud",cloud).remove("time").remove("error").apply();}}
    static synchronized void saveCloud(Context c,String email,String id,String secret,String password,long station)throws Exception{Cloud.save(c,email,id,secret,password,station);prefs(c).edit().putBoolean("cloud",true).remove("time").remove("error").apply();}
    static synchronized void saveConfig(Context c,String ip,int port,long serial,int unit) {
        prefs(c).edit().remove("time").remove("error").putBoolean("cloud",false).putString("ip",ip).putInt("port",port).putLong("serial",serial).putInt("unit",unit).apply();
    }
    static boolean refresh(Context c){return refresh(c,false);}
    static synchronized boolean refresh(Context c,boolean force) {
        SharedPreferences p=prefs(c);
        if(!configured(c)) return false;
        if(!force&&p.getLong("time",0)>System.currentTimeMillis()-2000 && p.getString("error","").isEmpty()) return true;
        try {
            if(cloud(c))return Cloud.refresh(c,p);
            int[] r=Solarman.read(p.getString("ip",""),p.getInt("port",8899),p.getLong("serial",0),p.getInt("unit",1),150,42);
            Solarman.Reading d=Solarman.single(r);
            p.edit().putInt("soc",d.soc).putInt("pv",d.pv).putInt("load",d.load).putInt("grid",d.grid).putInt("battery",d.battery).putFloat("volts",(float)d.volts).putLong("time",d.time).remove("error").apply();return true;
        } catch(Exception e) {
            String message=e.getMessage();p.edit().putString("error",message==null?e.getClass().getSimpleName():message).apply();return false;
        }
    }
    static String watts(int v) {return v==Cloud.MISSING?"—":v+" Вт";}
    static String signed(int v) {return v==Cloud.MISSING?"—":(v>0?"+":"")+v+" Вт";}
    static String status(Context c) {
        SharedPreferences p=prefs(c);if(!configured(c))return "Откройте настройки";
        long t=p.getLong("time",0);String e=p.getString("error","");
        String stamp=t==0?"нет данных":new SimpleDateFormat("HH:mm:ss",Locale.getDefault()).format(new Date(t));
        String mode=cloud(c)?"Облако · ":"Wi-Fi · ";
        if(!e.isEmpty())return mode+"нет связи · "+stamp;
        if(t==0)return "Ожидание данных";
        return mode+(System.currentTimeMillis()-t>(cloud(c)?900000:120000)?"устарело · ":"")+stamp;
    }
}