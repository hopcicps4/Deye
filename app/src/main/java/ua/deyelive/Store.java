package ua.deyelive;
import android.content.*;
import java.text.SimpleDateFormat;
import java.util.*;
final class Store {
    static SharedPreferences prefs(Context c) {return c.getSharedPreferences("deye",Context.MODE_PRIVATE);}
    static boolean configured(Context c) {return !prefs(c).getString("ip","").isEmpty();}
    static synchronized void saveConfig(Context c,String ip,int port,long serial,int unit) {
        prefs(c).edit().clear().putString("ip",ip).putInt("port",port).putLong("serial",serial).putInt("unit",unit).apply();
    }
    static synchronized boolean refresh(Context c) {
        SharedPreferences p=prefs(c);
        if(!configured(c)) return false;
        if(p.getLong("time",0)>System.currentTimeMillis()-2000 && p.getString("error","").isEmpty()) return true;
        try {
            int[] r=Solarman.read(p.getString("ip",""),p.getInt("port",8899),p.getLong("serial",0),p.getInt("unit",1),150,42);
            Solarman.Reading d=Solarman.single(r);
            p.edit().putInt("soc",d.soc).putInt("pv",d.pv).putInt("load",d.load).putInt("grid",d.grid).putInt("battery",d.battery).putFloat("volts",(float)d.volts).putLong("time",d.time).remove("error").apply();return true;
        } catch(Exception e) {
            String message=e.getMessage();p.edit().putString("error",message==null?e.getClass().getSimpleName():message).apply();return false;
        }
    }
    static String watts(int v) {return v+" Вт";}
    static String signed(int v) {return (v>0?"+":"")+v+" Вт";}
    static String status(Context c) {
        SharedPreferences p=prefs(c);if(!configured(c))return "Откройте настройки";
        long t=p.getLong("time",0);String e=p.getString("error","");
        String stamp=t==0?"нет данных":new SimpleDateFormat("HH:mm:ss",Locale.getDefault()).format(new Date(t));
        if(!e.isEmpty())return "Нет связи · "+stamp;
        if(t==0)return "Ожидание данных";
        return (System.currentTimeMillis()-t>120000?"Старые данные · ":"Обновлено · ")+stamp;
    }
}