package com.example.smartclick.app.features.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.smartclick.R
import com.example.smartclick.app.core.ui.theme.SmartClickThemeTokens
import com.example.smartclick.app.domain.model.AuthState
import com.example.smartclick.app.features.auth.AuthViewModel

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun AccountInformationScreen(
    onBack: () -> Unit,
    onNavigateToLogin: () -> Unit,
    settingsViewModel: SettingsViewModel = hiltViewModel(),
    authViewModel: AuthViewModel = hiltViewModel()
) {
    val colors = SmartClickThemeTokens.colors
    val settingsUiState by settingsViewModel.uiState.collectAsState()
    val authUiState by authViewModel.uiState.collectAsState()
    val authState = authUiState.authState
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    val signedInUser = (authState as? AuthState.SignedIn)?.user

    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { if (!authUiState.isLoading) showDeleteConfirmation = false },
            title = { Text(stringResource(R.string.auth_delete_account_title)) },
            text = { Text(stringResource(R.string.auth_delete_account_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmation = false
                        authViewModel.deleteAccount()
                    },
                    enabled = !authUiState.isLoading
                ) { Text(stringResource(R.string.auth_confirm_delete), color = colors.red) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }, enabled = !authUiState.isLoading) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    Scaffold(
        containerColor = colors.bg,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.account_information),
                        color = colors.tx1,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                            tint = colors.tx1
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.bg)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (signedInUser != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surf, RoundedCornerShape(16.dp))
                        .border(1.dp, colors.bord, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(52.dp).background(colors.primaryGradient, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Person, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                    Spacer(Modifier.size(14.dp))
                    Column {
                        Text(
                            signedInUser.displayName ?: stringResource(R.string.user_name_default),
                            color = colors.tx1,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                        Text(
                            signedInUser.email ?: stringResource(R.string.user_email_default),
                            color = colors.tx2,
                            fontSize = 13.sp
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = authViewModel::signOut,
                    enabled = !authUiState.isLoading,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.red),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    if (authUiState.isLoading) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                    else Text(stringResource(R.string.sign_out), fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { showDeleteConfirmation = true },
                    enabled = !authUiState.isLoading,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(stringResource(R.string.auth_delete_account), color = colors.red, fontWeight = FontWeight.Bold)
                }
            } else {
                Spacer(Modifier.height(40.dp))
                Box(
                    modifier = Modifier.size(72.dp).background(colors.surfEl, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Person, contentDescription = null, tint = colors.tx3, modifier = Modifier.size(36.dp))
                }
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.not_signed_in), color = colors.tx1, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.auth_account_benefits),
                    color = colors.tx2,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = onNavigateToLogin,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.acc),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(stringResource(R.string.sign_in), fontWeight = FontWeight.Bold)
                }
            }

            if (authUiState.isLoading) {
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.auth_loading), color = colors.tx2, fontSize = 13.sp)
            }
            authUiState.errorMessageRes?.let { errorRes ->
                Spacer(Modifier.height(12.dp))
                Text(stringResource(errorRes), color = colors.red, fontSize = 13.sp, textAlign = TextAlign.Center)
            }
            authUiState.successMessageRes?.let { successRes ->
                Spacer(Modifier.height(12.dp))
                Text(stringResource(successRes), color = colors.green, fontSize = 13.sp, textAlign = TextAlign.Center)
            }

            if (settingsUiState.isPremium) {
                Spacer(Modifier.height(20.dp))
                Text(stringResource(R.string.premium_member), color = colors.acc, fontWeight = FontWeight.Bold)
            }
        }
    }
}
