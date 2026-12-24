package com.example.ui.screens

import android.app.Activity
import android.util.Patterns
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.auth.AuthErrorKey
import com.example.auth.findActivity
import com.example.data.SpainData
import com.example.localization.AppLanguage
import com.example.localization.LocalLanguage
import com.example.localization.LocalStrings
import com.example.model.CraftType
import com.example.ui.components.OfiYaBrandLogo
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberDark
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.Charcoal800
import com.example.ui.theme.Charcoal900
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuthScreen(
    isLoading: Boolean = false,
    authError: AuthErrorKey = AuthErrorKey.NONE,
    authErrorDetail: String? = null,
    needsEmailCheck: Boolean = false,
    onClearFeedback: () -> Unit = {},
    onCancelAuth: () -> Unit = {},
    onGoogleSignIn: (Activity, role: String, clearStateFirst: Boolean) -> Unit,
    onGoogleBrowserSignIn: (Activity, role: String) -> Unit = { _, _ -> },
    onEmailLogin: (email: String, password: String) -> Unit,
    onEmailSignUp: (
        role: String,
        fullName: String,
        email: String,
        password: String,
        phone: String,
        city: String,
        postalCode: String,
        craft: String,
        hourlyRate: Double
    ) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val currentLang = LocalLanguage.current
    val reducedMotion = LocalReducedMotion.current

    var isSignUpMode by rememberSaveable { mutableStateOf(false) }
    var selectedRole by rememberSaveable { mutableStateOf("client") } // Only "client" or "craftsman"

    var fullName by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var phone by rememberSaveable { mutableStateOf("+34 ") }
    var city by rememberSaveable { mutableStateOf("Madrid") }
    var postalCode by rememberSaveable { mutableStateOf("28001") }
    var selectedCraft by rememberSaveable { mutableStateOf(CraftType.PLUMBER.id) }
    var hourlyRateInput by rememberSaveable { mutableStateOf("35") }
    var localError by remember { mutableStateOf<String?>(null) }

    val serverErrorText = when (authError) {
        AuthErrorKey.NONE -> null
        AuthErrorKey.INVALID_CREDENTIALS -> strings.errorInvalidCredentials
        AuthErrorKey.INVALID_EMAIL -> strings.errorInvalidEmail
        AuthErrorKey.EMAIL_TAKEN -> strings.errorEmailTaken
        AuthErrorKey.MISSING_FIELDS -> strings.errorMissingFields
        AuthErrorKey.WEAK_PASSWORD -> strings.errorWeakPassword
        AuthErrorKey.GOOGLE_UNAVAILABLE -> strings.errorGoogleUnavailable
        AuthErrorKey.GOOGLE_NO_ACCOUNT -> strings.errorGoogleNoAccount
        AuthErrorKey.GOOGLE_CLIENT_ID_MISSING -> strings.errorGoogleClientIdMissing
        AuthErrorKey.GOOGLE_PROVIDER_DISABLED -> strings.errorGoogleProviderDisabled
        AuthErrorKey.GOOGLE_DEVELOPER_ERROR -> strings.errorGoogleDeveloperConfig
        AuthErrorKey.GOOGLE_CANCELLED -> strings.errorGoogleCancelled
        AuthErrorKey.GOOGLE_NONCE_MISMATCH -> strings.errorGoogleNonceMismatch
        AuthErrorKey.TIMEOUT -> strings.errorGoogleTimeout
        AuthErrorKey.SUPABASE_NOT_CONFIGURED -> strings.errorSupabaseConfig
        AuthErrorKey.CHECK_EMAIL_CONFIRMATION -> strings.checkEmailNotice
        AuthErrorKey.NETWORK -> strings.errorNetwork
        AuthErrorKey.UNKNOWN -> strings.errorGenericLoad
    }
    val displayedError = localError ?: serverErrorText
    val isGoogleRelatedError = localError == null && authError in setOf(
        AuthErrorKey.GOOGLE_UNAVAILABLE,
        AuthErrorKey.GOOGLE_NO_ACCOUNT,
        AuthErrorKey.GOOGLE_CLIENT_ID_MISSING,
        AuthErrorKey.GOOGLE_PROVIDER_DISABLED,
        AuthErrorKey.GOOGLE_DEVELOPER_ERROR,
        AuthErrorKey.GOOGLE_CANCELLED,
        AuthErrorKey.GOOGLE_NONCE_MISMATCH,
        AuthErrorKey.TIMEOUT,
        AuthErrorKey.NETWORK,
        AuthErrorKey.UNKNOWN
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Bar Language Selector
        item {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AppLanguage.entries.forEach { lang ->
                    val isSelected = currentLang == lang
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) AmberPrimary else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { onLanguageChange(lang) }
                            .testTag("lang_chip_${lang.code}")
                    ) {
                        Text(
                            text = "${lang.flag} ${lang.code.uppercase()}",
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Emblem & Title
        item {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(vertical = 4.dp)
            ) {
                OfiYaBrandLogo(
                    size = 92.dp,
                    animatedHalo = true,
                    borderWidth = 2.dp
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = strings.welcomeTitle,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Text(
                    text = strings.selectRole,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Login vs Sign Up Mode Toggle
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (!isSignUpMode) Charcoal900 else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable {
                            isSignUpMode = false
                            localError = null
                            onClearFeedback()
                        }
                        .testTag("auth_login_tab")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = strings.loginTab,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (!isSignUpMode) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSignUpMode) Charcoal900 else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable {
                            isSignUpMode = true
                            localError = null
                            onClearFeedback()
                        }
                        .testTag("auth_signup_tab")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = strings.signupTab,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSignUpMode) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Email Confirmation Info Banner
        if (needsEmailCheck) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StatusSuccess.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = StatusSuccess,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.checkEmailNotice,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Role Selection Cards (Only Client or Craftsman; Admin is strictly server-assigned)
        item {
            AnimatedVisibility(
                visible = isSignUpMode,
                enter = if (reducedMotion) fadeIn(tween(0)) else fadeIn(tween(220)),
                exit = if (reducedMotion) fadeOut(tween(0)) else fadeOut(tween(180))
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    RoleChoiceCard(
                        title = strings.roleClientTitle,
                        description = strings.roleClientDesc,
                        icon = Icons.Default.Person,
                        isSelected = selectedRole == "client",
                        badge = null,
                        onClick = { selectedRole = "client" },
                        modifier = Modifier.testTag("role_client_card")
                    )

                    val craftsmanBadge = when (currentLang) {
                        AppLanguage.ES -> "14D GRATIS • 3 €/m"
                        AppLanguage.CA -> "14D GRATIS • 3 €/m"
                        AppLanguage.EN -> "14D FREE • €3/mo"
                        AppLanguage.FR -> "14J GRATUITS • 3 €/m"
                    }
                    RoleChoiceCard(
                        title = strings.roleCraftsmanTitle,
                        description = strings.roleCraftsmanDesc,
                        icon = Icons.Default.Build,
                        isSelected = selectedRole == "craftsman",
                        badge = craftsmanBadge,
                        onClick = { selectedRole = "craftsman" },
                        modifier = Modifier.testTag("role_craftsman_card")
                    )
                }
            }
        }

        // Credentials Form (Login & Sign Up)
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isSignUpMode) {
                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it; localError = null },
                            label = { Text(strings.fullNameLabel, fontSize = 12.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("signup_name_input")
                        )
                    }

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it; localError = null },
                        label = { Text(strings.emailLabel, fontSize = 12.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_email_input")
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; localError = null },
                        label = { Text(strings.passwordLabel, fontSize = 12.sp) },
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = strings.passwordLabel,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_password_input")
                    )

                    if (isSignUpMode) {
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text(strings.phoneLabel, fontSize = 12.sp) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = city,
                                onValueChange = { city = it },
                                label = { Text(strings.cityLabel, fontSize = 12.sp) },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = postalCode,
                                onValueChange = { if (it.length <= 5) postalCode = it },
                                label = { Text(strings.postalCodeLabel, fontSize = 12.sp) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (selectedRole == "craftsman") {
                            Text(
                                text = strings.craftCategoryLabel,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            LazyRow(
                                contentPadding = PaddingValues(vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(CraftType.entries.toTypedArray()) { craft ->
                                    val selected = selectedCraft == craft.id
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            selectedCraft = craft.id
                                            hourlyRateInput = craft.defaultPricePerHour.toInt().toString()
                                        },
                                        label = {
                                            Text(
                                                text = getCraftLocalizedName(craft, strings),
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = AmberPrimary,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = hourlyRateInput,
                                onValueChange = { hourlyRateInput = it },
                                label = { Text(strings.hourlyRateSignupLabel, fontSize = 12.sp) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    if (!displayedError.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = StatusError.copy(alpha = 0.08f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, StatusError.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_error_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = displayedError,
                                    fontSize = 12.sp,
                                    color = StatusError,
                                    fontWeight = FontWeight.Medium
                                )
                                if (localError == null && !authErrorDetail.isNullOrBlank()) {
                                    Text(
                                        text = "${strings.authErrorDetailPrefix}: $authErrorDetail",
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.testTag("auth_error_detail_text")
                                    )
                                }
                                if (isGoogleRelatedError) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        OutlinedButton(
                                            enabled = !isLoading,
                                            onClick = {
                                                val activity = context.findActivity()
                                                if (activity != null) {
                                                    localError = null
                                                    onGoogleSignIn(activity, selectedRole, true)
                                                }
                                            },
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("auth_retry_google_button"),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text(
                                                text = strings.googleRetryBtn,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Button(
                                            enabled = !isLoading,
                                            onClick = {
                                                val activity = context.findActivity()
                                                if (activity != null) {
                                                    localError = null
                                                    onGoogleBrowserSignIn(activity, selectedRole)
                                                }
                                            },
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("google_browser_oauth_button"),
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = Charcoal900)
                                        ) {
                                            Text(
                                                text = strings.googleBrowserFallbackBtn,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        enabled = !isLoading,
                        onClick = {
                            val cleanEmail = email.trim()
                            val cleanName = fullName.trim()
                            val cleanPhone = phone.trim()
                            val cleanCity = city.trim()
                            val cleanPostal = postalCode.trim()
                            val isEmailValid = Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()
                            if (isSignUpMode) {
                                when {
                                    cleanName.isBlank() || cleanEmail.isBlank() || password.isBlank() -> {
                                        localError = strings.errorMissingFields
                                    }
                                    !isEmailValid -> {
                                        localError = strings.errorInvalidEmail
                                    }
                                    password.length < 6 -> {
                                        localError = strings.errorWeakPassword
                                    }
                                    !SpainData.isValidSpanishPostalCode(cleanPostal) -> {
                                        localError = strings.invalidPostalCodeError
                                    }
                                    else -> {
                                        localError = null
                                        val rate = hourlyRateInput.trim().toDoubleOrNull() ?: 35.0
                                        onEmailSignUp(
                                            selectedRole,
                                            cleanName,
                                            cleanEmail,
                                            password,
                                            cleanPhone,
                                            cleanCity,
                                            cleanPostal,
                                            selectedCraft,
                                            rate
                                        )
                                    }
                                }
                            } else {
                                when {
                                    cleanEmail.isBlank() || password.isBlank() -> {
                                        localError = strings.errorMissingFields
                                    }
                                    !isEmailValid -> {
                                        localError = strings.errorInvalidEmail
                                    }
                                    else -> {
                                        localError = null
                                        onEmailLogin(cleanEmail, password)
                                    }
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("auth_submit_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary)
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = if (isSignUpMode) strings.createAccountBtn else strings.signInBtn,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        // Google Sign In Button (Credential Manager + nonce + Browser OAuth fallback)
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    enabled = !isLoading,
                    onClick = {
                        val activity = context.findActivity()
                        if (activity != null) {
                            localError = null
                            onGoogleSignIn(activity, selectedRole, false)
                        } else {
                            localError = strings.errorGoogleUnavailable
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("google_signin_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Charcoal900,
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        text = strings.signInGoogle,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    enabled = !isLoading,
                    onClick = {
                        val activity = context.findActivity()
                        if (activity != null) {
                            localError = null
                            onGoogleBrowserSignIn(activity, selectedRole)
                        } else {
                            localError = strings.errorGoogleUnavailable
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("auth_browser_fallback_btn"),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Text(
                        text = strings.googleBrowserFallbackBtn,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isLoading) {
                    TextButton(
                        onClick = onCancelAuth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("auth_cancel_loading_button")
                    ) {
                        Text(
                            text = strings.cancelLoadingBtn,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AmberPrimary
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoleChoiceCard(
    title: String,
    description: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isSelected: Boolean,
    badge: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        ),
        border = androidx.compose.foundation.BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) AmberPrimary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = if (isSelected) AmberPrimary else Charcoal800,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (badge != null) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = AmberContainer
                        ) {
                            Text(
                                text = badge,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = AmberDark,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = description,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 16.sp
                )
            }

            if (isSelected) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = strings.verifiedBadge,
                    tint = AmberPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
