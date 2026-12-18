package ua.deyelive;
import android.content.*;
import org.json.*;
import javax.net.ssl.HttpsURLConnection;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** Official Deye OpenAPI, personal EU account, READ ONLY. */
final class DeyeCloud {
    static final String BASE="https://eu1-developer.deyecloud.com/v1.0";
    static final long PERIOD=300000L, MANUAL_PERIOD=60000L;
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("deye_cloud",Context.MODE_PRIVATE);}
    static boolean configured(Context c){return prefs(c).contains("credentials");}
    static void save(Context c,String login,String appId,String secret,String password,long station,String device)throws Exception{
        JSONObject auth=new JSONObject().put(login.contains("@")?"email":"username",login).put("appId",appId).put("appSecret",secret).put("password",Cloud.hash(password));
        String encrypted=Cloud.seal(auth.toString());
        prefs(c).edit().clear().putString("credentials",encrypted).putLong("station",station).putString("device",device).apply();
    }
    static final class ApiException extends IOException{
        final int status;ApiException(int status,String message){super(message);this.status=status;}
    }
    static JSONObject post(String path,JSONObject body,String token)throws Exception{
        HttpsURLConnection conn=(HttpsURLConnection)new URL(BASE+path).openConnection();
        conn.setConnectTimeout(7000);conn.setReadTimeout(7000);conn.setInstanceFollowRedirects(false);
        conn.setRequestMethod("POST");conn.setRequestProperty("Content-Type","application/json");conn.setRequestProperty("Accept","application/json");
        if(token!=null)conn.setRequestProperty("Authorization","Bearer "+token);
        conn.setDoOutput(true);
        try{
            try(OutputStream out=conn.getOutputStream()){out.write(body.toString().getBytes(StandardCharsets.UTF_8));}
            int status=conn.getResponseCode();
            if(status<200||status>=300)throw new ApiException(status,"Deye Cloud HTTP "+status);
            try(InputStream in=conn.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] b=new byte[4096];int n;
                while((n=in.read(b))!=-1){if(out.size()+n>1048576)throw new IOException("Ответ Deye Cloud слишком большой");out.write(b,0,n);}
                JSONObject obj=new JSONObject(out.toString("UTF-8"));
                if(!obj.optBoolean("success",false))throw new ApiException(0,"Deye Cloud отклонил запрос: "+obj.optString("code","?").replaceAll("[^a-zA-Z0-9_-]",""));
                return obj;
            }
        }finally{conn.disconnect();}
    }
    static String token(Context c)throws Exception{
        SharedPreferences p=prefs(c);long now=System.currentTimeMillis();
        if(p.contains("token")&&p.getLong("expires",0)>now+60000)return Cloud.unseal(p.getString("token",""));
        JSONObject auth=new JSONObject(Cloud.unseal(p.getString("credentials","")));String id=auth.getString("appId");auth.remove("appId");
        JSONObject r=post("/account/token?appId="+URLEncoder.encode(id,"UTF-8"),auth,null);
        String t=r.optString("accessToken","").trim();
        if(t.regionMatches(true,0,"Bearer ",0,7))t=t.substring(7).trim();
        if(t.isEmpty())throw new IOException("Deye Cloud: нет токена. Проверьте логин и ключи приложения.");
        long seconds=Math.max(120,Math.min(r.optLong("expiresIn",3600),5184000L));
        p.edit().putString("token",Cloud.seal(t)).putLong("expires",now+seconds*1000L).apply();return t;
    }
    static long station(Context c,String token)throws Exception{
        SharedPreferences p=prefs(c);long id=p.getLong("station",0);
        if(id>0)return id;
        JSONObject r=post("/station/list",new JSONObject().put("page",1).put("size",50),token);
        JSONArray list=r.optJSONArray("stationList");
        if(list==null||list.length()==0)throw new IOException("В Deye Cloud нет доступных станций. Проверьте аккаунт и регион EU.");
        if(list.length()!=1||r.optLong("total",list.length())!=1){
            StringBuilder text=new StringBuilder("Укажите ID своей станции: ");
            for(int i=0;i<Math.min(list.length(),10);i++){
                JSONObject item=list.getJSONObject(i);text.append(item.optLong("id")).append(" — ").append(item.optString("name")).append("; ");
            }
            throw new IOException(text.toString());
        }
        id=list.getJSONObject(0).getLong("id");if(id<=0)throw new IOException("Некорректный ID станции Deye");
        p.edit().putLong("station",id).apply();return id;
    }
    static String device(Context c,String token,long station)throws Exception{
        SharedPreferences p=prefs(c);
        String explicit=p.getString("device","");if(!explicit.isEmpty())return explicit;
        String known=p.getString("discovered_device","");if(!known.isEmpty())return known;
        long now=System.currentTimeMillis();
        if(now-p.getLong("device_attempt",0)<3600000L)return "";
        p.edit().putLong("device_attempt",now).apply();
        JSONObject r=post("/station/device",new JSONObject().put("stationIds",new JSONArray().put(station)).put("page",1).put("size",200),token);
        JSONArray list=r.optJSONArray("deviceListItems");if(list==null)return "";
        String found="";int count=0;
        for(int i=0;i<list.length();i++){JSONObject item=list.optJSONObject(i);if(item!=null&&"INVERTER".equalsIgnoreCase(item.optString("deviceType"))){found=item.optString("deviceSn","");count++;}}
        if(count!=1||found.isEmpty())return "";
        p.edit().putString("discovered_device",found).apply();return found;
    }
    static int value(JSONObject r,String key){return DeyeValues.number(r.optString(key,""));}
    static void copy(SharedPreferences from,SharedPreferences to){
        SharedPreferences.Editor e=to.edit().putString("source","deye").putLong("time",from.getLong("sample_time",0));
        for(String k:new String[]{"soc","pv","load","grid","battery"})e.putInt(k,from.getInt(k,Cloud.MISSING));
        if(from.contains("volts"))e.putFloat("volts",from.getFloat("volts",0)).putLong("voltage_time",from.getLong("voltage_time",0));else e.remove("volts").remove("voltage_time");
        e.remove("error").apply();
    }
    static boolean refresh(Context c,SharedPreferences data,boolean force)throws Exception{
        SharedPreferences p=prefs(c);long now=System.currentTimeMillis(),age=now-p.getLong("attempt",0);
        boolean blocked=p.getLong("backoff_until",0)>now;
        if(blocked||(age>=0&&age<(force?MANUAL_PERIOD:PERIOD))){
            if(p.contains("sample_time")&&!p.contains("last_error")){copy(p,data);return true;}
            throw new IOException(p.getString("last_error","Deye Cloud: подождите перед следующим запросом"));
        }
        p.edit().putLong("attempt",now).apply();
        try{
            String token=token(c);long station=station(c,token);
            JSONObject r=post("/station/latest",new JSONObject().put("stationId",station),token);
            long time=DeyeValues.timestamp(r.optString("lastUpdateTime",""),System.currentTimeMillis());
            if(time==0)throw new IOException("Deye Cloud не вернул время измерений");
            int soc=value(r,"batterySOC");if(soc<0||soc>100)soc=Cloud.MISSING;
            int pv=value(r,"generationPower"),load=value(r,"consumptionPower"),grid=value(r,"wirePower");
            if(grid==Cloud.MISSING)grid=value(r,"gridPower");
            if(pv<0)pv=Cloud.MISSING;if(load<0)load=Cloud.MISSING;
            if(soc==Cloud.MISSING&&pv==Cloud.MISSING&&load==Cloud.MISSING&&grid==Cloud.MISSING)throw new IOException("Deye Cloud не вернул показания");
            SharedPreferences.Editor edit=p.edit().putLong("sample_time",time).putInt("soc",soc).putInt("pv",pv).putInt("load",load).putInt("grid",grid).putInt("battery",value(r,"batteryPower")).remove("volts").remove("voltage_time").remove("last_error").remove("backoff_until");
            // Station summaries don't include voltage. Read the actual inverter if identifiable.
            try{
                String sn=device(c,token,station);
                if(!sn.isEmpty()){
                    JSONObject latest=post("/device/latest",new JSONObject().put("deviceList",new JSONArray().put(sn)).put("deviceType","INVERTER"),token);
                    JSONArray list=latest.optJSONArray("deviceDataList");
                    if(list!=null)for(int i=0;i<list.length();i++){
                        JSONObject item=list.optJSONObject(i);
                        if(item==null||!sn.equals(item.optString("deviceSn"))||item.optInt("deviceState",0)==3)continue;
                        long vt=DeyeValues.timestamp(item.optString("collectionTime",""),System.currentTimeMillis());
                        if(vt==0||Math.abs(vt-time)>300000L)continue;
                        JSONArray fields=item.optJSONArray("dataList");if(fields==null)continue;
                        for(int j=0;j<fields.length();j++){
                            JSONObject field=fields.optJSONObject(j);if(field==null)continue;
                            double volts=DeyeValues.voltage(field.optString("key",""),field.optString("unit",""),field.optString("value",""));
                            if(Double.isFinite(volts)){edit.putFloat("volts",(float)volts).putLong("voltage_time",vt);break;}
                        }
                    }
                }
            }catch(ApiException e){if(e.status==429)edit.putLong("backoff_until",System.currentTimeMillis()+300000L);}
            catch(Exception ignored){} // No voltage is safer than inventing it.
            edit.apply();copy(p,data);return true;
        }catch(Exception e){
            String msg=e.getMessage();if(msg==null)msg="Ошибка Deye Cloud";
            SharedPreferences.Editor edit=p.edit().putString("last_error",msg);
            if(e instanceof ApiException){int status=((ApiException)e).status;if(status==401)edit.remove("token").remove("expires");if(status==429||status>=500)edit.putLong("backoff_until",System.currentTimeMillis()+300000L);}
            edit.apply();throw e;
        }
    }
}