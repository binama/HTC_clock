package com.htcsense.blackgold.ui

import android.animation.ValueAnimator
import android.widget.ImageView
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.viewinterop.AndroidView
import com.htcsense.blackgold.data.WidgetTheme
import com.htcsense.blackgold.weather.WeatherArtwork

/** The same Android animated drawable is played by the app and the widget host. */
@Composable
fun WeatherArt(
    artwork: WeatherArtwork,
    theme: WidgetTheme,
    modifier: Modifier = Modifier,
    animate: Boolean = false,
) {
    if (animate && ValueAnimator.areAnimatorsEnabled()) {
        val resource = artwork.drawable(theme, animate = true)
        key(resource) {
            AndroidView(
                modifier = modifier,
                factory = { context ->
                    ImageView(context).apply {
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        importantForAccessibility = ImageView.IMPORTANT_FOR_ACCESSIBILITY_NO
                        setImageResource(resource)
                    }
                },
            )
        }
    } else {
        Image(
            painter = painterResource(artwork.drawable(theme)),
            contentDescription = null,
            modifier = modifier,
        )
    }
}
