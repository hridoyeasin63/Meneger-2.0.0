package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.rememberAsyncImagePainter
import com.example.FinanceViewModel
import com.example.MenegerApplication
import com.example.SavedAccountInfo
import com.example.findActivity
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.ExpenseSoftBg
import com.example.ui.theme.HeroCardBorder
import com.example.ui.theme.HeroExpenseAccent
import com.example.ui.theme.HeroGlassBg
import com.example.ui.theme.HeroGlassBorder
import com.example.ui.theme.HeroIncomeAccent
import com.example.ui.theme.HeroOnSurface
import com.example.ui.theme.HeroOnSurfaceMuted
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.IncomeSoftBg
import com.example.ui.theme.MutedTextLight
import com.example.ui.theme.OutlineLight
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.SoftFabBorder
import com.example.ui.theme.SoftFabContainer
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

fun getCertificateFingerprint(context: Context, type: String): String {
    return try {
        val pm = context.packageManager
        val pkgName = context.packageName
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNING_CERTIFICATES)
            val signingInfo = info.signingInfo
            if (signingInfo == null) null
            else if (signingInfo.hasMultipleSigners()) signingInfo.apkContentsSigners
            else signingInfo.signingCertificateHistory
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(pkgName, PackageManager.GET_SIGNATURES).signatures
        }

        val firstCert = signatures?.firstOrNull() ?: return "Not Found"
        val digest = MessageDigest.getInstance(type).digest(firstCert.toByteArray())
        digest.joinToString(":") { "%02X".format(it) }
    } catch (e: Exception) {
        e.localizedMessage ?: "Error"
    }
}

@Composable
fun ModernCredentialRow(label: String, value: String, context: Context, tag: String? = null) {
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    val copyAction = {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, value))
        copied = true
        Toast.makeText(context, "$label copied to clipboard! 📋", Toast.LENGTH_SHORT).show()
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFF8FAFC),
        border = BorderStroke(1.dp, if (copied) Color(0xFF16A34A).copy(alpha = 0.6f) else Color(0xFFE2E8F0)),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (tag != null) Modifier.testTag(tag) else Modifier)
            .clickable { copyAction() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF334155)
                )
                Spacer(modifier = Modifier.height(3.dp))
                SelectionContainer {
                    Text(
                        text = value,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF0F172A),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                onClick = copyAction,
                shape = RoundedCornerShape(8.dp),
                color = if (copied) Color(0xFFDCFCE7) else Color(0xFFF1F5F9),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                        contentDescription = "Copy $label",
                        tint = if (copied) Color(0xFF16A34A) else Color(0xFF3B82F6),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun DrawerActionTile(
    title: String,
    subtitle: String? = null,
    icon: ImageVector,
    iconTint: Color,
    iconBgColor: Color,
    badgeText: String? = null,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconBgColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF0F172A)
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = subtitle,
                        fontSize = 11.sp,
                        color = Color(0xFF64748B),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (badgeText != null) {
                Surface(
                    shape = CircleShape,
                    color = iconTint.copy(alpha = 0.15f),
                    modifier = Modifier.padding(start = 6.dp)
                ) {
                    Text(
                        text = badgeText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = iconTint,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = Color(0xFFCBD5E1),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun AppHeader(
    viewModel: FinanceViewModel,
    onBackupClick: () -> Unit,
    onRestoreClick: () -> Unit,
    showDrawer: Boolean,
    onShowDrawerChange: (Boolean) -> Unit,
    onOpenTrashClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val currentUser = viewModel.currentUserState
    var showAuthDialog by remember { mutableStateOf(false) }
    var showCredentials by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()
    val credentialManager = remember(context) {
        try {
            CredentialManager.create(context)
        } catch (_: Throwable) {
            null
        }
    }
    var isSigningIn by remember { mutableStateOf(false) }

    fun launchGoogleSignIn() {
        if (isSigningIn) return
        val cm = credentialManager
        if (cm == null) {
            Toast.makeText(context, "Credential Manager is unavailable on this device", Toast.LENGTH_SHORT).show()
            return
        }
        val clientId = MenegerApplication.getGoogleWebClientId(context)
        if (clientId.isBlank()) {
            Toast.makeText(context, "Google Sign-In configuration missing (google-services.json)", Toast.LENGTH_LONG).show()
            return
        }

        isSigningIn = true
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()

        coroutineScope.launch {
            var switchBackup: Pair<String, String>? = null
            val prevAppName = MenegerApplication.getActiveAccountAppName(context)
            try {
                val activity = context.findActivity()
                if (activity == null) {
                    Toast.makeText(context, "Activity context is unavailable", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                if (viewModel.currentUserState != null) {
                    try {
                        cm.clearCredentialState(ClearCredentialStateRequest())
                    } catch (_: Throwable) {
                    }
                }
                val result = cm.getCredential(activity, request)
                val credential = result.credential
                if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                    val selectedEmail = googleCred.id
                    val authCredential = GoogleAuthProvider.getCredential(googleCred.idToken, null)
                    MenegerApplication.initFirebase(context)
                    val activeAuth = MenegerApplication.getFirebaseAuthSafe(context)
                    val prevUser = try { activeAuth?.currentUser } catch (_: Throwable) { null }
                    if (prevUser != null && !prevUser.email.isNullOrBlank() && prevUser.email.equals(selectedEmail, ignoreCase = true)) {
                        viewModel.upsertSavedAccount(prevUser)
                        Toast.makeText(context, "Already signed in as ${prevUser.displayName ?: prevUser.email}", Toast.LENGTH_SHORT).show()
                        showAuthDialog = false
                        return@launch
                    }

                    val targetApp = MenegerApplication.getOrCreateAccountFirebaseApp(context, selectedEmail)
                    val targetAuth = if (targetApp != null) {
                        FirebaseAuth.getInstance(targetApp)
                    } else {
                        activeAuth ?: try { FirebaseAuth.getInstance() } catch (_: Throwable) { null }
                    }
                    if (targetAuth == null) {
                        Toast.makeText(context, "Firebase initialization failed. Please check network/config.", Toast.LENGTH_LONG).show()
                        return@launch
                    }

                    viewModel.isAccountSwitchInProgress = true
                    if (prevUser != null) {
                        viewModel.upsertSavedAccount(prevUser)
                        switchBackup = viewModel.prepareForAccountSwitch(prevUser)
                    }

                    val existingTargetUser = try { targetAuth.currentUser } catch (_: Throwable) { null }
                    if (existingTargetUser == null || !existingTargetUser.email.equals(selectedEmail, ignoreCase = true)) {
                        targetAuth.signInWithCredential(authCredential).await()
                    }
                    val signedInUser = try { targetAuth.currentUser } catch (_: Throwable) { null }
                    if (signedInUser != null) {
                        if (targetApp != null) {
                            MenegerApplication.setActiveAccountAppName(context, targetApp.name)
                        }
                        viewModel.upsertSavedAccount(signedInUser, fallbackEmail = selectedEmail)
                        val isSwitch = prevUser != null && prevUser.uid != signedInUser.uid
                        viewModel.completeAccountSwitch(signedInUser, switchBackup)
                        switchBackup = null
                        val toastMsg = if (isSwitch) {
                            "Switched to ${signedInUser.displayName ?: signedInUser.email ?: "account"}! 🎉"
                        } else {
                            "Signed in successfully! 🎉"
                        }
                        Toast.makeText(context, toastMsg, Toast.LENGTH_SHORT).show()
                    } else {
                        MenegerApplication.setActiveAccountAppName(context, prevAppName)
                        if (switchBackup != null) {
                            viewModel.rollbackAccountSwitch(switchBackup.first, switchBackup.second)
                            switchBackup = null
                        }
                        Toast.makeText(context, "Sign-in did not return a user session.", Toast.LENGTH_SHORT).show()
                    }
                    showAuthDialog = false
                } else {
                    Toast.makeText(context, "Unexpected credential type", Toast.LENGTH_SHORT).show()
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            } catch (e: CancellationException) {
                MenegerApplication.setActiveAccountAppName(context, prevAppName)
                if (switchBackup != null) {
                    viewModel.rollbackAccountSwitch(switchBackup.first, switchBackup.second)
                }
                throw e
            } catch (e: Throwable) {
                MenegerApplication.setActiveAccountAppName(context, prevAppName)
                if (switchBackup != null) {
                    viewModel.rollbackAccountSwitch(switchBackup.first, switchBackup.second)
                }
                val errMsg = e.localizedMessage ?: e.message ?: "Unknown sign-in error"
                val isConfigMismatch = errMsg.contains("28444") ||
                    errMsg.contains("Developer console", ignoreCase = true)
                if (isConfigMismatch) {
                    val runningSha1 = getCertificateFingerprint(context, "SHA-1")
                    Log.e("Auth", "Google Sign-In failed (Developer Console / SHA-1 mismatch). Running APK SHA-1=$runningSha1", e)
                    Toast.makeText(
                        context,
                        "Google Sign-In failed (28444): এই বিল্ডের SHA-1 ($runningSha1) Firebase OAuth-এ নেই। Release APK ব্যবহার করুন বা Debug SHA-1 যোগ করুন।",
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    Log.e("Auth", "Google Sign-In failed", e)
                    Toast.makeText(context, "Sign-in failed: $errMsg", Toast.LENGTH_LONG).show()
                }
            } finally {
                viewModel.isAccountSwitchInProgress = false
                isSigningIn = false
            }
        }
    }

    fun switchToAccountDirectly(account: SavedAccountInfo) {
        if (isSigningIn) return
        isSigningIn = true
        coroutineScope.launch {
            try {
                val result = viewModel.switchToSavedAccountDirect(context, account)
                if (result.isSuccess) {
                    val switchedUser = result.getOrNull()
                    Toast.makeText(
                        context,
                        "Switched to ${switchedUser?.displayName ?: account.email.ifBlank { "account" }}! 🎉",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    val err = result.exceptionOrNull()
                    if (err?.message == "SESSION_NOT_STORED") {
                        isSigningIn = false
                        launchGoogleSignIn()
                        return@launch
                    } else {
                        Toast.makeText(
                            context,
                            "Switch failed: ${err?.localizedMessage ?: err?.message ?: "Unknown error"}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            } finally {
                isSigningIn = false
            }
        }
    }

    LaunchedEffect(Unit) {
        try {
            val auth = MenegerApplication.getFirebaseAuthSafe(context) ?: return@LaunchedEffect
            val user = try { auth.currentUser } catch (_: Throwable) { null }
            if (user != null) {
                viewModel.currentUserState = user
                viewModel.upsertSavedAccount(user)
            } else {
                val cm = credentialManager ?: return@LaunchedEffect
                val activity = context.findActivity() ?: return@LaunchedEffect
                val clientId = MenegerApplication.getGoogleWebClientId(context)
                if (clientId.isNotBlank()) {
                    val googleIdOption = GetGoogleIdOption.Builder()
                        .setFilterByAuthorizedAccounts(true)
                        .setServerClientId(clientId)
                        .setAutoSelectEnabled(true)
                        .build()
                    val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()
                    val result = cm.getCredential(activity, request)
                    val credential = result.credential
                    if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                        val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                        val authCredential = GoogleAuthProvider.getCredential(googleCred.idToken, null)
                        val targetApp = MenegerApplication.getOrCreateAccountFirebaseApp(context, googleCred.id)
                        val targetAuth = if (targetApp != null) FirebaseAuth.getInstance(targetApp) else auth
                        targetAuth.signInWithCredential(authCredential).await()
                        val signedInUser = try { targetAuth.currentUser } catch (_: Throwable) { null }
                        if (signedInUser != null) {
                            if (targetApp != null) {
                                MenegerApplication.setActiveAccountAppName(context, targetApp.name)
                            }
                            viewModel.currentUserState = signedInUser
                            viewModel.upsertSavedAccount(signedInUser)
                            viewModel.onUserAuthenticated(signedInUser.uid)
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.d("Auth", "Silent auto-sign in skipped: ${t.message}")
        }
    }

    if (showAuthDialog) {
        AlertDialog(
            onDismissRequest = { showAuthDialog = false },
            title = {
                Text(
                    text = "অ্যাপ সম্পর্কে তথ্য 📱",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A)
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Meneger 2.0 হলো একটি আধুনিক অল-ইন-ওয়ান ফাইন্যান্স ট্র্যাকার, বাজার তালিকা ও ডায়েরি অ্যাপ। এটি আপনাকে আপনার দৈনিক আয়-ব্যয় হিসাব করতে, দেনা-পাওনা লেজার বুক বজায় রাখতে, বাজারের তালিকা সাজাতে এবং নোটসমূহ লিখে রাখতে সাহায্য করে।",
                        fontSize = 12.sp,
                        color = Color(0xFF475569),
                        lineHeight = 18.sp
                    )
                    Text(
                        text = "প্রধান ফিচারসমূহ ✨:\n" +
                            "• ক্লাউড এবং লোকাল জেসন (JSON) ডাটা ব্যাকআপ ও রিস্টোর ব্যবস্থা\n" +
                            "• বাজারের তালিকা (Bazaar List) ও আইটেম উপরে/নিচে সাজানোর (Reorder) মোড\n" +
                            "• ট্র্যাকার সামারিতে আয়-ব্যয় ফিল্টারিং সুবিধা\n" +
                            "• সহজ দেনা-পাওনা লেজার বুক\n" +
                            "• ক্যাটাগরি অনুসারে বাজেট ট্র্যাকার\n" +
                            "• ডায়েরি/নোটবুক ব্যবহারের চমৎকার অভিজ্ঞতা",
                        fontSize = 11.sp,
                        color = Color(0xFF475569),
                        lineHeight = 16.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showAuthDialog = false }) {
                    Text("বন্ধ করুন", color = PrimaryBlue, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            },
            containerColor = Color.White,
            shape = RoundedCornerShape(16.dp)
        )
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = PrimaryBlue,
        shadowElevation = 4.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.clickable { showAuthDialog = true }
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(HeroGlassBg)
                            .border(
                                1.dp,
                                if (currentUser != null) HeroIncomeAccent.copy(alpha = 0.7f) else HeroGlassBorder,
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (currentUser != null) {
                            val photoUrl = currentUser.photoUrl?.toString()
                            if (photoUrl != null) {
                                Image(
                                    painter = rememberAsyncImagePainter(photoUrl),
                                    contentDescription = "Profile Picture",
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                val initial = currentUser.displayName?.firstOrNull()?.uppercase() ?: "H"
                                Text(
                                    text = initial,
                                    color = HeroOnSurface,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                            }
                        } else {
                            Text(
                                text = "H",
                                color = HeroOnSurface,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                        }
                    }

                    Column {
                        Text(
                            text = "Meneger 2.0",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = HeroOnSurface
                        )
                        Text(
                            text = if (currentUser != null) (currentUser.displayName ?: "Signed In") else "Personal Finance & Market",
                            fontSize = 10.5.sp,
                            color = HeroOnSurfaceMuted
                        )
                    }
                }

                IconButton(
                    onClick = { onShowDrawerChange(true) },
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(HeroGlassBg)
                        .border(1.dp, HeroGlassBorder, RoundedCornerShape(12.dp))
                ) {
                    Icon(
                        imageVector = Icons.Default.Menu,
                        contentDescription = "Menu Options",
                        tint = HeroOnSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            HorizontalDivider(color = HeroCardBorder, thickness = 1.dp)
        }
    }

    if (showDrawer) {
        Dialog(
            onDismissRequest = { onShowDrawerChange(false) },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            var drawerVisible by remember { mutableStateOf(false) }
            val drawerScope = rememberCoroutineScope()
            fun closeDrawer() {
                drawerVisible = false
                drawerScope.launch {
                    delay(200)
                    onShowDrawerChange(false)
                }
            }

            LaunchedEffect(Unit) {
                drawerVisible = true
            }

            BackHandler {
                closeDrawer()
            }

            var drawerDragX by remember { mutableStateOf(0f) }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = if (drawerVisible) 0.5f else 0f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { closeDrawer() }
            ) {
                AnimatedVisibility(
                    visible = drawerVisible,
                    enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
                    exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
                    modifier = Modifier.align(Alignment.CenterEnd)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .widthIn(max = 350.dp)
                            .fillMaxWidth(0.85f)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { }
                            .pointerInput(Unit) {
                                detectHorizontalDragGestures(
                                    onDragStart = { drawerDragX = 0f },
                                    onDragEnd = {
                                        if (drawerDragX > 80f) {
                                            closeDrawer()
                                        }
                                    },
                                    onDragCancel = { drawerDragX = 0f },
                                    onHorizontalDrag = { change, dragAmount ->
                                        change.consume()
                                        drawerDragX += dragAmount
                                        if (drawerDragX > 80f) {
                                            closeDrawer()
                                        }
                                    }
                                )
                            }
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = Color(0xFFECF3FF),
                            shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp),
                            tonalElevation = 8.dp,
                            shadowElevation = 16.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .statusBarsPadding()
                                    .navigationBarsPadding()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 18.dp, vertical = 14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .heroWaveBackground(scrimAlpha = 0f)
                                                .border(1.dp, HeroCardBorder, RoundedCornerShape(10.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("M", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                                        }
                                        Column {
                                            Text(
                                                text = "Meneger 2.0",
                                                fontSize = 17.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF0F172A)
                                            )
                                            Text(
                                                text = "Finance & Market Tracker",
                                                fontSize = 11.sp,
                                                color = Color(0xFF64748B)
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { closeDrawer() },
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFF1F5F9))
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Close Drawer",
                                            tint = Color(0xFF475569),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                HorizontalDivider(color = Color(0xFFE2E8F0), thickness = 0.5.dp)

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .verticalScroll(rememberScrollState())
                                        .padding(horizontal = 16.dp, vertical = 14.dp)
                                ) {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(18.dp),
                                        color = Color.Transparent,
                                        border = BorderStroke(1.dp, if (currentUser != null) HeroCardBorder else OutlineLight),
                                        shadowElevation = if (currentUser != null) 3.dp else 1.dp
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .then(
                                                    if (currentUser != null) {
                                                        Modifier.heroWaveBackground()
                                                    } else {
                                                        Modifier.background(
                                                            Brush.linearGradient(
                                                                listOf(Color(0xFFF4F8FF), Color(0xFFE9F1FF))
                                                            )
                                                        )
                                                    }
                                                )
                                                .padding(14.dp)
                                        ) {
                                            Column {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                ) {
                                                    if (currentUser?.photoUrl != null) {
                                                        Image(
                                                            painter = rememberAsyncImagePainter(currentUser.photoUrl),
                                                            contentDescription = "User Avatar",
                                                            modifier = Modifier
                                                                .size(48.dp)
                                                                .clip(CircleShape)
                                                                .border(2.dp, HeroGlassBorder, CircleShape)
                                                        )
                                                    } else {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(48.dp)
                                                                .clip(CircleShape)
                                                                .background(if (currentUser != null) HeroGlassBg else SoftFabContainer)
                                                                .border(
                                                                    1.dp,
                                                                    if (currentUser != null) HeroGlassBorder else SoftFabBorder,
                                                                    CircleShape
                                                                ),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            if (currentUser != null) {
                                                                val letter = currentUser.displayName?.take(1)?.uppercase()
                                                                    ?: currentUser.email?.take(1)?.uppercase() ?: "U"
                                                                Text(
                                                                    text = letter,
                                                                    color = HeroOnSurface,
                                                                    fontWeight = FontWeight.Bold,
                                                                    fontSize = 20.sp
                                                                )
                                                            } else {
                                                                Icon(
                                                                    imageVector = Icons.Default.Person,
                                                                    contentDescription = null,
                                                                    tint = PrimaryBlue,
                                                                    modifier = Modifier.size(24.dp)
                                                                )
                                                            }
                                                        }
                                                    }

                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = currentUser?.displayName ?: if (currentUser != null) "User" else "Guest Mode",
                                                            fontSize = 15.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (currentUser != null) HeroOnSurface else Color(0xFF0F172A),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Spacer(modifier = Modifier.height(2.dp))
                                                        Text(
                                                            text = currentUser?.email ?: if (currentUser != null) "" else "Local data only",
                                                            fontSize = 11.5.sp,
                                                            color = if (currentUser != null) HeroOnSurfaceMuted else Color(0xFF64748B),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }

                                                Spacer(modifier = Modifier.height(10.dp))
                                                HorizontalDivider(
                                                    color = if (currentUser != null) HeroGlassBorder else OutlineLight,
                                                    thickness = 0.5.dp
                                                )
                                                Spacer(modifier = Modifier.height(8.dp))

                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    val statusDotColor = when {
                                                        currentUser == null -> Color(0xFFF59E0B)
                                                        viewModel.isCloudSyncError -> HeroExpenseAccent
                                                        viewModel.isConnectingToCloud || viewModel.isPushingToCloud || viewModel.isSyncingFromCloud -> HeroOnSurface
                                                        else -> HeroIncomeAccent
                                                    }
                                                    val statusLabel = when {
                                                        currentUser == null -> "Offline / Local Mode"
                                                        viewModel.isConnectingToCloud || viewModel.isSyncingFromCloud -> "Restoring from Cloud..."
                                                        viewModel.isPushingToCloud -> "Backing up to Cloud..."
                                                        !viewModel.cloudSyncStatusMessage.isNullOrBlank() -> viewModel.cloudSyncStatusMessage!!
                                                        else -> "Cloud Sync Active"
                                                    }
                                                    val statusTextColor = when {
                                                        currentUser == null -> Color(0xFF64748B)
                                                        viewModel.isCloudSyncError -> HeroExpenseAccent
                                                        viewModel.isConnectingToCloud || viewModel.isPushingToCloud || viewModel.isSyncingFromCloud -> HeroOnSurface
                                                        else -> HeroIncomeAccent
                                                    }
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(8.dp)
                                                                .clip(CircleShape)
                                                                .background(statusDotColor)
                                                        )
                                                        Text(
                                                            text = statusLabel,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Medium,
                                                            color = statusTextColor,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(16.dp))

                                    Text(
                                        text = "Accounts",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF475569),
                                        letterSpacing = 0.5.sp,
                                        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                                    )

                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(4.dp)
                                        ) {
                                            viewModel.savedAccounts.forEach { account ->
                                                val isActiveAccount = currentUser?.uid == account.uid
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .defaultMinSize(minHeight = 52.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .clickable(enabled = !isSigningIn && !isActiveAccount) {
                                                            switchToAccountDirectly(account)
                                                        }
                                                        .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
                                                        .testTag("saved_account_row_${account.uid}"),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    if (!account.photoUrl.isNullOrBlank()) {
                                                        Image(
                                                            painter = rememberAsyncImagePainter(account.photoUrl),
                                                            contentDescription = "Account Avatar",
                                                            modifier = Modifier
                                                                .size(36.dp)
                                                                .clip(CircleShape)
                                                                .border(
                                                                    1.5.dp,
                                                                    if (isActiveAccount) IncomeGreen else SoftFabBorder,
                                                                    CircleShape
                                                                )
                                                        )
                                                    } else {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(36.dp)
                                                                .clip(CircleShape)
                                                                .background(if (isActiveAccount) PrimaryBlue else SoftFabContainer)
                                                                .border(
                                                                    1.dp,
                                                                    if (isActiveAccount) PrimaryBlue else SoftFabBorder,
                                                                    CircleShape
                                                                ),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            val accInitial = account.displayName.firstOrNull()?.uppercase()
                                                                ?: account.email.firstOrNull()?.uppercase() ?: "G"
                                                            Text(
                                                                text = accInitial,
                                                                color = if (isActiveAccount) Color.White else PrimaryBlue,
                                                                fontWeight = FontWeight.Bold,
                                                                fontSize = 14.sp
                                                            )
                                                        }
                                                    }

                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = account.displayName.ifBlank { "Google Account" },
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = Color(0xFF0F172A),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        if (account.email.isNotBlank()) {
                                                            Text(
                                                                text = account.email,
                                                                fontSize = 11.sp,
                                                                color = Color(0xFF64748B),
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }

                                                    if (isActiveAccount) {
                                                        Box(
                                                            modifier = Modifier
                                                                .padding(end = 6.dp)
                                                                .clip(RoundedCornerShape(10.dp))
                                                                .background(IncomeSoftBg)
                                                                .border(1.dp, IncomeGreen.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
                                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                                        ) {
                                                            Text(
                                                                text = "Active",
                                                                fontSize = 10.5.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = IncomeGreen
                                                            )
                                                        }
                                                    } else {
                                                        Box(
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(10.dp))
                                                                .background(SoftFabContainer)
                                                                .border(1.dp, SoftFabBorder, RoundedCornerShape(10.dp))
                                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                                        ) {
                                                            Text(
                                                                text = "Switch",
                                                                fontSize = 10.5.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = PrimaryBlue
                                                            )
                                                        }
                                                        IconButton(
                                                            onClick = { viewModel.removeSavedAccount(account.uid) },
                                                            modifier = Modifier.testTag("remove_saved_account_${account.uid}")
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.Close,
                                                                contentDescription = "Remove saved account",
                                                                tint = MutedTextLight,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                                HorizontalDivider(
                                                    color = Color(0xFFF1F5F9),
                                                    thickness = 1.dp,
                                                    modifier = Modifier.padding(horizontal = 8.dp)
                                                )
                                            }

                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .defaultMinSize(minHeight = 52.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable(enabled = !isSigningIn) {
                                                        launchGoogleSignIn()
                                                    }
                                                    .padding(horizontal = 10.dp, vertical = 10.dp)
                                                    .testTag("drawer_add_switch_account_button"),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(36.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(Color(0xFFEFF6FF)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = if (currentUser != null) Icons.Default.PersonAdd else Icons.Default.Login,
                                                        contentDescription = null,
                                                        tint = PrimaryBlue,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = if (currentUser != null) "Add Another Account" else "Sign in with Google",
                                                        fontSize = 13.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = Color(0xFF0F172A)
                                                    )
                                                    Text(
                                                        text = when {
                                                            isSigningIn -> "Connecting to Google..."
                                                            currentUser != null -> "Add another Google account for 1-tap switch"
                                                            else -> "Sign in with Google for cloud backup"
                                                        },
                                                        fontSize = 11.sp,
                                                        color = Color(0xFF64748B),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                if (isSigningIn) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(18.dp),
                                                        color = PrimaryBlue,
                                                        strokeWidth = 2.dp
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = Icons.Default.ChevronRight,
                                                        contentDescription = null,
                                                        tint = Color(0xFF94A3B8),
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(16.dp))

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Cloud,
                                            contentDescription = null,
                                            tint = PrimaryBlue,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "Cloud",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF475569),
                                            letterSpacing = 0.5.sp
                                        )
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("drawer_cloud_group_card")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(8.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Surface(
                                                onClick = {
                                                    closeDrawer()
                                                    if (currentUser != null) {
                                                        Toast.makeText(context, "Saving data to cloud... ☁️", Toast.LENGTH_SHORT).show()
                                                        viewModel.pushDataToCloud(showToast = true) { success, errorMsg ->
                                                            if (success) {
                                                                Toast.makeText(context, "Data saved to cloud! 🎉", Toast.LENGTH_SHORT).show()
                                                            } else if (errorMsg != null) {
                                                                Toast.makeText(context, "Cloud backup failed: $errorMsg", Toast.LENGTH_SHORT).show()
                                                            }
                                                        }
                                                    } else {
                                                        Toast.makeText(context, "Please sign in with Google to backup data", Toast.LENGTH_LONG).show()
                                                    }
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                color = Color(0xFFEFF6FF),
                                                border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.22f)),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .defaultMinSize(minHeight = 52.dp)
                                                    .testTag("drawer_cloud_backup_button")
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.CloudUpload,
                                                        contentDescription = "Cloud Backup",
                                                        tint = PrimaryBlue,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = "Backup",
                                                        fontSize = 13.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = Color(0xFF0F172A),
                                                        maxLines = 1
                                                    )
                                                }
                                            }

                                            Surface(
                                                onClick = {
                                                    closeDrawer()
                                                    if (currentUser != null) {
                                                        Toast.makeText(context, "ক্লাউড থেকে ডাটা খোঁজা হচ্ছে... 🔄", Toast.LENGTH_SHORT).show()
                                                        viewModel.syncFromCloud(
                                                            uid = currentUser.uid,
                                                            isManualRestore = true,
                                                            fromSignIn = false
                                                        ) { _, msg ->
                                                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                                        }
                                                    } else {
                                                        Toast.makeText(context, "Please sign in with Google to restore data", Toast.LENGTH_LONG).show()
                                                    }
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                color = Color(0xFFF0FDFA),
                                                border = BorderStroke(1.dp, Color(0xFF0D9488).copy(alpha = 0.24f)),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .defaultMinSize(minHeight = 52.dp)
                                                    .testTag("drawer_cloud_restore_button")
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.CloudDownload,
                                                        contentDescription = "Cloud Restore",
                                                        tint = Color(0xFF0D9488),
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = "Restore",
                                                        fontSize = 13.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = Color(0xFF0F172A),
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(16.dp))

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PhoneAndroid,
                                            contentDescription = null,
                                            tint = Color(0xFF4F46E5),
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "Local Storage",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF475569),
                                            letterSpacing = 0.5.sp
                                        )
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("drawer_local_storage_group_card")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(8.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Surface(
                                                onClick = {
                                                    closeDrawer()
                                                    onBackupClick()
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                color = Color(0xFFEEF2FF),
                                                border = BorderStroke(1.dp, Color(0xFF4F46E5).copy(alpha = 0.22f)),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .defaultMinSize(minHeight = 52.dp)
                                                    .testTag("drawer_local_backup_button")
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Backup,
                                                        contentDescription = "Local Backup",
                                                        tint = Color(0xFF4F46E5),
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = "Backup",
                                                        fontSize = 13.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = Color(0xFF0F172A),
                                                        maxLines = 1
                                                    )
                                                }
                                            }

                                            Surface(
                                                onClick = {
                                                    closeDrawer()
                                                    onRestoreClick()
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                color = Color(0xFFECFDF5),
                                                border = BorderStroke(1.dp, Color(0xFF059669).copy(alpha = 0.24f)),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .defaultMinSize(minHeight = 52.dp)
                                                    .testTag("drawer_local_restore_button")
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Restore,
                                                        contentDescription = "Local Restore",
                                                        tint = Color(0xFF059669),
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = "Restore",
                                                        fontSize = 13.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = Color(0xFF0F172A),
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(16.dp))

                                    val drawerTrashItems by viewModel.trashItems.collectAsStateWithLifecycle()

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Settings,
                                            contentDescription = null,
                                            tint = Color(0xFF64748B),
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "Tools & Info",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF475569),
                                            letterSpacing = 0.5.sp
                                        )
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("drawer_tools_group_card")
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(4.dp)
                                        ) {
                                            DrawerActionTile(
                                                title = "Recycle Bin",
                                                subtitle = "View and restore deleted items",
                                                icon = Icons.Default.Delete,
                                                iconTint = Color(0xFFE11D48),
                                                iconBgColor = Color(0xFFFFF1F2),
                                                badgeText = if (drawerTrashItems.isNotEmpty()) "${drawerTrashItems.size}" else null
                                            ) {
                                                closeDrawer()
                                                onOpenTrashClick()
                                            }

                                            HorizontalDivider(color = Color(0xFFF1F5F9), thickness = 1.dp, modifier = Modifier.padding(horizontal = 8.dp))

                                            DrawerActionTile(
                                                title = "Firebase & App Info",
                                                subtitle = if (showCredentials) {
                                                    "Tap to hide details"
                                                } else {
                                                    "Package Name, Project ID & Fingerprints"
                                                },
                                                icon = Icons.Default.Key,
                                                iconTint = Color(0xFFD97706),
                                                iconBgColor = Color(0xFFFEF3C7)
                                            ) {
                                                showCredentials = !showCredentials
                                            }
                                        }
                                    }

                                    AnimatedVisibility(
                                        visible = showCredentials,
                                        enter = expandVertically() + fadeIn(),
                                        exit = shrinkVertically() + fadeOut()
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = Color.White,
                                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 10.dp)
                                                .testTag("drawer_app_info_card")
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Info,
                                                        contentDescription = null,
                                                        tint = PrimaryBlue,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = "Tap any field to copy to clipboard",
                                                        fontSize = 11.5.sp,
                                                        color = PrimaryBlue,
                                                        fontWeight = FontWeight.Medium
                                                    )
                                                }

                                                val packageName = context.packageName
                                                val firebaseProjectId = remember {
                                                    MenegerApplication.getFirebaseAppSafe(context)?.options?.projectId
                                                        ?: "Not configured"
                                                }
                                                val sha1 = remember { getCertificateFingerprint(context, "SHA-1") }
                                                val sha256 = remember { getCertificateFingerprint(context, "SHA-256") }

                                                ModernCredentialRow(label = "Package Name", value = packageName, context = context, tag = "app_info_package_row")
                                                ModernCredentialRow(label = "Firebase Project ID", value = firebaseProjectId, context = context, tag = "app_info_project_row")
                                                ModernCredentialRow(label = "SHA-1 Fingerprint", value = sha1, context = context, tag = "app_info_sha1_row")
                                                ModernCredentialRow(label = "SHA-256 Fingerprint", value = sha256, context = context, tag = "app_info_sha256_row")
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(16.dp))
                                }

                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = Color.White,
                                    tonalElevation = 2.dp,
                                    shadowElevation = 8.dp,
                                    border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Button(
                                            onClick = {
                                                if (currentUser != null) {
                                                    closeDrawer()
                                                    viewModel.logoutAndClearLocal {
                                                        drawerScope.launch {
                                                            try {
                                                                credentialManager?.clearCredentialState(ClearCredentialStateRequest())
                                                            } catch (e: Throwable) {
                                                                Log.e("Auth", "Failed to clear credential state", e)
                                                            }
                                                            Toast.makeText(context, "Signed out successfully.", Toast.LENGTH_LONG).show()
                                                        }
                                                    }
                                                } else {
                                                    launchGoogleSignIn()
                                                }
                                            },
                                            enabled = !isSigningIn,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (currentUser != null) ExpenseSoftBg else SoftFabContainer,
                                                contentColor = if (currentUser != null) ExpenseRed else PrimaryBlue
                                            ),
                                            border = BorderStroke(
                                                1.dp,
                                                if (currentUser != null) Color(0xFFFECACA) else SoftFabBorder
                                            ),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(50.dp),
                                            contentPadding = PaddingValues(horizontal = 16.dp)
                                        ) {
                                            val buttonContentColor = if (currentUser != null) ExpenseRed else PrimaryBlue
                                            if (isSigningIn) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(20.dp),
                                                    color = buttonContentColor,
                                                    strokeWidth = 2.dp
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Text(
                                                    text = "Signing in...",
                                                    color = buttonContentColor,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            } else {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = if (currentUser != null) Icons.Default.Logout else Icons.Default.Login,
                                                        contentDescription = null,
                                                        tint = buttonContentColor,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Text(
                                                        text = if (currentUser != null) "Sign Out" else "Sign in with Google",
                                                        color = buttonContentColor,
                                                        fontSize = 14.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Meneger2.0 • Personal finance Meneger",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = Color(0xFF94A3B8),
                                            textAlign = TextAlign.Center
                                        )
                                        Text(
                                            text = "Hridoy Hasan Yeasin",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFF64748B),
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
