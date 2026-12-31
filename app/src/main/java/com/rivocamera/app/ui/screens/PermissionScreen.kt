package com.rivocamera.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rivocamera.app.R
import com.rivocamera.app.ui.components.RivoLogoGlow
import com.rivocamera.app.ui.theme.RivoColors
import com.rivocamera.app.ui.theme.rivoGlassSurface

@Composable
fun PermissionScreen(
    hasCamera: Boolean,
    hasMic: Boolean,
    hasStorage: Boolean,
    permanentlyDenied: Boolean,
    onRequestPermissions: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        RivoColors.DeepBlack,
                        RivoColors.DeepPurple.copy(alpha = 0.45f),
                        RivoColors.DeepBlack
                    )
                )
            )
            .systemBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            RivoLogoGlow(compact = true)
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.perm_title),
                color = RivoColors.TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.perm_subtitle),
                color = RivoColors.TextSecondary,
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(24.dp))

            PermissionRowCard(
                icon = Icons.Rounded.CameraAlt,
                title = stringResource(R.string.perm_camera_title),
                description = stringResource(R.string.perm_camera_desc),
                granted = hasCamera
            )
            Spacer(modifier = Modifier.height(12.dp))
            PermissionRowCard(
                icon = Icons.Rounded.Mic,
                title = stringResource(R.string.perm_mic_title),
                description = stringResource(R.string.perm_mic_desc),
                granted = hasMic
            )
            Spacer(modifier = Modifier.height(12.dp))
            PermissionRowCard(
                icon = Icons.Rounded.PhotoLibrary,
                title = stringResource(R.string.perm_storage_title),
                description = stringResource(R.string.perm_storage_desc),
                granted = hasStorage
            )

            if (permanentlyDenied) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.perm_denied_msg),
                    color = RivoColors.WarningAmber,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            Button(
                onClick = onRequestPermissions,
                colors = ButtonDefaults.buttonColors(
                    containerColor = RivoColors.RoyalPurple,
                    contentColor = RivoColors.TextPrimary
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(
                    text = stringResource(R.string.perm_grant_btn),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                )
            }

            if (permanentlyDenied) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text(
                        text = stringResource(R.string.perm_open_settings),
                        color = RivoColors.LavenderGlow,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionRowCard(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .rivoGlassSurface(shape = RoundedCornerShape(18.dp), highlighted = granted)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = if (granted) RivoColors.SuccessGreen else RivoColors.LavenderGlow,
            modifier = Modifier.size(28.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = RivoColors.TextPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                color = RivoColors.TextSecondary,
                fontSize = 12.sp
            )
        }
        if (granted) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = RivoColors.SuccessGreen,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
