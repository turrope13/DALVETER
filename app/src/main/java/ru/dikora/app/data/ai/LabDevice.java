package ru.dikora.app.data.ai;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import java.security.*;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;
import java.util.UUID;
import static java.nio.charset.StandardCharsets.UTF_8;

final class LabDevice {
    private static final String ALIAS = "dalveter.r59.v1";
    private static KeyStore store() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        return ks;
    }
    static synchronized String enroll() throws Exception {
        KeyStore ks = store();
        if (!ks.containsAlias(ALIAS)) {
            KeyPairGenerator gen = KeyPairGenerator.getInstance("EC", "AndroidKeyStore");
            gen.initialize(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN)
                .setAlgorithmParameterSpec(new ECGenParameterSpec("secp256r1"))
                .setDigests(KeyProperties.DIGEST_SHA256).build());
            gen.generateKeyPair();
        }
        return Base64.getEncoder().encodeToString(ks.getCertificate(ALIAS).getPublicKey().getEncoded());
    }
    static String authorization(byte[] body) throws Exception {
        KeyStore ks = store();
        if (!ks.containsAlias(ALIAS)) return null;
        return sign(ks.getCertificate(ALIAS).getPublicKey(), (PrivateKey)ks.getKey(ALIAS,null), body);
    }
    static String sign(PublicKey pub, PrivateKey priv, byte[] body) throws Exception {
        long time = System.currentTimeMillis()/1000;
        String nonce = UUID.randomUUID().toString().replace("-", "");
        Signature signer = Signature.getInstance("SHA256withECDSA");
        signer.initSign(priv);
        signer.update(("DALVETER/v1/ask\n"+time+"\n"+nonce+"\n").getBytes(UTF_8));
        signer.update(body);
        Base64.Encoder enc = Base64.getEncoder();
        return "Dalveter "+enc.encodeToString(pub.getEncoded())+"."+time+"."+nonce+"."+enc.encodeToString(signer.sign());
    }
}