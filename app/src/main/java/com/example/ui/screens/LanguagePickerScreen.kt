package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.localization.AppLanguage
import com.example.localization.LocalStrings
import com.example.ui.components.OfiYaBrandLogo
import com.example.ui.theme.AmberLight
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.Charcoal700
import com.example.ui.theme.Charcoal800
import com.example.ui.theme.Charcoal850
import com.example.ui.theme.Charcoal900
import com.example.ui.theme.Charcoal950
import com.example.ui.theme.Cream200
import com.example.ui.theme.Cream300
import com.example.ui.theme.LocalReducedMotion

@Composable
fun LanguagePickerScreen(
    initialLanguage: AppLanguage = AppLanguage.ES,
    onPreviewLanguage: (AppLanguage) -> Unit,
    onConfirmLanguage: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val reducedMotion = LocalReducedMotion.current
    var selected by remember { mutableStateOf(initialLanguage) }
    var visible by remember { mutableStateOf(reducedMotion) }

    LaunchedEffect(Unit) {
        visible = true
    }

    val contentAlpha by animateFloatAsState(
        targetValue = if (visible || reducedMotion) 1f else 0f,
        animationSpec = tween(if (reducedMotion) 0 else 420),
        label = "lang_picker_alpha"
    )

    val orderedLanguages = remember {
        listOf(AppLanguage.ES, AppLanguage.CA, AppLanguage.EN, AppLanguage.FR)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Charcoal900, Charcoal950)))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp)
                .alpha(contentAlpha),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            OfiYaBrandLogo(
                size = 76.dp,
                animatedHalo = !reducedMotion,
                borderWidth = 2.dp
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = strings.langPickerTitle,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("language_picker_title")
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = strings.langPickerSubtitle,
                fontSize = 13.sp,
                color = Cream200,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp
            )

            Spacer(modifier = Modifier.height(22.dp))

            orderedLanguages.forEach { lang ->
                val isSelected = selected == lang
                val scale by animateFloatAsState(
                    targetValue = if (isSelected && !reducedMotion) 1.02f else 1f,
                    animationSpec = if (reducedMotion) tween(0) else spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "lang_card_scale_${lang.code}"
                )
                val cardBg by animateColorAsState(
                    targetValue = if (isSelected) Charcoal800 else Charcoal850,
                    animationSpec = tween(if (reducedMotion) 0 else 200),
                    label = "lang_card_bg_${lang.code}"
                )
                val borderColor by animateColorAsState(
                    targetValue = if (isSelected) AmberPrimary else Charcoal700,
                    animationSpec = tween(if (reducedMotion) 0 else 200),
                    label = "lang_card_border_${lang.code}"
                )

                val subtitle = when (lang) {
                    AppLanguage.ES -> strings.langPickerSubEs
                    AppLanguage.CA -> strings.langPickerSubCa
                    AppLanguage.EN -> strings.langPickerSubEn
                    AppLanguage.FR -> strings.langPickerSubFr
                }

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .scale(scale)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            selected = lang
                            onPreviewLanguage(lang)
                        }
                        .testTag("language_option_${lang.code}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LanguageFlagBadge(language = lang, modifier = Modifier.size(width = 44.dp, height = 30.dp))
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = lang.displayName,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) AmberLight else Color.White
                            )
                            Text(
                                text = subtitle,
                                fontSize = 12.sp,
                                color = Cream300
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = lang.displayName,
                                tint = AmberPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        } else {
                            Surface(
                                shape = CircleShape,
                                color = Color.Transparent,
                                border = BorderStroke(1.5.dp, Charcoal700),
                                modifier = Modifier.size(22.dp)
                            ) {}
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f, fill = true))
            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = { onConfirmLanguage(selected) },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmberPrimary,
                    contentColor = Charcoal950
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("language_picker_continue_btn")
            ) {
                Text(
                    text = strings.langPickerContinueBtn,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun LanguageFlagBadge(
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier.clip(RoundedCornerShape(6.dp))
    ) {
        val w = size.width
        val h = size.height
        clipRect(0f, 0f, w, h) {
            when (language) {
                AppLanguage.ES -> {
                    drawRect(Color(0xFFC60B1E), topLeft = Offset.Zero, size = Size(w, h * 0.25f))
                    drawRect(Color(0xFFFFC400), topLeft = Offset(0f, h * 0.25f), size = Size(w, h * 0.5f))
                    drawRect(Color(0xFFC60B1E), topLeft = Offset(0f, h * 0.75f), size = Size(w, h * 0.25f))
                    drawRoundRect(
                        color = Color(0xFFA61C20),
                        topLeft = Offset(w * 0.22f, h * 0.36f),
                        size = Size(w * 0.14f, h * 0.28f),
                        cornerRadius = CornerRadius(3f, 3f)
                    )
                }
                AppLanguage.CA -> {
                    val stripeH = h / 9f
                    for (i in 0 until 9) {
                        val color = if (i % 2 == 0) Color(0xFFFCDD09) else Color(0xFFDA121A)
                        drawRect(color, topLeft = Offset(0f, i * stripeH), size = Size(w, stripeH + 1f))
                    }
                }
                AppLanguage.EN -> {
                    drawRect(Color(0xFF012169), topLeft = Offset.Zero, size = size)
                    drawLine(Color.White, Offset(0f, 0f), Offset(w, h), strokeWidth = h * 0.22f)
                    drawLine(Color.White, Offset(w, 0f), Offset(0f, h), strokeWidth = h * 0.22f)
                    drawLine(Color(0xFFC8102E), Offset(0f, 0f), Offset(w, h), strokeWidth = h * 0.10f)
                    drawLine(Color(0xFFC8102E), Offset(w, 0f), Offset(0f, h), strokeWidth = h * 0.10f)
                    drawRect(Color.White, topLeft = Offset(w * 0.38f, 0f), size = Size(w * 0.24f, h))
                    drawRect(Color.White, topLeft = Offset(0f, h * 0.34f), size = Size(w, h * 0.32f))
                    drawRect(Color(0xFFC8102E), topLeft = Offset(w * 0.42f, 0f), size = Size(w * 0.16f, h))
                    drawRect(Color(0xFFC8102E), topLeft = Offset(0f, h * 0.40f), size = Size(w, h * 0.20f))
                }
                AppLanguage.FR -> {
                    drawRect(Color(0xFF0055A4), topLeft = Offset.Zero, size = Size(w / 3f, h))
                    drawRect(Color.White, topLeft = Offset(w / 3f, 0f), size = Size(w / 3f, h))
                    drawRect(Color(0xFFEF4135), topLeft = Offset(2f * w / 3f, 0f), size = Size(w / 3f + 1f, h))
                }
            }
        }
    }
}
