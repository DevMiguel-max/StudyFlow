package com.studyflow.app.presentation.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import android.util.Patterns
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.navigation.NavController
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.studyflow.app.R
import com.studyflow.app.domain.manager.AgeGroup
import com.studyflow.app.domain.manager.PrivacyManager
import com.studyflow.app.presentation.theme.Slate900
import com.studyflow.app.presentation.theme.StudyFlowTheme
import com.studyflow.app.presentation.viewmodel.AuthState
import com.studyflow.app.presentation.viewmodel.AuthViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

internal fun Context.findActivity(): Activity? {
    var currentContext = this
    while (currentContext is ContextWrapper) {
        if (currentContext is Activity) return currentContext
        currentContext = currentContext.baseContext
    }
    return null
}

internal fun launchGoogleSignIn(
    context: Context,
    viewModel: AuthViewModel,
    scope: CoroutineScope
) {
    val activity = context.findActivity()
    if (activity == null) {
        viewModel.setError("Não foi possível identificar a janela do app para o login Google.")
        return
    }

    val clientId = try {
        val id = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        check(id != 0)
        context.getString(id).also { check(it.isNotBlank()) }
    } catch (e: Exception) {
        viewModel.setError("Configuração Google Sign-In ausente: default_web_client_id não encontrado.")
        return
    }

    val credentialManager = CredentialManager.create(context)
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()

    viewModel.setLoading(true)
    scope.launch {
        try {
            val result = credentialManager.getCredential(activity, request)
            val credential = result.credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                viewModel.signInWithGoogle(googleIdToken)
            } else {
                viewModel.setError("Tipo de credencial incompatível retornado pelo Google.")
            }
        } catch (_: androidx.credentials.exceptions.NoCredentialException) {
            viewModel.setError("Nenhuma conta Google disponível. Adicione uma conta ou entre por e-mail.")
        } catch (e: GetCredentialCancellationException) {
            Log.w("AuthScreens", "Google Sign-In cancelado ou dispensado")
            viewModel.setLoading(false)
        } catch (e: Exception) {
            Log.e("AuthScreens", "Erro no fluxo de autenticação com o Google")
            viewModel.setError("Falha ao autenticar com o Google. Verifique a conexão e a configuração do aplicativo.")
        }
    }
}

@Composable
fun LastUsedBadge(
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.testTag("badge_last_used"),
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.background)
    ) {
        Text(
            text = "Último usado",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                letterSpacing = 0.2.sp,
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun GoogleSignInButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    isLastUsed: Boolean = false,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_google),
                    contentDescription = "Google",
                    tint = Color.Unspecified,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        if (isLastUsed) {
            LastUsedBadge(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-12).dp, y = (-10).dp)
            )
        }
    }
}

@Composable
fun AppleSignInButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    isLastUsed: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val containerColor = if (isDark) Color.White else Slate900
    val contentColor = if (isDark) Slate900 else Color.White

    Box(modifier = modifier.fillMaxWidth()) {
        Button(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = containerColor,
                contentColor = contentColor
            )
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_apple),
                    contentDescription = "Apple",
                    tint = contentColor,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        if (isLastUsed) {
            LastUsedBadge(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-12).dp, y = (-10).dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    navController: NavController,
    viewModel: AuthViewModel = koinViewModel(),
    privacyManager: PrivacyManager = koinInject()
) {
    val state by viewModel.state.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val lastAuthProvider by privacyManager.lastAuthProvider.collectAsState(initial = null)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showEmailModal by remember { mutableStateOf(false) }

    LaunchedEffect(currentUser) {
        if (currentUser != null) {
            navController.navigate("home") {
                popUpTo("login") { inclusive = true }
            }
        }
    }

    LoginScreenContent(
        state = state,
        lastAuthProvider = lastAuthProvider,
        snackbarHostState = snackbarHostState,
        onGoogleClick = {
            viewModel.clearError()
            launchGoogleSignIn(context, viewModel, scope)
        },
        onAppleClick = {
            viewModel.clearError()
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar("Login com Apple estará disponível em breve no Android.")
            }
        },
        onEmailLinkClick = {
            viewModel.clearError()
            showEmailModal = true
        },
        onOfflineClick = {
            navController.navigate("home") {
                popUpTo("login") { inclusive = true }
            }
        },
        onPrivacyPolicyClick = { navController.navigate("privacy_policy") },
        onTermsOfServiceClick = { navController.navigate("terms_of_service") }
    )

    if (showEmailModal) {
        EmailAuthModalSheet(
            state = state,
            onDismiss = {
                showEmailModal = false
                viewModel.clearError()
            },
            onSignIn = { email, password -> viewModel.signInWithEmail(email, password) },
            onSignUp = { email, password -> viewModel.signUpWithEmail(email, password) },
            onClearError = { viewModel.clearError() },
            onRecoverPassword = {
                showEmailModal = false
                viewModel.clearError()
                navController.navigate("recover_password")
            }
        )
    }
}

@Composable
internal fun LoginScreenContent(
    state: AuthState,
    lastAuthProvider: String?,
    snackbarHostState: SnackbarHostState,
    onGoogleClick: () -> Unit,
    onAppleClick: () -> Unit,
    onEmailLinkClick: () -> Unit,
    onOfflineClick: () -> Unit,
    onPrivacyPolicyClick: () -> Unit,
    onTermsOfServiceClick: () -> Unit
) {
    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val isCompactHeight = maxHeight < 520.dp

            if (isCompactHeight) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    LoginHeroSection(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                    )
                    LoginActionsSection(
                        state = state,
                        lastAuthProvider = lastAuthProvider,
                        onGoogleClick = onGoogleClick,
                        onAppleClick = onAppleClick,
                        onEmailLinkClick = onEmailLinkClick,
                        onOfflineClick = onOfflineClick,
                        onPrivacyPolicyClick = onPrivacyPolicyClick,
                        onTermsOfServiceClick = onTermsOfServiceClick,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Metade superior (50%): Imagem alinhada à identidade visual do StudyFlow
                    LoginHeroSection(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )

                    // Metade inferior (50%): Botões principais, links e rodapé legal
                    LoginActionsSection(
                        state = state,
                        lastAuthProvider = lastAuthProvider,
                        onGoogleClick = onGoogleClick,
                        onAppleClick = onAppleClick,
                        onEmailLinkClick = onEmailLinkClick,
                        onOfflineClick = onOfflineClick,
                        onPrivacyPolicyClick = onPrivacyPolicyClick,
                        onTermsOfServiceClick = onTermsOfServiceClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun LoginHeroSection(
    modifier: Modifier = Modifier
) {
    val backgroundColor = MaterialTheme.colorScheme.background
    Box(modifier = modifier) {
        Image(
            painter = painterResource(id = R.drawable.img_login_hero),
            contentDescription = "Ilustração de estudos StudyFlow",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, backgroundColor)
                    )
                )
        )
    }
}

@Composable
private fun LoginActionsSection(
    state: AuthState,
    lastAuthProvider: String?,
    onGoogleClick: () -> Unit,
    onAppleClick: () -> Unit,
    onEmailLinkClick: () -> Unit,
    onOfflineClick: () -> Unit,
    onPrivacyPolicyClick: () -> Unit,
    onTermsOfServiceClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.weight(0.5f))

        // 1º Botão Principal: Continuar com Google
        GoogleSignInButton(
            text = "Continuar com Google",
            onClick = onGoogleClick,
            enabled = !state.isLoading,
            isLastUsed = lastAuthProvider == PrivacyManager.AUTH_PROVIDER_GOOGLE,
            modifier = Modifier.testTag("button_continue_google")
        )

        Spacer(modifier = Modifier.height(14.dp))

        // 2º Botão Principal: Continuar com Apple
        AppleSignInButton(
            text = "Continuar com Apple",
            onClick = onAppleClick,
            enabled = !state.isLoading,
            isLastUsed = lastAuthProvider == PrivacyManager.AUTH_PROVIDER_APPLE,
            modifier = Modifier.testTag("button_continue_apple")
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Link simples embaixo: Continuar com email
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            TextButton(
                onClick = onEmailLinkClick,
                enabled = !state.isLoading,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("link_continue_email")
            ) {
                Text(
                    text = "Continuar com email",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (lastAuthProvider == PrivacyManager.AUTH_PROVIDER_EMAIL) {
                Spacer(modifier = Modifier.width(4.dp))
                LastUsedBadge()
            }
        }

        // Link discreto: Continuar Offline
        TextButton(
            onClick = onOfflineClick,
            enabled = !state.isLoading,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("link_continue_offline")
        ) {
            Text(
                text = "Continuar Offline",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (state.isLoading) {
            Spacer(modifier = Modifier.height(8.dp))
            CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
        }

        if (state.error != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = state.error,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        // Rodapé jurídico em letra pequena
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Política de Privacidade",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    letterSpacing = 0.sp,
                    fontWeight = FontWeight.Medium,
                    textDecoration = TextDecoration.Underline
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(enabled = !state.isLoading, onClick = onPrivacyPolicyClick)
                    .padding(horizontal = 8.dp, vertical = 10.dp)
                    .testTag("link_footer_privacy_policy")
            )
            Text(
                text = "•",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Termos de Uso",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    letterSpacing = 0.sp,
                    fontWeight = FontWeight.Medium,
                    textDecoration = TextDecoration.Underline
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(enabled = !state.isLoading, onClick = onTermsOfServiceClick)
                    .padding(horizontal = 8.dp, vertical = 10.dp)
                    .testTag("link_footer_terms_of_service")
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EmailAuthModalSheet(
    state: AuthState,
    onDismiss: () -> Unit,
    onSignIn: (email: String, password: String) -> Unit,
    onSignUp: (email: String, password: String) -> Unit,
    onClearError: () -> Unit,
    onRecoverPassword: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var isCreateAccountMode by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }

    val isEmailValid = email.isNotEmpty() && Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()
    val emailError = if (email.isNotEmpty() && !isEmailValid) "E-mail inválido" else null

    val isPasswordValid = password.length >= 6
    val passwordError = if (password.isNotEmpty() && !isPasswordValid) "A senha deve ter no mínimo 6 caracteres" else null

    val isConfirmValid = !isCreateAccountMode || (confirmPassword.isNotEmpty() && confirmPassword == password)
    val confirmError = if (isCreateAccountMode && confirmPassword.isNotEmpty() && confirmPassword != password) {
        "As senhas não coincidem"
    } else null

    val isFormValid = isEmailValid && isPasswordValid && isConfirmValid

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (isCreateAccountMode) "Criar conta com e-mail" else "Entrar com e-mail",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = email,
                onValueChange = {
                    email = it
                    onClearError()
                },
                label = { Text("E-mail") },
                leadingIcon = { Icon(Icons.Default.Email, contentDescription = "E-mail") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                isError = emailError != null,
                supportingText = emailError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("modal_email_input"),
                enabled = !state.isLoading
            )

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    onClearError()
                },
                label = { Text("Senha") },
                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = "Senha") },
                trailingIcon = {
                    val icon = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff
                    val desc = if (passwordVisible) "Ocultar senha" else "Mostrar senha"
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(imageVector = icon, contentDescription = desc)
                    }
                },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                isError = passwordError != null,
                supportingText = passwordError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("modal_password_input"),
                enabled = !state.isLoading
            )

            if (isCreateAccountMode) {
                PasswordStrengthIndicator(password = password)

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it
                        onClearError()
                    },
                    label = { Text("Confirmar Senha") },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = "Confirmar Senha") },
                    trailingIcon = {
                        val icon = if (confirmPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff
                        val desc = if (confirmPasswordVisible) "Ocultar senha" else "Mostrar senha"
                        IconButton(onClick = { confirmPasswordVisible = !confirmPasswordVisible }) {
                            Icon(imageVector = icon, contentDescription = desc)
                        }
                    },
                    visualTransformation = if (confirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    isError = confirmError != null,
                    supportingText = confirmError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("modal_confirm_password_input"),
                    enabled = !state.isLoading
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onRecoverPassword,
                        enabled = !state.isLoading
                    ) {
                        Text("Esqueci a senha", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            if (state.error != null) {
                Text(
                    text = state.error,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = {
                    if (isCreateAccountMode) {
                        onSignUp(email.trim(), password)
                    } else {
                        onSignIn(email.trim(), password)
                    }
                },
                enabled = isFormValid && !state.isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("modal_email_submit_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp
                    )
                } else {
                    Text(
                        text = if (isCreateAccountMode) "Criar conta" else "Entrar",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            TextButton(
                onClick = {
                    isCreateAccountMode = !isCreateAccountMode
                    confirmPassword = ""
                    onClearError()
                },
                enabled = !state.isLoading,
                modifier = Modifier.testTag("modal_toggle_auth_mode")
            ) {
                Text(
                    text = if (isCreateAccountMode) {
                        "Já tem uma conta? Entrar"
                    } else {
                        "Não tem conta? Criar uma agora"
                    },
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Preview(
    name = "Login Screen Android Phone",
    showSystemUi = true,
    device = Devices.PIXEL_7
)
@Composable
fun LoginScreenPhonePreview() {
    StudyFlowTheme(darkTheme = false) {
        LoginScreenContent(
            state = AuthState(),
            lastAuthProvider = PrivacyManager.AUTH_PROVIDER_GOOGLE,
            snackbarHostState = remember { SnackbarHostState() },
            onGoogleClick = {},
            onAppleClick = {},
            onEmailLinkClick = {},
            onOfflineClick = {},
            onPrivacyPolicyClick = {},
            onTermsOfServiceClick = {}
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignUpScreen(
    navController: NavController,
    viewModel: AuthViewModel = koinViewModel()
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }
    var selectedAgeGroup by remember { mutableStateOf<AgeGroup?>(null) }
    var termsAccepted by remember { mutableStateOf(false) }

    val privacyManager: PrivacyManager = koinInject()
    val state by viewModel.state.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val isEmailValid = email.isNotEmpty() && Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()
    val emailError = if (email.isNotEmpty() && !isEmailValid) "E-mail inválido" else null

    val isPasswordValid = password.length >= 6
    val passwordError = if (password.isNotEmpty() && !isPasswordValid) "A senha deve ter no mínimo 6 caracteres" else null

    val isConfirmValid = confirmPassword.isNotEmpty() && confirmPassword == password
    val confirmError = if (confirmPassword.isNotEmpty() && confirmPassword != password) "As senhas não coincidem" else null

    val isAgeAllowed = selectedAgeGroup != null && selectedAgeGroup != AgeGroup.UNDER_12
    val isSignUpFormValid = isEmailValid && isPasswordValid && isConfirmValid && termsAccepted && isAgeAllowed

    LaunchedEffect(currentUser, state.isSuccess) {
        if (currentUser != null) {
            navController.navigate("home") {
                popUpTo("login") { inclusive = true }
            }
        } else if (state.isSuccess) {
            navController.popBackStack()
        }
    }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 32.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(24.dp))

            Text("Criar Conta", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(24.dp))

            // Campo E-mail
            OutlinedTextField(
                value = email,
                onValueChange = {
                    email = it
                    viewModel.clearError()
                },
                label = { Text("E-mail") },
                leadingIcon = { Icon(Icons.Default.Email, contentDescription = "Email") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                isError = emailError != null,
                supportingText = emailError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isLoading
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Campo Senha
            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    viewModel.clearError()
                },
                label = { Text("Senha") },
                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = "Senha") },
                trailingIcon = {
                    val image = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff
                    val description = if (passwordVisible) "Ocultar senha" else "Mostrar senha"
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(imageVector = image, contentDescription = description)
                    }
                },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                isError = passwordError != null,
                supportingText = passwordError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isLoading
            )

            // Indicador visual de força da senha
            PasswordStrengthIndicator(password = password)

            Spacer(modifier = Modifier.height(8.dp))

            // Campo Confirmar senha
            OutlinedTextField(
                value = confirmPassword,
                onValueChange = {
                    confirmPassword = it
                    viewModel.clearError()
                },
                label = { Text("Confirmar Senha") },
                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = "Confirmar Senha") },
                trailingIcon = {
                    val image = if (confirmPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff
                    val description = if (confirmPasswordVisible) "Ocultar senha" else "Mostrar senha"
                    IconButton(onClick = { confirmPasswordVisible = !confirmPasswordVisible }) {
                        Icon(imageVector = image, contentDescription = description)
                    }
                },
                visualTransformation = if (confirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                isError = confirmError != null,
                supportingText = confirmError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isLoading
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Faixa Etária (ECA Digital)
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Faixa etária (ECA Digital — Lei 15.211/2025)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedAgeGroup == AgeGroup.UNDER_12,
                        onClick = { selectedAgeGroup = AgeGroup.UNDER_12 },
                        label = { Text("< 12 anos", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = selectedAgeGroup == AgeGroup.TEEN_12_17,
                        onClick = { selectedAgeGroup = AgeGroup.TEEN_12_17 },
                        label = { Text("12 a 17 anos", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.weight(1.1f)
                    )
                    FilterChip(
                        selected = selectedAgeGroup == AgeGroup.ADULT_18_PLUS,
                        onClick = { selectedAgeGroup = AgeGroup.ADULT_18_PLUS },
                        label = { Text("18+ anos", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (selectedAgeGroup == AgeGroup.UNDER_12) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Cadastro Indisponível para menores de 12 anos",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Em conformidade com o ECA Digital (Lei 15.211/2025), o StudyFlow não permite o cadastro direto de crianças menores de 12 anos sem a representação formal e consentimento dos pais ou responsáveis legais.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                } else if (selectedAgeGroup == AgeGroup.TEEN_12_17) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Privacidade Protegida (12 a 17 anos)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "A coleta de estatísticas de uso e telemetria permanecerá permanentemente desativada para sua proteção e privacidade.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Checkbox não pré-marcado para Termos e Política
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = termsAccepted,
                    onCheckedChange = { termsAccepted = it },
                    enabled = !state.isLoading
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text(
                        text = "Li e aceito os:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Termos de Uso",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { navController.navigate("terms_of_service") }
                        )
                        Text(
                            text = " e a ",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Política de Privacidade",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { navController.navigate("privacy_policy") }
                        )
                    }
                }
            }

            if (state.error != null) {
                Text(
                    text = state.error!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (state.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }

            // Botão "Cadastrar"
            Button(
                onClick = {
                    scope.launch {
                        selectedAgeGroup?.let { privacyManager.acceptCurrentTerms(it) }
                    }
                    viewModel.signUpWithEmail(email.trim(), password)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                enabled = isSignUpFormValid && !state.isLoading
            ) {
                Text("Cadastrar", style = MaterialTheme.typography.titleMedium)
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = "ou",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
            }

            Spacer(modifier = Modifier.height(16.dp))

            GoogleSignInButton(
                text = "Cadastrar com o Google",
                onClick = {
                    scope.launch {
                        selectedAgeGroup?.let { privacyManager.acceptCurrentTerms(it) }
                    }
                    launchGoogleSignIn(context, viewModel, scope)
                },
                enabled = termsAccepted && isAgeAllowed && !state.isLoading
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Botão/link "Voltar"
            TextButton(
                onClick = { navController.popBackStack() },
                enabled = !state.isLoading
            ) {
                Text("Voltar")
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecoverPasswordScreen(
    navController: NavController,
    viewModel: AuthViewModel = koinViewModel()
) {
    var email by remember { mutableStateOf("") }
    val state by viewModel.state.collectAsState()

    val isEmailValid = email.isNotEmpty() && Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()
    val emailError = if (email.isNotEmpty() && !isEmailValid) "E-mail inválido" else null

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Recuperar Senha", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                "Digite seu e-mail para receber o link de redefinição.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(32.dp))

            OutlinedTextField(
                value = email,
                onValueChange = {
                    email = it
                    viewModel.clearError()
                },
                label = { Text("E-mail") },
                leadingIcon = { Icon(Icons.Default.Email, contentDescription = "Email") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                isError = emailError != null,
                supportingText = emailError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isLoading
            )

            if (state.error != null) {
                Text(state.error!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
            }
            if (state.isSuccess) {
                Text("E-mail enviado! Verifique sua caixa de entrada.", color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))
            }

            Spacer(modifier = Modifier.height(32.dp))

            if (state.isLoading) {
                CircularProgressIndicator()
            } else {
                Button(
                    onClick = { viewModel.recoverPassword(email.trim()) },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    enabled = isEmailValid && !state.isLoading
                ) {
                    Text("Enviar Link", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(modifier = Modifier.height(16.dp))
                TextButton(onClick = { navController.popBackStack() }) {
                    Text("Voltar")
                }
            }
        }
    }
}

enum class PasswordStrength(
    val label: String,
    val level: Int,
    val color: Color
) {
    WEAK("Fraca", 1, Color(0xFFEF4444)),
    MEDIUM("Média", 2, Color(0xFFF59E0B)),
    STRONG("Forte", 3, Color(0xFF10B981));

    companion object {
        fun calculate(password: String): PasswordStrength {
            if (password.length < 6) return WEAK

            val hasMinLength = password.length >= 8
            val hasNumber = password.any { it.isDigit() }
            val hasSpecial = password.any { !it.isLetterOrDigit() }
            val hasUpperLower = password.any { it.isUpperCase() } && password.any { it.isLowerCase() }

            var score = 0
            if (hasMinLength) score++
            if (password.length >= 10) score++
            if (hasNumber) score++
            if (hasSpecial) score++
            if (hasUpperLower) score++

            return when {
                hasMinLength && hasNumber && hasSpecial && score >= 3 -> STRONG
                score >= 2 -> MEDIUM
                else -> WEAK
            }
        }
    }
}

@Composable
fun PasswordStrengthIndicator(password: String) {
    if (password.isEmpty()) return

    val strength = remember(password) { PasswordStrength.calculate(password) }
    val hasMinLength = password.length >= 8
    val hasNumber = password.any { it.isDigit() }
    val hasSpecial = password.any { !it.isLetterOrDigit() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Força da senha",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = strength.label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = strength.color
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Barras de progresso com 3 segmentos
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            for (i in 1..3) {
                val isActive = strength.level >= i
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            if (isActive) strength.color
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Indicadores visuais de critérios adicionais
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PasswordCriteriaItem(
                label = "8+ caracteres",
                isMet = hasMinLength,
                modifier = Modifier.weight(1f)
            )
            PasswordCriteriaItem(
                label = "Número (0-9)",
                isMet = hasNumber,
                modifier = Modifier.weight(1f)
            )
            PasswordCriteriaItem(
                label = "Especial (!@#)",
                isMet = hasSpecial,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PasswordCriteriaItem(
    label: String,
    isMet: Boolean,
    modifier: Modifier = Modifier
) {
    val activeColor = Color(0xFF10B981)
    val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (isMet) Icons.Default.Check else Icons.Default.Close,
            contentDescription = null,
            tint = if (isMet) activeColor else inactiveColor,
            modifier = Modifier.size(12.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (isMet) activeColor else inactiveColor
        )
    }
}

