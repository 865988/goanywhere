package com.wei.goanywhere.ui.welcome

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wei.goanywhere.R
import com.wei.goanywhere.core.util.SystemPermissionHelper

@Composable
fun WelcomeScreen(
    onEnterApp: () -> Unit,
    viewModel: WelcomeViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        if (SystemPermissionHelper.hasLocationPermission(context)) {
            onEnterApp()
        } else {
            Toast.makeText(context, R.string.app_error_permission, Toast.LENGTH_SHORT).show()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = R.drawable.welcome),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            shape = MaterialTheme.shapes.extraLarge,
            tonalElevation = 6.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.app_statement),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = state.canProceed,
                        onCheckedChange = { checked ->
                            if (checked && !state.canProceed) {
                                Toast.makeText(context, R.string.app_error_read, Toast.LENGTH_SHORT).show()
                            } else {
                                viewModel.toggleCheck(checked)
                            }
                        }
                    )
                    TextButton(onClick = viewModel::openAgreementDialog) {
                        Text(text = "《${stringResource(R.string.app_agreement)}》")
                    }
                    Text(text = "和", style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = viewModel::openPrivacyDialog) {
                        Text(text = "《${stringResource(R.string.app_privacy)}》")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = {
                        when {
                            !state.canProceed -> {
                                Toast.makeText(context, R.string.app_error_agreement, Toast.LENGTH_SHORT).show()
                            }
                            !SystemPermissionHelper.hasLocationPermission(context) -> {
                                permissionLauncher.launch(SystemPermissionHelper.requiredRuntimePermissions())
                            }
                            else -> onEnterApp()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text = stringResource(R.string.welcome_btn_txt))
                }
            }
        }
    }

    if (state.showAgreementDialog) {
        LegalDialog(
            title = stringResource(R.string.app_agreement),
            content = stringResource(R.string.app_agreement_content),
            onAgree = { viewModel.onAgreementDecision(true) },
            onDisagree = { viewModel.onAgreementDecision(false) }
        )
    }

    if (state.showPrivacyDialog) {
        LegalDialog(
            title = stringResource(R.string.app_privacy),
            content = stringResource(R.string.app_privacy_content),
            onAgree = { viewModel.onPrivacyDecision(true) },
            onDisagree = { viewModel.onPrivacyDecision(false) }
        )
    }
}

@Composable
private fun LegalDialog(
    title: String,
    content: String,
    onAgree: () -> Unit,
    onDisagree: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDisagree,
        title = { Text(text = title) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(text = content, style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = {
            Button(onClick = onAgree) {
                Text(text = stringResource(R.string.app_btn_agree))
            }
        },
        dismissButton = {
            TextButton(onClick = onDisagree) {
                Text(text = stringResource(R.string.app_btn_disagree))
            }
        }
    )
}
