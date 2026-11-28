package com.sahaj.naad.ui.designsystem

import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * The few transport icons the app needs, drawn here so we don't pull in the
 * multi-megabyte material-icons-extended artifact. Paths use the standard 24dp Material grid.
 */
object PlayerIcons {
    val Play: ImageVector by lazy {
        materialIcon("Play") {
            materialPath {
                moveTo(8f, 5f)
                lineTo(8f, 19f)
                lineTo(19f, 12f)
                close()
            }
        }
    }

    val Pause: ImageVector by lazy {
        materialIcon("Pause") {
            materialPath {
                moveTo(6f, 5f); lineTo(10f, 5f); lineTo(10f, 19f); lineTo(6f, 19f); close()
                moveTo(14f, 5f); lineTo(18f, 5f); lineTo(18f, 19f); lineTo(14f, 19f); close()
            }
        }
    }

    val SkipNext: ImageVector by lazy {
        materialIcon("SkipNext") {
            materialPath {
                moveTo(6f, 18f); lineTo(14.5f, 12f); lineTo(6f, 6f); close()
                moveTo(16f, 6f); lineTo(18f, 6f); lineTo(18f, 18f); lineTo(16f, 18f); close()
            }
        }
    }
}
