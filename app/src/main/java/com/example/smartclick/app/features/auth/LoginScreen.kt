package com.example.smartclick.app.features.auth

import android.app.Activity
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.smartclick.BuildConfig
import com.example.smartclick.R
import com.example.smartclick.app.ads.findActivity
import com.example.smartclick.app.core.ui.theme.SmartClickThemeTokens
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    onLoginSuccess: () -> Unit,
    onSkip: (() -> Unit)?,
    onBack: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val colors = SmartClickThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val passwordFocus = remember { FocusRequester() }
    var showPassword by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val webClientId = remember(context) {
        val resourceId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        if (resourceId == 0) null else context.getString(resourceId).takeIf(String::isNotBlank)
    }
    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = colors.tx1,
        unfocusedTextColor = colors.tx1,
        focusedBorderColor = colors.acc,
        unfocusedBorderColor = colors.bord,
        focusedLabelColor = colors.acc,
        unfocusedLabelColor = colors.tx2,
        cursorColor = colors.acc,
        focusedContainerColor = colors.surf,
        unfocusedContainerColor = colors.surf
    )

    LaunchedEffect(uiState.shouldNavigateBack) {
        if (uiState.shouldNavigateBack) {
            viewModel.onNavigationHandled()
            onLoginSuccess()
        }
    }

    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Image(
            painter = painterResource(id = R.drawable.img),
            contentDescription = stringResource(R.string.app_name),
            modifier = Modifier.size(70.dp),
            contentScale = ContentScale.Fit
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = when (uiState.mode) {
                AuthFormMode.SignIn -> stringResource(R.string.auth_sign_in_title)
                AuthFormMode.SignUp -> stringResource(R.string.create_account)
                AuthFormMode.ForgotPassword -> stringResource(R.string.login_forgot_password)
            },
            color = colors.tx1,
            fontWeight = FontWeight.Bold,
            fontSize = 26.sp
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(
                if (uiState.mode == AuthFormMode.SignIn) R.string.auth_sign_in_optional_subtitle
                else R.string.auth_account_benefits
            ),
            color = colors.tx2,
            fontSize = 14.sp
        )
        Spacer(Modifier.height(28.dp))

        OutlinedTextField(
            value = uiState.email,
            onValueChange = viewModel::setEmail,
            enabled = !uiState.isLoading,
            label = { Text(stringResource(R.string.email)) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
            colors = textFieldColors,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = if (uiState.mode == AuthFormMode.ForgotPassword) ImeAction.Done else ImeAction.Next
            ),
            keyboardActions = KeyboardActions(
                onNext = { passwordFocus.requestFocus() },
                onDone = { focusManager.clearFocus(); viewModel.submit() }
            )
        )

        if (uiState.mode != AuthFormMode.ForgotPassword) {
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = uiState.password,
                onValueChange = viewModel::setPassword,
                enabled = !uiState.isLoading,
                label = { Text(stringResource(R.string.password)) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().focusRequester(passwordFocus),
                colors = textFieldColors,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }, enabled = !uiState.isLoading) {
                        Icon(
                            painter = androidx.compose.ui.res.painterResource(
                                if (showPassword) R.drawable.ic_visibility_off else R.drawable.ic_visibility
                            ),
                            contentDescription = stringResource(if (showPassword) R.string.auth_hide_password else R.string.auth_show_password),
                            tint = colors.tx2
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus(); viewModel.submit() })
            )
        }

        if (uiState.mode == AuthFormMode.SignIn) {
            Text(
                text = stringResource(R.string.login_forgot_password),
                color = colors.acc,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                modifier = Modifier.align(Alignment.End).clickable(enabled = !uiState.isLoading) {
                    viewModel.setMode(AuthFormMode.ForgotPassword)
                }.padding(vertical = 12.dp)
            )
        } else {
            Spacer(Modifier.height(16.dp))
        }

        uiState.errorMessageRes?.let { messageRes ->
            Text(
                text = stringResource(messageRes),
                color = colors.red,
                fontSize = 13.sp,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )
        }
        uiState.successMessageRes?.let { messageRes ->
            Text(
                text = stringResource(messageRes),
                color = colors.green,
                fontSize = 13.sp,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )
        }

        Spacer(Modifier.height(20.dp))
        Button(
            onClick = { focusManager.clearFocus(); viewModel.submit() },
            enabled = !uiState.isLoading,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.acc, contentColor = Color.White)
        ) {
            if (uiState.isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
                Text(
                    text = when (uiState.mode) {
                        AuthFormMode.SignIn -> stringResource(R.string.sign_in)
                        AuthFormMode.SignUp -> stringResource(R.string.create_account)
                        AuthFormMode.ForgotPassword -> stringResource(R.string.auth_send_reset_link)
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
        }

        if (uiState.mode != AuthFormMode.ForgotPassword && webClientId != null) {
            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(Modifier.weight(1f), color = colors.bord)
                Text(stringResource(R.string.login_or), color = colors.tx2, modifier = Modifier.padding(horizontal = 12.dp))
                HorizontalDivider(Modifier.weight(1f), color = colors.bord)
            }
            Spacer(Modifier.height(20.dp))
            OutlinedButton(
                onClick = {
                    if (!viewModel.beginGoogleSignIn()) return@OutlinedButton
                    val activity = context.findActivity() as? Activity
                    if (activity == null) {
                        viewModel.googleSignInFailed(com.example.smartclick.app.domain.model.AuthError.Unknown)
                        return@OutlinedButton
                    }
                    scope.launch {
                        try {
                            val credentialManager = CredentialManager.create(activity)
                            val response = try {
                                credentialManager.getCredential(activity, googleCredentialRequest(webClientId, true))
                            } catch (exception: NoCredentialException) {
                                logGoogleSignInException(exception)
                                Log.d("AuthDebug", "Retrying Google Sign-In with authorized-account filter disabled")
                                credentialManager.getCredential(activity, googleCredentialRequest(webClientId, false))
                            }
                            val credential = response.credential
                            if (credential is CustomCredential &&
                                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                            ) {
                                viewModel.signInWithGoogleIdToken(GoogleIdTokenCredential.createFrom(credential.data).idToken)
                            } else {
                                viewModel.googleSignInFailed(com.example.smartclick.app.domain.model.AuthError.Unknown)
                            }
                        } catch (cancellation: CancellationException) {
                            logGoogleSignInException(cancellation)
                            viewModel.googleSignInFailed(com.example.smartclick.app.domain.model.AuthError.Cancelled)
                            throw cancellation
                        } catch (exception: GetCredentialCancellationException) {
                            logGoogleSignInException(exception)
                            viewModel.googleSignInFailed(com.example.smartclick.app.domain.model.AuthError.Cancelled)
                        } catch (exception: NoCredentialException) {
                            logGoogleSignInException(exception)
                            viewModel.googleSignInFailed(
                                requireNotNull(mapCredentialManagerFailure(CredentialManagerFailureKind.NoCredential))
                            )
                        } catch (exception: GetCredentialException) {
                            logGoogleSignInException(exception)
                            viewModel.googleSignInFailed(
                                requireNotNull(mapCredentialManagerFailure(CredentialManagerFailureKind.ServiceOrNetwork))
                            )
                        } catch (exception: GoogleIdTokenParsingException) {
                            logGoogleSignInException(exception)
                            viewModel.googleSignInFailed(
                                requireNotNull(mapCredentialManagerFailure(CredentialManagerFailureKind.Unknown))
                            )
                        } catch (exception: Exception) {
                            logGoogleSignInException(exception)
                            viewModel.googleSignInFailed(
                                requireNotNull(mapCredentialManagerFailure(CredentialManagerFailureKind.Unknown))
                            )
                        }
                    }
                },
                enabled = !uiState.isLoading,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.bord),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.tx1)
            ) {
                Text(stringResource(R.string.continue_with_google), fontSize = 15.sp, fontWeight = FontWeight.Medium)
            }
        }

        Spacer(Modifier.height(20.dp))
        when (uiState.mode) {
            AuthFormMode.SignIn -> AuthModeLink(
                prompt = stringResource(R.string.login_dont_have_account),
                action = stringResource(R.string.sign_up),
                onClick = { viewModel.setMode(AuthFormMode.SignUp) }
            )
            AuthFormMode.SignUp -> AuthModeLink(
                prompt = stringResource(R.string.auth_already_have_account),
                action = stringResource(R.string.sign_in),
                onClick = { viewModel.setMode(AuthFormMode.SignIn) }
            )
            AuthFormMode.ForgotPassword -> AuthModeLink(
                prompt = stringResource(R.string.auth_remembered_password),
                action = stringResource(R.string.sign_in),
                onClick = { viewModel.setMode(AuthFormMode.SignIn) }
            )
        }

        Spacer(Modifier.height(20.dp))
        if (onSkip != null) {
            Text(
                text = stringResource(R.string.auth_use_without_account),
                color = colors.tx2,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.clickable(enabled = !uiState.isLoading, onClick = onSkip).padding(12.dp)
            )
        }
    }
}

private fun googleCredentialRequest(webClientId: String, authorizedOnly: Boolean): GetCredentialRequest {
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(authorizedOnly)
        .setServerClientId(webClientId)
        .build()
    return GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()
}

private fun logGoogleSignInException(exception: Exception) {
    if (!BuildConfig.DEBUG) return
    val type = (exception as? GetCredentialException)?.type
    val message = if (type == null) {
        "Google Sign-In exception=${exception.javaClass.simpleName}"
    } else {
        "Google Sign-In exception=${exception.javaClass.simpleName} type=$type"
    }
    Log.d("AuthDebug", message)
}

@Composable
private fun AuthModeLink(prompt: String, action: String, onClick: () -> Unit) {
    val colors = SmartClickThemeTokens.colors
    Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Text(prompt, color = colors.tx2, fontSize = 14.sp)
        Text(
            text = action,
            color = colors.acc,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            modifier = Modifier.clickable(onClick = onClick).padding(start = 4.dp, top = 4.dp, bottom = 4.dp)
        )
    }
}
