package com.boratreino.feature.calendar

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import java.time.LocalDate

/** This feature's only public entry point; everything else stays internal to the module. */
const val CALENDAR_ROUTE = "calendar"

internal const val SESSION_ID_ARG = "sessionId"
internal const val SESSION_ROUTE = "calendar/session/{$SESSION_ID_ARG}"

internal fun sessionRoute(sessionId: Long): String = "calendar/session/$sessionId"

/** The route of one session's editor, for other features to open through :app. */
fun calendarSessionRoute(sessionId: Long): String = sessionRoute(sessionId)

/** The editor for a session that does not exist yet: it is created with its first set, so only the date is known. */
internal const val DATE_ARG = "date"
internal const val NEW_SESSION_ROUTE = "calendar/session/new/{$DATE_ARG}"

internal fun newSessionRoute(date: LocalDate): String = "calendar/session/new/$date"

/**
 * The Calendar tab and the session editor it opens. [navController] is only used for this feature's own screens;
 * [onOpenMachine] lets :app open an exercise's progress, since features never depend on each other.
 */
fun NavGraphBuilder.calendarGraph(navController: NavController, onOpenMachine: (machineId: Long) -> Unit = {}) {
    composable(CALENDAR_ROUTE) {
        CalendarScreen(
            onOpenSession = { navController.navigate(sessionRoute(it)) },
            onNewSession = { navController.navigate(newSessionRoute(it)) },
            onOpenMachine = onOpenMachine,
        )
    }
    composable(
        route = NEW_SESSION_ROUTE,
        arguments = listOf(navArgument(DATE_ARG) { type = NavType.StringType }),
    ) {
        SessionEditorScreen(onBack = { navController.popBackStack() })
    }
    composable(
        route = SESSION_ROUTE,
        arguments = listOf(navArgument(SESSION_ID_ARG) { type = NavType.LongType }),
    ) {
        SessionEditorScreen(onBack = { navController.popBackStack() })
    }
}
