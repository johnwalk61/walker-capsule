package com.walker.walkercapsule.ui.core.cards

import com.walker.walkercapsule.ui.links.translated
import com.walker.walkercapsule.ui.links.translatable
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.walker.walkercapsule.ui.links.LinkRow
import com.walker.walkercapsule.ui.links.LocalLinkRow
import com.walker.walkercapsule.ui.theme.cardListItemColors
import com.walker.walkercapsule.utils.HapticUtil

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FeatureCard(
    title: String,
    @DrawableRes iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    isSelected: Boolean = false,
) {
    val view = LocalView.current
    CompositionLocalProvider(LocalLinkRow provides LinkRow(onClick = onClick)) {
    ListItem(
        onClick = {
            HapticUtil.performVirtualKeyHaptic(view)
            onClick()
        },
        modifier = modifier.translatable(title, description),
        verticalAlignment = Alignment.CenterVertically,
        leadingContent = { PastelIcon(iconRes, contentDescription = null) },
        supportingContent = description?.let {
            {
                Text(
                    text = translated(it),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        colors = cardListItemColors(
            if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceBright,
        ),
        contentPadding = PaddingValues(16.dp),
        content = {
            Text(
                text = translated(title),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
    )
    }
}
