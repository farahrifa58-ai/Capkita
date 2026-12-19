package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Approval
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Approval
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.auth.signOut
import com.example.data.CapKitaRepository
import com.example.data.LoyaltyCard
import com.example.data.RequestStatus
import com.example.data.StampProgram
import com.example.data.StampRequest
import com.example.data.UiState
import com.example.ui.components.ApprovedShareDialog
import com.example.ui.components.CardDetailSheet
import com.example.ui.components.ProgramEditorSheet
import com.example.ui.components.QrPosterDialog
import com.example.ui.screens.ApprovalsScreen
import com.example.ui.screens.CustomersScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ScanQrScreen
import com.example.ui.viewmodel.CapKitaEvent
import com.example.ui.viewmodel.CapKitaViewModel
import com.example.util.CustomStickerStore
import com.example.util.NotificationHelper
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay

const val ROUTE_HOME = "home"
const val ROUTE_SCAN = "scan"
const val ROUTE_APPROVALS = "approvals"
const val ROUTE_CUSTOMERS = "customers"

private data class NavDest(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private val Destinations = listOf(
    NavDest(ROUTE_HOME, "Beranda", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    NavDest(ROUTE_SCAN, "Catat Cap", Icons.Rounded.QrCodeScanner, Icons.Outlined.QrCodeScanner, "nav_scan"),
    NavDest(ROUTE_APPROVALS, "Persetujuan", Icons.Rounded.Approval, Icons.Outlined.Approval, "nav_approvals"),
    NavDest(ROUTE_CUSTOMERS, "Pelanggan", Icons.Rounded.Groups, Icons.Outlined.Groups, "nav_customers")
)

@Composable
fun CapKitaApp(
    user: FirebaseUser,
    isDarkTheme: Boolean = false,
    onToggleTheme: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: CapKitaViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                CapKitaViewModel(CapKitaRepository(db), user.uid)
            }
        }
    )

    val programsState by viewModel.programsState.collectAsStateWithLifecycle()
    val requestsState by viewModel.incomingRequestsState.collectAsStateWithLifecycle()
    val cardsState by viewModel.cardsState.collectAsStateWithLifecycle()
    val redemptionsState by viewModel.redemptionsState.collectAsStateWithLifecycle()
    val scannedProgram by viewModel.scannedProgram.collectAsStateWithLifecycle()
    val scanBusy by viewModel.scanBusy.collectAsStateWithLifecycle()
    val actionBusy by viewModel.actionBusy.collectAsStateWithLifecycle()
    val scanError by viewModel.scanError.collectAsStateWithLifecycle()
    val approvedPreview by viewModel.approvedCardPreview.collectAsStateWithLifecycle()

    val programs = (programsState as? UiState.Success)?.data.orEmpty()
    val pendingCount = (requestsState as? UiState.Success)?.data
        ?.count { it.parsedStatus == RequestStatus.PENDING } ?: 0

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_HOME
    val snackbarHostState = remember { SnackbarHostState() }

    var editingProgram by remember { mutableStateOf<StampProgram?>(null) }
    var showProgramEditor by remember { mutableStateOf(false) }
    var qrPosterProgram by remember { mutableStateOf<StampProgram?>(null) }
    var selectedCard by remember { mutableStateOf<LoyaltyCard?>(null) }
    var lastSubmitted by remember { mutableStateOf<Pair<String, String>?>(null) }
    var liveBannerRequest by remember { mutableStateOf<StampRequest?>(null) }

    // Request POST_NOTIFICATIONS cleanly on Android 13+
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Graceful regardless of choice */ }

    LaunchedEffect(Unit) {
        NotificationHelper.ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Collect one-shot UI & notification events
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is CapKitaEvent.Toast -> snackbarHostState.showSnackbar(event.message)
                is CapKitaEvent.StampSubmitted -> {
                    lastSubmitted = event.programTitle to event.customerName
                }
                is CapKitaEvent.StampApproved -> {
                    // Handled by approvedPreview dialog
                }
                is CapKitaEvent.NewPendingRequest -> {
                    liveBannerRequest = event.request
                    NotificationHelper.showIncomingStampRequestNotification(
                        context = context,
                        requestId = event.request.id,
                        customerName = event.request.customerName,
                        programTitle = event.request.programTitle
                    )
                }
            }
        }
    }

    // Auto-dismiss floating banner after 6 seconds
    LaunchedEffect(liveBannerRequest) {
        if (liveBannerRequest != null) {
            delay(6000L)
            liveBannerRequest = null
        }
    }

    fun navigateTab(route: String) {
        navController.navigate(route) {
            popUpTo(ROUTE_HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background,
            floatingActionButton = {
                if (currentRoute == ROUTE_HOME) {
                    FloatingActionButton(
                        onClick = {
                            editingProgram = null
                            showProgramEditor = true
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.testTag("fab_create_program")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Buat program stiker baru")
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        Destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTab(dest.route) },
                                icon = {
                                    if (dest.route == ROUTE_APPROVALS && pendingCount > 0) {
                                        BadgedBox(
                                            badge = {
                                                Badge(containerColor = MaterialTheme.colorScheme.primary) {
                                                    Text("$pendingCount")
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    }
                                },
                                label = { Text(dest.label, maxLines = 1) },
                                modifier = Modifier.testTag(dest.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.size(16.dp))
                        Destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTab(dest.route) },
                                icon = {
                                    if (dest.route == ROUTE_APPROVALS && pendingCount > 0) {
                                        BadgedBox(
                                            badge = {
                                                Badge(containerColor = MaterialTheme.colorScheme.primary) {
                                                    Text("$pendingCount")
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    }
                                },
                                label = { Text(dest.label) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_HOME,
                        modifier = Modifier.widthIn(max = 720.dp).fillMaxSize()
                    ) {
                        composable(ROUTE_HOME) {
                            HomeScreen(
                                displayName = user.displayName ?: user.email ?: "Penjual",
                                photoUrl = user.photoUrl?.toString(),
                                isDarkTheme = isDarkTheme,
                                onToggleTheme = onToggleTheme,
                                programsState = programsState,
                                requestsState = requestsState,
                                cardsState = cardsState,
                                onCreateProgram = {
                                    editingProgram = null
                                    showProgramEditor = true
                                },
                                onEditProgram = { prog ->
                                    editingProgram = prog
                                    showProgramEditor = true
                                },
                                onShowQr = { prog -> qrPosterProgram = prog },
                                onOpenScan = { navigateTab(ROUTE_SCAN) },
                                onOpenApprovals = { navigateTab(ROUTE_APPROVALS) },
                                onOpenCustomers = { navigateTab(ROUTE_CUSTOMERS) },
                                onSelectCard = { card -> selectedCard = card },
                                onSignOut = { signOut(credentialManager, scope) }
                            )
                        }

                        composable(ROUTE_SCAN) {
                            ScanQrScreen(
                                ownPrograms = programs,
                                preselectedProgram = scannedProgram,
                                isSubmitBusy = actionBusy,
                                onClearPreselected = viewModel::clearScannedProgram,
                                onCreateProgram = {
                                    editingProgram = null
                                    showProgramEditor = true
                                },
                                onShowQr = { prog -> qrPosterProgram = prog },
                                onIssueStamp = { prog, name, phone, onDone ->
                                    viewModel.issueStampFromWhatsApp(prog, name, phone, onDone)
                                }
                            )
                        }

                        composable(ROUTE_APPROVALS) {
                            ApprovalsScreen(
                                requestsState = requestsState,
                                isBusy = actionBusy,
                                onApprove = viewModel::approveRequest,
                                onReject = viewModel::rejectRequest
                            )
                        }

                        composable(ROUTE_CUSTOMERS) {
                            CustomersScreen(
                                cardsState = cardsState,
                                redemptionsState = redemptionsState,
                                onSelectCard = { card -> selectedCard = card }
                            )
                        }
                    }
                }
            }
        }

        // Live floating in-app notification banner for new stamp approval requests
        AnimatedVisibility(
            visible = liveBannerRequest != null,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .widthIn(max = 520.dp)
        ) {
            liveBannerRequest?.let { req ->
                Surface(
                    onClick = {
                        liveBannerRequest = null
                        navigateTab(ROUTE_APPROVALS)
                    },
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.inverseSurface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                    shadowElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        androidx.compose.foundation.layout.Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Permintaan Cap Baru!",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.inverseOnSurface
                            )
                            Text(
                                text = "${req.customerName} • ${req.programTitle}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.8f)
                            )
                        }
                        IconButton(onClick = { liveBannerRequest = null }) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Tutup notifikasi",
                                tint = MaterialTheme.colorScheme.inverseOnSurface
                            )
                        }
                    }
                }
            }
        }
    }

    // --- Modal Sheets & Dialogs ---

    if (showProgramEditor) {
        val currentEdit = editingProgram
        ProgramEditorSheet(
            existingProgram = currentEdit,
            isBusy = actionBusy,
            onDismiss = {
                if (currentEdit == null) CustomStickerStore.clearDraft(context)
                showProgramEditor = false
                editingProgram = null
            },
            onSave = { shop, title, reward, target, theme, style, icon, phone, active ->
                viewModel.saveProgram(
                    existingId = currentEdit?.id,
                    shopName = shop,
                    programTitle = title,
                    rewardText = reward,
                    targetStamps = target,
                    themeKey = theme,
                    cardStyle = style,
                    stampIconKey = icon,
                    shopPhone = phone,
                    active = active
                ) { code ->
                    if (code != null) {
                        if (currentEdit == null) {
                            CustomStickerStore.commitDraftToProgram(context, code)
                        }
                        showProgramEditor = false
                        editingProgram = null
                    }
                }
            },
            onDelete = if (currentEdit != null) {
                {
                    CustomStickerStore.deleteFor(context, currentEdit.id)
                    viewModel.deleteProgram(currentEdit)
                    showProgramEditor = false
                    editingProgram = null
                }
            } else null
        )
    }

    qrPosterProgram?.let { prog ->
        QrPosterDialog(
            program = prog,
            onDismiss = { qrPosterProgram = null },
            onEditPhone = {
                editingProgram = prog
                showProgramEditor = true
            },
            onOpenQuickStamp = {
                viewModel.selectProgramForRequest(prog)
                navigateTab(ROUTE_SCAN)
            }
        )
    }

    approvedPreview?.let { card ->
        ApprovedShareDialog(
            card = card,
            onDismiss = viewModel::dismissApprovedCardPreview
        )
    }

    selectedCard?.let { card ->
        CardDetailSheet(
            card = card,
            isBusy = actionBusy,
            onDismiss = { selectedCard = null },
            onAddManualStamp = {
                viewModel.addManualStamp(card) { updated -> selectedCard = updated }
            },
            onRemoveStamp = {
                viewModel.removeStamp(card) { updated -> selectedCard = updated }
            },
            onResetStamps = {
                viewModel.resetCardStamps(card) { updated -> selectedCard = updated }
            },
            onDeleteCard = {
                viewModel.deleteCustomerCard(card) { selectedCard = null }
            },
            onRedeemReward = {
                viewModel.redeemReward(card) { reset -> selectedCard = reset }
            }
        )
    }
}
