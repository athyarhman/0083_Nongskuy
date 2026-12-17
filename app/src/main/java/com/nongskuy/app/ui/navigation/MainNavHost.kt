package com.nongskuy.app.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.nongskuy.app.data.model.User
import com.nongskuy.app.ui.screens.admin.AdminDashboardScreen
import com.nongskuy.app.ui.screens.admin.UserFormScreen
import com.nongskuy.app.ui.screens.admin.UserManagementScreen
import com.nongskuy.app.ui.screens.cafe.CafeDetailScreen
import com.nongskuy.app.ui.screens.cafe.CafeFormScreen
import com.nongskuy.app.ui.screens.cafe.CafeListScreen
import com.nongskuy.app.ui.screens.home.HomeScreen
import com.nongskuy.app.ui.screens.plan.PlanDetailScreen
import com.nongskuy.app.ui.screens.plan.PlanFormScreen
import com.nongskuy.app.ui.screens.plan.PlanListScreen
import com.nongskuy.app.ui.screens.profile.LocalFilesScreen
import com.nongskuy.app.ui.screens.profile.ProfileEditScreen
import com.nongskuy.app.ui.screens.profile.ProfileScreen
import com.nongskuy.app.ui.screens.review.MyReviewsScreen

/**
 * Navigasi utama untuk pengguna yang sudah login.
 *
 * Satu NavHost menangani seluruh halaman. Bottom navigation hanya tampil pada
 * halaman tingkat atas agar halaman detail/form memiliki ruang penuh.
 */
@Composable
fun MainNavHost(
    currentUser: User,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute in Routes.topLevelRoutes

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                NongskuyBottomBar(
                    navController = navController,
                    currentRoute = currentRoute,
                    isAdmin = currentUser.isAdmin,
                )
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.padding(innerPadding),
        ) {
            // ---------------- Beranda ----------------
            composable(Routes.HOME) {
                HomeScreen(
                    onCafeClick = { cafeId -> navController.navigate(Routes.cafeDetail(cafeId)) },
                    onPlanClick = { planId -> navController.navigate(Routes.planDetail(planId)) },
                    onSeeAllCafes = { navController.navigateToTab(Routes.CAFE_LIST) },
                    onSeeAllPlans = { navController.navigateToTab(Routes.PLAN_LIST) },
                    onCreatePlan = { navController.navigate(Routes.planForm()) },
                    onOpenAdmin = { navController.navigateToTab(Routes.ADMIN_DASHBOARD) },
                    onOpenMyReviews = { navController.navigate(Routes.MY_REVIEWS) },
                    onOpenLocalFiles = { navController.navigate(Routes.LOCAL_FILES) },
                )
            }

            // ---------------- Kafe ----------------
            composable(Routes.CAFE_LIST) {
                CafeListScreen(
                    onCafeClick = { cafeId -> navController.navigate(Routes.cafeDetail(cafeId)) },
                    onCreateCafe = { navController.navigate(Routes.cafeForm()) },
                    onEditCafe = { cafeId -> navController.navigate(Routes.cafeForm(cafeId)) },
                )
            }

            composable(
                route = Routes.CAFE_DETAIL,
                arguments = listOf(navArgument("cafeId") { type = NavType.LongType }),
            ) { entry ->
                val cafeId = entry.arguments?.getLong("cafeId") ?: 0L
                CafeDetailScreen(
                    cafeId = cafeId,
                    onBack = { navController.popBackStack() },
                    onEditCafe = { id -> navController.navigate(Routes.cafeForm(id)) },
                    onCreatePlanHere = { id ->
                        navController.navigate(Routes.planForm(cafeId = id))
                    },
                )
            }

            composable(
                route = Routes.CAFE_FORM,
                arguments = listOf(
                    navArgument("cafeId") { type = NavType.LongType; defaultValue = Routes.EMPTY_ID },
                ),
            ) { entry ->
                val cafeId = entry.arguments?.getLong("cafeId") ?: Routes.EMPTY_ID
                CafeFormScreen(
                    cafeId = cafeId,
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() },
                )
            }

            // ---------------- Rencana nongkrong ----------------
            composable(Routes.PLAN_LIST) {
                PlanListScreen(
                    onPlanClick = { planId -> navController.navigate(Routes.planDetail(planId)) },
                    onCreatePlan = { navController.navigate(Routes.planForm()) },
                )
            }

            composable(
                route = Routes.PLAN_DETAIL,
                arguments = listOf(navArgument("planId") { type = NavType.LongType }),
            ) { entry ->
                val planId = entry.arguments?.getLong("planId") ?: 0L
                PlanDetailScreen(
                    planId = planId,
                    onBack = { navController.popBackStack() },
                    onEditPlan = { id -> navController.navigate(Routes.planForm(planId = id)) },
                    onOpenCafe = { cafeId -> navController.navigate(Routes.cafeDetail(cafeId)) },
                    onDeleted = { navController.popBackStack() },
                )
            }

            composable(
                route = Routes.PLAN_FORM,
                arguments = listOf(
                    navArgument("planId") { type = NavType.LongType; defaultValue = Routes.EMPTY_ID },
                    navArgument("cafeId") { type = NavType.LongType; defaultValue = Routes.EMPTY_ID },
                ),
            ) { entry ->
                val planId = entry.arguments?.getLong("planId") ?: Routes.EMPTY_ID
                val preselectedCafeId = entry.arguments?.getLong("cafeId") ?: Routes.EMPTY_ID
                PlanFormScreen(
                    planId = planId,
                    preselectedCafeId = preselectedCafeId.takeIf { it > 0L },
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() },
                )
            }

            // ---------------- Ulasan & profil ----------------
            composable(Routes.MY_REVIEWS) {
                MyReviewsScreen(onBack = { navController.popBackStack() })
            }

            composable(Routes.PROFILE) {
                ProfileScreen(
                    onEditProfile = { navController.navigate(Routes.PROFILE_EDIT) },
                    onOpenMyReviews = { navController.navigate(Routes.MY_REVIEWS) },
                    onOpenLocalFiles = { navController.navigate(Routes.LOCAL_FILES) },
                    onOpenAdmin = { navController.navigateToTab(Routes.ADMIN_DASHBOARD) },
                )
            }

            composable(Routes.PROFILE_EDIT) {
                ProfileEditScreen(
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() },
                )
            }

            composable(Routes.LOCAL_FILES) {
                LocalFilesScreen(onBack = { navController.popBackStack() })
            }

            // ---------------- Admin ----------------
            composable(Routes.ADMIN_DASHBOARD) {
                AdminDashboardScreen(
                    onOpenUserManagement = { navController.navigate(Routes.ADMIN_USERS) },
                    onOpenCafeManagement = { navController.navigateToTab(Routes.CAFE_LIST) },
                )
            }

            composable(Routes.ADMIN_USERS) {
                UserManagementScreen(
                    onBack = { navController.popBackStack() },
                    onCreateUser = { navController.navigate(Routes.adminUserForm()) },
                    onEditUser = { userId -> navController.navigate(Routes.adminUserForm(userId)) },
                )
            }

            composable(
                route = Routes.ADMIN_USER_FORM,
                arguments = listOf(
                    navArgument("userId") { type = NavType.LongType; defaultValue = Routes.EMPTY_ID },
                ),
            ) { entry ->
                val userId = entry.arguments?.getLong("userId") ?: Routes.EMPTY_ID
                UserFormScreen(
                    userId = userId,
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() },
                )
            }
        }
    }
}

/** Berpindah tab tanpa menumpuk halaman di back stack. */
private fun NavHostController.navigateToTab(route: String) {
    navigate(route) {
        popUpTo(Routes.HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Item bottom navigation. */
private data class BottomNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
)

@Composable
private fun NongskuyBottomBar(
    navController: NavHostController,
    currentRoute: String?,
    isAdmin: Boolean,
) {
    val items = buildList {
        add(BottomNavItem(Routes.HOME, "Beranda", Icons.Default.Home))
        add(BottomNavItem(Routes.CAFE_LIST, "Kafe", Icons.Default.Place))
        add(BottomNavItem(Routes.PLAN_LIST, "Nongkrong", Icons.Default.List))
        add(BottomNavItem(Routes.PROFILE, "Profil", Icons.Default.Person))
        if (isAdmin) {
            add(BottomNavItem(Routes.ADMIN_DASHBOARD, "Admin", Icons.Default.Settings))
        }
    }

    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        items.forEach { item ->
            NavigationBarItem(
                selected = currentRoute == item.route,
                onClick = {
                    if (currentRoute != item.route) {
                        navController.navigate(item.route) {
                            popUpTo(Routes.HOME) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
                icon = { Icon(imageVector = item.icon, contentDescription = item.label) },
                label = { Text(item.label) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                ),
            )
        }
    }
}
