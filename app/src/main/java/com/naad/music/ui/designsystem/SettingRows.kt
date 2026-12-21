package com.naad.music.ui.designsystem

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.naad.music.R

/*
 * The rows of Settings, Streaming Quality and the Sleep Timer sheet (Figma "Settings · Phone", "Settings · Streaming
 * Quality", "Sleep Timer · Sheet"): the title in Body Large and an optional line under it in Body Medium on
 * On Surface Variant, on the screen margin, at least 56 dp tall (taller with larger text). The whole row is the target.
 */

/** A row that opens something or runs an action. */
@Composable
fun SettingRow(title: String, onClick: () -> Unit, modifier: Modifier = Modifier, subtitle: String? = null) {
    RowLayout(title, subtitle, modifier.clickable(role = Role.Button, onClick = onClick))
}

/**
 * A row with a Material [Switch] at the end (with a check in its thumb when on, as in the design); tapping anywhere on
 * the row flips it.
 */
@Composable
fun SwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    RowLayout(
        title,
        subtitle,
        modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
        trailing = {
            Switch(
                checked = checked,
                onCheckedChange = null,
                thumbContent = if (checked) {
                    { Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(SwitchDefaults.IconSize)) }
                } else {
                    null
                },
            )
        },
    )
}

/** One choice of a group: a Material [RadioButton] at the start, the label beside it. */
@Composable
fun RadioRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    RowLayout(
        title,
        subtitle,
        modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        leading = { RadioButton(selected = selected, onClick = null) },
    )
}

@Composable
private fun RowLayout(
    title: String,
    subtitle: String?,
    modifier: Modifier,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val margin = screenMargin()
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(PaddingValues(horizontal = margin, vertical = 8.dp)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        trailing?.invoke()
    }
}
