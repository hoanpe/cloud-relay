package dev.mayrelay.net;

import java.util.Map;
import org.webrtc.RTCStats;
import org.webrtc.RTCStatsReport;

/** Negative numbers denote unavailable values. RTT is not end-to-end latency. */
public final class VideoStats {
    public String codec="",encoder="",limitation="";
    public int width=-1,height=-1,rtt=-1,kbps=-1,receiveFps=-1,receiveMs=-1;
    public long encoded=-1,sent=-1,bytes=-1;
    public double fps=-1,loss=-1,timestampUs;
    public Boolean powerEfficient;
    private static double n(Map<String,Object> values,String key){
        Object o=values.get(key);
        return o instanceof Number ? ((Number)o).doubleValue() : -1;
    }
    static VideoStats read(RTCStatsReport report, VideoStats prev) {
        VideoStats v=new VideoStats();
        v.timestampUs=report.getTimestampUs();
        Map<String,RTCStats> all=report.getStatsMap();
        for(RTCStats stat:all.values()) {
            Map<String,Object> m=stat.getMembers();
            switch(stat.getType()) {
                case "outbound-rtp":
                    if(!"video".equals(m.get("kind")))break;
                    v.encoded=(long)n(m,"framesEncoded");
                    v.sent=(long)n(m,"framesSent");v.bytes=(long)n(m,"bytesSent");
                    v.width=(int)n(m,"frameWidth");v.height=(int)n(m,"frameHeight");
                    v.fps=n(m,"framesPerSecond");
                    v.encoder=String.valueOf(m.getOrDefault("encoderImplementation",""));
                    v.limitation=String.valueOf(m.getOrDefault("qualityLimitationReason",""));
                    if(m.get("powerEfficientEncoder") instanceof Boolean)
                        v.powerEfficient=(Boolean)m.get("powerEfficientEncoder");
                    RTCStats c=all.get(String.valueOf(m.get("codecId")));
                    if(c!=null)v.codec=String.valueOf(c.getMembers().getOrDefault("mimeType","")).replace("video/","");
                    break;
                case "candidate-pair":
                    if(Boolean.TRUE.equals(m.get("nominated")) && n(m,"currentRoundTripTime")>=0)
                        v.rtt=(int)Math.round(n(m,"currentRoundTripTime")*1000);
                    break;
                case "remote-inbound-rtp":
                    if("video".equals(m.get("kind")))v.loss=n(m,"fractionLost");
                    break;
            }
        }
        double dt=(v.timestampUs-prev.timestampUs)/1e6;
        if(dt>0 && prev.bytes>=0 && v.bytes>=prev.bytes) {
            v.kbps=(int)Math.round((v.bytes-prev.bytes)*.008/dt);
            if(v.fps<0 && prev.encoded>=0 && v.encoded>=prev.encoded)v.fps=(v.encoded-prev.encoded)/dt;
        }
        return v;
    }
}
