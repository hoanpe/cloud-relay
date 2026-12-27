package dev.mayrelay.net;

import android.os.SystemClock;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Proxy;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.Collection;
import java.util.List;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;

/**
 * Each pairing uses a fresh trust store. For manual entry the PC operator must
 * compare the certificate checksum before authorizing the first video offer.
 * A QR code can supply the full SHA-256 pin before the first request.
 */
final class Signaling implements X509TrustManager {
    static final class ApiError extends IOException {
        final String code;
        ApiError(String code) {super(code);this.code=code;}
    }
    final String ip;
    private final SSLSocketFactory sockets;
    private volatile String pin;
    long sentMs,receivedMs;
    private final javax.net.ssl.HostnameVerifier verifier=this::verify;
    private boolean verify(String host,javax.net.ssl.SSLSession session){
        try{
            String seen=Lan.hex(MessageDigest.getInstance("SHA-256").digest(session.getPeerCertificates()[0].getEncoded()));
            return ip.equals(host)&&!pin.isEmpty()&&pin.equals(seen);
        }catch(Exception e){return false;}
    }
    Signaling(String ip, String expectedHash) throws GeneralSecurityException {
        if(!Lan.allowed(ip)) throw new IllegalArgumentException("LAN");
        this.ip=ip;pin=expectedHash;
        SSLContext tls=SSLContext.getInstance("TLS");
        tls.init(null,new TrustManager[]{this},null);
        sockets=tls.getSocketFactory();
    }
    String check(){return Lan.check(pin);}
    @Override public X509Certificate[] getAcceptedIssuers(){return new X509Certificate[0];}
    @Override public void checkClientTrusted(X509Certificate[] chain,String type)throws CertificateException{
        throw new CertificateException("client");
    }
    @Override public synchronized void checkServerTrusted(X509Certificate[] chain,String type)throws CertificateException{
        if(chain==null || chain.length!=1)throw new CertificateException("Single LAN identity required");
        try{
            X509Certificate leaf=chain[0];
            leaf.checkValidity();
            leaf.verify(leaf.getPublicKey());
            Collection<List<?>> names=leaf.getSubjectAlternativeNames();
            boolean found=false;
            if(names!=null) for(List<?> entry:names) {
                if(entry.size()>1 && Integer.valueOf(7).equals(entry.get(0)) &&
                        (ip.equals(entry.get(1)) || ("10.0.2.2".equals(ip)&&"127.0.0.1".equals(entry.get(1)))))found=true;
            }
            if(!found)throw new CertificateException("LAN address changed");
            String actual=Lan.hex(MessageDigest.getInstance("SHA-256").digest(leaf.getEncoded()));
            if(pin.isEmpty())pin=actual;
            if(!pin.equals(actual))throw new CertificateException("Receiver changed");
        }catch(GeneralSecurityException e) { throw new CertificateException(e); }
    }
    JSONObject post(String endpoint,JSONObject input)throws IOException,JSONException{
        URL url=new URL("https://"+ip+":58642/v1/"+endpoint);
        HttpsURLConnection c=(HttpsURLConnection)url.openConnection(Proxy.NO_PROXY);
        boolean consumed=false;
        try {
            c.setSSLSocketFactory(sockets);
            c.setHostnameVerifier(verifier);
            c.setConnectTimeout(4500); c.setReadTimeout(6000);
            c.setInstanceFollowRedirects(false); c.setUseCaches(false);
            c.setRequestMethod("POST"); c.setDoOutput(true);
            c.setRequestProperty("Content-Type","application/json");
            byte[] bytes=input.toString().getBytes(StandardCharsets.UTF_8);
            c.setFixedLengthStreamingMode(bytes.length);
            // Bound clock error to the interval containing the receiver's timestamp.
            // Negotiating TLS and parsing the JSON afterwards are outside this interval.
            try(OutputStream out=c.getOutputStream()){
                sentMs=SystemClock.elapsedRealtime();
                out.write(bytes);
            }
            int rc=c.getResponseCode();
            receivedMs=SystemClock.elapsedRealtime();
            if(rc!=200 && rc!=400 && rc!=401 && rc!=403 && rc!=409 && rc!=429)
                throw new IOException("HTTP "+rc);
            try(InputStream in=rc==200?c.getInputStream():c.getErrorStream()){
                if(in==null)throw new IOException("No response");
                ByteArrayOutputStream result=new ByteArrayOutputStream();
                byte[] buf=new byte[4096];
                for(int n;(n=in.read(buf))!=-1;){
                    if(result.size()+n>98304)throw new IOException("Signalling response too large");
                    result.write(buf,0,n);
                }
                consumed=true;
                JSONObject res=new JSONObject(new String(result.toByteArray(),StandardCharsets.UTF_8));
                if(rc!=200)throw new ApiError(res.optString("error","network"));
                return res;
            }
        } finally {if(!consumed)c.disconnect();}
    }
}
