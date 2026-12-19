package com.boratreino.feature.progress

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument

/** This feature's only public entry point; everything else stays internal to the module. */
const val PROGRESS_ROUTE = "progress"

internal const val MACHINE_ID_ARG = "machineId"
internal const val MACHINE_PROGRESS_ROUTE = "progress/machine/{$MACHINE_ID_ARG}"

internal fun machineProgressRoute(machineId: Long): String = "progress/machine/$machineId"

/** The route of one exercise's progress, for other features to open through :app. */
fun progressMachineRoute(machineId: Long): String = machineProgressRoute(machineId)

/**
 * The Progress tab and the machine detail it opens. [navController] is only used for this feature's own screens;
 * [onOpenCalendar] lets :app switch to the Calendar tab, since features never depend on each other.
 */
fun NavGraphBuilder.progressGraph(navController: NavController, onOpenCalendar: () -> Unit) {
    composable(PROGRESS_ROUTE) {
        ProgressShell(
            onOpenMachine = { navController.navigate(machineProgressRoute(it)) },
            onOpenCalendar = onOpenCalendar,
        )
    }
    composable(
        route = MACHINE_PROGRESS_ROUTE,
        arguments = listOf(navArgument(MACHINE_ID_ARG) { type = NavType.LongType }),
    ) {
        MachineProgressScreen(onBack = { navController.popBackStack() })
    }
}
