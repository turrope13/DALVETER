package ru.dikora.app.ui.map

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mapsforge.map.android.graphics.AndroidGraphicFactory
import org.mapsforge.map.android.view.MapView
import org.mapsforge.map.model.common.Observer
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MapsforgeRendererLifetimeTest {
    @Test fun observerReplacementDoesNotDestroyTheMountedScaleBar() {
        val owner = Robolectric.buildActivity(Activity::class.java).setup()
        val activity = owner.get()
        AndroidGraphicFactory.createInstance(activity.application)
        val view = MapView(activity)
        val observer = Observer {}
        val frame = Bitmap.createBitmap(320, 320, Bitmap.Config.ARGB_8888)
        try {
            activity.setContentView(view)
            val spec = View.MeasureSpec.makeMeasureSpec(320, View.MeasureSpec.EXACTLY)
            view.measure(spec, spec)
            view.layout(0, 0, 320, 320)
            assertTrue("Precondition: mounted scale visible", view.mapScaleBar.isVisible)
            view.draw(Canvas(frame))
            view.model.mapViewPosition.addObserver(observer)

            // Equivalent to the first view-key change: observation ends but Android still owns the view.
            stopMapsforgeViewportObservation(view, observer)

            assertTrue("Scale remains visible until the actual view is released", view.mapScaleBar.isVisible)
            view.draw(Canvas(frame))
            view.model.mapViewPosition.addObserver(observer)
            stopMapsforgeViewportObservation(view, observer)
            view.draw(Canvas(frame))
        } finally {
            frame.recycle()
            owner.pause().stop().destroy()
            runCatching { view.destroyAll() }
        }
    }
}
