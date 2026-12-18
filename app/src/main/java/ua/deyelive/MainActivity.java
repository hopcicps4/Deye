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
    LinearLayout body; EditText ip,serial,port,unit,email,appId,appSecret,password,station,device; LinearLayout localFields,cloudFields; Spinner modeSelect; TextView cloudTitle,cloudHelp,cloudSaved,deviceLabel; Button portal; int lastProvider=-1; TextView reading,status; Button test,start; Spinner outageGroup; TextView outageSummary; ImageView dailyBar;
    final Handler handler=new Handler(Looper.getMainLooper());
    final Runnable uiTick=new Runnable(){public void run(){showReading();handler.postDelayed(this,2000);}};
    int dp(int v){return (int)(getResources().getDisplayMetrics().density*v+0.5f);}
    TextView text(String s,int size,int color){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);v.setPadding(0,dp(6),0,dp(6));body.addView(v);return v;}
    EditText field(String label,String value,boolean number){text(label,13,MUTED);EditText e=new EditText(this);e.setSingleLine(true);e.setTextColor(TEXT);e.setInputType(number?InputType.TYPE_CLASS_NUMBER:InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);e.setText(value);body.addView(e,new LinearLayout.LayoutParams(-1,-2));return e;}
    Button button(String label,Runnable click){Button b=new Button(this);b.setText(label);b.setAllCaps(false);body.addView(b,new LinearLayout.LayoutParams(-1,-2));b.setOnClickListener(v->click.run());return b;}
    @Override public void onCreate(Bundle s){super.onCreate(s);ScrollView scroll=new ScrollView(this);body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(22),dp(20),dp(22),dp(20));body.setBackgroundColor(0xff111b29);scroll.addView(body);setContentView(scroll);
        text("DEYE LIVE",28,GREEN);text("Локальный доступ + Deye Cloud",14,MUTED);reading=text("—",23,TEXT);status=text("",13,MUTED);
        SharedPreferences p=Store.prefs(this);
        text("Режим подключения",15,MUTED);
        modeSelect=new Spinner(this);
        String[] modes={"Только локальная сеть", "Deye Cloud — из любой сети", "Авто — Wi-Fi + Deye Cloud", "SOLARMAN OpenAPI"};
        ArrayAdapter<String> modesAdapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,modes);modesAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);modeSelect.setAdapter(modesAdapter);modeSelect.setSelection(Store.mode(this));body.addView(modeSelect);
        LinearLayout main=body;localFields=new LinearLayout(this);localFields.setOrientation(1);main.addView(localFields);body=localFields;
        text("Подключение · Deye Hybrid 1PH",19,TEXT);
        ip=field("IP логгера (как в SunPulse)",p.getString("ip",""),false);ip.setHint("192.168.1.x");
        port=field("TCP-порт",String.valueOf(p.getInt("port",8899)),true);
        serial=field("Серийный номер логгера",p.getLong("serial",0)==0?"":String.valueOf(p.getLong("serial",0)),true);
        unit=field("Modbus ID",String.valueOf(p.getInt("unit",1)),true);
        body=main;cloudFields=new LinearLayout(this);cloudFields.setOrientation(1);main.addView(cloudFields);body=cloudFields;
        cloudTitle=text("Deye Cloud · Европа",19,TEXT);
        cloudHelp=text("",13,MUTED);
        portal=button("Открыть кабинет разработчика Deye",()->{
            try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://developer.deyecloud.com/app")));}catch(Exception ex){Toast.makeText(this,"developer.deyecloud.com/app",Toast.LENGTH_LONG).show();}
        });
        email=field("Email или логин облачного аккаунта","",false);
        appId=field("APP ID","",false);
        appSecret=field("APP SECRET","",false);appSecret.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        password=field("Пароль облачного аккаунта","",false);password.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        station=field("ID станции (пусто — автопоиск)","",true);
        deviceLabel=text("Номер инвертора, не логгера (необязательно)",13,MUTED);
        device=new EditText(this);device.setSingleLine(true);device.setTextColor(TEXT);device.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);body.addView(device,new LinearLayout.LayoutParams(-1,-2));
        cloudSaved=text("",13,MUTED);
        body=main;
        modeSelect.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onItemSelected(android.widget.AdapterView<?> parent,android.view.View view,int position,long id){updateModeUi();}
            public void onNothingSelected(android.widget.AdapterView<?> parent){}
        });
        updateModeUi();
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
        text("Только чтение. Локальная сеть: 30 сек; облако: каждые 5 мин (Deye — ручной запрос раз в минуту). Данные зависят от времени загрузки логгера в облако. Разрешите фоновую работу в EMUI. Кнопка ↻ обновляет инвертор и график света.",13,MUTED);
        showReading();
    }
    void updateModeUi(){
        int mode=modeSelect.getSelectedItemPosition(),provider=mode==Store.SOLARMAN?Store.SOLARMAN:Store.DEYE;
        localFields.setVisibility(mode==Store.LOCAL||mode==Store.AUTO?0:8);cloudFields.setVisibility(mode==Store.LOCAL?8:0);
        if(lastProvider!=-1&&provider!=lastProvider){email.setText("");appId.setText("");appSecret.setText("");password.setText("");station.setText("");device.setText("");}
        lastProvider=provider;
        boolean solarman=provider==Store.SOLARMAN;
        cloudTitle.setText(solarman?"SOLARMAN OpenAPI":"Deye Cloud · Европа (EU)");
        cloudHelp.setText(solarman?"Ключи APP ID и APP SECRET от SOLARMAN должны быть активированы.":"Создайте своё приложение в кабинете разработчика Deye. Введите ключи и данные того аккаунта Deye Cloud, где видна станция.");
        portal.setVisibility(solarman?8:0);deviceLabel.setVisibility(solarman?8:0);device.setVisibility(solarman?8:0);
        cloudSaved.setText((solarman?Cloud.configured(this):DeyeCloud.configured(this))?"Ключи сохранены. Оставьте четыре поля пустыми, чтобы использовать их.":"Ключи хранятся на телефоне в зашифрованном виде.");
    }
    boolean save(){
        try{
            int mode=modeSelect.getSelectedItemPosition();
            boolean local=mode==Store.LOCAL||mode==Store.AUTO, cloud=mode!=Store.LOCAL;
            String address="";int pt=8899,u=1;long sn=0,sid=0;String login="",id="",secret="",pw="",dev="";
            boolean existing=false;
            if(local){
                address=ip.getText().toString().trim();String[] parts=address.split("\\.",-1);
                if(parts.length!=4)throw new Exception("Введите IPv4 логгера");int[] a=new int[4];for(int i=0;i<4;i++){if(!parts[i].matches("[0-9]{1,3}"))throw new Exception("Неверный IP");a[i]=Integer.parseInt(parts[i]);if(a[i]>255)throw new Exception("Неверный IP");}
                if(!(a[0]==10||a[0]==192&&a[1]==168||a[0]==172&&a[1]>=16&&a[1]<=31))throw new Exception("Нужен локальный IP (10.x, 172.16–31.x, 192.168.x)");
                pt=Integer.parseInt(port.getText().toString());u=Integer.parseInt(unit.getText().toString());sn=Long.parseLong(serial.getText().toString());
                if(pt<1||pt>65535||u<1||u>247||sn<1||sn>0xffffffffL)throw new Exception("Проверьте порт, серийный номер и Modbus ID");
            }
            if(cloud){
                login=email.getText().toString().trim();id=appId.getText().toString().trim();secret=appSecret.getText().toString().trim();pw=password.getText().toString();
                String st=station.getText().toString().trim();sid=st.isEmpty()?0:Long.parseLong(st);if(sid<0||!st.isEmpty()&&sid==0)throw new Exception("Неверный ID станции");
                dev=mode==Store.SOLARMAN?"":device.getText().toString().trim();
                if(!dev.isEmpty()&&!dev.matches("[a-zA-Z0-9_-]{1,64}"))throw new Exception("Неверный серийный номер инвертора");
                existing=login.isEmpty()&&id.isEmpty()&&secret.isEmpty()&&pw.isEmpty()&&(mode==Store.SOLARMAN?Cloud.configured(this):DeyeCloud.configured(this));
                if(!existing&&(login.isEmpty()||id.isEmpty()||secret.isEmpty()||pw.isEmpty()))throw new Exception("Заполните четыре поля облачного подключения");
            }
            if(cloud){if(existing)Store.selectCloud(this,mode,sid,dev);else Store.saveCloud(this,mode,login,id,secret,pw,sid,dev);}
            if(local){SharedPreferences p=Store.prefs(this);if(!address.equals(p.getString("ip",""))||pt!=p.getInt("port",8899)||sn!=p.getLong("serial",0)||u!=p.getInt("unit",1))Store.saveConfig(this,address,pt,sn,u);}
            Store.mode(this,mode);
            if(cloud){email.setText("");appId.setText("");appSecret.setText("");password.setText("");station.setText("");device.setText("");updateModeUi();}
            return true;
        }catch(Exception e){Toast.makeText(this,e.getMessage()==null?"Проверьте параметры":e.getMessage(),Toast.LENGTH_LONG).show();return false;}
    }
    void testConnection(){if(!save())return;test.setEnabled(false);status.setText("Проверяем связь…");new Thread(()->{boolean ok=Store.refresh(this,true);LiveWidget.render(this);runOnUiThread(()->{test.setEnabled(true);showReading();Toast.makeText(this,ok?"Связь установлена":"Нет связи. Проверьте сообщение о причине.",Toast.LENGTH_LONG).show();});}).start();}
    void toggleMonitoring(){if(MonitorService.running){stopService(new Intent(this,MonitorService.class));return;}if(!save())return;
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},9);
        startForegroundService(new Intent(this,MonitorService.class));
    }
    void showReading(){if(reading==null)return;if(outageSummary!=null){Outages.View v=Outages.view(this);outageSummary.setText(v.line+"\n"+v.next+"\n"+v.info);outageSummary.setTextColor(v.color);if(dailyBar!=null)dailyBar.setImageBitmap(Outages.bar(v));}SharedPreferences p=Store.prefs(this);if(p.getLong("time",0)>0){reading.setText("АКБ  "+(p.getInt("soc",Cloud.MISSING)==Cloud.MISSING?"—":p.getInt("soc",0)+"%")+"\nСолнце  "+Store.watts(p.getInt("pv",Cloud.MISSING))+"\nДом  "+Store.watts(p.getInt("load",Cloud.MISSING))+"\nСеть  "+(Store.voltageFresh(this)?Math.round(p.getFloat("volts",0))+" В · ":"")+Store.signed(p.getInt("grid",Cloud.MISSING)));}else reading.setText("АКБ —%\nСолнце —\nДом —\nСеть —");String err=p.getString("error","");status.setText(Store.status(this)+(err.isEmpty()?"":"\n"+err));start.setText(MonitorService.running?"Остановить автообновление":"Включить автообновление");}
    @Override protected void onResume(){super.onResume();handler.post(uiTick);}
    @Override protected void onPause(){handler.removeCallbacks(uiTick);super.onPause();}
}