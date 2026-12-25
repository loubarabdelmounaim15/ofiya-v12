package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.localization.AppLanguage
import com.example.localization.LocalLanguage
import com.example.localization.LocalStrings
import com.example.model.CraftType
import com.example.ui.components.AnimatedCraftIcon
import com.example.ui.components.OfiYaBrandLogo
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberLight
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.Charcoal700
import com.example.ui.theme.Charcoal800
import com.example.ui.theme.Charcoal900
import com.example.ui.theme.Charcoal950
import com.example.ui.theme.Cream200
import com.example.ui.theme.LocalReducedMotion

@Composable
fun OnboardingScreen(
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val currentLanguage = LocalLanguage.current
    val reducedMotion = LocalReducedMotion.current
    var currentPage by remember { mutableIntStateOf(0) }

    val pulse: Float
    if (reducedMotion) {
        pulse = 1f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "onboarding_pulse")
        val rawPulse by infiniteTransition.animateFloat(
            initialValue = 0.97f,
            targetValue = 1.03f,
            animationSpec = infiniteRepeatable(
                animation = tween(1500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse"
        )
        pulse = rawPulse
    }

    val slides = listOf(
        Triple(strings.onboardingTitle1, strings.onboardingDesc1, CraftType.PLUMBER),
        Triple(strings.onboardingTitle2, strings.onboardingDesc2, CraftType.ELECTRICIAN),
        Triple(strings.onboardingTitle3, strings.onboardingDesc3, CraftType.LOCKSMITH)
    )

    val trialBadgeText = when (currentLanguage) {
        AppLanguage.ES -> "14 DÍAS GRATIS • 3 €/MES"
        AppLanguage.CA -> "14 DIES GRATIS • 3 €/MES"
        AppLanguage.EN -> "14 DAYS FREE • €3/MO"
        AppLanguage.FR -> "14 JOURS GRATUITS • 3 €/MOIS"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Charcoal900, Charcoal950)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Skip Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OfiYaBrandLogo(
                    size = 38.dp,
                    borderWidth = 1.5.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = strings.appName,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = AmberLight
                )
            }

            TextButton(
                onClick = onFinish,
                modifier = Modifier.testTag("onboarding_skip_button")
            ) {
                Text(
                    text = strings.onboardingSkip,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AmberLight
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        AnimatedContent(
            targetState = currentPage,
            transitionSpec = {
                if (reducedMotion) {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                } else {
                    (slideInHorizontally(tween(340)) { width -> width / 3 } + fadeIn(tween(340))) togetherWith
                        (slideOutHorizontally(tween(260)) { width -> -width / 3 } + fadeOut(tween(260)))
                }
            },
            label = "onboarding_slide"
        ) { pageIndex ->
            val (title, desc, craftIcon) = slides[pageIndex]
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Visual Showcase Card in Warm Charcoal & Amber
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = Charcoal900,
                    modifier = Modifier
                        .fillMaxWidth(0.86f)
                        .widthIn(min = 220.dp, max = 300.dp)
                        .heightIn(min = 210.dp)
                        .scale(pulse)
                        .border(1.5.dp, AmberPrimary.copy(alpha = 0.6f), RoundedCornerShape(28.dp))
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(20.dp)
                    ) {
                        if (pageIndex == 0) {
                            OfiYaBrandLogo(
                                size = 104.dp,
                                animatedHalo = true,
                                borderWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AnimatedCraftIcon(craftType = CraftType.PLUMBER, size = 42.dp, isSelected = true, useDarkContainer = true)
                                AnimatedCraftIcon(craftType = CraftType.CARPENTER, size = 42.dp, isSelected = true, useDarkContainer = true)
                                AnimatedCraftIcon(craftType = CraftType.PAINTER, size = 42.dp, isSelected = true, useDarkContainer = true)
                            }
                        } else if (pageIndex == 1) {
                            AnimatedCraftIcon(
                                craftType = craftIcon,
                                size = 88.dp,
                                isSelected = true,
                                useDarkContainer = true
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Charcoal800
                            ) {
                                Text(
                                    text = "Madrid • Barcelona • Valencia • Sevilla",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AmberLight,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        } else {
                            AnimatedCraftIcon(
                                craftType = CraftType.HVAC,
                                size = 86.dp,
                                isSelected = true,
                                useDarkContainer = true
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = AmberContainer
                            ) {
                                Text(
                                    text = trialBadgeText,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF92400E),
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(34.dp))

                Text(
                    text = title,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    lineHeight = 30.sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = desc,
                    fontSize = 14.sp,
                    color = Cream200,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // Animated Page Indicators
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(slides.size) { index ->
                val isActive = index == currentPage
                val pillWidth by animateDpAsState(
                    targetValue = if (isActive) 28.dp else 8.dp,
                    animationSpec = tween(250),
                    label = "indicator_w"
                )
                val pillColor by animateColorAsState(
                    targetValue = if (isActive) AmberPrimary else Charcoal700,
                    animationSpec = tween(250),
                    label = "indicator_c"
                )
                Box(
                    modifier = Modifier
                        .height(8.dp)
                        .width(pillWidth)
                        .clip(RoundedCornerShape(4.dp))
                        .background(pillColor)
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = {
                if (currentPage < slides.lastIndex) {
                    currentPage++
                } else {
                    onFinish()
                }
            },
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = AmberPrimary,
                contentColor = Charcoal950
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("onboarding_next_button")
        ) {
            Text(
                text = if (currentPage < slides.lastIndex) strings.onboardingNext else strings.onboardingStart,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
