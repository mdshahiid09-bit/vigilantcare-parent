package com.vigilantcare.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.vigilantcare.android.ui.screens.*
import com.vigilantcare.android.ui.theme.VigilantCareTheme
import com.vigilantcare.android.viewmodel.ParentViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            VigilantCareTheme {
                VigilantCareAppRoot()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VigilantCareAppRoot(vm: ParentViewModel = viewModel()) {
    val context = LocalContext.current
    val maintenance by vm.maintenanceState.collectAsState()
    val currentUser by vm.currentUser.collectAsState()
    val banner by vm.statusBanner.collectAsState()

    var authLoading by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    // 1. Global Full-Screen Maintenance Mode controlled by Web Admin Panel
    if (maintenance.enabled) {
        FullScreenMaintenanceOverlay(maintenance)
        return
    }

    // 2. Google Sign-In
    val webClientId = remember {
        val id = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        if (id != 0) context.getString(id) else ""
    }

    val googleClient = remember(webClientId) {
        val builder = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN).requestEmail()
        if (webClientId.isNotBlank()) builder.requestIdToken(webClientId)
        GoogleSignIn.getClient(context, builder.build())
    }

    val signInLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(res.data)
        try {
            val account = task.getResult(ApiException::class.java)
            val idToken = account.idToken
            if (idToken != null) {
                FirebaseAuth.getInstance().signInWithCredential(GoogleAuthProvider.getCredential(idToken, null))
                    .addOnCompleteListener { authTask ->
                        authLoading = false
                        if (!authTask.isSuccessful) {
                            authError = authTask.exception?.localizedMessage ?: "Authentication failed"
                        }
                    }
            } else {
                authLoading = false
                authError = "Use Email Sign-In below or add Parent APK SHA-1 in Firebase."
            }
        } catch (e: ApiException) {
            authLoading = false
            authError = "Google Sign-In Error (${e.statusCode}). You can sign in with Email below."
        }
    }

    if (currentUser == null) {
        ParentLoginScreen(
            isLoading = authLoading,
            errorMessage = authError,
            onGoogleSignInClick = {
                authLoading = true
                authError = null
                signInLauncher.launch(googleClient.signInIntent)
            },
            onLoadingChange = { authLoading = it },
            onErrorChange = { authError = it }
        )
        return
    }

    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val route = backStack?.destination?.route ?: "dashboard"
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(banner) {
        banner?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearBanner()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Vigilant Care") }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = route == "dashboard",
                    onClick = { navController.navigate("dashboard") { launchSingleTop = true } },
                    icon = { Icon(Icons.Rounded.Dashboard, contentDescription = null) },
                    label = { Text("Control") }
                )
                NavigationBarItem(
                    selected = route == "wellbeing",
                    onClick = { navController.navigate("wellbeing") { launchSingleTop = true } },
                    icon = { Icon(Icons.Rounded.BarChart, contentDescription = null) },
                    label = { Text("Apps") }
                )
                NavigationBarItem(
                    selected = route == "safety",
                    onClick = { navController.navigate("safety") { launchSingleTop = true } },
                    icon = { Icon(Icons.Rounded.NotificationsActive, contentDescription = null) },
                    label = { Text("Safety") }
                )
                NavigationBarItem(
                    selected = route == "location",
                    onClick = { navController.navigate("location") { launchSingleTop = true } },
                    icon = { Icon(Icons.Rounded.LocationOn, contentDescription = null) },
                    label = { Text("GPS") }
                )
                NavigationBarItem(
                    selected = route == "bind",
                    onClick = { navController.navigate("bind") { launchSingleTop = true } },
                    icon = { Icon(Icons.Rounded.QrCodeScanner, contentDescription = null) },
                    label = { Text("Bind") }
                )
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "dashboard",
            modifier = Modifier.padding(padding)
        ) {
            composable("dashboard") {
                ParentDashboardScreen(
                    viewModel = vm,
                    onNavigateToBind = { navController.navigate("bind") { launchSingleTop = true } }
                )
            }
            composable("wellbeing") { ParentWellbeingScreen(vm) }
            composable("safety") { ParentSafetyAlertsScreen(vm) }
            composable("location") { ParentLocationGeofenceScreen(vm) }
            composable("bind") {
                ParentBindAndGuideScreen(
                    viewModel = vm,
                    onBoundNavigateDashboard = { navController.navigate("dashboard") { launchSingleTop = true } }
                )
            }
        }
    }
}
