package ru.dikora.app.ui.map;

import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mapsforge.core.graphics.TileBitmap;
import org.mapsforge.core.model.BoundingBox;
import org.mapsforge.core.model.LatLong;
import org.mapsforge.core.model.Tag;
import org.mapsforge.core.model.Tile;
import org.mapsforge.core.util.MercatorProjection;
import org.mapsforge.map.android.graphics.AndroidGraphicFactory;
import org.mapsforge.map.datastore.MapDataStore;
import org.mapsforge.map.datastore.MapReadResult;
import org.mapsforge.map.datastore.Way;
import org.mapsforge.map.layer.renderer.DatabaseRenderer;
import org.mapsforge.map.layer.renderer.RendererJob;
import org.mapsforge.map.model.DisplayModel;
import org.mapsforge.map.rendertheme.StreamRenderTheme;
import org.mapsforge.map.rendertheme.rule.RenderThemeFuture;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MapsforgeSyntheticRasterTest {
    private static final int SIZE = 256;
    private static final int MAGENTA = Color.MAGENTA;
    private static final int OVERLAY = Color.GREEN;
    private static final byte MIN_ZOOM = 4;
    private static final byte MAX_ZOOM = 5;
    private static final long FIXTURE_TIMESTAMP = 337;
    // Original synthetic render style. No symbols, embedded assets, or resource lookups.
    private static final String THEME =
            "<rendertheme xmlns=\"http://mapsforge.org/renderTheme\" version=\"1\" map-background=\"#ffffff\">" +
            "<rule e=\"way\" k=\"dv_synthetic\" v=\"stripe\">" +
            "<line stroke=\"#ff00ff\" stroke-width=\"10\"/>" +
            "</rule></rendertheme>";

    @Test public void actualRendererCompletesTwoTilesWithKnownInteriorRasterAndExcludesBlankAndOverlay() throws Exception {
        Application app = RuntimeEnvironment.getApplication();
        AndroidGraphicFactory.createInstance(app);
        Tile first = new Tile(8, 8, MIN_ZOOM, SIZE);
        assertTrue("z4 -> z5 is an allowed non-clamped change for this test store", first.zoomLevel < MAX_ZOOM);
        Tile second = new Tile(first.tileX * 2, first.tileY * 2, (byte) (first.zoomLevel + 1), SIZE);
        assertFrame(first, 88, 54, 88);
        assertFrame(second, 176, 108, 176);
    }

    private static void assertFrame(Tile tile, int targetX, int yA, int yB) throws Exception {
        try (Rendered active = render(tile, true); Rendered blank = render(tile, false)) {
            // First independent criterion: the actual DatabaseRenderer called the intended store and delivered this tile.
            assertEquals(1, active.readCount);
            assertEquals(1, blank.readCount);
            assertEquals(FIXTURE_TIMESTAMP, active.tileBitmap.getTimestamp());
            assertEquals(FIXTURE_TIMESTAMP, blank.tileBitmap.getTimestamp());
            assertEquals(SIZE, active.bitmap.getWidth());
            assertEquals(SIZE, active.bitmap.getHeight());
            // Second criterion: both fixture-projected windows contain the authored geometry, at the expected zoom.
            assertPatch(active.bitmap, targetX, yA, MAGENTA);
            assertPatch(active.bitmap, targetX, yB, MAGENTA);
            assertPatch(blank.bitmap, targetX, yA, Color.TRANSPARENT);
            assertPatch(blank.bitmap, targetX, yB, Color.TRANSPARENT);
            // A static overlay-only draw outside the test windows may change pixels but cannot be geometry evidence.
            Bitmap overlayOnly = blank.bitmap.copy(Bitmap.Config.ARGB_8888, true);
            try {
                Paint paint = new Paint();
                paint.setColor(OVERLAY);
                new Canvas(overlayOnly).drawRect(0, 0, 24, 24, paint);
                assertEquals(OVERLAY, overlayOnly.getPixel(12, 12));
                assertPatch(overlayOnly, targetX, yA, Color.TRANSPARENT);
                assertPatch(overlayOnly, targetX, yB, Color.TRANSPARENT);
            } finally {
                overlayOnly.recycle();
            }
            // Interior points away from the line stay transparent even on a real rendered tile.
            assertPatch(active.bitmap, targetX - 25, yA, Color.TRANSPARENT);
            assertPatch(active.bitmap, targetX - 25, yB, Color.TRANSPARENT);
            // Reject a static old tile masquerading as a zoomed render in the disjoint projected window.
            int otherZoomX = tile.zoomLevel == MIN_ZOOM ? 176 : 88;
            assertPatch(active.bitmap, otherZoomX, yA, Color.TRANSPARENT);
            assertPatch(active.bitmap, otherZoomX, yB, Color.TRANSPARENT);
        }
    }

    private static void assertPatch(Bitmap image, int x, int y, int expected) {
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                assertEquals("fixture window (" + x + "," + y + ") at offset " + dx + "," + dy,
                        expected, image.getPixel(x + dx, y + dy));
            }
        }
    }

    private static Rendered render(Tile tile, boolean withGeometry) {
        TestStore store = new TestStore(tile, withGeometry);
        DisplayModel display = new DisplayModel();
        AndroidGraphicFactory graphic = AndroidGraphicFactory.INSTANCE;
        RenderThemeFuture theme = new RenderThemeFuture(graphic, new StreamRenderTheme("",
                new ByteArrayInputStream(THEME.getBytes(StandardCharsets.UTF_8))), display);
        theme.run(); // synchronous, bounded fake data; no worker, tile fetcher, map download, or external inputs
        try {
            DatabaseRenderer renderer = new DatabaseRenderer(store, graphic, null, null, false, false, null);
            TileBitmap out = renderer.executeJob(new RendererJob(tile, store, theme, display, 1f, true, false));
            assertNotNull("actual local Mapsforge render did not complete", out);
            assertSame("readMapData received the exact requested tile", tile, store.lastRead);
            Bitmap image = AndroidGraphicFactory.getBitmap(out);
            assertNotNull(image);
            return new Rendered(out, image, store.readCount);
        } finally {
            theme.decrementRefCount();
            store.close();
        }
    }

    private static LatLong originalZoomPixel(int x, int y) {
        long mapSize = MercatorProjection.getMapSize(MIN_ZOOM, SIZE);
        double origin = 8 * SIZE;
        return new LatLong(MercatorProjection.pixelYToLatitude(origin + y, mapSize),
                MercatorProjection.pixelXToLongitude(origin + x, mapSize));
    }

    private static final class Rendered implements AutoCloseable {
        final TileBitmap tileBitmap;
        final Bitmap bitmap;
        final int readCount;

        Rendered(TileBitmap tileBitmap, Bitmap bitmap, int readCount) {
            this.tileBitmap = tileBitmap;
            this.bitmap = bitmap;
            this.readCount = readCount;
        }

        @Override public void close() {
            tileBitmap.decrementRefCount();
        }
    }

    private static final class TestStore extends MapDataStore {
        final Tile expected;
        final boolean withGeometry;
        int readCount;
        Tile lastRead;

        TestStore(Tile expected, boolean withGeometry) {
            this.expected = expected;
            this.withGeometry = withGeometry;
        }

        @Override public BoundingBox boundingBox() { return new BoundingBox(-30, -1, 1, 30); }
        @Override public void close() { }
        @Override public long getDataTimestamp(Tile tile) { return FIXTURE_TIMESTAMP; }
        @Override public LatLong startPosition() { return originalZoomPixel(64, 64); }
        @Override public Byte startZoomLevel() { return MIN_ZOOM; }
        @Override public boolean supportsTile(Tile tile) { return tile.equals(expected); }
        @Override public boolean supportsFullTile(Tile tile) { return supportsTile(tile); }
        @Override public boolean supportsArea(BoundingBox box, byte zoom) { return zoom >= MIN_ZOOM && zoom <= MAX_ZOOM; }
        @Override public boolean supportsFullArea(BoundingBox box, byte zoom) { return supportsArea(box, zoom); }
        @Override public MapReadResult readPoiData(Tile tile) { return new MapReadResult(); }

        @Override public MapReadResult readMapData(Tile tile) {
            lastRead = tile;
            readCount++;
            MapReadResult result = new MapReadResult();
            if (withGeometry) {
                LatLong[][] geographicLine = {{ originalZoomPixel(88, 32), originalZoomPixel(88, 108) }};
                result.ways.add(new Way((byte) 0, Collections.singletonList(new Tag("dv_synthetic", "stripe")),
                        geographicLine, null));
            }
            return result;
        }
    }
}
