package dev.mayrelay.net;

import android.os.Build;
import android.os.SystemClock;
import android.util.Log;
import dev.mayrelay.render.Stage;
import org.json.JSONObject;
import java.io.IOException;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import javax.net.ssl.SSLException;

/**
 * All native peer and HTTP transitions run on one worker. Each session owns one
 * sender and a single in-memory ticket. Never write the PIN, SDP or ticket to logs.
 */
public final class Relay {
    private final ScheduledThreadPoolExecutor worker=new ScheduledThreadPoolExecutor(1,r->new Thread(r,"May-Link"));
    private final Stage stage;
    private volatile Session active;
    private volatile String state="idle",check="";
    private volatile VideoStats stats=new VideoStats();
    public Relay(Stage stage){this.stage=stage;worker.setRemoveOnCancelPolicy(true);}
    public String state(){return state;}
    public String check(){return check;}
    public VideoStats stats(){return stats;}
    public boolean busy(){return active!=null;}

    public synchronized void connect(String ip,String code,String pin){
        if(active!=null || worker.isShutdown())return;
        if(!Lan.allowed(ip)){state="ip";return;}
        if(!code.matches("[0-9]{6}")){state="invalid_pin";return;}
        state="pairing";check=""; stats=new VideoStats();stage.frameClock.clear();
        Session s=new Session();
        active=s;
        worker.execute(()->s.start(ip,code,pin));
    }
    public synchronized void stop(){
        Session old=active;
        active=null;state="idle";check="";stats=new VideoStats();
        if(old!=null)stage.route(null);
        if(old!=null)worker.execute(old::close);
    }
    public synchronized void destroy(){
        stop();
        worker.execute(stage::close);
        worker.shutdown();
    }

    private final class Session {
        private Signaling signal;
        private RtcSender sender;
        private String ticket="",offer="";
        private long gen=-1;
        private boolean reset,preferVp8;
        private int failures;
        private long failedAt;
        private void publish(String value){
            synchronized(Relay.this){
                if(active!=this)return;
                if(!state.equals(value))Log.i("CloudRelay","Link "+value);
                state=value;
                if(signal!=null)check=signal.check();
                if(sender!=null)stats=sender.stats();
            }
        }
        private void finish(String reason){
            synchronized(Relay.this){
                if(active!=this)return;
                publish(reason);active=null;check="";stats=new VideoStats();
            }
            close();
        }
        void start(String ip,String code,String hash){
            try {
                signal=new Signaling(ip,hash);
                JSONObject msg=signal.post("pair",new JSONObject().put("code",code)
                        .put("device",Build.MANUFACTURER+" "+Build.MODEL));
                ticket=msg.getString("ticket");
                publish("confirm");
                schedule(500);
            }catch(Signaling.ApiError e){finish(e.code);}
            catch(SSLException e){finish("identity");}
            catch(Exception e){Log.w("CloudRelay","Pair "+e.getClass().getSimpleName());finish("network");}
        }
        private void schedule(int ms){
            synchronized(Relay.this){
                if(active==this)worker.schedule(this::poll,ms,TimeUnit.MILLISECONDS);
            }
        }
        private void drop(){
            if(sender!=null){sender.close();sender=null;}
            if(active==this)stats=new VideoStats();
            offer="";
        }
        private void close(){
            drop();
            if(!ticket.isEmpty())try{
                signal.post("poll",new JSONObject().put("ticket",ticket).put("command","bye"));
            }catch(Exception ignored){}finally{ticket="";}
        }
        private void poll(){
            if(active!=this)return;
            try{
                if(sender!=null && sender.stalled()){
                    if(preferVp8){finish("rtc");return;}
                    preferVp8=true;drop();reset=true;publish("retry");
                }else if(sender!=null && sender.needsReset()) {
                    drop();reset=true;publish("retry");
                }
                JSONObject query=new JSONObject().put("ticket",ticket).put("gen",gen);
                if(reset)query.put("command","reset");
                else if(sender!=null && sender.hasAnswer())query.put("command","ack");
                else if(!offer.isEmpty())query.put("sdp",offer);
                JSONObject msg=signal.post("poll",query);
                if(active==this&&msg.has("serverMs"))stage.frameClock.sample(signal.sentMs,msg.optLong("serverMs"),signal.receivedMs);
                if(active!=this)return;
                failedAt=0;failures=0;reset=false;
                long next=msg.optLong("gen",-1);
                if(next!=gen){drop();gen=next;}
                String status=msg.getString("state");
                switch(status){
                    case "confirm":case "waiting":
                        if(sender!=null)drop();
                        publish(status);schedule(800);return;
                    case "offer":
                        if(sender==null){
                            publish("negotiating");
                            sender=new RtcSender(stage,preferVp8);
                            offer=sender.offer();
                        }
                        schedule(75);return;
                    case "answering":
                        offer="";publish("negotiating");schedule(320);return;
                    case "active":
                        if(sender==null){reset=true;schedule(300);return;}
                        if(!sender.hasAnswer()){
                            sender.answer(msg.getString("sdp"),signal.ip);
                            synchronized(Relay.this){
                                if(active!=this)return;
                                sender.startVideo();
                            }
                        }
                        offer="";sender.sample(msg.optInt("receiveFps",-1),msg.optInt("receiveMs",-1));
                        publish(sender.connected()?"live":"negotiating");
                        schedule(1000);return;
                    default:finish("expired");
                }
            }catch(Signaling.ApiError e){finish(e.code);}
            catch(SSLException e){finish("identity");}
            catch(IOException e){
                long now=SystemClock.elapsedRealtime();
                if(failedAt==0)failedAt=now;
                if(now-failedAt>60000){finish("network");return;}
                if(now-failedAt>5000){drop();reset=true;}
                publish("retry");schedule(Math.min(4500,500*(++failures)));
            }catch(Exception e){
                Log.w("CloudRelay","Negotiation "+e.getClass().getSimpleName());
                if(preferVp8){finish("rtc");return;}
                drop();reset=true;preferVp8=true;publish("retry");schedule(1000);
            }
        }
    }
}
