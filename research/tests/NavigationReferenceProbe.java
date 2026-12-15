import btools.util.CheapRuler;
import btools.util.CheapAngleMeter;

public final class NavigationReferenceProbe {
    private static int checks, failures;
    private static int lon(double x) { return (int)Math.round((x + 180) * 1e6); }
    private static int lat(double x) { return (int)Math.round((x + 90) * 1e6); }
    private static void check(String name, boolean condition, double actual) {
        checks++;
        if (!condition) failures++;
        System.out.printf(java.util.Locale.ROOT, "%s %s actual=%.6f%n", condition ? "PASS" : "FAIL", name, actual);
    }
    public static void main(String[] args) {
        double d = CheapRuler.distance(lon(37.6),lat(55.75),lon(37.6),lat(55.75));
        check("same_point",d==0,d);
        d = CheapRuler.distance(lon(37.6),lat(55.75),lon(37.6),lat(55.76));
        check("moscow_0.01_deg_north",d>1100 && d<1130,d);
        int[] end = CheapRuler.destination(lon(37.6),lat(55.75),1000,90);
        d = CheapRuler.distance(lon(37.6),lat(55.75),end[0],end[1]);
        check("east_destination_roundtrip",Math.abs(d-1000)<2,d);
        d = CheapAngleMeter.getDifferenceFromDirection(359,1);
        check("bearing_wrap_difference",d==2,d);
        d = CheapAngleMeter.normalize(-360);
        check("normalize_negative_full_turn",d==0,d);
        d = CheapRuler.distance(lon(179.99),lat(65),lon(-179.99),lat(65));
        check("chukotka_antimeridian",d>800 && d<1100,d);
        d = CheapAngleMeter.getDirection(lon(37.6),lat(55.75),lon(37.61),lat(55.76));
        check("latitude_scaled_bearing",d>28 && d<31,d);
        try { d = CheapRuler.distance(lon(0),lat(90),lon(0),lat(90)); check("north_pole",d==0,d); }
        catch (RuntimeException e) { check("north_pole",false,Double.NaN); }
        System.out.println("SUMMARY checks="+checks+" failures="+failures);
        if (failures!=0) System.exit(1);
    }
}
