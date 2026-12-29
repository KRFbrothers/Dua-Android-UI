package ai.duagenai.design.core.ui

import ai.duagenai.design.R
import ai.duagenai.design.core.data.ImageAltText
import ai.duagenai.design.core.model.AltSource
import ai.duagenai.design.core.model.ImageAlt
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

/** The sentence a screen reader should say for [alt]. */
@Composable
fun imageAltText(alt: ImageAlt): String =
    when (alt.source) {
        AltSource.SERVER -> alt.detail
        AltSource.PROMPT -> stringResource(R.string.image_alt_prompt, alt.detail)
        AltSource.TITLE -> stringResource(R.string.image_alt_title, alt.detail)
        AltSource.NONE -> stringResource(R.string.image_alt_generic)
    }

/**
 * Card announcement. A server description is appended after it has been cleaned.
 * With no description the card keeps its title and type, which it already spoke.
 */
@Composable
fun artifactContentDescription(
    title: String,
    type: String,
    altText: String?,
): String {
    val detail = ImageAltText.clean(altText)
    return if (detail == null) {
        stringResource(R.string.artifacts_row_cd, title, type)
    } else {
        stringResource(R.string.artifacts_row_alt_cd, title, type, detail)
    }
}
