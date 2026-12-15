import java.io.*;
import java.util.*;
import java.security.*;
import java.security.cert.X509Certificate;
import com.android.apksig.*;
public class DebugSign {
 public static void main(String[] args) throws Exception {
  File apk = new File(args[0]);
  KeyStore keys = KeyStore.getInstance(new File(System.getProperty("user.home"),".android/debug.keystore"),"android".toCharArray());
  String alias="androiddebugkey";
  X509Certificate cert=(X509Certificate)keys.getCertificate(alias);
  if(!cert.getSubjectX500Principal().getName().contains("CN=Android Debug")) throw new SecurityException();
  var debug = new ApkSigner.SignerConfig.Builder("AndroidDebugKey",(PrivateKey)keys.getKey(alias,"android".toCharArray()),List.of(cert)).build();
  new ApkSigner.Builder(List.of(debug)).setInputApk(new File("debug-unsigned.apk")).setOutputApk(apk)
   .setAlignmentPreserved(true).setV4SigningEnabled(false).build().sign();
  var result = new ApkVerifier.Builder(apk).build().verify();
  System.out.println("Verified="+result.isVerified()+" v2="+result.isVerifiedUsingV2Scheme()+" v3="+result.isVerifiedUsingV3Scheme()+" errors="+result.getAllErrors()+" warnings="+result.getWarnings());
  if(!result.isVerified() || !result.isVerifiedUsingV2Scheme() || !result.getSignerCertificates().equals(List.of(cert))) throw new SecurityException();
 }
}
