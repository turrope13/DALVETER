import com.google.openlocationcode.OpenLocationCode;
import ru.dikora.app.data.map.FieldPlusCode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Random;

public final class FieldPlusCodeChecks {
    private static int checks;
    private static void check(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
        checks++;
    }
    private static void near(double actual, double expected, String label) {
        check(Math.abs(actual - expected) < 0.0000006, label + ": " + actual + " != " + expected);
    }
    public static void main(String[] args) throws Exception {
        check("8FVC2222+22".equals(FieldPlusCode.encode(47.0000625, 8.0000625)), "official Zurich example");
        check("4VCPPQGP+Q9".equals(FieldPlusCode.encode(-41.2730625,174.7859375)), "official southern example");
        check("22222222+22".equals(FieldPlusCode.encode(-89.9999375,-179.9999375)), "official extreme example");
        check(FieldPlusCode.decode(" 8fvc2222+22 ") != null, "case and trim");
        check(FieldPlusCode.decode("6FH32222+222") != null, "eleven digit full code");
        check(FieldPlusCode.decode("8FF22222+22") != null, "literal ASCII code");
        check(FieldPlusCode.decode("8\uFB0022222+22") == null, "reject a Unicode ligature that expands to two symbols");
        check(FieldPlusCode.decode("8FVC2222+2\uFB00") == null, "reject expansion in the suffix");
        for (String invalid : new String[]{null,"","22+22","222222+22","7FG49Q00+","8FVC2222+2","8FVC2222+2O","ZZZZZZZZ+ZZ","8FVC2222+22222222","a".repeat(33),"8FVC2222+22\n55"})
            check(FieldPlusCode.decode(invalid)==null,"invalid code: "+invalid);
        for (double[] invalid : new double[][]{{Double.NaN,0},{0,Double.POSITIVE_INFINITY},{90.0000001,0},{-90.0000001,0},{0,180.0000001},{0,-180.0000001}})
            check(FieldPlusCode.encode(invalid[0],invalid[1])==null,"invalid coordinates");
        check(FieldPlusCode.encode(0,180).equals(FieldPlusCode.encode(0,-180)),"antimeridian alias");
        check(FieldPlusCode.decode(FieldPlusCode.encode(90,180))!=null,"north pole");
        check(FieldPlusCode.decode(FieldPlusCode.encode(-90,-180))!=null,"south pole");
        Random random=new Random(75);
        for(int i=0;i<10000;i++) {
            double lat=-90+180*random.nextDouble(), lon=-180+360*random.nextDouble();
            String code=FieldPlusCode.encode(lat,lon);
            OpenLocationCode.CodeArea a=FieldPlusCode.decode(code);
            check(a!=null && a.getLength()==10,"valid roundtrip");
            check(lat>=a.getSouthLatitude()-1e-8 && lat<=a.getNorthLatitude()+1e-8 && lon>=a.getWestLongitude()-1e-8 && lon<=a.getEastLongitude()+1e-8,"cell contains sample");
            check(code.equals(FieldPlusCode.encode(a.getCenterLatitude(),a.getCenterLongitude())),"stable cell center");
        }
        System.out.println("DALVETER adapter and random assertions: "+checks);
        if(args.length==2) {
            int enc=0, dec=0;
            for(String line:Files.readAllLines(Path.of(args[0]))) {
                if(line.isBlank()||line.startsWith("#")) continue;
                String[] r=line.split(",",-1);
                if(r.length!=6) throw new AssertionError("encoding row: "+line);
                String actual;
                try {actual=OpenLocationCode.encode(Double.parseDouble(r[0]),Double.parseDouble(r[1]),Integer.parseInt(r[4]));}
                catch(IllegalArgumentException ex) {actual="";}
                check(actual.equals(r[5]),"upstream encoding: "+line); enc++;
            }
            for(String line:Files.readAllLines(Path.of(args[1]))) {
                if(line.isBlank()||line.startsWith("#")) continue;
                String[] r=line.split(",",-1);
                if(r.length!=6) throw new AssertionError("decoding row: "+line);
                OpenLocationCode.CodeArea a=OpenLocationCode.decode(r[0]);
                check(a.getLength()==Integer.parseInt(r[1]),"upstream length: "+line);
                near(a.getSouthLatitude(),Double.parseDouble(r[2]),line);
                near(a.getWestLongitude(),Double.parseDouble(r[3]),line);
                near(a.getNorthLatitude(),Double.parseDouble(r[4]),line);
                near(a.getEastLongitude(),Double.parseDouble(r[5]),line); dec++;
            }
            System.out.println("Upstream CSV cases: encoding="+enc+", decoding="+dec);
        }
        System.out.println("PASS total assertions: "+checks);
    }
}
