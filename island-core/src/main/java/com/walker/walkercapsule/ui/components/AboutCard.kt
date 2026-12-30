package com.walker.walkercapsule.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.walker.walkercapsule.IslandHost
import com.walker.walkercapsule.R
import com.walker.walkercapsule.ui.core.sheets.LicensesBottomSheet
import com.walker.walkercapsule.utils.HapticUtil

private const val REPO = "johnwalk61"

private val AVATAR_SIZE = 180.dp
private val START_SHAPE = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 6.dp, bottomEnd = 6.dp)
private val MIDDLE_SHAPE = RoundedCornerShape(6.dp)
private val END_SHAPE = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 20.dp, bottomEnd = 20.dp)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AboutCard(onAvatarLongClick: (Offset) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val view = LocalView.current
    var showLicenses by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceBright, MaterialTheme.shapes.extraSmall)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "${stringResource(R.string.app_name)} v${IslandHost.current.versionName}",
            style = MaterialTheme.typography.headlineLarge,
        )
        val appNameText = stringResource(R.string.app_name)
        val tagline = remember(appNameText) {
            val synonyms = listOf("awesome", "brilliant", "fantastic", "superb", "ace", "neat", "sweet", "stellar", "classy", "wonderful")
            "$appNameText is really ${synonyms.random()}"
        }
        Text(
            text = tagline,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )

        val rotation by rememberInfiniteTransition(label = "avatar").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(durationMillis = 30_000, easing = LinearEasing), RepeatMode.Restart),
            label = "avatar_rotation",
        )
        var avatarCenter by remember { mutableStateOf(Offset.Zero) }
        Box(
            modifier = Modifier
                .size(AVATAR_SIZE)
                .onGloballyPositioned { avatarCenter = it.boundsInRoot().center }
                .graphicsLayer { rotationZ = rotation }
                .clip(MaterialShapes.Cookie12Sided.toShape())
                .background(MaterialTheme.colorScheme.primaryContainer)
                .combinedClickable(
                    onClick = {},
                    onLongClick = { onAvatarLongClick(avatarCenter) },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.avatar),
                contentDescription = stringResource(R.string.content_desc_developer_avatar),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(AVATAR_SIZE)
                    .graphicsLayer { rotationZ = -rotation },
            )
        }

        Text(
            text = stringResource(R.string.developed_by_format, stringResource(R.string.app_developer_name)),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .clickable {
                    HapticUtil.performUIHaptic(view)
                    openUrl(context, "https://github.com/$REPO")
                }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(painterResource(R.drawable.brand_github), contentDescription = null, modifier = Modifier.size(20.dp))
            Text(text = REPO, style = MaterialTheme.typography.labelLarge)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .clickable {
                    HapticUtil.performUIHaptic(view)
                    openUrl(context, "https://github.com/johnwalk61/walker-climate/releases")
                }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(painterResource(R.drawable.brand_github), contentDescription = null, modifier = Modifier.size(20.dp))
            Text(text = "Walker Climate", style = MaterialTheme.typography.labelLarge)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .clickable {
                    HapticUtil.performUIHaptic(view)
                    openUrl(context, "https://github.com/johnwalk61/frig-droid/releases")
                }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(painterResource(R.drawable.brand_github), contentDescription = null, modifier = Modifier.size(20.dp))
            Text(text = "FrigDroid", style = MaterialTheme.typography.labelLarge)
        }

        OutlinedButton(
            onClick = {
                HapticUtil.performUIHaptic(view)
                showLicenses = true
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(painterResource(R.drawable.rounded_code_24), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.action_licenses_and_credits))
        }
    }

    if (showLicenses) LicensesBottomSheet(onDismissRequest = { showLicenses = false })
}

fun openUrl(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) }
}

