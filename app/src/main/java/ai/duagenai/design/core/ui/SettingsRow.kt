package ai.duagenai.design.core.ui

import ai.duagenai.design.core.designsystem.TeamilyShapes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

internal enum class SegmentedItemPosition {
    Single,
    First,
    Middle,
    Last,
}

internal fun segmentedShape(position: SegmentedItemPosition): RoundedCornerShape =
    when (position) {
        SegmentedItemPosition.Single -> TeamilyShapes.segmentSingle
        SegmentedItemPosition.First -> TeamilyShapes.segmentFirst
        SegmentedItemPosition.Middle -> TeamilyShapes.segmentMiddle
        SegmentedItemPosition.Last -> TeamilyShapes.segmentLast
    }

@Composable
internal fun SettingsRow(
    title: String,
    subtitle: String,
    icon: ImageVector?,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    /** Optional leading slot, drawn before the icon. Used by "Choose cube" to
     *  show the current cube as a thumbnail. */
    leading: (@Composable () -> Unit)? = null,
    /**
     * Whether the row can be tapped.
     *
     * A disabled row is not clickable AND publishes `disabled()` semantics, so a
     * screen reader announces the state instead of the user discovering it by
     * tapping a dead control. Its chevron is hidden too: a row that cannot go
     * anywhere must not advertise that it can.
     */
    enabled: Boolean = true,
    /** Overrides the title colour. [Color.Unspecified] keeps the enabled/disabled ink. */
    titleColor: Color = Color.Unspecified,
    /** Overrides the subtitle colour. [Color.Unspecified] keeps onSurfaceVariant. */
    subtitleColor: Color = Color.Unspecified,
    position: SegmentedItemPosition? = null,
    shape: Shape = if (position != null) segmentedShape(position) else TeamilyShapes.lg,
) {
    // the Settings screen rows: a surface card with a 1dp outline when the row
    // stands alone in a segmented group; transparent inside a grouped card.
    val containerColor = if (position != null) MaterialTheme.colorScheme.surface else Color.Transparent
    val borderStroke =
        if (position != null) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        } else {
            null
        }

    Surface(
        shape = shape,
        color = containerColor,
        border = borderStroke,
        modifier =
            modifier
                .fillMaxWidth()
                .then(
                    if (onClick != null && enabled) {
                        Modifier.clickable(role = Role.Button, onClick = onClick)
                    } else {
                        Modifier
                    },
                ).then(
                    if (enabled) {
                        Modifier
                    } else {
                        Modifier.semantics(mergeDescendants = true) { disabled() }
                    },
                ),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = 56.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(16.dp))
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style =
                        MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = FontWeight.Bold,
                        ),
                    color =
                        when {
                            titleColor != Color.Unspecified -> titleColor
                            enabled -> MaterialTheme.colorScheme.onSurface
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                )
                if (subtitle.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color =
                            if (subtitleColor != Color.Unspecified) {
                                subtitleColor
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                    )
                }
            }
            if (enabled) {
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = DuaIcons.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
