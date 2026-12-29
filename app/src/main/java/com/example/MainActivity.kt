package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.authStateFlow
import com.example.core.configureAppCheck
import com.example.core.isAuthorizedAdmin
import com.example.core.signOut
import com.example.data.EnquiryRepository
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CustomerHomeScreen
import com.example.ui.screens.MyEnquiriesScreen
import com.example.ui.screens.VehicleEnquiryFormScreen
import com.example.ui.theme.SeagullFinanceTheme
import com.example.ui.viewmodel.EnquiryViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class AppDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "Home", Icons.Filled.Home, Icons.Outlined.Home),
    ENQUIRY("enquiry", "Enquiry", Icons.Filled.DirectionsCar, Icons.Outlined.DirectionsCar),
    MY_ENQUIRIES("my_enquiries", "Enquiries", Icons.Filled.History, Icons.Outlined.History),
    ADMIN("admin", "Admin", Icons.Filled.AdminPanelSettings, Icons.Outlined.AdminPanelSettings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI, ViewModels, or Firebase ops.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            SeagullFinanceTheme {
                AppRoot()
            }
        }
    }
}

@Composable
private fun AppRoot(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedSeagullApp(user = user)
        }
    }
}

@Composable
private fun AuthenticatedSeagullApp(user: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val isAdmin = remember(user.email, user.isEmailVerified) { isAuthorizedAdmin(user) }

    val viewModel: EnquiryViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                EnquiryViewModel(
                    repository = EnquiryRepository(db),
                    currentUserId = user.uid,
                    currentUserEmail = user.email,
                    currentUserDisplayName = user.displayName,
                    isAdmin = isAdmin
                )
            }
        }
    )

    val formState by viewModel.formState.collectAsStateWithLifecycle()
    val aiScanState by viewModel.aiScanState.collectAsStateWithLifecycle()
    val submitState by viewModel.submitState.collectAsStateWithLifecycle()
    val adminActionState by viewModel.adminActionState.collectAsStateWithLifecycle()
    val myEnquiriesState by viewModel.myEnquiriesState.collectAsStateWithLifecycle()
    val allEnquiriesState by viewModel.allEnquiriesState.collectAsStateWithLifecycle()
    val selectedPhotosState by viewModel.selectedPhotosState.collectAsStateWithLifecycle()

    var currentDestName by rememberSaveable { mutableStateOf(AppDestination.HOME.name) }
    val currentDest = AppDestination.entries.firstOrNull { it.name == currentDestName } ?: AppDestination.HOME

    val destinations = remember(isAdmin) {
        if (isAdmin) AppDestination.entries else listOf(AppDestination.HOME, AppDestination.ENQUIRY, AppDestination.MY_ENQUIRIES)
    }

    val navigateTo: (AppDestination) -> Unit = { dest ->
        currentDestName = dest.name
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        val screenContent: @Composable (Modifier) -> Unit = { contentModifier ->
            Box(modifier = contentModifier.fillMaxSize()) {
                when (currentDest) {
                    AppDestination.HOME -> CustomerHomeScreen(
                        displayName = user.displayName,
                        email = user.email,
                        isAdmin = isAdmin,
                        myEnquiriesState = myEnquiriesState,
                        onOpenEnquiryForm = { enableAi ->
                            viewModel.toggleIncludeValuation(enableAi)
                            navigateTo(AppDestination.ENQUIRY)
                        },
                        onOpenMyEnquiries = { navigateTo(AppDestination.MY_ENQUIRIES) },
                        onOpenAdminPanel = {
                            if (isAdmin) navigateTo(AppDestination.ADMIN)
                        },
                        onSignOut = {
                            viewModel.stopObservingPhotos()
                            signOut(credentialManager, scope)
                        }
                    )

                    AppDestination.ENQUIRY -> VehicleEnquiryFormScreen(
                        formState = formState,
                        aiScanState = aiScanState,
                        submitState = submitState,
                        onUpdateForm = viewModel::updateForm,
                        onToggleValuation = viewModel::toggleIncludeValuation,
                        onAddPhoto = viewModel::addPhoto,
                        onRemovePhoto = viewModel::removePhoto,
                        onRunAiScan = viewModel::runAiVehicleScan,
                        onRequestManualSummary = viewModel::requestManualValuationSummary,
                        onSubmit = viewModel::submitEnquiry,
                        onDismissSubmitState = viewModel::clearSubmitState,
                        onSubmittedNavigate = { navigateTo(AppDestination.MY_ENQUIRIES) },
                        onBack = { navigateTo(AppDestination.HOME) }
                    )

                    AppDestination.MY_ENQUIRIES -> MyEnquiriesScreen(
                        enquiriesState = myEnquiriesState,
                        selectedPhotosState = selectedPhotosState,
                        onOpenEnquiry = viewModel::observeEnquiryPhotos,
                        onCloseEnquiry = viewModel::stopObservingPhotos,
                        onNewEnquiry = { navigateTo(AppDestination.ENQUIRY) },
                        onBack = { navigateTo(AppDestination.HOME) }
                    )

                    AppDestination.ADMIN -> {
                        if (isAdmin) {
                            AdminPanelScreen(
                                allEnquiriesState = allEnquiriesState,
                                selectedPhotosState = selectedPhotosState,
                                adminActionState = adminActionState,
                                onOpenEnquiry = viewModel::observeEnquiryPhotos,
                                onCloseEnquiry = viewModel::stopObservingPhotos,
                                onSaveReview = viewModel::saveAdminReview,
                                onDeleteEnquiry = viewModel::deleteEnquiry,
                                onClearAdminActionState = viewModel::clearAdminActionState,
                                onBack = { navigateTo(AppDestination.HOME) }
                            )
                        } else {
                            androidx.compose.runtime.LaunchedEffect(Unit) {
                                navigateTo(AppDestination.HOME)
                            }
                        }
                    }
                }
            }
        }

        if (useRail) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                    destinations.forEach { dest ->
                        val selected = currentDest == dest
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTo(dest) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = dest.label
                                )
                            },
                            label = { Text(dest.label) },
                            modifier = Modifier.testTag("nav_${dest.route}")
                        )
                    }
                }
                screenContent(Modifier.weight(1f))
            }
        } else {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        destinations.forEach { dest ->
                            val selected = currentDest == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            ) { innerPadding ->
                screenContent(Modifier.padding(innerPadding))
            }
        }
    }
}
