package ua.deyelive;
import android.Manifest;
import android.app.*;
import android.appwidget.AppWidgetManager;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.text.InputType;
import android.widget.*;
public class MainActivity extends Activity {
    final int TEXT=0xffe1ebf5,MUTED=0xffa7b8cc,GREEN=0xff5be4a2;
    LinearLayout body; EditText ip,serial,port,unit,email,appId,appSecret,password,station; LinearLayout localFields,cloudFields; Switch cloudMode; TextView reading,status; Button test,start; Spinner outageGroup; TextView outageSummary; ImageView dailyBar;
    final Handler handler=new Handler(Looper.getMainLooper());
    final Runnable uiTick=new Runnable(){public void run(){showReading();handler.postDelayed(this,2000);}};
    int dp(int v){return (int)(getResources().getDisplayMetrics().density*v+0.5f);}
    TextView text(String s,int size,int color){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);v.setPadding(0,dp(6),0,dp(6));body.addView(v);return v;}
    EditText field(String label,String value,boolean number){text(label,13,MUTED);EditText e=new EditText(this);e.setSingleLine(true);e.setTextColor(TEXT);e.setInputType(number?InputType.TYPE_CLASS_NUMBER:InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);e.setText(value);body.addView(e,new LinearLayout.LayoutParams(-1,-2));return e;}
    Button button(String label,Runnable click){Button b=new Button(this);b.setText(label);b.setAllCaps(false);body.addView(b,new LinearLayout.LayoutParams(-1,-2));b.setOnClickListener(v->click.run());return b;}
    @Override public void onCreate(Bundle s){super.onCreate(s);ScrollView scroll=new ScrollView(this);body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(22),dp(20),dp(22),dp(20));body.setBackgroundColor(0xff111b29);scroll.addView(body);setContentView(scroll);
        text("DEYE LIVE",28,GREEN);text("Wi-Fi + SOLARMAN Cloud",14,MUTED);reading=text("—",23,TEXT);status=text("",13,MUTED);
        SharedPreferences p=Store.prefs(this);
        cloudMode=new Switch(this);cloudMode.setText("Облачный режим (из любой сети)");cloudMode.setChecked(Store.cloud(this));body.addView(cloudMode);
        LinearLayout main=body;localFields=new LinearLayout(this);localFields.setOrientation(1);main.addView(localFields);body=localFields;
        text("Подключение · Deye Hybrid 1PH",19,TEXT);
        ip=field("IP логгера (как в SunPulse)",p.getString("ip",""),false);ip.setHint("192.168.1.x");
        port=field("TCP-порт",String.valueOf(p.getInt("port",8899)),true);
        serial=field("Серийный номер логгера",p.getLong("serial",0)==0?"":String.valueOf(p.getLong("serial",0)),true);
        unit=field("Modbus ID",String.valueOf(p.getInt("unit",1)),true);
        body=main;cloudFields=new LinearLayout(this);cloudFields.setOrientation(1);main.addView(cloudFields);body=cloudFields;
        text("SOLARMAN OpenAPI · бесплатный доступ",19,TEXT);
        text("Нужны APP ID и APP SECRET от SOLARMAN. Запрашиваются у customerservice@solarmanpv.com. Данные вводятся только здесь.",13,MUTED);
        email=field("Email SOLARMAN","",false);appId=field("APP ID","",false);appSecret=field("APP SECRET","",false);appSecret.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        password=field("Пароль SOLARMAN","",false);password.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        station=field("ID станции (пусто — автопоиск)","",true);
        text(Cloud.configured(this)?"Облачные данные уже сохранены. Оставьте поля пустыми, чтобы использовать их.":"Вводите данные после активации OpenAPI.",13,MUTED);
        body=main;cloudMode.setOnCheckedChangeListener((v,on)->{localFields.setVisibility(on?8:0);cloudFields.setVisibility(on?0:8);});localFields.setVisibility(cloudMode.isChecked()?8:0);cloudFields.setVisibility(cloudMode.isChecked()?0:8);
        text("График света · Чернівціобленерго",19,TEXT);
        outageGroup=new Spinner(this);String[] groups=new String[19];groups[0]="Не выбрана";for(int i=1;i<groups.length;i++)groups[i]="Группа "+i;
        ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,groups);adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);outageGroup.setAdapter(adapter);outageGroup.setSelection(Math.max(0,Math.min(18,Outages.group(this))));body.addView(outageGroup);
        outageSummary=text("",14,MUTED);
        dailyBar=new ImageView(this);dailyBar.setScaleType(ImageView.ScaleType.FIT_XY);dailyBar.setContentDescription("График на сутки");body.addView(dailyBar,new LinearLayout.LayoutParams(-1,dp(12)));
        text("00:00              06:00              12:00              18:00              24:00",10,MUTED);
        Switch lockCard=new Switch(this);lockCard.setText("Тихая карточка на экране блокировки");lockCard.setChecked(Store.prefs(this).getBoolean("lock_card",false));body.addView(lockCard);
        lockCard.setOnCheckedChangeListener((v,on)->{Store.prefs(this).edit().putBoolean("lock_card",on).apply();if(MonitorService.running)startService(new Intent(this,MonitorService.class));});
        text("Карточка использует одно системное уведомление службы, без звука, вибрации и предупреждений. Если выключена, данные на экране блокировки скрыты. Видимость зависит от EMUI.",12,MUTED);
        button("Сохранить группу и обновить график",()->{int g=outageGroup.getSelectedItemPosition();new Thread(()->{Outages.select(this,g);Outages.refresh(this);LiveWidget.render(this);runOnUiThread(this::showReading);}).start();});
        text("График — план, не гарантия. Фактическое наличие сети определяется по свежему напряжению Deye, когда оно доступно.",12,MUTED);
        test=button("Сохранить и проверить связь",this::testConnection);
        start=button("Включить автообновление",this::toggleMonitoring);
        button("Добавить виджет на рабочий стол",()->{
            AppWidgetManager m=AppWidgetManager.getInstance(this);
            if(m.isRequestPinAppWidgetSupported())m.requestPinAppWidget(new ComponentName(this,LiveWidget.class),null,null);
            else Toast.makeText(this,"Главный экран → Виджеты → Deye Live",Toast.LENGTH_LONG).show();
        });
        text("Только чтение. Wi-Fi: 30 сек; облако: не чаще 5 мин. Разрешите фоновую работу в EMUI. Кнопка ↻ обновляет инвертор и график света; для облака действует интервал 5 минут. При потере связи остаются последние данные с временем.",13,MUTED);
        showReading();
    }
    boolean save(){
        try {
            if(cloudMode.isChecked()){
                String e=email.getText().toString().trim(),id=appId.getText().toString().trim(),secret=appSecret.getText().toString().trim(),pw=password.getText().toString(),st=station.getText().toString().trim();
                if(e.isEmpty()&&id.isEmpty()&&secret.isEmpty()&&pw.isEmpty()&&Cloud.configured(this)){if(!st.isEmpty()){long sid=Long.parseLong(st);if(sid<=0)throw new Exception("Неверный ID станции");Cloud.prefs(this).edit().putLong("station",sid).apply();}Store.mode(this,true);return true;}
                if(e.isEmpty()||id.isEmpty()||secret.isEmpty()||pw.isEmpty())throw new Exception("Заполните все четыре поля OpenAPI");
                long sid=st.isEmpty()?0:Long.parseLong(st);if(sid<0)throw new Exception("Неверный ID станции");
                Store.saveCloud(this,e,id,secret,pw,sid);email.setText("");appId.setText("");appSecret.setText("");password.setText("");station.setText("");return true;
            }
            String address=ip.getText().toString().trim();String[] parts=address.split("\\.",-1);
            if(parts.length!=4)throw new Exception("Введите IPv4 логгера");int[] a=new int[4];for(int i=0;i<4;i++){if(!parts[i].matches("[0-9]{1,3}"))throw new Exception("Неверный IP");a[i]=Integer.parseInt(parts[i]);if(a[i]>255)throw new Exception("Неверный IP");}
            if(!(a[0]==10||a[0]==192&&a[1]==168||a[0]==172&&a[1]>=16&&a[1]<=31))throw new Exception("Нужен локальный IP (10.x, 172.16–31.x, 192.168.x)");
            int pt=Integer.parseInt(port.getText().toString()),u=Integer.parseInt(unit.getText().toString());long sn=Long.parseLong(serial.getText().toString());
            if(pt<1||pt>65535||u<1||u>247||sn<1||sn>0xffffffffL)throw new Exception("Проверьте порт, серийный номер и Modbus ID");
            SharedPreferences p=Store.prefs(this);
            if(!address.equals(p.getString("ip",""))||pt!=p.getInt("port",8899)||sn!=p.getLong("serial",0)||u!=p.getInt("unit",1))Store.saveConfig(this,address,pt,sn,u);
            Store.mode(this,false);return true;
        }catch(Exception e){Toast.makeText(this,e.getMessage()==null?"Проверьте параметры":e.getMessage(),Toast.LENGTH_LONG).show();return false;}
    }
    void testConnection(){if(!save())return;test.setEnabled(false);status.setText("Проверяем связь…");new Thread(()->{boolean ok=Store.refresh(this);LiveWidget.render(this);runOnUiThread(()->{test.setEnabled(true);showReading();Toast.makeText(this,ok?"Связь установлена":"Нет связи. Проверьте сообщение о причине.",Toast.LENGTH_LONG).show();});}).start();}
    void toggleMonitoring(){if(MonitorService.running){stopService(new Intent(this,MonitorService.class));return;}if(!save())return;
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},9);
        startForegroundService(new Intent(this,MonitorService.class));
    }
    void showReading(){if(reading==null)return;if(outageSummary!=null){Outages.View v=Outages.view(this);outageSummary.setText(v.line+"\n"+v.next+"\n"+v.info);outageSummary.setTextColor(v.color);if(dailyBar!=null)dailyBar.setImageBitmap(Outages.bar(v));}SharedPreferences p=Store.prefs(this);if(p.getLong("time",0)>0){reading.setText("АКБ  "+(p.getInt("soc",Cloud.MISSING)==Cloud.MISSING?"—":p.getInt("soc",0)+"%")+"\nСолнце  "+Store.watts(p.getInt("pv",Cloud.MISSING))+"\nДом  "+Store.watts(p.getInt("load",Cloud.MISSING))+"\nСеть  "+(Store.cloud(this)?"":Math.round(p.getFloat("volts",0))+" В · ")+Store.signed(p.getInt("grid",Cloud.MISSING)));}else reading.setText("АКБ —%\nСолнце —\nДом —\nСеть —");String err=p.getString("error","");status.setText(Store.status(this)+(err.isEmpty()?"":"\n"+err));start.setText(MonitorService.running?"Остановить автообновление":"Включить автообновление");}
    @Override protected void onResume(){super.onResume();handler.post(uiTick);}
    @Override protected void onPause(){handler.removeCallbacks(uiTick);super.onPause();}
}