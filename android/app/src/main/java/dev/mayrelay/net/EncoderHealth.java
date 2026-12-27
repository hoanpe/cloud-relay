package dev.mayrelay.net;

/** Watches the local encoder counter. Losing the peer is a transport problem.
 * Only a connected peer with a measurable silent encoder needs a codec fallback. */
final class EncoderHealth {
    private long previous=-1,changedAt;
    boolean stalled(long time,boolean active,long frames){
        if(!active||frames<0||frames!=previous){
            previous=active?frames:-1;
            changedAt=time;
            return false;
        }
        return time-changedAt>=8500;
    }
}
