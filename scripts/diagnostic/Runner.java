import org.junit.runner.*;
import org.junit.runner.notification.*;
import java.util.*;
import java.nio.file.*;
public class Runner {
 public static void main(String[] args) throws Exception {
  JUnitCore core=new JUnitCore();
  core.addListener(new RunListener(){
   Set<Description> failed=new HashSet<>(),skipped=new HashSet<>();
   public void testFailure(Failure f){ failed.add(f.getDescription()); System.out.println("FAIL "+f.getDescription()); System.out.println(f.getTrace()); }
   public void testAssumptionFailure(Failure f){ skipped.add(f.getDescription()); System.out.println("SKIP "+f.getDescription()); }
   public void testIgnored(Description d){ System.out.println("IGNORE "+d); }
   public void testFinished(Description d){if(!failed.contains(d)&&!skipped.contains(d)) System.out.println("PASS "+d);}
  });
  List<Class<?>> tests=new ArrayList<>();
  for(String name: Files.readAllLines(Paths.get(args[0]))) tests.add(Class.forName(name));
  Result r=core.run(tests.toArray(new Class<?>[0]));
  System.out.printf("Run %d, failures %d, assumptions %d, ignored %d, ms %d%n",r.getRunCount(),r.getFailureCount(),r.getAssumptionFailureCount(),r.getIgnoreCount(),r.getRunTime());
  System.exit(r.wasSuccessful() ? 0 : 1);
 }
}
