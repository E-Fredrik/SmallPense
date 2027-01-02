package com.cukupsampaigajian.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.cukupsampaigajian.CukupSampaiGajianApp
import com.cukupsampaigajian.R
import com.cukupsampaigajian.ui.screens.home.HomeScreen
import com.cukupsampaigajian.ui.screens.onboarding.OnboardingScreen
import com.cukupsampaigajian.ui.screens.plan.PlanScreen
import com.cukupsampaigajian.ui.screens.savings.SavingsScreen
import com.cukupsampaigajian.ui.screens.signin.SignInScreen
import com.cukupsampaigajian.ui.screens.transactions.TransactionsScreen

const val SIGN_IN_ROUTE = "signin"
const val ONBOARDING_ROUTE = "onboarding"

enum class Tab(val route: String, @StringRes val label: Int, val icon: ImageVector) {
    Home("home", R.string.tab_home, Icons.Filled.Home),
    Transactions("transactions", R.string.tab_transactions, Icons.AutoMirrored.Filled.List),
    Plan("plan", R.string.tab_plan, Icons.Filled.DateRange),
    Savings("savings", R.string.tab_savings, Icons.Filled.Favorite)
}

@Composable
fun AppNavigation() {
    val app = LocalContext.current.applicationContext as CukupSampaiGajianApp
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val destination = backStack?.destination

    Scaffold(
        bottomBar = {
            if (destination?.route != SIGN_IN_ROUTE && destination?.route != ONBOARDING_ROUTE) {
                NavigationBar {
                    Tab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = destination?.hierarchy?.any { it.route == tab.route } == true,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(stringResource(tab.label)) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        val modifier = Modifier.padding(padding)
        val start = remember { if (app.authProfileRepository.isOnboardingComplete.value) Tab.Home.route else SIGN_IN_ROUTE }
        NavHost(navController, startDestination = start) {
            composable(SIGN_IN_ROUTE) {
                SignInScreen(
                    repository = app.authProfileRepository,
                    onSignedIn = {
                        val next = if (app.authProfileRepository.isOnboardingComplete.value) Tab.Home.route else ONBOARDING_ROUTE
                        navController.navigate(next) { popUpTo(SIGN_IN_ROUTE) { inclusive = true } }
                    },
                    modifier = modifier
                )
            }
            composable(ONBOARDING_ROUTE) {
                OnboardingScreen(
                    auth = app.authProfileRepository,
                    categories = app.categoryRepository,
                    onDone = {
                        navController.navigate(Tab.Home.route) { popUpTo(ONBOARDING_ROUTE) { inclusive = true } }
                    },
                    modifier = modifier
                )
            }
            composable(Tab.Home.route) { HomeScreen(modifier) }
            composable(Tab.Transactions.route) {
                TransactionsScreen(app.transactionRepository, app.authProfileRepository, app.categoryRepository, modifier)
            }
            composable(Tab.Plan.route) { PlanScreen(modifier) }
            composable(Tab.Savings.route) { SavingsScreen(modifier) }
        }
    }
}
