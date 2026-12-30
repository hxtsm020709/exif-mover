package local.exifcopier

import android.os.Build
import android.view.View
import android.view.WindowInsets

object SystemBars {
    /**
     * Keeps content clear of the status bar, display cutout, navigation bar and keyboard on
     * edge-to-edge windows. [topTarget] gets the status bar height added to [baseTop] so a header
     * band can extend under the system bar without overlapping it; [root] gets [baseBottom] plus
     * the navigation bar / keyboard height as bottom padding.
     */
    fun apply(root: View, topTarget: View? = null, baseTop: Int = 0, baseBottom: Int = 0) {
        root.setOnApplyWindowInsetsListener { view, insets ->
            val top: Int
            val bottom: Int
            if (Build.VERSION.SDK_INT >= 30) {
                val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                val ime = insets.getInsets(WindowInsets.Type.ime())
                top = bars.top
                bottom = maxOf(bars.bottom, ime.bottom)
            } else {
                @Suppress("DEPRECATION")
                top = insets.systemWindowInsetTop
                @Suppress("DEPRECATION")
                bottom = insets.systemWindowInsetBottom
            }
            topTarget?.setPadding(topTarget.paddingLeft, baseTop + top, topTarget.paddingRight, topTarget.paddingBottom)
            view.setPadding(view.paddingLeft, view.paddingTop, view.paddingRight, baseBottom + bottom)
            insets
        }
    }
}
