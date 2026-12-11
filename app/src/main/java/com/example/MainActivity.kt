package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.compose.AsyncImage
import com.example.auth.signOutUser
import com.example.data.firebase.EarningsRepository
import com.example.ui.AuthScreen
import com.example.ui.EarningsHistoryScreen
import com.example.ui.EarningsInputScreen
import com.example.ui.EarningsViewModel
import com.example.ui.theme.CatatOjolTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class MainTab {
    INPUT,
    HISTORY
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CatatOjolTheme {
                CatatOjolApp()
            }
        }
    }
}

@Composable
fun CatatOjolApp() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
            }
        )
    } else {
        key(user.uid) {
            AuthenticatedMainShell(user = user)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedMainShell(user: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: EarningsViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                EarningsViewModel(
                    repository = EarningsRepository(db),
                    currentUserId = user.uid
                )
            }
        }
    )

    val earningsState by viewModel.earningsState.collectAsStateWithLifecycle()
    val formState by viewModel.formState.collectAsStateWithLifecycle()
    val todaySummary by viewModel.todaySummary.collectAsStateWithLifecycle()
    val filteredHistory by viewModel.filteredHistory.collectAsStateWithLifecycle()
    val filteredSummary by viewModel.filteredSummary.collectAsStateWithLifecycle()
    val filterState by viewModel.filterState.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableStateOf(MainTab.INPUT) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(formState.snackbarMessage) {
        val message = formState.snackbarMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearSnackbar()
        }
    }

    BackHandler(enabled = selectedTab != MainTab.INPUT) {
        selectedTab = MainTab.INPUT
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text("Keluar Akun?") },
            text = { Text("Anda perlu masuk kembali dengan Google untuk melihat atau mencatat pendapatan.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutDialog = false
                        signOutUser(
                            credentialManager = credentialManager,
                            scope = scope
                        )
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(stringResource(R.string.sign_out))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val photoUrl = user.photoUrl
                            if (photoUrl != null) {
                                AsyncImage(
                                    model = photoUrl,
                                    contentDescription = "Foto profil pengguna",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                )
                            } else {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                ) {
                                    Text(
                                        text = (user.displayName?.firstOrNull() ?: 'D').uppercaseChar().toString(),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = user.displayName ?: user.email ?: "Driver Ojol",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showSignOutDialog = true },
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = stringResource(R.string.sign_out)
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar {
                        NavigationBarItem(
                            selected = selectedTab == MainTab.INPUT,
                            onClick = { selectedTab = MainTab.INPUT },
                            icon = {
                                Icon(
                                    imageVector = if (selectedTab == MainTab.INPUT) {
                                        Icons.Rounded.EditNote
                                    } else {
                                        Icons.Outlined.EditNote
                                    },
                                    contentDescription = null
                                )
                            },
                            label = { Text(stringResource(R.string.nav_record)) },
                            modifier = Modifier.testTag("nav_tab_record")
                        )
                        NavigationBarItem(
                            selected = selectedTab == MainTab.HISTORY,
                            onClick = { selectedTab = MainTab.HISTORY },
                            icon = {
                                Icon(
                                    imageVector = if (selectedTab == MainTab.HISTORY) {
                                        Icons.Rounded.History
                                    } else {
                                        Icons.Outlined.History
                                    },
                                    contentDescription = null
                                )
                            },
                            label = { Text(stringResource(R.string.nav_history)) },
                            modifier = Modifier.testTag("nav_tab_history")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        Spacer(Modifier.size(12.dp))
                        NavigationRailItem(
                            selected = selectedTab == MainTab.INPUT,
                            onClick = { selectedTab = MainTab.INPUT },
                            icon = {
                                Icon(
                                    imageVector = if (selectedTab == MainTab.INPUT) {
                                        Icons.Rounded.EditNote
                                    } else {
                                        Icons.Outlined.EditNote
                                    },
                                    contentDescription = null
                                )
                            },
                            label = { Text(stringResource(R.string.nav_record)) },
                            modifier = Modifier.testTag("nav_tab_record")
                        )
                        NavigationRailItem(
                            selected = selectedTab == MainTab.HISTORY,
                            onClick = { selectedTab = MainTab.HISTORY },
                            icon = {
                                Icon(
                                    imageVector = if (selectedTab == MainTab.HISTORY) {
                                        Icons.Rounded.History
                                    } else {
                                        Icons.Outlined.History
                                    },
                                    contentDescription = null
                                )
                            },
                            label = { Text(stringResource(R.string.nav_history)) },
                            modifier = Modifier.testTag("nav_tab_history")
                        )
                    }
                }

                Crossfade(
                    targetState = selectedTab,
                    label = "tab_crossfade",
                    modifier = Modifier.weight(1f)
                ) { tab ->
                    when (tab) {
                        MainTab.INPUT -> {
                            EarningsInputScreen(
                                formState = formState,
                                todaySummary = todaySummary,
                                onSelectPlatform = viewModel::selectPlatform,
                                onAmountChange = viewModel::updateAmountInput,
                                onQuickAddAmount = viewModel::addQuickAmount,
                                onBonusChange = viewModel::updateBonusInput,
                                onExpenseChange = viewModel::updateExpenseInput,
                                onIncrementOrder = viewModel::incrementOrderCount,
                                onDecrementOrder = viewModel::decrementOrderCount,
                                onDateChange = viewModel::updateDateMillis,
                                onNoteChange = viewModel::updateNoteInput,
                                onCancelEdit = viewModel::cancelEditing,
                                onSubmit = {
                                    viewModel.submitForm(
                                        onSaved = { selectedTab = MainTab.HISTORY }
                                    )
                                },
                                onNavigateToHistory = { selectedTab = MainTab.HISTORY }
                            )
                        }

                        MainTab.HISTORY -> {
                            EarningsHistoryScreen(
                                earningsState = earningsState,
                                filteredHistory = filteredHistory,
                                filteredSummary = filteredSummary,
                                filterState = filterState,
                                onSelectPeriod = viewModel::setPeriodFilter,
                                onSelectPlatform = viewModel::setFilterPlatform,
                                onEditRecord = { record ->
                                    viewModel.startEditing(record)
                                    selectedTab = MainTab.INPUT
                                },
                                onDeleteRecord = viewModel::deleteRecord,
                                onNavigateToInput = { selectedTab = MainTab.INPUT }
                            )
                        }
                    }
                }
            }
        }
    }
}
