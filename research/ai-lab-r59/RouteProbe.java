package ru.dikora.app.data.ai;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,manifest=Config.NONE)
public class RouteProbe {
 @Test public void live() throws Exception {
   assertFalse(R59Route.verify("false","AA=="));
   java.util.concurrent.FutureTask<java.net.URL> f=new java.util.concurrent.FutureTask<>(R59Route::resolve);
   new Thread(f).start();
   java.net.URL endpoint=f.get(25,java.util.concurrent.TimeUnit.SECONDS);
   assertNotNull(endpoint);
   assertEquals("/v1/ask",endpoint.getPath());
   System.out.println("Android signed discovery PASS");
 }
}