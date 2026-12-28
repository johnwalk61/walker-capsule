package com.walker.walkercapsule.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.walker.walkercapsule.ui.features.display.IslandPluginsUI
import com.walker.walkercapsule.ui.links.LinkMenuHost
import com.walker.walkercapsule.ui.links.LinkTarget
import com.walker.walkercapsule.ui.links.LocalLinkPath
import com.walker.walkercapsule.ui.navigation.IslandRoute
import com.walker.walkercapsule.ui.navigation.LinkPlace
import com.walker.walkercapsule.ui.theme.IslandTheme
import com.walker.walkercapsule.viewmodels.IslandViewModel

// One settings page, for a host that brings its own navigation. The link is the row to show, and the option inside its sheet
@Composable
fun IslandSettingsPage(place: LinkPlace, link: List<String> = emptyList(), onOpenPage: (String) -> Unit = {}) {
    val viewModel = viewModel<IslandViewModel>()
    LaunchedEffect(place, link) {
        viewModel.refreshPermissions()
        if (link.isNotEmpty()) LinkTarget.follow(place.path + link)
    }
    IslandTheme {
        LinkMenuHost {
            CompositionLocalProvider(LocalLinkPath provides place.path) {
                when (val route = place.route) {
                    is IslandRoute.Page -> PageContent(route.id, viewModel)
                    else -> if (place == LinkPlace.DUO) {
                        DuoTab(viewModel)
                    } else {
                        Column {
                            BehaviorTab(selectedPage = null, onOpenPage = onOpenPage)
                            IslandPluginsUI(viewModel, onOpenPage = onOpenPage)
                        }
                    }
                }
            }
        }
    }
}
