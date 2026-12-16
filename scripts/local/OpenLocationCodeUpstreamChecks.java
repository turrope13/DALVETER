package com.google.openlocationcode;

import java.nio.file.Files;
import java.nio.file.Path;

/** Reproduce upstream integer and degree-conversion contracts separately. */
public final class OpenLocationCodeUpstreamChecks {
    public static void main(String[] args) throws Exception {
        int rows=0, differences=0, tenDigitDifferences=0;
        for (String line : Files.readAllLines(Path.of(args[0]))) {
            if (line.isBlank() || line.startsWith("#")) continue;
            String[] r=line.split(",",-1);
            if (r.length!=6) throw new AssertionError("Invalid fixture row: "+line);
            double lat=Double.parseDouble(r[0]), lon=Double.parseDouble(r[1]);
            long latInt=Long.parseLong(r[2]), lonInt=Long.parseLong(r[3]);
            int length=Integer.parseInt(r[4]);
            long[] ints=OpenLocationCode.degreesToIntegers(lat,lon);
            if ((ints[0]!=latInt && ints[0]!=latInt-1) || (ints[1]!=lonInt && ints[1]!=lonInt-1))
                throw new AssertionError("Integer conversion outside upstream tolerance: "+line);
            if (!r[5].equals(OpenLocationCode.encodeIntegers(latInt,lonInt,length)))
                throw new AssertionError("Exact integer encoding mismatch: "+line);
            String actual=OpenLocationCode.encode(lat,lon,length);
            if (!r[5].equals(actual)) {
                differences++;
                if(length==10) tenDigitDifferences++;
                System.out.printf("DEGREE_BOUNDARY_DIFFERENCE length=%d expected=%s actual=%s%n", length,r[5],actual);
            }
            rows++;
        }
        if(rows==0 || differences>rows*0.05)
            throw new AssertionError("Degree encoding exceeds upstream 5% comparison threshold");
        System.out.printf("UPSTREAM_INTEGER_PASS=%d DEGREE_DIFFERENCES=%d TEN_DIGIT_DIFFERENCES=%d TOTAL=%d%n", rows,differences,tenDigitDifferences,rows);
        int decoded=0;
        for (String line : Files.readAllLines(Path.of(args[1]))) {
            if(line.isBlank()||line.startsWith("#")) continue;
            String[] r=line.split(",",-1);
            if(r.length!=6) throw new AssertionError("Invalid decoding fixture");
            var a=OpenLocationCode.decode(r[0]);
            if(a.getLength()!=Integer.parseInt(r[1])) throw new AssertionError("Length mismatch: "+line);
            double[] actual={a.getSouthLatitude(),a.getWestLongitude(),a.getNorthLatitude(),a.getEastLongitude()};
            for(int i=0;i<4;i++) if(Math.abs(actual[i]-Double.parseDouble(r[i+2]))>=0.0000006)
                throw new AssertionError("Decoding bounds mismatch: "+line);
            decoded++;
        }
        if(decoded==0) throw new AssertionError("No decoding rows");
        System.out.println("UPSTREAM_DECODING_PASS="+decoded);
    }
}
