package ua.deyelive;
import android.content.*;
import android.graphics.*;
import java.io.*;
import java.net.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import javax.net.ssl.HttpsURLConnection;
final class Outages {
    static final String URL="https://oblenergo.cv.ua/shutdowns/";
    static final ZoneId KYIV=kyivZone();
    static ZoneId kyivZone(){try{return ZoneId.of("Europe/Kyiv");}catch(java.time.DateTimeException e){return ZoneId.of("Europe/Kiev");}}
    static final int GREEN=0xff5be4a2,RED=0xfff58d89,YELLOW=0xffffd27d,GRAY=0xff72869b;
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("outages",0);}
    static int group(Context c){return prefs(c).getInt("group",0);}
    static synchronized void select(Context c,int group){if(group!=group(c))prefs(c).edit().clear().putInt("group",group).apply();}
    static String fetch(String url)throws Exception{
        HttpsURLConnection h=(HttpsURLConnection)new URL(url).openConnection();h.setConnectTimeout(5000);h.setReadTimeout(5000);h.setInstanceFollowRedirects(false);h.setRequestProperty("User-Agent","DeyeLive/0.5 (personal schedule viewer)");h.setRequestProperty("Accept","text/html");
        try{int code=h.getResponseCode();if(code!=200)throw new IOException("HTTP "+code);
        try(InputStream in=h.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(out.size()+n>2000000)throw new IOException("Большой ответ");out.write(b,0,n);}return out.toString("UTF-8");}}finally{h.disconnect();}
    }
    static void refresh(Context c){refresh(c,false);}
    static synchronized boolean refresh(Context c,boolean force){
        SharedPreferences p=prefs(c);int g=group(c);if(g==0)return true;long now=System.currentTimeMillis();long last=p.getLong("attempt",0);if(!force&&now>=last&&now-last<300000)return !p.contains("error")&&p.getLong("checked",0)>0;
        p.edit().putLong("attempt",now).apply();LocalDate date=LocalDate.now(KYIV);
        try{
            String today=ScheduleParser.parse(fetch(URL),g,date);
            p.edit().putString("day",date.toString()).putString("today",today).putLong("checked",System.currentTimeMillis()).remove("error").apply();
            try{String tomorrow=ScheduleParser.parse(fetch(URL+"?next"),g,date.plusDays(1));p.edit().putString("tomorrowDay",date.plusDays(1).toString()).putString("tomorrow",tomorrow).apply();}
            catch(Exception e){p.edit().remove("tomorrowDay").remove("tomorrow").apply();}
            return true;
        }catch(Exception e){p.edit().putString("error","Источник недоступен").apply();return false;}
    }
    static class View {
        String line,next,info,slots="";int color=GRAY,slot;
    }
    static View view(Context c){
        View v=new View();SharedPreferences p=prefs(c);int g=group(c);ZonedDateTime now=ZonedDateTime.now(KYIV);v.slot=now.getHour()*2+now.getMinute()/30;
        if(g==0){v.line="График света";v.next="Выберите группу в приложении";v.info="Чернівціобленерго";return v;}
        String day=now.toLocalDate().toString();String today=p.getString("day","").equals(day)?p.getString("today",""):"";
        v.info="Группа "+g+" · Киев";
        if(today.length()!=48){v.line="Нет графика на сегодня";v.next=p.contains("error")?"Источник недоступен":"Ожидание обновления";return v;}
        v.slots=today;char state=today.charAt(v.slot);
        long age=System.currentTimeMillis()-p.getLong("checked",0);boolean stale=age>3600000||p.contains("error");
        v.line="По графику: "+(state=='1'?"свет есть":state=='0'?"света нет":"возможно свет");v.color=stale?GRAY:state=='1'?GREEN:state=='0'?RED:YELLOW;
        String tomorrow=p.getString("tomorrowDay","").equals(now.toLocalDate().plusDays(1).toString())?p.getString("tomorrow",""):"";
        v.next=ScheduleParser.next(today,tomorrow,v.slot);
        v.info="Гр. "+g+" · "+(stale?"не обновлён · ":"")+"Киев "+Instant.ofEpochMilli(p.getLong("checked",0)).atZone(KYIV).format(DateTimeFormatter.ofPattern("HH:mm"));
        if(stale)v.next="Старый график: "+v.next;
        return v;
    }
    static Bitmap bar(View v){
        Bitmap b=Bitmap.createBitmap(480,20,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);Paint p=new Paint();
        for(int i=0;i<48;i++){char s=v.slots.length()==48?v.slots.charAt(i):'?';p.setColor(s=='1'?GREEN:s=='0'?RED:s=='3'?YELLOW:0xff30445b);c.drawRect(i*10,2,i*10+9,18,p);}
        p.setColor(0xffffffff);c.drawRect(v.slot*10,0,v.slot*10+2,20,p);return b;
    }
}