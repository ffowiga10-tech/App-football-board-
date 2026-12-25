package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stadium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ads.AdLoadState
import com.example.data.BoardTheme
import com.example.data.GraphicsQuality
import com.example.data.MatchSnapshot
import com.example.data.StadiumCatalog
import com.example.data.StadiumSpec
import com.example.firebase.OnlineUserProfile
import com.example.ui.BoardCanvas3D
import com.example.ui.theme.BrassGold
import com.example.ui.theme.CharcoalPanel
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.IvoryChalk
import com.example.ui.theme.MutedSage
import com.example.ui.theme.ObsidianSlate
import com.example.ui.theme.OnBrassGold
import com.example.ui.theme.SuccessMint

@Composable
fun StadiumsScreen(
    snapshot: MatchSnapshot,
    selectedTheme: BoardTheme,
    graphicsQuality: GraphicsQuality,
    tiltDeg: Float,
    yawDeg: Float,
    zoom: Float,
    pulsePhase: Float,
    isSignedIn: Boolean,
    profile: OnlineUserProfile?,
    adLoadState: AdLoadState,
    isUsingTestAds: Boolean,
    isBusy: Boolean,
    statusMessage: String?,
    onEquip: (StadiumSpec) -> Unit,
    onUnlockWithCoins: (StadiumSpec) -> Unit,
    onWatchAdForCoin: () -> Unit,
    onWatchAdForStadium: (StadiumSpec) -> Unit,
    onRetryLoadAd: () -> Unit,
    onSignInClick: () -> Unit,
    onClearMessage: () -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val coins = profile?.coins ?: 0L
    val ownedIds = remember(profile) {
        (profile?.unlockedStadiums.orEmpty() + StadiumCatalog.STARTER_ID).toSet()
    }
    val equippedId = profile?.equippedStadiumId?.takeIf { it in StadiumCatalog.validIds }
        ?: StadiumCatalog.STARTER_ID
    var previewId by remember(equippedId) { mutableStateOf(equippedId) }
    var showPayoutInfo by remember { mutableStateOf(false) }

    val previewSpec = StadiumCatalog.byId(previewId)
    val previewPalette = StadiumCatalog.resolvePalette(previewSpec.id, selectedTheme)
    val backdropFallback = if (LocalInspectionMode.current) {
        painterResource(previewSpec.backdropResId)
    } else null

    BackHandler { onBack() }

    Box(modifier = modifier.fillMaxSize().background(ObsidianSlate)) {
        // Live backdrop preview of the selected/equipped stadium
        AsyncImage(
            model = previewSpec.backdropResId,
            contentDescription = previewSpec.name,
            placeholder = backdropFallback,
            error = backdropFallback,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Subtle orbiting 3D board tinted with the previewed stadium's palette
        BoardCanvas3D(
            snapshot = snapshot,
            palette = previewPalette,
            tiltDeg = tiltDeg,
            yawDeg = yawDeg,
            zoom = zoom,
            pulsePhase = pulsePhase,
            localTeam = com.example.data.Team.HOME,
            canInteract = false,
            showTurnHalo = false,
            graphicsQuality = graphicsQuality,
            onCameraUpdated = {},
            modifier = Modifier.fillMaxSize()
        )

        // Atmospheric scrim so stadium cards and balance remain crystal clear
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to ObsidianSlate.copy(alpha = 0.88f),
                        0.45f to ObsidianSlate.copy(alpha = 0.62f),
                        1.0f to ObsidianSlate.copy(alpha = 0.92f)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top bar: Back + Title + TEST ADS badge | Coins + Watch Ad (+1) / Sign In
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(shape = CircleShape, color = CharcoalPanel.copy(alpha = 0.88f)) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("stadiums_back_button")) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = IvoryChalk
                            )
                        }
                    }
                    Icon(Icons.Filled.Stadium, contentDescription = null, tint = BrassGold, modifier = Modifier.size(20.dp))
                    Text(
                        text = stringResource(R.string.stadiums_title).uppercase(),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp
                        ),
                        color = IvoryChalk
                    )
                    if (isUsingTestAds) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = CharcoalSurface.copy(alpha = 0.9f),
                            modifier = Modifier.border(1.dp, BrassGold.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        ) {
                            Text(
                                text = stringResource(R.string.test_ads_badge),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.8.sp),
                                color = BrassGold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Gold coin balance pill
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = CharcoalPanel.copy(alpha = 0.92f),
                        modifier = Modifier
                            .border(1.dp, BrassGold.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
                            .testTag("stadiums_coin_balance")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MonetizationOn,
                                contentDescription = stringResource(R.string.cd_coin_icon),
                                tint = BrassGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.coins_label, coins),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = IvoryChalk
                            )
                        }
                    }

                    if (!isSignedIn) {
                        Button(
                            onClick = onSignInClick,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = OnBrassGold),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.height(48.dp).testTag("stadiums_signin_button")
                        ) {
                            Icon(Icons.Filled.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(stringResource(R.string.sign_in_google), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                        }
                    } else {
                        Button(
                            onClick = {
                                if (adLoadState == AdLoadState.UNAVAILABLE) onRetryLoadAd()
                                else onWatchAdForCoin()
                            },
                            enabled = !isBusy && adLoadState != AdLoadState.LOADING,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (adLoadState == AdLoadState.READY) BrassGold else CharcoalSurface,
                                contentColor = if (adLoadState == AdLoadState.READY) OnBrassGold else IvoryChalk
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.height(48.dp).testTag("watch_ad_coin_button")
                        ) {
                            when (adLoadState) {
                                AdLoadState.LOADING -> {
                                    CircularProgressIndicator(strokeWidth = 2.dp, color = BrassGold, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.watch_ad_loading), style = MaterialTheme.typography.labelLarge)
                                }
                                AdLoadState.UNAVAILABLE -> {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(stringResource(R.string.watch_ad_unavailable), style = MaterialTheme.typography.labelLarge)
                                }
                                else -> {
                                    Icon(Icons.Filled.OndemandVideo, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = stringResource(R.string.watch_ad_coin),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            }
                        }
                    }
                    Surface(shape = CircleShape, color = CharcoalPanel.copy(alpha = 0.88f)) {
                        IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("stadiums_settings_button")) {
                            Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.cd_settings), tint = IvoryChalk, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }

            // Optional status banner (unlocked, equipped, coin earned, ad notice)
            if (statusMessage != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CharcoalPanel.copy(alpha = 0.94f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, BrassGold.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                        .clickable { onClearMessage() }
                        .testTag("stadium_status_banner")
                ) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = IvoryChalk,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            // Center horizontal gallery of 5 stadiums
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(StadiumCatalog.all, key = { it.id }) { spec ->
                        val isOwned = spec.id in ownedIds
                        val isEquipped = spec.id == equippedId
                        val isSelectedPreview = spec.id == previewId
                        val adsWatched = (profile?.stadiumAdProgress?.get(spec.id) ?: 0L).toInt()
                        val canAfford = coins >= spec.coinCost.toLong()

                        StadiumCard(
                            spec = spec,
                            isOwned = isOwned,
                            isEquipped = isEquipped,
                            isSelectedPreview = isSelectedPreview,
                            canAfford = canAfford,
                            adsWatched = adsWatched,
                            isSignedIn = isSignedIn,
                            adLoadState = adLoadState,
                            isBusy = isBusy,
                            onSelectPreview = { previewId = spec.id },
                            onEquip = {
                                previewId = spec.id
                                onEquip(spec)
                            },
                            onUnlockCoins = {
                                previewId = spec.id
                                onUnlockWithCoins(spec)
                            },
                            onWatchAdUnlock = {
                                previewId = spec.id
                                if (adLoadState == AdLoadState.UNAVAILABLE) onRetryLoadAd()
                                else onWatchAdForStadium(spec)
                            }
                        )
                    }
                }
            }

            // Compact bottom info bar explaining coins + creator payout setup button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CharcoalPanel.copy(alpha = 0.88f),
                    modifier = Modifier.border(1.dp, HairlineBorder, RoundedCornerShape(16.dp))
                ) {
                    Text(
                        text = stringResource(R.string.stadium_economy_bar),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = MutedSage,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CharcoalPanel.copy(alpha = 0.88f),
                    modifier = Modifier
                        .border(1.dp, HairlineBorder, RoundedCornerShape(16.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .clickable { showPayoutInfo = true }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("payout_info_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = stringResource(R.string.cd_payout_info),
                            tint = BrassGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.how_to_earn_title),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = IvoryChalk
                        )
                    }
                }
            }
        }
    }

    if (showPayoutInfo) {
        AlertDialog(
            onDismissRequest = { showPayoutInfo = false },
            containerColor = CharcoalPanel,
            titleContentColor = IvoryChalk,
            textContentColor = MutedSage,
            title = {
                Text(
                    text = stringResource(R.string.how_to_earn_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.how_to_earn_hint),
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(onClick = { showPayoutInfo = false }) {
                    Text("Got it", color = BrassGold, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun StadiumCard(
    spec: StadiumSpec,
    isOwned: Boolean,
    isEquipped: Boolean,
    isSelectedPreview: Boolean,
    canAfford: Boolean,
    adsWatched: Int,
    isSignedIn: Boolean,
    adLoadState: AdLoadState,
    isBusy: Boolean,
    onSelectPreview: () -> Unit,
    onEquip: () -> Unit,
    onUnlockCoins: () -> Unit,
    onWatchAdUnlock: () -> Unit
) {
    val borderColor = when {
        isEquipped -> BrassGold
        isSelectedPreview -> spec.previewAccent
        else -> HairlineBorder
    }
    val previewPlaceholder = if (LocalInspectionMode.current) {
        painterResource(spec.backdropResId)
    } else null

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CharcoalPanel.copy(alpha = 0.94f),
        border = BorderStroke(if (isEquipped || isSelectedPreview) 2.dp else 1.dp, borderColor),
        modifier = Modifier
            .width(248.dp)
            .clickable(onClick = onSelectPreview)
            .testTag("stadium_card_${spec.id}")
    ) {
        Column {
            // 16:9 backdrop thumbnail with badges & turf swatches
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            ) {
                AsyncImage(
                    model = spec.backdropResId,
                    contentDescription = stringResource(R.string.cd_stadium_card, spec.name),
                    placeholder = previewPlaceholder,
                    error = previewPlaceholder,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.65f to ObsidianSlate.copy(alpha = 0.25f),
                                1f to ObsidianSlate.copy(alpha = 0.85f)
                            )
                        )
                )

                // Top-right ownership badge
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                ) {
                    when {
                        isEquipped -> BadgePill(stringResource(R.string.equipped_badge), BrassGold, OnBrassGold)
                        spec.coinCost == 0 -> BadgePill(stringResource(R.string.free_badge), SuccessMint, ObsidianSlate)
                        !isOwned -> {
                            Surface(
                                shape = CircleShape,
                                color = ObsidianSlate.copy(alpha = 0.8f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = "Locked",
                                    tint = BrassGold,
                                    modifier = Modifier.padding(5.dp).size(14.dp)
                                )
                            }
                        }
                    }
                }

                // Turf / Rail / Accent swatches pinned bottom-left over thumbnail
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    SwatchDot(spec.palette.turfLight)
                    SwatchDot(spec.palette.frameTop)
                    SwatchDot(spec.palette.cornerBrass)
                }
            }

            // Metadata & CTA actions
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = spec.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = IvoryChalk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = spec.subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = MutedSage,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val adReq = spec.adUnlocksRequired
                if (!isOwned && adReq != null) {
                    LinearProgressIndicator(
                        progress = { (adsWatched.toFloat() / adReq.toFloat()).coerceIn(0f, 1f) },
                        color = spec.previewAccent,
                        trackColor = CharcoalSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }

                when {
                    isEquipped -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(BrassGold.copy(alpha = 0.16f)),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = BrassGold, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = stringResource(R.string.equipped_badge),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = BrassGold
                            )
                        }
                    }

                    isOwned -> {
                        OutlinedButton(
                            onClick = onEquip,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("equip_${spec.id}")
                        ) {
                            Text(
                                text = stringResource(R.string.equip_action),
                                color = IvoryChalk,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    else -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Button(
                                onClick = onUnlockCoins,
                                enabled = !isBusy && (!isSignedIn || canAfford),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BrassGold,
                                    contentColor = OnBrassGold,
                                    disabledContainerColor = CharcoalSurface,
                                    disabledContentColor = MutedSage
                                ),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("unlock_coins_${spec.id}")
                            ) {
                                Icon(Icons.Filled.MonetizationOn, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = stringResource(R.string.unlock_with_coins, spec.coinCost),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1
                                )
                            }

                            if (adReq != null) {
                                OutlinedButton(
                                    onClick = onWatchAdUnlock,
                                    enabled = !isBusy && adLoadState != AdLoadState.LOADING,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, spec.previewAccent.copy(alpha = 0.75f)),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .weight(0.85f)
                                        .height(48.dp)
                                        .testTag("unlock_ad_${spec.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.OndemandVideo,
                                        contentDescription = null,
                                        tint = spec.previewAccent,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = stringResource(R.string.unlock_with_ads, adsWatched, adReq),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = IvoryChalk,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BadgePill(text: String, bg: Color, fg: Color) {
    Surface(shape = RoundedCornerShape(8.dp), color = bg) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
            color = fg,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun SwatchDot(color: Color) {
    Box(
        modifier = Modifier
            .size(11.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape)
    )
}
