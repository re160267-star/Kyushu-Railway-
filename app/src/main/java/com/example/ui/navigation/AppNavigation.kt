package com.example.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.authStateFlow
import com.example.data.RailwayRepository
import com.example.data.local.KyushuDataImporter
import com.example.data.local.KyushuRailDatabase
import com.example.data.remote.UserProgressRepository
import com.example.ui.KyushuViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.concierge.ConciergeProfileTab
import com.example.ui.map.ExploreMapTab
import com.example.ui.quiz.QuizTab
import com.example.ui.scanner.ScannerDexTab
import com.example.ui.stamps.StampAlbumTab
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

private data class RailTab(
    val label: String,
    val icon: ImageVector,
    val tag: String
)

@Composable
fun AppNavigation() {
    val authUser by remember { Firebase.auth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    val user = authUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
        return
    }

    val uid = user.uid
    val context = LocalContext.current.applicationContext

    key(uid) {
        val viewModel: KyushuViewModel = viewModel(
            key = uid,
            factory = object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val db = KyushuRailDatabase.getInstance(context)
                    val importer = KyushuDataImporter(context, db.kyushuRailDao())
                    val railwayRepo = RailwayRepository(db.kyushuRailDao(), importer)
                    val progressRepo = UserProgressRepository(context)
                    return KyushuViewModel(
                        currentUserId = uid,
                        defaultDisplayName = user.displayName ?: "九州鐵道旅人",
                        railwayRepository = railwayRepo,
                        userProgressRepository = progressRepo
                    ) as T
                }
            }
        )

        KyushuRailScaffold(
            viewModel = viewModel,
            userEmail = user.email
        )
    }
}

@Composable
private fun KyushuRailScaffold(
    viewModel: KyushuViewModel,
    userEmail: String?
) {
    val tabs = remember {
        listOf(
            RailTab("探索地圖", Icons.Default.Explore, "nav_explore"),
            RailTab("尋站挑戰", Icons.Default.Quiz, "nav_quiz"),
            RailTab("車站集章", Icons.Default.EmojiEvents, "nav_stamps"),
            RailTab("辨識圖鑑", Icons.Default.CameraAlt, "nav_scanner"),
            RailTab("AI 車掌", Icons.Default.SmartToy, "nav_concierge")
        )
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }
    val feedback by viewModel.actionFeedback.collectAsStateWithLifecycle()
    val importErr by viewModel.importStatusMessage.collectAsStateWithLifecycle()

    LaunchedEffect(feedback) {
        val msg = feedback
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    LaunchedEffect(importErr) {
        val msg = importErr
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpandedWidth = maxWidth >= 700.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!isExpandedWidth) {
                    NavigationBar {
                        tabs.forEachIndexed { idx, tab ->
                            NavigationBarItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.tag)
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
                if (isExpandedWidth) {
                    NavigationRail {
                        tabs.forEachIndexed { idx, tab ->
                            NavigationRailItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (selectedTab) {
                        0 -> ExploreMapTab(viewModel = viewModel)
                        1 -> QuizTab(viewModel = viewModel)
                        2 -> StampAlbumTab(viewModel = viewModel)
                        3 -> ScannerDexTab(viewModel = viewModel)
                        else -> ConciergeProfileTab(viewModel = viewModel, userEmail = userEmail)
                    }
                }
            }
        }
    }
}
