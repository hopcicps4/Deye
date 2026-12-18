package ua.deyelive;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/** User-initiated, one-shot refresh. A JobService keeps longer HTTPS requests
 * outside the broadcast receiver's short execution window, without notifications. */
public final class RefreshJob extends JobService {
    private static final int JOB_ID=37019;
    private static final long PENDING_LIMIT=90000L, NOTICE_LIMIT=20000L;
    private static final String REQUEST="manual_refresh_request", NOTICE="manual_refresh_notice", DONE="manual_refresh_done";
    private static final ExecutorService WORK=Executors.newFixedThreadPool(2);
    private final Handler main=new Handler(Looper.getMainLooper());
    private Run active;

    private static SharedPreferences prefs(Context c){return Store.prefs(c);}
    static boolean pending(Context c){
        long age=System.currentTimeMillis()-prefs(c).getLong(REQUEST,0);
        return age>=0&&age<PENDING_LIMIT;
    }
    static String notice(Context c){
        long age=System.currentTimeMillis()-prefs(c).getLong(DONE,0);
        return age>=0&&age<NOTICE_LIMIT?prefs(c).getString(NOTICE,""):"";
    }
    static synchronized void request(Context c){
        if(pending(c))return;
        prefs(c).edit().putLong(REQUEST,System.currentTimeMillis()).remove(NOTICE).apply();
        LiveWidget.render(c);
        try{
            JobScheduler scheduler=c.getSystemService(JobScheduler.class);
            // No internet requirement: the local inverter can be reached on a LAN.
            JobInfo job=new JobInfo.Builder(JOB_ID,new ComponentName(c,RefreshJob.class))
                .setOverrideDeadline(0L).build();
            if(scheduler==null||scheduler.schedule(job)!=JobScheduler.RESULT_SUCCESS)
                finishState(c,"Не удалось обновить");
        }catch(RuntimeException e){finishState(c,"Не удалось обновить");}
    }
    private static synchronized void finishState(Context c,String message){
        prefs(c).edit().remove(REQUEST).putString(NOTICE,message).putLong(DONE,System.currentTimeMillis()).apply();
        LiveWidget.render(c);
    }
    private static final class Run{
        final JobParameters params;
        final AtomicInteger remaining=new AtomicInteger(2);
        volatile boolean inverter, schedule, cloudLimited;
        Run(JobParameters params){this.params=params;}
    }
    @Override public boolean onStartJob(JobParameters params){
        Run run=new Run(params);active=run;
        prefs(this).edit().putLong(REQUEST,System.currentTimeMillis()).apply();LiveWidget.render(this);
        WORK.execute(()->{
            try{
                if(Store.mode(this)==Store.SOLARMAN){
                    long age=System.currentTimeMillis()-Cloud.prefs(this).getLong("attempt",0);
                    run.cloudLimited=age>=0&&age<Cloud.PERIOD;
                }
                run.inverter=Store.refresh(this,true);
            }catch(RuntimeException ignored){}finally{complete(run);}
        });
        WORK.execute(()->{
            try{run.schedule=Outages.refresh(this,true);}
            catch(RuntimeException ignored){}finally{complete(run);}
        });
        return true;
    }
    private void complete(Run run){
        if(run.remaining.decrementAndGet()!=0)return;
        main.post(()->{
            if(active!=run)return;
            active=null;
            String message=!run.inverter&&!run.schedule?"Источники недоступны":
                !run.inverter?"Инвертор: нет связи":
                !run.schedule?"График не обновлён":
                run.cloudLimited?"Облако · интервал 5 мин":"";
            finishState(this,message);
            jobFinished(run.params,false);
        });
    }
    @Override public boolean onStopJob(JobParameters params){
        active=null;finishState(this,"Обновление прервано");
        return false;
    }
}