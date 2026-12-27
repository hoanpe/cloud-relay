package dev.mayrelay.net;

import android.os.SystemClock;
import android.util.Log;
import dev.mayrelay.render.Quality;
import dev.mayrelay.render.Stage;
import org.webrtc.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

final class RtcSender implements PeerConnection.Observer, AutoCloseable {
    private final Stage stage;
    private final PeerConnectionFactory factory;
    private final VideoSource video;
    private final VideoTrack track;
    private final PeerConnection pc;
    private final RtpSender sender;
    private final CompletableFuture<Boolean> gathered=new CompletableFuture<>();
    private volatile PeerConnection.PeerConnectionState state=PeerConnection.PeerConnectionState.NEW;
    private volatile VideoStats stats=new VideoStats();
    private final long started=SystemClock.elapsedRealtime();
    private volatile long disconnected;
    private Quality quality;
    private boolean answered;
    private long lastLog;
    private final EncoderHealth health=new EncoderHealth();

    RtcSender(Stage stage, boolean preferVp8) {
        this.stage=stage;
        PeerConnectionFactory.Options opt=new PeerConnectionFactory.Options();
        opt.networkIgnoreMask=PeerConnectionFactory.Options.ADAPTER_TYPE_CELLULAR
                |PeerConnectionFactory.Options.ADAPTER_TYPE_VPN|PeerConnectionFactory.Options.ADAPTER_TYPE_LOOPBACK;
        factory=PeerConnectionFactory.builder().setOptions(opt)
                .setVideoEncoderFactory(new DefaultVideoEncoderFactory(stage.context(),false,true))
                .setVideoDecoderFactory(new DefaultVideoDecoderFactory(stage.context()))
                .createPeerConnectionFactory();
        video=factory.createVideoSource(false);
        track=factory.createVideoTrack("may-video",video);
        PeerConnection.RTCConfiguration cfg=new PeerConnection.RTCConfiguration(Collections.emptyList());
        cfg.sdpSemantics=PeerConnection.SdpSemantics.UNIFIED_PLAN;
        cfg.bundlePolicy=PeerConnection.BundlePolicy.MAXBUNDLE;
        cfg.tcpCandidatePolicy=PeerConnection.TcpCandidatePolicy.DISABLED;
        cfg.disableIPv6OnWifi=true;cfg.maxIPv6Networks=0;
        pc=factory.createPeerConnection(cfg,this);
        if(pc==null){close();throw new IllegalStateException("PeerConnection");}
        RtpTransceiver t=pc.addTransceiver(track,new RtpTransceiver.RtpTransceiverInit(
                RtpTransceiver.RtpTransceiverDirection.SEND_ONLY,Collections.singletonList("may")));
        sender=t.getSender();
        var codecs=new ArrayList<>(factory.getRtpSenderCapabilities(MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO).codecs);
        codecs.sort(Comparator.comparingInt(c->{
            if(c.name.equalsIgnoreCase("H264"))return preferVp8?1:0;
            if(c.name.equalsIgnoreCase("VP8"))return preferVp8?0:1;
            return 2;
        }));
        t.setCodecPreferences(codecs);
        updateQuality();
    }
    private void updateQuality(){
        Quality q=stage.quality();
        if(q==quality)return;
        RtpParameters p=sender.getParameters();
        // The app owns the resolution and frame rate. Permit congestion control
        // to vary bitrate. Starting at the default WebRTC WAN rate can downscale
        // a 720p source to 180p before the first frame reaches the LAN.
        int startRate=q.kbps*800, minimum=Math.min(650000,q.kbps*300);
        for(RtpParameters.Encoding enc:p.encodings){
            enc.minBitrateBps=minimum;
            enc.maxBitrateBps=q.kbps*1000;
            enc.maxFramerate=q.fps;
        }
        p.degradationPreference=RtpParameters.DegradationPreference.MAINTAIN_FRAMERATE_AND_RESOLUTION;
        if(sender.setParameters(p))quality=q;
        pc.setBitrate(minimum,startRate,q.kbps*1000);
    }
    String offer() throws Exception {
        Sdp s=new Sdp();pc.createOffer(s,new MediaConstraints());
        SessionDescription desc=s.description.get(12,TimeUnit.SECONDS);
        Sdp local=new Sdp();pc.setLocalDescription(local,desc);
        local.set.get(12,TimeUnit.SECONDS);
        try{gathered.get(4,TimeUnit.SECONDS);}catch(java.util.concurrent.TimeoutException ignored){}
        String sdp=pc.getLocalDescription().description;
        // Some builds report candidates only through the observer.
        StringBuilder all=new StringBuilder(sdp);
        synchronized(hosts) {
            for(String host:hosts)if(!sdp.contains(host))all.append("a=").append(host).append("\r\n");
        }
        return all.toString();
    }
    void answer(String sdp,String ip)throws Exception {
        if(!Lan.validAnswer(sdp,ip))throw new IllegalArgumentException("LAN answer");
        Sdp remote=new Sdp();
        pc.setRemoteDescription(remote,new SessionDescription(SessionDescription.Type.ANSWER,sdp));
        remote.set.get(10,TimeUnit.SECONDS);
        answered=true;
        quality=null;
        updateQuality();
    }
    void startVideo(){
        stage.route(video.getCapturerObserver());
    }
    boolean stalled(){
        return health.stalled(SystemClock.elapsedRealtime(),answered&&connected(),stats.encoded);
    }
    boolean needsReset(){
        long now=SystemClock.elapsedRealtime();
        if(state==PeerConnection.PeerConnectionState.DISCONNECTED)return now-disconnected>6500;
        if(state==PeerConnection.PeerConnectionState.CONNECTED)return false;
        return state==PeerConnection.PeerConnectionState.FAILED || now-started>30000;
    }
    boolean connected(){return state==PeerConnection.PeerConnectionState.CONNECTED;}
    boolean hasAnswer(){return answered;}
    VideoStats stats(){return stats;}
    void sample(int receiveFps,int receiveMs){
        updateQuality();
        pc.getStats(report->{
            VideoStats v=VideoStats.read(report,stats);
            v.receiveFps=receiveFps;v.receiveMs=receiveMs;
            stats=v;
            if(v.encoded>0 && SystemClock.elapsedRealtime()-lastLog>10000){
                lastLog=SystemClock.elapsedRealtime();
                Log.i("CloudRelay","Video "+v.codec+" / "+v.encoder+" "+v.width+"x"+v.height+
                        " fps="+v.fps+" encoded="+v.encoded+" kbps="+v.kbps+" RTTms="+v.rtt);
            }
        });
    }

    @Override public void close(){
        stage.route(null);
        if(pc!=null)pc.dispose();
        track.dispose();video.dispose();factory.dispose();
    }

    private static final class Sdp implements SdpObserver {
        final CompletableFuture<SessionDescription> description=new CompletableFuture<>();
        final CompletableFuture<Boolean> set=new CompletableFuture<>();
        @Override public void onCreateSuccess(SessionDescription d){description.complete(d);}
        @Override public void onSetSuccess(){set.complete(true);}
        @Override public void onCreateFailure(String s){description.completeExceptionally(new IllegalStateException("Offer failed"));}
        @Override public void onSetFailure(String s){set.completeExceptionally(new IllegalStateException("SDP failed"));}
    }
    @Override public void onIceGatheringChange(PeerConnection.IceGatheringState s) {
        if(s==PeerConnection.IceGatheringState.COMPLETE)gathered.complete(true);
    }
    @Override public void onConnectionChange(PeerConnection.PeerConnectionState s){
        if(s==PeerConnection.PeerConnectionState.DISCONNECTED)disconnected=SystemClock.elapsedRealtime();
        state=s;
        Log.i("CloudRelay","WebRTC "+s);
    }
    @Override public void onSignalingChange(PeerConnection.SignalingState s){}
    @Override public void onIceConnectionChange(PeerConnection.IceConnectionState s){}
    @Override public void onIceConnectionReceivingChange(boolean value){}
    private final ArrayList<String> hosts=new ArrayList<>();
    @Override public void onIceCandidate(IceCandidate c){
        String[] parts=c.sdp.split(" +");
        if(parts.length>=8 && parts[2].equalsIgnoreCase("udp") && Lan.allowed(parts[4])
                && parts[7].equals("host"))synchronized(hosts){hosts.add(c.sdp.trim());}
    }
    @Override public void onIceCandidatesRemoved(IceCandidate[] c){}
    @Override public void onAddStream(MediaStream s){}
    @Override public void onRemoveStream(MediaStream s){}
    @Override public void onDataChannel(DataChannel c){c.close();}
    @Override public void onRenegotiationNeeded(){}
}
