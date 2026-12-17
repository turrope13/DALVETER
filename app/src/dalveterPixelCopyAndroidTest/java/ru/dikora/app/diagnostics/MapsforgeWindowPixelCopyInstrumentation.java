package ru.dikora.app.diagnostics;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Rect;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.view.PixelCopy;
import org.mapsforge.core.model.MapPosition;
import org.mapsforge.map.android.view.MapView;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/** Actual Android Window pixels of a debug-only synthetic MapView, not the production DALVETER map. */
public final class MapsforgeWindowPixelCopyInstrumentation extends Instrumentation {
    private static final int MAGENTA = Color.MAGENTA;
    private static final int OVERLAY = Color.GREEN;
    private static final int BACKGROUND = Color.WHITE;
    private static final int N = MapsforgeWindowFixtureActivity.VIEW_SIZE;
    private static final byte MIN = MapsforgeWindowFixtureActivity.MIN_ZOOM;
    private static final byte MAX = MapsforgeWindowFixtureActivity.MAX_ZOOM;

    @Override public void onCreate(Bundle arguments) {
        super.onCreate(arguments);
        start();
    }

    @Override public void onStart() {
        Bundle report=new Bundle();
        int outcome=Activity.RESULT_CANCELED;
        try {
            verifyOfflineSyntheticMapWindow();
            report.putString("DV_OFFLINE_WINDOW_RESULT","PASS_TWO_ZOOMS_AND_NEGATIVE_CONTROL");
            outcome=Activity.RESULT_OK;
        } catch (Throwable problem) {
            String detail=problem.getMessage();
            String status=problem instanceof AssertionError && detail!=null && detail.matches("[A-Z0-9_]{1,80}")
                    ? detail : "DIAGNOSTIC_INTERNAL_FAILURE";
            report.putString("DV_OFFLINE_WINDOW_RESULT",status);
        } finally {
            finish(outcome,report);
        }
    }

    private static void expect(boolean condition,String code) {
        if (!condition) throw new AssertionError(code);
    }

    private void verifyOfflineSyntheticMapWindow() throws Throwable {
        expect(Build.VERSION.SDK_INT==35,"EXPECTED_ANDROID_API_35");
        HandlerThread thread = new HandlerThread("mapsforge-pixel-copy-test");
        thread.start();
        Handler handler = new Handler(thread.getLooper());
        MapsforgeWindowFixtureActivity blank = null;
        MapsforgeWindowFixtureActivity positive = null;
        try {
            blank = startFixture(false);
            awaitWindow(blank, MIN, false, 0L, handler);
            finish(blank);
            blank = null;

            positive = startFixture(true);
            long first = awaitWindow(positive, MIN, true, 0L, handler);
            MapsforgeWindowFixtureActivity view = positive;
            onMain(() -> {
                expect(MIN==view.mapView().getModel().mapViewPosition.getZoomLevelMin(),"NON_CLAMPED_FIXTURE_MIN");
                expect(MAX==view.mapView().getModel().mapViewPosition.getZoomLevelMax(),"NON_CLAMPED_FIXTURE_MAX");
                expect(MIN==view.mapView().getModel().mapViewPosition.getZoomLevel(),"CAMERA_FIRST_ZOOM");
                expect(MAX>MIN,"NON_CLAMPED_FIXTURE_ZOOM_CHANGE");
                view.setFixtureZoom(MAX);
            });
            awaitWindow(positive, MAX, true, first, handler);
            android.util.Log.i("DalveterSyntheticMap", "PIXELCOPY_PROOF=PASS_NEGATIVE_CONTROL_AND_TWO_ZOOMS");
        } finally {
            if (positive != null) finish(positive);
            if (blank != null) finish(blank);
            thread.quitSafely();
            thread.join(5_000);
        }
    }

    private MapsforgeWindowFixtureActivity startFixture(boolean geometry) {
        Intent intent = new Intent(Intent.ACTION_MAIN)
                .setClass(getTargetContext(), MapsforgeWindowFixtureActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(MapsforgeWindowFixtureActivity.GEOMETRY, geometry);
        return (MapsforgeWindowFixtureActivity) startActivitySync(intent);
    }

    private void finish(MapsforgeWindowFixtureActivity fixture) throws Throwable {
        onMain(fixture::finish);
        // Framework's normal finish owns view detachment; never destroy the renderer while attached.
        waitForIdleSync();
    }

    private void onMain(Runnable action) throws Throwable {
        AtomicReference<Throwable> cause = new AtomicReference<>();
        runOnMainSync(() -> {
            try {
                action.run();
            } catch (Throwable failure) {
                cause.set(failure);
            }
        });
        if (cause.get()!=null) throw cause.get();
    }

    private long awaitWindow(MapsforgeWindowFixtureActivity activity, byte zoom, boolean geometry,
                             long minimumNewDraw, Handler handler) throws Throwable {
        long timeout = SystemClock.elapsedRealtime() + 30_000;
        long acceptedDraw = minimumNewDraw;
        int streak = 0;
        boolean tileCompleted = false;
        boolean realCamera = false;
        boolean cropAvailable = false;
        boolean atLeastOneCopy = false;
        AtomicInteger pixelStatus = new AtomicInteger(PixelCopy.ERROR_SOURCE_NO_DATA);
        while (SystemClock.elapsedRealtime() < timeout) {
            AtomicReference<Rect> available = new AtomicReference<>();
            AtomicReference<Long> drawn = new AtomicReference<>(0L);
            AtomicReference<Boolean> rendered = new AtomicReference<>(false);
            AtomicReference<Boolean> camera = new AtomicReference<>(false);
            onMain(() -> {
                MapView map = activity.mapView();
                map.postInvalidateOnAnimation();
                MapPosition displayed = activity.displayedPosition();
                MapPosition requested = map.getModel().mapViewPosition.getMapPosition();
                rendered.set(activity.engineCompletedCenterTile(zoom));
                camera.set(correctCamera(displayed, zoom) && correctCamera(requested, zoom));
                if (!activity.hasWindowFocus() || !map.isShown() || !map.isAttachedToWindow()
                        || map.getWidth() != N || map.getHeight() != N) return;
                int[] location = new int[2];
                map.getLocationInWindow(location);
                ViewSize extent = new ViewSize(activity.getWindow().getDecorView().getWidth(),
                        activity.getWindow().getDecorView().getHeight());
                Rect mapBounds = new Rect(location[0], location[1], location[0] + N, location[1] + N);
                if (mapBounds.left < 0 || mapBounds.top < 0 ||
                        mapBounds.right > extent.width || mapBounds.bottom > extent.height) return;
                available.set(mapBounds);
                drawn.set(activity.completedViewDraws());
            });
            tileCompleted |= rendered.get();
            realCamera |= camera.get();
            Rect crop = available.get();
            cropAvailable |= crop != null;
            if (crop == null || !rendered.get() || !camera.get() || drawn.get() <= acceptedDraw) {
                SystemClock.sleep(100);
                continue;
            }
            Bitmap bitmap = Bitmap.createBitmap(N, N, Bitmap.Config.ARGB_8888);
            boolean callbackReturned = false;
            try {
                CountDownLatch done = new CountDownLatch(1);
                onMain(() -> PixelCopy.request(activity.getWindow(), crop, bitmap, result -> {
                    pixelStatus.set(result);
                    done.countDown();
                }, handler));
                callbackReturned = done.await(3, TimeUnit.SECONDS);
                expect(callbackReturned,"PIXEL_COPY_CALLBACK_TIMEOUT");
                int status = pixelStatus.get();
                if (status != PixelCopy.SUCCESS && status != PixelCopy.ERROR_SOURCE_NO_DATA) {
                    throw new AssertionError("PIXEL_COPY_FAILED_STATUS_" + status);
                }
                if (status == PixelCopy.SUCCESS) {
                    atLeastOneCopy = true;
                    AtomicReference<Boolean> cameraStillValid = new AtomicReference<>(false);
                    onMain(() -> cameraStillValid.set(activity.hasWindowFocus()
                            && correctCamera(activity.displayedPosition(), zoom)
                            && correctCamera(activity.mapView().getModel().mapViewPosition.getMapPosition(), zoom)));
                    if (cameraStillValid.get() && oracle(bitmap, zoom, geometry)) {
                        acceptedDraw = drawn.get();
                        if (++streak == 2) return acceptedDraw;
                    } else {
                        streak = 0;
                    }
                }
            } finally {
                // If a callback timed out, do not recycle its potential pending destination.
                if (callbackReturned) bitmap.recycle();
            }
            SystemClock.sleep(100);
        }
        if (!cropAvailable) throw new AssertionError("BLOCKED_WINDOW_CROP");
        if (!tileCompleted) throw new AssertionError("BLOCKED_NO_ACTUAL_TILE_COMPLETION");
        if (!realCamera) throw new AssertionError("BLOCKED_NO_DISPLAYED_NONCLAMPED_CAMERA");
        if (!atLeastOneCopy) throw new AssertionError("BLOCKED_PIXEL_COPY_SURFACE_NOT_READY");
        throw new AssertionError("FAIL_EXPECTED_SYNTHETIC_RASTER_OR_NEGATIVE_CONTROL_MISSING_Z" + zoom);
    }

    private static boolean correctCamera(MapPosition position, byte zoom) {
        return position != null && position.zoomLevel == zoom
                && Math.abs(position.latLong.latitude - MapsforgeWindowFixtureActivity.center().latitude) < 0.00001
                && Math.abs(position.latLong.longitude - MapsforgeWindowFixtureActivity.center().longitude) < 0.00001;
    }

    private static boolean oracle(Bitmap image, byte z, boolean geometry) {
        int expectedX = z == MIN ? 120 : 80;
        int otherX = z == MIN ? 80 : 120;
        int expected = geometry ? MAGENTA : BACKGROUND;
        // Two separately bounded interior windows on the known fixture stripe. Static top-left overlay
        // and native bottom scale are outside them; the expected other-zoom window must remain blank.
        return patch(image, 12, 12, OVERLAY)
                && patch(image, expectedX, 120, expected) && patch(image, expectedX, 200, expected)
                && patch(image, otherX, 120, BACKGROUND) && patch(image, otherX, 200, BACKGROUND)
                && patch(image, 240, 120, BACKGROUND) && patch(image, 240, 200, BACKGROUND);
    }

    private static boolean patch(Bitmap image, int x, int y, int argb) {
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (image.getPixel(x + dx, y + dy) != argb) return false;
            }
        }
        return true;
    }

    private static final class ViewSize {
        final int width;
        final int height;
        ViewSize(int width, int height) { this.width = width; this.height = height; }
    }
}
