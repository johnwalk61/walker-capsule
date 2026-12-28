package com.walker.walkercapsule.ui.screens

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.walker.walkercapsule.ui.core.cards.FeatureCard
import com.walker.walkercapsule.ui.core.containers.RoundedCardContainer
import com.walker.walkercapsule.ui.features.display.ISLAND_SUB_PAGES
import com.walker.walkercapsule.ui.links.linkTo
import com.walker.walkercapsule.ui.navigation.IslandRoute
import com.walker.walkercapsule.ui.navigation.LinkPlace

@Composable
fun BehaviorTab(selectedPage: String?, onOpenPage: (String) -> Unit) {
    RoundedCardContainer(modifier = Modifier.padding(16.dp)) {
        ISLAND_SUB_PAGES.forEach { (id, titleRes, iconRes) ->
            FeatureCard(
                title = stringResource(titleRes),
                iconRes = iconRes,
                modifier = LinkPlace.of(IslandRoute.Page(id))?.let { Modifier.linkTo(it.path) } ?: Modifier,
                onClick = { onOpenPage(id) },
                isSelected = id == selectedPage,
            )
        }
    }
}
