package ru.dikora.app.diagnostics;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import org.mapsforge.core.graphics.TileBitmap;
import org.mapsforge.core.model.BoundingBox;
import org.mapsforge.core.model.LatLong;
import org.mapsforge.core.model.MapPosition;
import org.mapsforge.core.model.Tag;
import org.mapsforge.core.model.Tile;
import org.mapsforge.core.util.MercatorProjection;
import org.mapsforge.map.android.graphics.AndroidGraphicFactory;
import org.mapsforge.map.android.util.AndroidUtil;
import org.mapsforge.map.android.view.MapView;
import org.mapsforge.map.datastore.MapDataStore;
import org.mapsforge.map.datastore.MapReadResult;
import org.mapsforge.map.datastore.Way;
import org.mapsforge.map.layer.cache.InMemoryTileCache;
import org.mapsforge.map.layer.queue.Job;
import org.mapsforge.map.layer.renderer.TileRendererLayer;
import org.mapsforge.map.rendertheme.StreamRenderTheme;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** Ephemeral internal debug-only Window. No data files, product UI, network, permissions, or assets. */
public final class MapsforgeWindowFixtureActivity extends Activity {
    static final String GEOMETRY = "ru.dikora.app.synthetic-map-geometry";
    static final int VIEW_SIZE = 320;
    static final int TILE_SIZE = 256;
    static final byte MIN_ZOOM = 4;
    static final byte MAX_ZOOM = 5;
    private static final long FIXTURE_TIMESTAMP = 337;
    private static final BoundingBox BOUNDS = new BoundingBox(-45, -10, 15, 45);
    private static final String STYLE =
            "<rendertheme xmlns=\"http://mapsforge.org/renderTheme\" version=\"1\" map-background=\"#ffffff\">" +
            "<rule e=\"way\" k=\"dv_synthetic\" v=\"stripe\">" +
            "<line stroke=\"#ff00ff\" stroke-width=\"10\"/>" +
            "</rule></rendertheme>";

    private FixtureMapView fixtureView;
    private RecordingCache cache;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        AndroidGraphicFactory.createInstance(getApplication());
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.DKGRAY);
        FrameLayout mapFrame = new FrameLayout(this);
        root.addView(mapFrame, new FrameLayout.LayoutParams(VIEW_SIZE, VIEW_SIZE, Gravity.CENTER));
        fixtureView = new FixtureMapView(this);
        fixtureView.getModel().displayModel.setFixedTileSize(TILE_SIZE);
        fixtureView.setBuiltInZoomControls(false);
        fixtureView.setZoomLevelMin(MIN_ZOOM);
        fixtureView.setZoomLevelMax(MAX_ZOOM);
        mapFrame.addView(fixtureView, new FrameLayout.LayoutParams(VIEW_SIZE, VIEW_SIZE));
        View staticOverlay = new View(this);
        staticOverlay.setBackgroundColor(Color.GREEN);
        mapFrame.addView(staticOverlay, new FrameLayout.LayoutParams(24, 24, Gravity.TOP | Gravity.LEFT));
        setContentView(root);
        setFixtureZoom(MIN_ZOOM);
        cache = new RecordingCache();
        TileRendererLayer layer = AndroidUtil.createTileRendererLayer(cache,
                fixtureView.getModel().mapViewPosition, new FixtureStore(getIntent().getBooleanExtra(GEOMETRY, false)),
                new StreamRenderTheme("", new ByteArrayInputStream(STYLE.getBytes(StandardCharsets.UTF_8))),
                false, false, false);
        fixtureView.getLayerManager().getLayers().add(layer);
    }

    void setFixtureZoom(byte requested) {
        if (requested < MIN_ZOOM || requested > MAX_ZOOM) {
            throw new IllegalArgumentException("FIXTURE_ZOOM_OUT_OF_RANGE");
        }
        fixtureView.getModel().mapViewPosition.setMapPosition(new MapPosition(zoom4Pixel(128, 128), requested), false);
    }

    MapView mapView() { return fixtureView; }
    long completedViewDraws() { return fixtureView.draws.get(); }
    MapPosition displayedPosition() { return fixtureView.getModel().frameBufferModel.getMapPosition(); }
    boolean engineCompletedCenterTile(byte zoom) {
        if (zoom == MIN_ZOOM) return cache.saved.contains(new Tile(8, 8, zoom, TILE_SIZE));
        // z5 visible center is on the four-tile junction; the stripe is on the left pair.
        return cache.saved.contains(new Tile(16, 16, zoom, TILE_SIZE))
                && cache.saved.contains(new Tile(16, 17, zoom, TILE_SIZE));
    }
    static LatLong center() { return zoom4Pixel(128, 128); }

    private static LatLong zoom4Pixel(int x, int y) {
        long mapSize = MercatorProjection.getMapSize(MIN_ZOOM, TILE_SIZE);
        double origin = 8 * TILE_SIZE;
        return new LatLong(MercatorProjection.pixelYToLatitude(origin + y, mapSize),
                MercatorProjection.pixelXToLongitude(origin + x, mapSize));
    }

    private static final class FixtureMapView extends MapView {
        final AtomicLong draws = new AtomicLong();
        boolean retired;

        FixtureMapView(Activity activity) { super(activity); }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            draws.incrementAndGet();
        }
        @Override protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            if (!retired) {
                retired = true;
                destroyAll(); // Only unmounted diagnostic views; no app renderer change.
            }
        }
    }

    private static final class RecordingCache extends InMemoryTileCache {
        final Set<Tile> saved = ConcurrentHashMap.newKeySet();
        RecordingCache() { super(48); }
        @Override public synchronized void put(Job key, TileBitmap bitmap) {
            super.put(key, bitmap);
            if (bitmap.getTimestamp() == FIXTURE_TIMESTAMP) saved.add(key.tile);
        }
    }

    private static final class FixtureStore extends MapDataStore {
        private final boolean geometry;
        FixtureStore(boolean geometry) { this.geometry = geometry; }
        @Override public BoundingBox boundingBox() { return BOUNDS; }
        @Override public void close() { }
        @Override public long getDataTimestamp(Tile ignored) { return FIXTURE_TIMESTAMP; }
        @Override public LatLong startPosition() { return center(); }
        @Override public Byte startZoomLevel() { return MIN_ZOOM; }
        @Override public boolean supportsTile(Tile tile) { return supportsArea(BOUNDS, tile.zoomLevel); }
        @Override public boolean supportsFullTile(Tile tile) { return supportsTile(tile); }
        @Override public boolean supportsArea(BoundingBox ignored, byte zoom) { return zoom >= MIN_ZOOM && zoom <= MAX_ZOOM; }
        @Override public boolean supportsFullArea(BoundingBox box, byte zoom) { return supportsArea(box, zoom); }
        @Override public MapReadResult readPoiData(Tile tile) { return new MapReadResult(); }
        @Override public MapReadResult readMapData(Tile tile) {
            MapReadResult out = new MapReadResult();
            if (geometry) {
                LatLong[][] line = {{zoom4Pixel(88, 48), zoom4Pixel(88, 208)}};
                out.ways.add(new Way((byte) 0, Collections.singletonList(new Tag("dv_synthetic", "stripe")), line, null));
            }
            return out;
        }
    }
}
