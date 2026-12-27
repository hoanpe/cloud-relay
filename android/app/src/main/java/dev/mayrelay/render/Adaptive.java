package dev.mayrelay.render;

/** Inputs are one-second observations. The controller selects only a video
 * configuration and tracking budget. It never sees or changes an avatar. */
public final class Adaptive {
    public static final String[] MODES={"auto","eco","balanced","high","custom"};
    public static final Quality[] LEVELS={
        new Quality(360,15,430),new Quality(360,24,600),new Quality(480,30,1050),
        Quality.BALANCED,new Quality(1080,30,4800),new Quality(1080,60,7800)
    };
    public static final int ECO=2,BALANCED=3,HIGH=4;
    public static int level(String mode,int suggested){
        return switch(mode){case "eco"->ECO;case "balanced"->BALANCED;case "high"->HIGH;default->suggested;};
    }
    public static int tracking(Quality q){return q.height<=360?8:q.height<=480?10:q.height<=720?15:q.fps>30?24:20;}
    public static int texture(Quality q){return q.height<=480?512:q.height<=720?1024:4096;}
    public static final class Load {
        public int delivered=-1,thermal=-1,encoderHeight=-1,rtt=-1,receiveFps=-1,receiveMs=-1;
        public float gpuMs=-1;
        public double loss=-1,encoded=-1;
        public boolean lowMemory,live;
    }
    private int ceiling,step,pressure,healthy,warmup,cooldown;
    private String fault="";
    public Adaptive(int recommendation){reset(recommendation);}
    public void reset(int recommendation){
        ceiling=step=Math.max(0,Math.min(LEVELS.length-1,recommendation));
        pressure=healthy=cooldown=0;warmup=5;fault="";
    }
    public Quality current(){return LEVELS[step];}
    public String warning(){return fault;}
    public int index(){return step;}
    public void warmup(){warmup=4;pressure=healthy=0;}
    public boolean tick(Load m,Quality target,boolean auto){
        boolean temp=m.thermal>=3,stress=m.lowMemory||temp;
        if(cooldown>0)cooldown--;
        if(warmup>0){warmup--;if(!stress)return false;}
        String issue=m.lowMemory?"memory":temp?"heat":
            m.gpuMs>880f/target.fps?"gpu":
            m.delivered>=0&&m.delivered<target.fps*.84?"fps":
            m.live&&(m.loss>.045||m.rtt>180)?"network":
            m.live&&(m.encoded>=0&&m.encoded<target.fps*.76||
                    m.encoderHeight>0&&m.encoderHeight<target.height*.82)?"encoder":
            m.live&&(m.receiveMs>250||m.receiveFps>=0&&m.receiveFps<target.fps*.75)?"receiver":"";
        if(!issue.isEmpty()){
            healthy=0;pressure++;
            if(pressure>=(stress?2:5)){
                fault=issue;
                if(auto&&step>0&&(cooldown==0||stress&&cooldown<8)){
                    step=Math.max(0,step-(m.thermal>=4?2:1));
                    pressure=0;cooldown=12;warmup=4;
                    return true;
                }
            }
        }else{
            pressure=Math.max(0,pressure-2);
            if(m.delivered>=target.fps*.92&&m.thermal<2&&(!m.live||(m.loss<.02&&m.rtt<110)))
                healthy++;
            else healthy=0;
            if(healthy>=6)fault="";
            if(auto&&healthy>=45&&cooldown==0&&step<ceiling){
                step++;healthy=0;warmup=5;cooldown=15;
                return true;
            }
        }
        return false;
    }
}
