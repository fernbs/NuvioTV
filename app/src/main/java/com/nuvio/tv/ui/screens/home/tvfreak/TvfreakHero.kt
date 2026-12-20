package com.nuvio.tv.ui.screens.home.tvfreak

import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.ui.screens.home.HeroPreview
import com.nuvio.tv.ui.screens.home.extractYearText
import com.nuvio.tv.ui.screens.home.firstNonBlank
import com.nuvio.tv.ui.screens.home.isSeriesType
import com.nuvio.tv.ui.util.asStable
import com.nuvio.tv.ui.util.formatHeroRuntime
import java.util.Locale

// A movie and a series may share the same numeric TMDB id.
internal fun MetaPreview.tvfreakHero(
    details: MetaPreview?,
    original: HeroPreview? = null,
    label: String? = null
): HeroPreview {
    val extra = details?.takeIf { it.id == id && it.apiType == apiType }
    val rating = extra?.imdbRating ?: imdbRating
    return HeroPreview(
        title = firstNonBlank(extra?.name, name, original?.title).orEmpty(),
        logo = firstNonBlank(extra?.logo, logo, original?.logo),
        description = firstNonBlank(extra?.description, description, original?.description),
        contentTypeText = original?.contentTypeText ?: label,
        isSeries = isSeriesType(apiType),
        yearText = extractYearText(type, extra?.releaseInfo ?: releaseInfo, extra?.released ?: released)
            ?: original?.yearText,
        runtimeText = formatHeroRuntime(extra?.runtime ?: runtime) ?: original?.runtimeText,
        secondaryHighlightText = original?.secondaryHighlightText,
        imdbText = rating?.takeIf { it > 0f }?.let { String.format(Locale.US, "%.1f", it) } ?: original?.imdbText,
        ageRatingText = extra?.ageRating ?: ageRating,
        statusText = extra?.status ?: status,
        countryText = extra?.country ?: country,
        languageText = (extra?.language ?: language)?.uppercase(),
        genres = (extra?.genres?.takeIf { it.isNotEmpty() } ?: genres).take(3).asStable(),
        poster = firstNonBlank(extra?.poster, poster),
        backdrop = firstNonBlank(extra?.background, background, extra?.landscapePoster, landscapePoster, extra?.poster, poster),
        imageUrl = original?.imageUrl ?: poster,
        mdbListRatings = extra?.mdbListRatings ?: mdbListRatings ?: original?.mdbListRatings,
        mdbListRatingOrder = extra?.mdbListRatingOrder ?: mdbListRatingOrder,
        frozenBackdropUrl = original?.frozenBackdropUrl,
        frozenLogoUrl = original?.frozenLogoUrl
    )
}
