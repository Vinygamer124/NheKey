package com.alex.nhekey

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import io.github.liquidglass.LiquidGlass
import io.github.liquidglass.liquidGlassSource
import io.github.liquidglass.rememberLiquidGlassState

/** Compose needs these owners, and an input method window has none of its own. */
class GlassOwner : LifecycleOwner, SavedStateRegistryOwner {
  private val registry = LifecycleRegistry(this)
  private val saved = SavedStateRegistryController.create(this)
  override val lifecycle: Lifecycle get() = registry
  override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry
  init { saved.performRestore(null); registry.currentState = Lifecycle.State.RESUMED }
  fun destroy() { registry.currentState = Lifecycle.State.DESTROYED }
}

/** Glass panes under the keys. They bend the picture (or a gradient) drawn behind them. */
class GlassKeys {
  var keys by mutableStateOf(listOf<RectF>())
  var picture by mutableStateOf<Bitmap?>(null)
  var dark by mutableStateOf(true)

  fun view(context: Context) = ComposeView(context).apply {
    setContent {
      val state = rememberLiquidGlassState()
      val density = LocalDensity.current
      Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().liquidGlassSource(state)) {
          val image = picture
          if (image != null) Image(image.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
          else Box(Modifier.fillMaxSize().background(Brush.linearGradient(
            if (dark) listOf(Color(0xFF1B2040), Color(0xFF4A2A5E), Color(0xFF123B45))
            else listOf(Color(0xFFC9D8FF), Color(0xFFF6D0E8), Color(0xFFCDEFE8)))))
        }
        for (r in keys) with(density) {
          LiquidGlass(state, Modifier.offset(r.left.toDp(), r.top.toDp()).size(r.width().toDp(), r.height().toDp()),
            cornerRadius = 9.dp, interactive = false) {}
        }
      }
    }
  }
}
