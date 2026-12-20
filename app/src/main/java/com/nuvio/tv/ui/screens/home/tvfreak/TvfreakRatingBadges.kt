package com.nuvio.tv.ui.screens.home.tvfreak

// TVFREAK: notas pequeñas de IMDb y Rotten Tomatoes en los pósters del inicio.
// Usa los datos que Nuvio ya carga de MDBList. Si no hay notas, no dibuja nada.
// Los colores son los de marca de IMDb y Rotten Tomatoes (única excepción a "mandan los ajustes de Nuvio").

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.nuvio.tv.domain.model.MDBListRatings
import java.util.Locale
import kotlin.math.roundToInt

private val ImdbYellow = Color(0xFFF5C518)
private val TomatoRed = Color(0xFFFA320A)
private val BadgeShape = RoundedCornerShape(6.dp)
private val BadgeText = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, lineHeight = 14.sp)

@Composable
fun TvfreakRatingBadges(
    ratings: MDBListRatings?,
    modifier: Modifier = Modifier,
    fallback: Float? = null,
    stacked: Boolean = false,
    showImdb: Boolean = true
) {
    val imdb = (ratings?.imdb ?: fallback?.toDouble())?.takeIf { showImdb && it > 0.0 && it <= 10.0 }
    val tomatoes = ratings?.tomatoes?.takeIf { it in 0.0..100.0 }
    if (imdb == null && tomatoes == null) return

    val badges: @Composable () -> Unit = {
        if (imdb != null) Badge("IMDb", "IMDb", String.format(Locale.US, "%.1f", imdb), ImdbYellow, Color.Black)
        if (tomatoes != null) Badge("Rotten Tomatoes", "RT", "${tomatoes.roundToInt()}%", TomatoRed, Color.White)
    }
    if (stacked) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) { badges() }
    } else {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) { badges() }
    }
}

@Composable
private fun Badge(source: String, mark: String, text: String, background: Color, textColor: Color) {
    Row(
        modifier = Modifier.clearAndSetSemantics { contentDescription = "$source $text" }
            .background(Color.Black.copy(alpha = .8f), BadgeShape)
            .padding(start = 2.dp, end = 5.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(mark, style = BadgeText.copy(fontSize = 10.sp), color = textColor, maxLines = 1,
            modifier = Modifier.background(background, RoundedCornerShape(4.dp)).padding(horizontal = 3.dp))
        Text(text, style = BadgeText, color = Color.White, maxLines = 1)
    }
}
