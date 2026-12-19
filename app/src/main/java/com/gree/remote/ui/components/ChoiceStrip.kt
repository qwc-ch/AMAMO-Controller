package com.gree.remote.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gree.remote.ui.theme.PillShape

/** 自然换行，选中项从胶囊变为圆角矩形，不只依靠颜色区分。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChoiceStrip(
    labels: List<String>,
    selected: Int,
    enabled: Boolean = true,
    onSelect: (Int) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    FlowRow(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        labels.forEachIndexed { index, label ->
            val active = index == selected
            Surface(
                selected = active,
                onClick = { onSelect(index) },
                enabled = enabled,
                modifier = Modifier.weight(1f).defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .semantics { role = Role.RadioButton },
                shape = if (active) MaterialTheme.shapes.medium else PillShape,
                color = if (active) colors.primary else colors.surfaceContainer,
                contentColor = if (active) colors.onPrimary else colors.onSurface,
            ) {
                Text(label, modifier = Modifier.padding(horizontal = 8.dp, vertical = 14.dp),
                    textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
