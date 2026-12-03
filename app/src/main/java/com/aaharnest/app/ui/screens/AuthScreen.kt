package com.aaharnest.app.ui.screens

import android.util.Patterns
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aaharnest.app.data.remote.ApiAuthCheckResponse
import com.aaharnest.app.ui.components.AaharNestLogoMark
import com.aaharnest.app.ui.components.AaharNestWordmark
import com.aaharnest.app.ui.theme.CharcoalText
import com.aaharnest.app.ui.theme.DangerRed
import com.aaharnest.app.ui.theme.DeepForest
import com.aaharnest.app.ui.theme.HarvestGold
import com.aaharnest.app.ui.theme.MutedSageText
import com.aaharnest.app.ui.theme.PlayfairDisplay
import com.aaharnest.app.ui.theme.PrimaryGreen
import com.aaharnest.app.ui.theme.PureWhite
import com.aaharnest.app.ui.theme.SageSurface
import com.aaharnest.app.ui.theme.SoftCream
import com.aaharnest.app.ui.theme.SoftSage
import com.aaharnest.app.ui.theme.WarmBorder
import com.aaharnest.app.ui.theme.WarmCream

private enum class AuthFlowStep {
    EMAIL,
    PASSWORD,
    OTP,
    RESET_PASSWORD
}

/**
 * Implements the exact AaharNest web authentication flow (/en/auth):
 * 1. Enter email -> POST /api/auth/check
 * 2. If existing user with password -> Password step (POST /api/auth/login -> GET /api/auth/me)
 *    with option to switch to Email OTP or Forgot Password.
 * 3. Otherwise -> calls POST /api/auth/otp/request and shows OTP verification step
 *    (with optional Name input for new user registration) -> POST /api/auth/otp/verify -> GET /api/auth/me.
 * 4. Forgot password -> POST /api/auth/password/forgot -> 6-digit code + new password (>=8 chars) -> POST /api/auth/password/reset.
 */
@Composable
fun AuthScreen(
    initialEmail: String = "",
    onCheckEmail: (email: String, onResult: (Result<ApiAuthCheckResponse>) -> Unit) -> Unit,
    onRequestOtp: (email: String, onResult: (Boolean, String) -> Unit) -> Unit,
    onVerifyOtp: (email: String, code: String, name: String?, onResult: (Boolean, String) -> Unit) -> Unit,
    onSignInWithPassword: (email: String, password: String, onResult: (Boolean, String) -> Unit) -> Unit,
    onForgotPassword: (email: String, onResult: (Boolean, String) -> Unit) -> Unit,
    onResetPassword: (email: String, code: String, newPassword: String, onResult: (Boolean, String) -> Unit) -> Unit,
    onContinueAsGuest: () -> Unit,
    onAuthSuccess: () -> Unit
) {
    var step by remember { mutableStateOf(AuthFlowStep.EMAIL) }
    var email by remember(initialEmail) { mutableStateOf(initialEmail) }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var code by remember { mutableStateOf("") }
    var fullName by remember { mutableStateOf("") }
    var isNewUser by remember { mutableStateOf(false) }
    var accountHasPassword by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    fun validateEmail(raw: String): Boolean =
        raw.isNotBlank() && Patterns.EMAIL_ADDRESS.matcher(raw.trim()).matches()

    fun resetToEmailStep() {
        step = AuthFlowStep.EMAIL
        password = ""
        code = ""
        fullName = ""
        isNewUser = false
        accountHasPassword = false
        feedbackMessage = null
        isError = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmCream)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .testTag("auth_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = SoftCream),
                border = BorderStroke(1.dp, WarmBorder),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AaharNestLogoMark(size = 38.dp)
                        AaharNestWordmark(fontSizeSp = 22f)
                    }

                    Spacer(Modifier.height(16.dp))

                    Text(
                        text = when (step) {
                            AuthFlowStep.EMAIL -> "Welcome to AaharNest"
                            AuthFlowStep.PASSWORD -> "Welcome Back"
                            AuthFlowStep.OTP -> if (isNewUser) "Create Your Account" else "Verify Your Email"
                            AuthFlowStep.RESET_PASSWORD -> "Reset Password"
                        },
                        fontFamily = PlayfairDisplay,
                        fontWeight = FontWeight.Bold,
                        fontSize = 25.sp,
                        color = DeepForest,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(6.dp))

                    Text(
                        text = when (step) {
                            AuthFlowStep.EMAIL -> "Sign in or create your AaharNest account using your email."
                            AuthFlowStep.PASSWORD -> "Enter your password to sign in."
                            AuthFlowStep.OTP -> "Enter the 6-digit code we emailed you."
                            AuthFlowStep.RESET_PASSWORD -> "Enter the 6-digit reset code from your email and choose a new password."
                        },
                        fontSize = 13.5.sp,
                        color = MutedSageText,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(18.dp))

                    if (step != AuthFlowStep.EMAIL) {
                        Surface(
                            color = SageSurface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, SoftSage),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = email.trim(),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = DeepForest,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = { if (!isLoading) resetToEmailStep() },
                                    enabled = !isLoading
                                ) {
                                    Text("Change", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = DeepForest)
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }

                    when (step) {
                        AuthFlowStep.EMAIL -> {
                            OutlinedTextField(
                                value = email,
                                onValueChange = { email = it; feedbackMessage = null; isError = false },
                                placeholder = { Text("Email address", fontSize = 14.sp, color = MutedSageText) },
                                leadingIcon = {
                                    Icon(Icons.Filled.Email, contentDescription = null, tint = DeepForest, modifier = Modifier.size(19.dp))
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                singleLine = true,
                                enabled = !isLoading,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = PureWhite,
                                    unfocusedContainerColor = PureWhite,
                                    focusedBorderColor = DeepForest,
                                    unfocusedBorderColor = WarmBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_email_input")
                            )
                        }

                        AuthFlowStep.PASSWORD -> {
                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it; feedbackMessage = null; isError = false },
                                placeholder = { Text("Password", fontSize = 14.sp, color = MutedSageText) },
                                leadingIcon = {
                                    Icon(Icons.Filled.Lock, contentDescription = null, tint = DeepForest, modifier = Modifier.size(19.dp))
                                },
                                trailingIcon = {
                                    IconButton(onClick = { showPassword = !showPassword }) {
                                        Icon(
                                            imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (showPassword) "Hide password" else "Show password",
                                            tint = MutedSageText
                                        )
                                    }
                                },
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                singleLine = true,
                                enabled = !isLoading,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = PureWhite,
                                    unfocusedContainerColor = PureWhite,
                                    focusedBorderColor = DeepForest,
                                    unfocusedBorderColor = WarmBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_password_input")
                            )
                        }

                        AuthFlowStep.OTP -> {
                            if (isNewUser) {
                                OutlinedTextField(
                                    value = fullName,
                                    onValueChange = { fullName = it; feedbackMessage = null; isError = false },
                                    placeholder = { Text("Your name (optional)", fontSize = 14.sp, color = MutedSageText) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Person, contentDescription = null, tint = DeepForest, modifier = Modifier.size(19.dp))
                                    },
                                    singleLine = true,
                                    enabled = !isLoading,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = PureWhite,
                                        unfocusedContainerColor = PureWhite,
                                        focusedBorderColor = DeepForest,
                                        unfocusedBorderColor = WarmBorder
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_name_input")
                                )
                                Spacer(Modifier.height(10.dp))
                            }
                            OutlinedTextField(
                                value = code,
                                onValueChange = { next ->
                                    code = next.filter { it.isDigit() }.take(6)
                                    feedbackMessage = null
                                    isError = false
                                },
                                placeholder = { Text("6-digit verification code", fontSize = 14.sp, color = MutedSageText) },
                                leadingIcon = {
                                    Icon(Icons.Filled.Dialpad, contentDescription = null, tint = DeepForest, modifier = Modifier.size(19.dp))
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                enabled = !isLoading,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = PureWhite,
                                    unfocusedContainerColor = PureWhite,
                                    focusedBorderColor = DeepForest,
                                    unfocusedBorderColor = WarmBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_otp_input")
                            )
                        }

                        AuthFlowStep.RESET_PASSWORD -> {
                            OutlinedTextField(
                                value = code,
                                onValueChange = { next ->
                                    code = next.filter { it.isDigit() }.take(6)
                                    feedbackMessage = null
                                    isError = false
                                },
                                placeholder = { Text("6-digit reset code", fontSize = 14.sp, color = MutedSageText) },
                                leadingIcon = {
                                    Icon(Icons.Filled.Dialpad, contentDescription = null, tint = DeepForest, modifier = Modifier.size(19.dp))
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                enabled = !isLoading,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = PureWhite,
                                    unfocusedContainerColor = PureWhite,
                                    focusedBorderColor = DeepForest,
                                    unfocusedBorderColor = WarmBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_reset_code_input")
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it; feedbackMessage = null; isError = false },
                                placeholder = { Text("New password (min 8 characters)", fontSize = 14.sp, color = MutedSageText) },
                                leadingIcon = {
                                    Icon(Icons.Filled.Lock, contentDescription = null, tint = DeepForest, modifier = Modifier.size(19.dp))
                                },
                                trailingIcon = {
                                    IconButton(onClick = { showPassword = !showPassword }) {
                                        Icon(
                                            imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (showPassword) "Hide password" else "Show password",
                                            tint = MutedSageText
                                        )
                                    }
                                },
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                singleLine = true,
                                enabled = !isLoading,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = PureWhite,
                                    unfocusedContainerColor = PureWhite,
                                    focusedBorderColor = DeepForest,
                                    unfocusedBorderColor = WarmBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_new_password_input")
                            )
                        }
                    }

                    if (!feedbackMessage.isNullOrBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = feedbackMessage!!,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (isError) DangerRed else PrimaryGreen,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    Button(
                        onClick = {
                            val trimmedEmail = email.trim()
                            when (step) {
                                AuthFlowStep.EMAIL -> {
                                    if (!validateEmail(trimmedEmail)) {
                                        isError = true
                                        feedbackMessage = "Please enter a valid email address."
                                        return@Button
                                    }
                                    isLoading = true
                                    feedbackMessage = null
                                    onCheckEmail(trimmedEmail) { checkResult ->
                                        checkResult.fold(
                                            onSuccess = { check ->
                                                accountHasPassword = check.hasPassword
                                                isNewUser = !check.exists
                                                if (check.exists && check.hasPassword) {
                                                    isLoading = false
                                                    isError = false
                                                    step = AuthFlowStep.PASSWORD
                                                } else {
                                                    onRequestOtp(trimmedEmail) { ok, msg ->
                                                        isLoading = false
                                                        isError = !ok
                                                        feedbackMessage = msg
                                                        if (ok) {
                                                            code = ""
                                                            step = AuthFlowStep.OTP
                                                        }
                                                    }
                                                }
                                            },
                                            onFailure = { err ->
                                                isLoading = false
                                                isError = true
                                                feedbackMessage = err.message ?: "Unable to verify email. Please try again."
                                            }
                                        )
                                    }
                                }

                                AuthFlowStep.PASSWORD -> {
                                    if (password.isBlank()) {
                                        isError = true
                                        feedbackMessage = "Please enter your password."
                                        return@Button
                                    }
                                    isLoading = true
                                    onSignInWithPassword(trimmedEmail, password) { ok, msg ->
                                        isLoading = false
                                        isError = !ok
                                        feedbackMessage = if (ok) null else msg
                                        if (ok) onAuthSuccess()
                                    }
                                }

                                AuthFlowStep.OTP -> {
                                    if (code.length != 6) {
                                        isError = true
                                        feedbackMessage = "Enter the 6-digit verification code from your email."
                                        return@Button
                                    }
                                    isLoading = true
                                    onVerifyOtp(trimmedEmail, code, if (isNewUser) fullName else null) { ok, msg ->
                                        isLoading = false
                                        isError = !ok
                                        feedbackMessage = if (ok) null else msg
                                        if (ok) onAuthSuccess()
                                    }
                                }

                                AuthFlowStep.RESET_PASSWORD -> {
                                    if (code.length != 6) {
                                        isError = true
                                        feedbackMessage = "Enter the 6-digit reset code from your email."
                                        return@Button
                                    }
                                    if (password.length < 8) {
                                        isError = true
                                        feedbackMessage = "New password must be at least 8 characters."
                                        return@Button
                                    }
                                    isLoading = true
                                    onResetPassword(trimmedEmail, code, password) { ok, msg ->
                                        isLoading = false
                                        isError = !ok
                                        feedbackMessage = msg
                                        if (ok) {
                                            code = ""
                                            password = ""
                                            accountHasPassword = true
                                            step = AuthFlowStep.PASSWORD
                                        }
                                    }
                                }
                            }
                        },
                        enabled = !isLoading,
                        shape = RoundedCornerShape(99.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HarvestGold,
                            contentColor = DeepForest
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("auth_continue_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                color = DeepForest,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Text(
                                text = when (step) {
                                    AuthFlowStep.EMAIL -> "Continue"
                                    AuthFlowStep.PASSWORD -> "Sign In"
                                    AuthFlowStep.OTP -> "Verify & Continue"
                                    AuthFlowStep.RESET_PASSWORD -> "Reset Password"
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                    }

                    when (step) {
                        AuthFlowStep.PASSWORD -> {
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                TextButton(
                                    enabled = !isLoading,
                                    onClick = {
                                        isLoading = true
                                        onRequestOtp(email.trim()) { ok, msg ->
                                            isLoading = false
                                            isError = !ok
                                            feedbackMessage = msg
                                            if (ok) {
                                                code = ""
                                                step = AuthFlowStep.OTP
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("auth_switch_otp_btn")
                                ) {
                                    Text("Sign in with Email OTP", color = DeepForest, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                                TextButton(
                                    enabled = !isLoading,
                                    onClick = {
                                        isLoading = true
                                        onForgotPassword(email.trim()) { ok, msg ->
                                            isLoading = false
                                            isError = !ok
                                            feedbackMessage = msg
                                            if (ok) {
                                                code = ""
                                                password = ""
                                                step = AuthFlowStep.RESET_PASSWORD
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("auth_forgot_password_btn")
                                ) {
                                    Text("Forgot password?", color = MutedSageText, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }

                        AuthFlowStep.OTP -> {
                            Spacer(Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = if (accountHasPassword) Arrangement.SpaceBetween else Arrangement.Center
                            ) {
                                TextButton(
                                    enabled = !isLoading,
                                    onClick = {
                                        isLoading = true
                                        onRequestOtp(email.trim()) { ok, msg ->
                                            isLoading = false
                                            isError = !ok
                                            feedbackMessage = msg
                                        }
                                    },
                                    modifier = Modifier.testTag("auth_resend_otp_btn")
                                ) {
                                    Text("Resend code", color = DeepForest, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                                if (accountHasPassword) {
                                    TextButton(
                                        enabled = !isLoading,
                                        onClick = {
                                            feedbackMessage = null
                                            isError = false
                                            step = AuthFlowStep.PASSWORD
                                        },
                                        modifier = Modifier.testTag("auth_use_password_btn")
                                    ) {
                                        Text("Use password instead", color = CharcoalText, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                        }

                        AuthFlowStep.RESET_PASSWORD -> {
                            Spacer(Modifier.height(4.dp))
                            TextButton(
                                enabled = !isLoading,
                                onClick = {
                                    feedbackMessage = null
                                    isError = false
                                    password = ""
                                    step = AuthFlowStep.PASSWORD
                                }
                            ) {
                                Text("Back to Sign In", color = DeepForest, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        AuthFlowStep.EMAIL -> Unit
                    }

                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = "We never ask for your password or OTP by email or phone.",
                        fontSize = 11.5.sp,
                        color = MutedSageText,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            OutlinedButton(
                onClick = onContinueAsGuest,
                enabled = !isLoading,
                shape = RoundedCornerShape(99.dp),
                border = BorderStroke(1.dp, DeepForest.copy(alpha = 0.35f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = DeepForest),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("auth_guest_button")
            ) {
                Text(
                    text = "Browse Store Without Signing In",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp
                )
            }
        }
    }
}
