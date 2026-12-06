package com.myliberty.portal.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.myliberty.portal.BuildConfig
import com.myliberty.portal.R
import com.myliberty.portal.model.PortalUser

@Composable
fun LoginScreen(
    demoUsers: List<PortalUser>,
    errorMessage: String?,
    localSandboxHost: String?,
    onConnectLocalSandbox: (String) -> Unit,
    onEmailSignIn: (String, String) -> Unit,
    onGoogleWorkspaceSignIn: () -> Unit,
    onQuickDemoSignIn: (PortalUser) -> Unit
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var sandboxHostInput by remember { mutableStateOf(localSandboxHost ?: "10.0.2.2") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.myliberty_seal),
                contentDescription = "MyLiberty International English School Official Seal",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
            )
            Text(
                text = "MyLiberty Portal",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Kota Gorontalo Pilot · Unified School & Staff Attendance",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Sign In",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMessage != null) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Button(
                    onClick = { onEmailSignIn(email, password) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Sign In with Email")
                }
                OutlinedButton(
                    onClick = onGoogleWorkspaceSignIn,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Continue with Google Workspace")
                }
            }
        }

        if (BuildConfig.DEBUG) {
            HorizontalDivider()

            // Local PC Firebase Sandbox Card (Debug Builds ONLY — Live DB stays 100% untouched)
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (localSandboxHost != null) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    }
                )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (localSandboxHost != null) {
                            "✓ Connected to Local PC Sandbox ($localSandboxHost)"
                        } else {
                            "Local PC Sandbox (Safe E2E Testing · Debug Only)"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (localSandboxHost != null) {
                            "Your real live database is 100% untouched. Tap any sandbox account below to sign in and test full Firebase sync & rules!"
                        } else {
                            "Run Start_Local_Sandbox.bat on your PC first. Use 10.0.2.2 on Virtual Phone, or your PC's Wi-Fi IP on a real phone."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (localSandboxHost == null) {
                        OutlinedTextField(
                            value = sandboxHostInput,
                            onValueChange = { sandboxHostInput = it },
                            label = { Text("PC Sandbox IP (10.0.2.2 or 192.168.x.x)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { onConnectLocalSandbox(sandboxHostInput) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Connect to Local PC Sandbox")
                        }
                    } else {
                        val sandboxAccounts = listOf(
                            "Owner" to "owner@sandbox.myliberty.local",
                            "Op Admin" to "admin@sandbox.myliberty.local",
                            "Front Office" to "frontoffice@sandbox.myliberty.local",
                            "Instructor + Parent" to "instructor@sandbox.myliberty.local",
                            "Student (Master)" to "student@sandbox.myliberty.local"
                        )
                        sandboxAccounts.forEach { (roleLabel, sbxEmail) ->
                            OutlinedButton(
                                onClick = {
                                    email = sbxEmail
                                    password = "sandbox123"
                                    onEmailSignIn(sbxEmail, "sandbox123")
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Sign In as Sandbox $roleLabel")
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            Text(
                text = "Debug Pilot Preview Only (Offline Single-Device · Hidden in Release)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )

            demoUsers.forEach { user ->
                Card(
                    onClick = { onQuickDemoSignIn(user) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = user.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            val roleText = user.assignments.joinToString(" · ") { it.role.displayName }
                            Text(
                                text = roleText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            val detail = buildString {
                                append(user.primaryBranch.displayName)
                                user.studentDivision?.let { append(" · ${it.displayName}") }
                                user.academicLevel?.let { append(" · ${it.displayName}") }
                            }
                            Text(
                                text = detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "Open →",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}
