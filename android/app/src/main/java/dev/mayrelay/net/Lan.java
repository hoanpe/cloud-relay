package dev.mayrelay.net;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Locale;
import java.util.regex.Pattern;

/** Only numeric private addresses. Never pass arbitrary input to a name resolver. */
public final class Lan {
    private static final Pattern QUAD=Pattern.compile("(0|[1-9][0-9]{0,2})(\\.(0|[1-9][0-9]{0,2})){3}");
    private Lan() {}
    public static boolean allowed(String ip) {
        if(ip==null || !QUAD.matcher(ip).matches())return false;
        String[] parts=ip.split("\\.");
        byte[] bytes=new byte[4];
        for(int i=0;i<4;i++){
            int n=Integer.parseInt(parts[i]);
            if(n>255)return false;
            bytes[i]=(byte)n;
        }
        try {return InetAddress.getByAddress(bytes).isSiteLocalAddress();}
        catch(UnknownHostException impossible){return false;}
    }
    static String hex(byte[] hash) {
        StringBuilder s=new StringBuilder();
        for(byte b:hash)s.append(String.format(Locale.ROOT,"%02x",b&255));
        return s.toString();
    }
    public static String check(String hash) {
        if(hash.length()<10)return "";
        return hash.substring(0,10).toUpperCase(Locale.ROOT).replaceAll("..(?!$)","$0 ");
    }
    static boolean validAnswer(String sdp, String expectedIp) {
        int videos=0,candidates=0;
        for(String line:sdp.split("\\r?\\n")){
            if(line.startsWith("m=")){
                if(!line.startsWith("m=video ") || !line.contains(" UDP/TLS/RTP/SAVPF "))return false;
                videos++;
            }
            if(line.startsWith("a=remote-candidates:"))return false;
            if(line.startsWith("a=candidate:")){
                String[] terms=line.split(" +");
                if(terms.length!=8||!terms[2].equalsIgnoreCase("udp")||!terms[4].equals(expectedIp)
                        ||!terms[6].equals("typ")||!terms[7].equals("host"))return false;
                candidates++;
            }
        }
        return videos==1 && candidates>0;
    }
}
