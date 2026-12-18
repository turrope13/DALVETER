package org.mapsforge.map.writer.osmosis;

import java.io.File;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.mapsforge.core.model.LatLong;
import org.mapsforge.core.model.Tile;
import org.mapsforge.core.util.MercatorProjection;
import org.mapsforge.map.datastore.Way;
import org.mapsforge.map.reader.MapFile;
import org.mapsforge.map.writer.model.MapWriterConfiguration;
import org.openstreetmap.osmosis.xml.common.CompressionMethod;
import org.openstreetmap.osmosis.xml.v0_6.XmlReader;

public final class SyntheticMapFixture {
    private static void require(boolean valid, String reason) {
        if (!valid) throw new IllegalStateException(reason);
    }
    private static Tile tile(double lat, double lon, int zoom) {
        return new Tile(
            (int) MercatorProjection.longitudeToTileX(lon, (byte) zoom),
            (int) MercatorProjection.latitudeToTileY(lat, (byte) zoom),
            (byte) zoom, 256);
    }
    private static boolean tagged(Way way, String key, String value) {
        return way.tags.stream().anyMatch(tag -> tag.key.equals(key) && tag.value.equals(value));
    }
    private static boolean monitor(Way way, boolean west) {
        for (LatLong[] ring : way.latLongs) {
            for (LatLong point : ring) {
                if (west != (point.longitude < -145.0)) return false;
            }
        }
        return true;
    }
    public static void main(String[] args) throws Exception {
        File osm = new File(args[0]);
        File map = new File(args[1]);
        var config = new MapWriterConfiguration();
        config.addOutputFile(map.getPath());
        config.setTagValues(true);
        config.loadTagMappingFile(null);
        config.addMapStartPosition("0,-145");
        config.addMapStartZoom("14");
        config.addBboxConfiguration("-0.012,-145.012,0.012,-144.988");
        config.addZoomIntervalConfiguration("14,14,15");
        config.addEncodingChoice("auto");
        config.setComment("DALVETER synthetic fixture (no OSM or real-world data)");
        config.setDataProcessorType("ram");
        config.setThreads(1);
        config.setBboxEnlargement(20);
        config.setPolygonClipping(true);
        config.setWayClipping(true);
        config.validate();
        var input = new XmlReader(osm, false, CompressionMethod.None);
        input.setSink(new MapFileWriterTask(config));
        input.run();
        require(map.isFile() && map.length() > 0 && map.length() < 1024 * 1024, "Missing or huge map output");
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(map.toPath())));
        System.out.printf("Generated %d bytes sha256=%s%n", map.length(), hash);
        MapFile readback = new MapFile(map);
        try {
            var info = readback.getMapFileInfo();
            require(info.fileVersion == 5 && info.zoomLevelMin == 14 && info.zoomLevelMax == 15, "Header version/zoom");
            require(info.startPosition != null && Math.abs(info.startPosition.latitude) < 1e-6 &&
                Math.abs(info.startPosition.longitude + 145) < 1e-6 && info.startZoomLevel == 14, "Header start");
            require(Math.abs(info.boundingBox.minLatitude + .012) < 1e-6 &&
                Math.abs(info.boundingBox.maxLatitude - .012) < 1e-6 &&
                Math.abs(info.boundingBox.minLongitude + 145.012) < 1e-6 &&
                Math.abs(info.boundingBox.maxLongitude + 144.988) < 1e-6, "Header bounding box");
            System.out.printf("Header PASS v%d zoom %d..%d start %s bounds %s%n",
                info.fileVersion, info.zoomLevelMin, info.zoomLevelMax, info.startPosition, info.boundingBox);
            for (int zoom : new int[]{14, 15}) {
                Tile upperLeft = tile(.011, -145.011, zoom);
                Tile lowerRight = tile(-.011, -144.989, zoom);
                var result = readback.readMapData(upperLeft, lowerRight);
                require(result != null, "Map read result is null at " + zoom);
                require(result.ways.stream().anyMatch(w -> tagged(w, "landuse", "grass")), "Missing grass");
                require(result.ways.stream().anyMatch(w -> tagged(w, "highway", "motorway") && monitor(w, true)), "Missing west motorway");
                require(result.ways.stream().anyMatch(w -> tagged(w, "natural", "water") && monitor(w, false)), "Missing east water");
                require(!readback.supportsTile(tile(0, -144.8, zoom)), "Outside control unexpectedly supported");
                System.out.printf("Geometry PASS z%d tiles [%d,%d]–[%d,%d], %d ways (grass/west road/east water)%n",
                    zoom, upperLeft.tileX, upperLeft.tileY, lowerRight.tileX, lowerRight.tileY, result.ways.size());
            }
        } finally {
            readback.close();
        }
        // The XML reader closes the writer sink in its finally block, and MapFile
        // is closed above. Report non-daemon threads before exiting this CLI.
        // An assertion/IO/close failure never reaches this success path.
        for (var entry : Thread.getAllStackTraces().entrySet()) {
            var thread = entry.getKey();
            if (thread == Thread.currentThread() || thread.isDaemon() || !thread.isAlive()) continue;
            System.out.printf("Remaining non-daemon JVM thread: %s (%s)%n", thread.getName(), thread.getState());
            for (var frame : java.util.Arrays.stream(entry.getValue()).limit(8).toList()) {
                System.out.println("  at " + frame);
            }
        }
        System.out.println("Validated fixture: writer sink and reader closed; exiting CLI");
        System.out.flush();
        if (System.out.checkError()) throw new IllegalStateException("Could not write validation report");
        System.exit(0);
    }
}
