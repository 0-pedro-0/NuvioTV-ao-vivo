package com.nuvio.tv.ui.screens.tvchannels.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.nuvio.tv.R
import com.nuvio.tv.domain.model.TvChannelItem

private val CardBgIdle = Color(0xFF131826)
private val CardBgPlaying = Color(0xFF162438)
private val CardBgFocused = Color(0xFF1B2B44)
private val BrandCyan = Color(0xFF38BDF8)
private val BrandViolet = Color(0xFF8E44F6)
private val BrandAccentBrush = Brush.verticalGradient(listOf(Color(0xFF26CCEE), Color(0xFF8E44F6)))

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvChannelListItem(
    channel: TvChannelItem,
    isSelected: Boolean,
    isPlaying: Boolean = false,
    nowEpochMs: Long = System.currentTimeMillis(),
    onFocused: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isItemFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)

    Surface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { focusState ->
                isItemFocused = focusState.isFocused
                if (focusState.isFocused) {
                    onFocused()
                }
            },
        shape = ClickableSurfaceDefaults.shape(shape),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.015f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = when {
                isPlaying -> CardBgPlaying
                isSelected -> Color(0xFF172033)
                else -> CardBgIdle
            },
            focusedContainerColor = CardBgFocused
        ),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(2.dp, BrandCyan),
                shape = shape
            ),
            border = Border(
                border = BorderStroke(
                    1.dp,
                    when {
                        isPlaying -> BrandCyan.copy(alpha = 0.55f)
                        isSelected -> Color.White.copy(alpha = 0.18f)
                        else -> Color.White.copy(alpha = 0.06f)
                    }
                ),
                shape = shape
            )
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Faixa lateral de destaque ciano-violeta no canal focado ou em reprodução
            if (isItemFocused || isPlaying) {
                Box(
                    modifier = Modifier
                        .width(3.5.dp)
                        .fillMaxHeight()
                        .background(BrandAccentBrush)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Logo compacta do canal (decodificada no tamanho exato para economizar RAM na Mi Stick 4K)
                Box(
                    modifier = Modifier
                        .size(width = 48.dp, height = 34.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(Color(0xFF1B2030))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(7.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    val logoUrl = channel.displayLogo
                    if (!logoUrl.isNullOrBlank()) {
                        val context = LocalContext.current
                        val logoRequest = remember(logoUrl, context) {
                            ImageRequest.Builder(context)
                                .data(logoUrl)
                                .size(104, 74)
                                .build()
                        }
                        AsyncImage(
                            model = logoRequest,
                            contentDescription = channel.name,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(3.dp),
                            contentScale = ContentScale.Fit
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Tv,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.4f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Nome, tags de qualidade/codec e EPG compacto
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = channel.name,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )

                            if (channel.isFavorite) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = stringResource(R.string.tv_channels_favorited_button),
                                    tint = Color(0xFFFFD700),
                                    modifier = Modifier.size(13.dp)
                                )
                            }

                            // Até 3 selos limpos de resolução/codec (4K, FHD, H265, HD, SD)
                            channel.qualityTags.take(3).forEach { tag ->
                                QualityMicroTag(label = tag)
                            }
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        val nowProgram = channel.epgInfo?.nowProgram
                        if (isPlaying) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(BrandCyan.copy(alpha = 0.22f))
                                    .border(1.dp, BrandCyan.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 1.5.dp)
                            ) {
                                Text(
                                    text = "NO AR",
                                    color = BrandCyan,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1
                                )
                            }
                        } else if (nowProgram != null) {
                            val rem = nowProgram.remainingMinutes(nowEpochMs)
                            Text(
                                text = if (rem <= 0) "Finalizando" else stringResource(R.string.tv_channels_remaining_minutes, rem),
                                fontSize = 10.sp,
                                color = Color(0xFF94A3B8),
                                maxLines = 1
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    val nowProgram = channel.epgInfo?.nowProgram
                    if (nowProgram != null) {
                        val prog = nowProgram.progress(nowEpochMs)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = nowProgram.title,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFCBD5E1),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 11.sp,
                                modifier = Modifier.weight(1f)
                            )

                            if (prog > 0f) {
                                LinearProgressIndicator(
                                    progress = { prog },
                                    modifier = Modifier
                                        .width(52.dp)
                                        .height(3.dp)
                                        .clip(CircleShape),
                                    color = if (isPlaying || isItemFocused) BrandCyan else BrandViolet,
                                    trackColor = Color.White.copy(alpha = 0.12f)
                                )
                            }
                        }
                    } else {
                        Text(
                            text = channel.addonName,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF64748B),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun QualityMicroTag(label: String) {
    val upper = label.uppercase()
    val (bg, fg, border) = when {
        upper.contains("4K") -> Triple(
            Color(0x33F59E0B), Color(0xFFFCD34D), Color(0x66F59E0B)
        )
        upper.contains("H265") -> Triple(
            Color(0x33A855F7), Color(0xFFD8B4FE), Color(0x66A855F7)
        )
        upper.contains("FHD") -> Triple(
            Color(0x3338BDF8), Color(0xFF7DD3FC), Color(0x6638BDF8)
        )
        upper.contains("HD") -> Triple(
            Color(0x3310B981), Color(0xFF6EE7B7), Color(0x6610B981)
        )
        else -> Triple(
            Color(0x2894A3B8), Color(0xFFCBD5E1), Color(0x4494A3B8)
        )
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bg)
            .border(0.8.dp, border, RoundedCornerShape(4.dp))
            .padding(horizontal = 4.5.dp, vertical = 1.dp)
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}
