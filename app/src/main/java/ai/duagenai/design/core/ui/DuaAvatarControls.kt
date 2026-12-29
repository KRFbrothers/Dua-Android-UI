package ai.duagenai.design.core.ui

import ai.duagenai.design.core.data.SettingsStore
import ai.duagenai.design.core.designsystem.DuaGenAITextStyles
import ai.duagenai.design.core.designsystem.LocalDuaGenAISizes
import ai.duagenai.design.core.designsystem.LocalDuaGenAISpacing
import ai.duagenai.design.core.designsystem.teamilyPalette
import ai.duagenai.design.core.model.AgentLook
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The one avatar in the app, in two kinds. For an agent, pass its [seed]: its `look:` value (the Dua Bot) or a
 * small `data:image/` picture from [avatar] shows, and with neither the Dua Bot of that seed shows, so the same
 * agent always looks the same. For the user, leave [seed] out: the saved photo at [photoPath] shows, else the
 * silhouette chosen in Profile, else the default mark. [modifier] is applied last so a ring (`border`) draws over it.
 */
@Composable
fun DuaAvatar(
    size: Dp,
    modifier: Modifier = Modifier,
    seed: String? = null,
    avatar: String? = null,
    photoPath: String? = null,
    /** Bumped on every photo save/clear, so a replaced file always reloads. */
    photoVersion: Long = 0L,
    contentDescription: String? = null,
) {
    val look = remember(avatar) { AgentLook.parse(avatar) }
    val shapeKey = remember(avatar) { agentShapeKey(avatar) }
    val isPicture = remember(avatar) { AgentLook.isPicture(avatar) }
    val cachedPicture =
        remember(avatar, isPicture) {
            if (isPicture && avatar != null) avatarPictureCache.get(avatar) else null
        }
    // Decoded off the main thread and downsampled, keyed on avatar so cache hits render immediately.
    val decodedPicture by produceState<Pair<String, ImageBitmap>?>(
        initialValue = if (cachedPicture != null && avatar != null) avatar to cachedPicture else null,
        avatar,
        isPicture,
    ) {
        if (!isPicture || avatar == null) {
            value = null
            return@produceState
        }
        val cached = avatarPictureCache.get(avatar)
        if (cached != null) {
            value = avatar to cached
            return@produceState
        }
        value = null
        val decoded = withContext(Dispatchers.Default) { decodeAvatarPicture(avatar) }
        if (decoded != null) {
            avatarPictureCache.put(avatar, decoded)
            value = avatar to decoded
        }
    }
    val picture =
        if (isPicture && avatar != null) {
            cachedPicture ?: decodedPicture?.takeIf { it.first == avatar }?.second
        } else {
            null
        }
    // Decoded off the main thread and downsampled, keyed on path AND version so a new photo always reloads.
    val photo by produceState<Bitmap?>(initialValue = null, photoPath, photoVersion) {
        value = photoPath?.let { path -> withContext(Dispatchers.IO) { SettingsStore.decodeSampledFile(path) } }
    }
    val described =
        if (contentDescription !=
            null
        ) {
            Modifier.semantics { this.contentDescription = contentDescription }
        } else {
            Modifier
        }
    val bitmap = photo
    val profileLook = LocalProfileLook.current
    val parsedProfileLook = if (seed == null) AgentLook.parse(profileLook) else null
    when {
        bitmap != null -> {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier
                        .size(size)
                        .clip(CircleShape)
                        .then(described)
                        .then(modifier),
            )
        }

        parsedProfileLook != null -> {
            Box(
                modifier =
                    Modifier
                        .size(size)
                        .clip(CircleShape)
                        .then(described)
                        .then(modifier),
            ) { DuaBotAvatar(look = parsedProfileLook, size = size) }
        }

        seed == null && profileLook != null -> {
            DuaProfileAvatar(
                look = profileLook,
                size = size,
                contentDescription = contentDescription,
                modifier = modifier,
            )
        }

        seed == null -> {
            DuaMark(size = size, contentDescription = contentDescription, modifier = modifier)
        }

        shapeKey != null -> {
            DuaProfileAvatar(look = shapeKey, size = size, contentDescription = contentDescription, modifier = modifier)
        }

        else -> {
            Box(
                modifier =
                    Modifier
                        .size(size)
                        .clip(CircleShape)
                        .then(described)
                        .then(modifier),
                contentAlignment = Alignment.Center,
            ) {
                if (picture != null) {
                    Image(
                        bitmap = picture,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(size),
                    )
                } else {
                    DuaBotAvatar(look = look ?: AgentLook.fromSeed(seed), size = size)
                }
            }
        }
    }
}

/** Target longest side, in px, for decoded `data:image/` avatar bitmaps. */
internal const val AVATAR_PICTURE_MAX_SIDE_PX = 256

/** Decoded `data:image/` avatar bitmaps keyed by raw avatar string, bounded to keep memory in check. */
private val avatarPictureCache = LruCache<String, ImageBitmap>(48)

/** Clears the in-memory decoded avatar cache. Intended for unit tests. */
internal fun clearAvatarPictureCache() {
    avatarPictureCache.evictAll()
}

/** Returns the cached bitmap for [avatar], or null if not cached. Intended for unit tests. */
internal fun cachedAvatarPicture(avatar: String): ImageBitmap? = avatarPictureCache.get(avatar)

/** The downsampled picture inside a `data:image/...;base64,...` avatar value, or null when it cannot be read. */
internal fun decodeAvatarPicture(
    value: String?,
    maxSide: Int = AVATAR_PICTURE_MAX_SIDE_PX,
): ImageBitmap? =
    runCatching {
        val encoded = value.orEmpty().substringAfter("base64,", missingDelimiterValue = "")
        if (encoded.isEmpty()) return null
        val bytes = Base64.decode(encoded, Base64.DEFAULT)
        if (bytes.isEmpty()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val opts =
            BitmapFactory.Options().apply {
                inSampleSize = SettingsStore.sampleSizeFor(bounds.outWidth, bounds.outHeight, maxSide)
            }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
    }.getOrNull()

/**
 * A circular avatar with an optional status mini-badge at its bottom-end.
 * The badge is ringed in [ring] (the surface behind it) so it reads as a badge.
 */
@Composable
fun DuaBadgedAvatar(
    ring: Color,
    miniBadge: Boolean,
    size: Dp,
    mini: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val sizes = LocalDuaGenAISizes.current
    val spacing = LocalDuaGenAISpacing.current
    // The default badge is resolved HERE, not in the parameter list: a default
    // argument cannot read a composition local, so `sizes` is not in scope
    // there. Null means "use the standard badge".
    val badge: @Composable () -> Unit = mini ?: { DuaMark(size = sizes.avatarBadge) }
    val badgeSize = if (size > sizes.controlButton) sizes.avatarBadgeLg else sizes.avatarBadgeSm
    Box(Modifier.size(size + spacing.xs)) {
        Box(Modifier.align(Alignment.TopStart).size(size).clip(CircleShape)) { content() }
        if (miniBadge) {
            Box(
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .size(badgeSize)
                        .clip(CircleShape)
                        .background(ring)
                        .padding(spacing.xxxs),
                contentAlignment = Alignment.Center,
            ) {
                badge()
            }
        }
    }
}

/**
 * The user's own face at 32dp: the photo or chosen look when there is one,
 * otherwise the name's first letter on the mint tile.
 * Shared by the Dua home top bar and the Sidebar footer.
 */
@Composable
internal fun DuaMeAvatar(
    photoPath: String?,
    userName: String,
) {
    val initial = Monogram.initial(userName)
    if (photoPath == null && LocalProfileLook.current == null && initial != null) {
        val palette = teamilyPalette()
        Box(
            modifier = Modifier.size(32.dp).clip(CircleShape).background(palette.tileMint),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initial,
                style = DuaGenAITextStyles.pillLabel,
                color = palette.tileInk,
            )
        }
        return
    }
    DuaAvatar(photoPath = photoPath, size = 32.dp, contentDescription = null)
}
