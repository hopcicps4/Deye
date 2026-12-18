package ua.deyelive;
import android.content.*;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import org.json.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import javax.net.ssl.HttpsURLConnection;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
final class Cloud {
    static final String BASE="https://globalapi.solarmanpv.com";
    static final long PERIOD=300000L;
    static final int MISSING=Integer.MIN_VALUE;
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("cloud",Context.MODE_PRIVATE);}
    static SecretKey key() throws Exception {
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        if(!ks.containsAlias("deye_cloud_v1")){
            KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
            g.init(new KeyGenParameterSpec.Builder("deye_cloud_v1",KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());g.generateKey();
        }
        return (SecretKey)ks.getKey("deye_cloud_v1",null);
    }
    static String seal(String s)throws Exception{Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key());return Base64.encodeToString(c.getIV(),Base64.NO_WRAP)+"."+Base64.encodeToString(c.doFinal(s.getBytes(StandardCharsets.UTF_8)),Base64.NO_WRAP);}
    static String unseal(String s)throws Exception{String[] a=s.split("\\.",2);Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(a[0],Base64.NO_WRAP)));return new String(c.doFinal(Base64.decode(a[1],Base64.NO_WRAP)),StandardCharsets.UTF_8);}
    static String hash(String s)throws Exception{byte[] b=MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));StringBuilder out=new StringBuilder();for(byte v:b)out.append(String.format(java.util.Locale.ROOT,"%02x",v&255));return out.toString();}
    static boolean configured(Context c){return prefs(c).contains("credentials");}
    static synchronized void save(Context c,String email,String appId,String secret,String password,long station)throws Exception{
        JSONObject o=new JSONObject().put("email",email).put("appId",appId).put("appSecret",secret).put("password",hash(password));
        prefs(c).edit().clear().putString("credentials",seal(o.toString())).putLong("station",station).apply();
    }
    static JSONObject post(String path,JSONObject body,String token)throws Exception{
        HttpsURLConnection conn=(HttpsURLConnection)new URL(BASE+path).openConnection();
        conn.setConnectTimeout(7000);conn.setReadTimeout(7000);conn.setInstanceFollowRedirects(false);
        conn.setRequestMethod("POST");conn.setRequestProperty("Content-Type","application/json");conn.setRequestProperty("Accept","application/json");if(token!=null)conn.setRequestProperty("Authorization","Bearer "+token);conn.setDoOutput(true);
        try{
            try(OutputStream out=conn.getOutputStream()){out.write(body.toString().getBytes(StandardCharsets.UTF_8));}
            int code=conn.getResponseCode();if(code<200||code>=300)throw new IOException("SOLARMAN HTTP "+code);
            try(InputStream in=conn.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(out.size()+n>1048576)throw new IOException("Ответ слишком большой");out.write(b,0,n);}
                JSONObject r=new JSONObject(out.toString("UTF-8"));if(r.has("success")&&!r.optBoolean("success",false))throw new IOException("SOLARMAN отклонил запрос ("+r.optString("code","?")+")");return r;
            }
        }finally{conn.disconnect();}
    }
    static String token(Context c)throws Exception{
        SharedPreferences p=prefs(c);long now=System.currentTimeMillis();
        if(p.contains("token")&&p.getLong("expires",0)>now+60000)return unseal(p.getString("token",""));
        JSONObject auth=new JSONObject(unseal(p.getString("credentials","")));String appId=auth.getString("appId");auth.remove("appId");
        JSONObject r=post("/account/v1.0/token?appId="+URLEncoder.encode(appId,"UTF-8")+"&language=en",auth,null);
        String t=r.optString("access_token","");if(t.isEmpty())throw new IOException("Нет токена: проверьте доступ OpenAPI и учётные данные");
        long expires=r.optLong("expires_in",3600);expires=Math.max(60,Math.min(expires,8640000));
        p.edit().putString("token",seal(t)).putLong("expires",now+expires*1000L).apply();return t;
    }
    static int value(JSONObject r,String name){double n=r.optDouble(name,Double.NaN);return Double.isNaN(n)||Double.isInfinite(n)||Math.abs(n)>100000000?MISSING:(int)Math.round(n);}
    static synchronized boolean refresh(Context c,SharedPreferences data)throws Exception{
        SharedPreferences p=prefs(c);long now=System.currentTimeMillis(),last=p.getLong("attempt",0);
        if(now>=last&&now-last<PERIOD)return data.getLong("time",0)>0&&data.getString("error","").isEmpty();
        p.edit().putLong("attempt",now).commit();
        String t=token(c);long station=p.getLong("station",0);
        if(station<=0){
            JSONObject list=post("/station/v1.0/list?language=en",new JSONObject().put("page",1).put("size",50),t);
            JSONArray a=list.optJSONArray("stationList");
            if(a==null||a.length()==0)throw new IOException("В аккаунте нет доступных станций");
            if(a.length()!=1||list.optInt("total",a.length())!=1){StringBuilder s=new StringBuilder("Выберите ID станции: ");for(int i=0;i<Math.min(a.length(),10);i++){JSONObject v=a.getJSONObject(i);s.append(v.optLong("id")).append(" ").append(v.optString("name")).append("; ");}throw new IOException(s.toString());}
            station=a.getJSONObject(0).getLong("id");p.edit().putLong("station",station).apply();
        }
        JSONObject r;try{r=post("/station/v1.0/realTime?language=en",new JSONObject().put("stationId",station),t);}catch(IOException e){if(e.getMessage()!=null&&e.getMessage().contains("HTTP 401"))p.edit().remove("token").remove("expires").apply();throw e;}
        double ts=r.optDouble("lastUpdateTime",0);long time=ts>100000000000L?(long)ts:(long)(ts*1000);
        if(time<1000000000000L||time>now+300000L)throw new IOException("Нет корректного времени данных станции");
        int soc=value(r,"batterySoc");if(soc<0||soc>100)soc=MISSING;
        int grid=value(r,"wirePower");if(grid==MISSING)grid=value(r,"gridPower");
        data.edit().putInt("soc",soc).putInt("pv",value(r,"generationPower")).putInt("load",value(r,"usePower")).putInt("grid",grid).putInt("battery",value(r,"batteryPower")).remove("volts").remove("voltage_time").putString("source","solarman").putLong("time",time).remove("error").apply();return true;
    }
}