package com.example.ui.navigation

import android.net.Uri
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.repository.TicketRepository
import com.example.domain.company.AesoltecInfo
import com.example.ui.screens.dashboard.DashboardScreen
import com.example.ui.screens.dashboard.DashboardViewModel
import com.example.ui.screens.detail.LotDetailScreen
import com.example.ui.screens.detail.LotDetailViewModel
import com.example.ui.screens.folder.WifiFolderScreen
import com.example.ui.screens.folder.WifiFolderViewModel
import com.example.ui.screens.history.HistoryScreen
import com.example.ui.screens.history.HistoryViewModel
import com.example.ui.screens.home.HomeScreen
import com.example.ui.screens.home.HomeViewModel
import com.example.ui.screens.importer.ImportScreen
import com.example.ui.screens.importer.ImportViewModel
import com.example.ui.screens.more.AboutScreen
import com.example.ui.screens.more.ContactScreen
import com.example.ui.screens.more.HelpScreen
import com.example.ui.screens.more.LegalDocScreen
import com.example.ui.screens.more.MoreMenuScreen
import com.example.ui.screens.more.ServicesScreen
import com.example.ui.screens.search.SearchScreen
import com.example.ui.screens.search.SearchViewModel
import com.example.ui.screens.settings.SettingsScreen
import com.example.ui.screens.settings.SettingsViewModel
import com.example.ui.screens.trash.TrashScreen
import com.example.ui.screens.trash.TrashViewModel
import kotlinx.coroutines.launch

object Routes {
    const val HOME = "home"
    const val HISTORY = "history"
    const val SEARCH = "search"
    const val DASHBOARD = "dashboard"
    const val MORE = "more"
    const val SETTINGS = "settings"
    const val TRASH = "trash"
    const val ABOUT = "about"
    const val SERVICES = "services"
    const val CONTACT = "contact"
    const val HELP = "help"
    const val CONTRACT = "contract"
    const val CHARTER = "charter"
    const val WIFI_FOLDER = "wifi_folder/{wifiId}"
    const val LOT_DETAIL = "lot_detail/{lotId}"
    const val IMPORT = "import?wifiName={wifiName}"

    fun wifiFolder(wifiId: Long) = "wifi_folder/$wifiId"
    fun lotDetail(lotId: Long) = "lot_detail/$lotId"
    fun importForWifi(wifiName: String?): String {
        return if (wifiName.isNullOrBlank()) "import"
        else "import?wifiName=${Uri.encode(wifiName)}"
    }
}

private data class TopLevelDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val topLevelDestinations = listOf(
    TopLevelDestination(
        route = Routes.HOME,
        label = "Accueil",
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_home",
    ),
    TopLevelDestination(
        route = Routes.HISTORY,
        label = "Historique",
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_history",
    ),
    TopLevelDestination(
        route = Routes.SEARCH,
        label = "Recherche",
        selectedIcon = Icons.Filled.Search,
        unselectedIcon = Icons.Outlined.Search,
        testTag = "nav_search",
    ),
    TopLevelDestination(
        route = Routes.DASHBOARD,
        label = "Stats",
        selectedIcon = Icons.Filled.BarChart,
        unselectedIcon = Icons.Outlined.BarChart,
        testTag = "nav_dashboard",
    ),
    TopLevelDestination(
        route = Routes.MORE,
        label = "Plus",
        selectedIcon = Icons.Filled.MoreHoriz,
        unselectedIcon = Icons.Outlined.MoreHoriz,
        testTag = "nav_more",
    ),
)

@Composable
fun TicketNavHost(
    repository: TicketRepository,
    showLicenseReviewBanner: Boolean = false,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val scope = rememberCoroutineScope()
    val trashCount by repository.totalTrashCount.collectAsStateWithLifecycle(initialValue = 0)
    val isTopLevel = topLevelDestinations.any { dest ->
        currentDestination?.hierarchy?.any { it.route == dest.route } == true
    }

    val navigateTopLevel: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail && isTopLevel) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
                ) {
                    topLevelDestinations.forEach { dest ->
                        val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTopLevel(dest.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = dest.label,
                                )
                            },
                            label = { Text(dest.label) },
                            modifier = Modifier.testTag(dest.testTag),
                        )
                    }
                }
            }

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!useRail && isTopLevel) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            windowInsets = WindowInsets.navigationBars,
                        ) {
                            topLevelDestinations.forEach { dest ->
                                val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label,
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag(dest.testTag),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    composable(Routes.HOME) {
                        val vm: HomeViewModel = viewModel(factory = HomeViewModel.factory(repository))
                        HomeScreen(
                            viewModel = vm,
                            onOpenWifi = { wifiId -> navController.navigate(Routes.wifiFolder(wifiId)) },
                            onNewLot = { wifiName -> navController.navigate(Routes.importForWifi(wifiName)) },
                            onOpenTrash = { navController.navigate(Routes.TRASH) },
                        )
                    }

                    composable(Routes.HISTORY) {
                        val vm: HistoryViewModel = viewModel(factory = HistoryViewModel.factory(repository))
                        HistoryScreen(
                            viewModel = vm,
                            onOpenLot = { lotId -> navController.navigate(Routes.lotDetail(lotId)) },
                        )
                    }

                    composable(Routes.SEARCH) {
                        val vm: SearchViewModel = viewModel(factory = SearchViewModel.factory(repository))
                        SearchScreen(
                            viewModel = vm,
                            onOpenLot = { lotId -> navController.navigate(Routes.lotDetail(lotId)) },
                        )
                    }

                    composable(Routes.DASHBOARD) {
                        val vm: DashboardViewModel = viewModel(factory = DashboardViewModel.factory(repository))
                        DashboardScreen(
                            viewModel = vm,
                            onOpenWifi = { wifiId -> navController.navigate(Routes.wifiFolder(wifiId)) },
                            onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                        )
                    }

                    composable(Routes.MORE) {
                        MoreMenuScreen(
                            trashCount = trashCount,
                            showLicenseReviewBanner = showLicenseReviewBanner,
                            onAcceptLicense = { scope.launch { repository.setLicenseAccepted(true) } },
                            onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                            onOpenTrash = { navController.navigate(Routes.TRASH) },
                            onOpenAbout = { navController.navigate(Routes.ABOUT) },
                            onOpenServices = { navController.navigate(Routes.SERVICES) },
                            onOpenContact = { navController.navigate(Routes.CONTACT) },
                            onOpenHelp = { navController.navigate(Routes.HELP) },
                            onOpenContract = { navController.navigate(Routes.CONTRACT) },
                            onOpenCharter = { navController.navigate(Routes.CHARTER) },
                        )
                    }

                    composable(Routes.SETTINGS) {
                        val vm: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(repository))
                        SettingsScreen(
                            viewModel = vm,
                            onOpenTrash = { navController.navigate(Routes.TRASH) },
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable(Routes.ABOUT) {
                        AboutScreen(
                            onBack = { navController.popBackStack() },
                            onOpenContact = { navController.navigate(Routes.CONTACT) },
                            onOpenServices = { navController.navigate(Routes.SERVICES) },
                        )
                    }

                    composable(Routes.SERVICES) {
                        ServicesScreen(onBack = { navController.popBackStack() })
                    }

                    composable(Routes.CONTACT) {
                        ContactScreen(onBack = { navController.popBackStack() })
                    }

                    composable(Routes.HELP) {
                        HelpScreen(onBack = { navController.popBackStack() })
                    }

                    composable(Routes.CONTRACT) {
                        LegalDocScreen(
                            title = "Contrat de licence",
                            sections = AesoltecInfo.contractSections,
                            onBack = { navController.popBackStack() },
                            showAcceptButton = showLicenseReviewBanner,
                            onAccept = {
                                scope.launch { repository.setLicenseAccepted(true) }
                                navController.popBackStack()
                            },
                        )
                    }

                    composable(Routes.CHARTER) {
                        LegalDocScreen(
                            title = "Charte & confidentialité",
                            sections = AesoltecInfo.charterSections,
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable(Routes.TRASH) {
                        val vm: TrashViewModel = viewModel(factory = TrashViewModel.factory(repository))
                        TrashScreen(
                            viewModel = vm,
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable(
                        route = Routes.WIFI_FOLDER,
                        arguments = listOf(navArgument("wifiId") { type = NavType.LongType }),
                    ) { entry ->
                        val wifiId = entry.arguments?.getLong("wifiId") ?: return@composable
                        val vm: WifiFolderViewModel = viewModel(
                            factory = WifiFolderViewModel.factory(wifiId, repository)
                        )
                        WifiFolderScreen(
                            viewModel = vm,
                            onBack = { navController.popBackStack() },
                            onOpenLot = { lotId -> navController.navigate(Routes.lotDetail(lotId)) },
                            onNewLotForWifi = { wifiName -> navController.navigate(Routes.importForWifi(wifiName)) },
                        )
                    }

                    composable(
                        route = Routes.LOT_DETAIL,
                        arguments = listOf(navArgument("lotId") { type = NavType.LongType }),
                    ) { entry ->
                        val lotId = entry.arguments?.getLong("lotId") ?: return@composable
                        val vm: LotDetailViewModel = viewModel(
                            factory = LotDetailViewModel.factory(lotId, repository)
                        )
                        LotDetailScreen(
                            viewModel = vm,
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable(
                        route = Routes.IMPORT,
                        arguments = listOf(
                            navArgument("wifiName") {
                                type = NavType.StringType
                                nullable = true
                                defaultValue = null
                            }
                        ),
                    ) { entry ->
                        val wifiName = entry.arguments?.getString("wifiName")?.let { Uri.decode(it) }
                        val vm: ImportViewModel = viewModel(
                            factory = ImportViewModel.factory(wifiName, repository)
                        )
                        ImportScreen(
                            viewModel = vm,
                            onBack = { navController.popBackStack() },
                            onLotCreated = { lotId ->
                                navController.navigate(Routes.lotDetail(lotId)) {
                                    popUpTo(Routes.HOME) { saveState = false }
                                }
                            },
                            onGoHome = {
                                navController.popBackStack(Routes.HOME, inclusive = false)
                            },
                        )
                    }
                }
            }
        }
    }
}
