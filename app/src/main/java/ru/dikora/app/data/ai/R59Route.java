package ru.dikora.app.data.ai;

import java.io.*;
import java.net.URL;
import java.security.*;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.UUID;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;
import static java.nio.charset.StandardCharsets.UTF_8;

public final class R59Route {
    public static final String DIRECTORY = "https://ntfy.sh/dv59-3ca3572ab038ee2bb331ebbdc2d32a98da1ced84/json?poll=1&since=latest";
    private static final String KEY = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEMh/6VMAWGeWqW1GO6A88chSzqd07s3OZfoBSsJ5xJTgJKgQfiThJO6BJ60+4I74HSh9/bdSJxl9TRwoua43wNA==";
    private static String origin;
    private static long until;

    static boolean verify(String payload, String proof) {
        try {
            PublicKey pub = KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(KEY)));
            Signature signer = Signature.getInstance("SHA256withECDSA");
            signer.initVerify(pub);
            signer.update(payload.getBytes(UTF_8));
            return signer.verify(Base64.getDecoder().decode(proof));
        } catch (Exception e) { return false; }
    }

    private static JSONObject read(String url) throws Exception {
        HttpsURLConnection c = (HttpsURLConnection)new URL(url).openConnection();
        c.setInstanceFollowRedirects(false);
        c.setUseCaches(false);
        c.setConnectTimeout(3500);
        c.setReadTimeout(4000);
        try {
            if(c.getResponseCode()!=200) throw new IOException();
            try(InputStream in=c.getInputStream()){
                ByteArrayOutputStream out=new ByteArrayOutputStream();
                byte[] buf=new byte[1024];
                int n;
                while((n=in.read(buf))!=-1){
                    if(out.size()+n>8192)throw new IOException();
                    out.write(buf,0,n);
                }
                return new JSONObject(new String(out.toByteArray(),UTF_8));
            }
        } finally { c.disconnect(); }
    }

    static synchronized void invalidate(){origin=null;until=0;}
    public static synchronized URL resolve(){
        for(int i=0;i<2;i++){
            boolean cached=origin!=null && until>System.currentTimeMillis()/1000;
            try {
                if(!cached){
                    String[] m=read(DIRECTORY).getString("message").split("\\|",-1);
                    if(m.length!=3 || !m[0].matches("https://[a-z0-9-]{1,63}\\.app\\.lhr\\.life") ||
                        !verify(m[0]+"|"+m[1],m[2]))throw new IOException();
                    long ttl=Long.parseLong(m[1])-System.currentTimeMillis()/1000;
                    if(ttl<5||ttl>1260)throw new IOException();
                    origin=m[0];until=Long.parseLong(m[1]);
                }
                String path="/v1/probe/"+UUID.randomUUID().toString().replace("-","");
                if(!verify(origin+"|"+path,read(origin+path).getString("proof")))throw new IOException();
                return new URL(origin+"/v1/ask");
            } catch(Exception e){invalidate();if(!cached)return null;}
        }
        return null;
    }
}