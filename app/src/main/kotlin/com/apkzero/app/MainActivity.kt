package com.apkzero.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.apkzero.app.ui.components.ApkZeroLogo
import com.apkzero.app.ui.theme.ApkZeroTheme
import com.apkzero.app.ui.theme.glassCard
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ApkZeroTheme(darkTheme = true) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ApkZeroHomeDashboard()
                }
            }
        }
    }
}

@Composable
fun ApkZeroHomeDashboard() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ApkZeroLogo(size = 48.dp)
            Column {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
                Text(stringResource(R.string.app_tagline), style = MaterialTheme.typography.labelMedium)
            }
        }

        Column(modifier = Modifier.fillMaxWidth().glassCard().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.signing_notice_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.signing_notice_body), style = MaterialTheme.typography.bodyMedium)
        }

        Column(modifier = Modifier.fillMaxWidth().glassCard().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.dev_verification_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.dev_verification_body), style = MaterialTheme.typography.bodyMedium)
        }
    }
}
