package com.footballiq.kids.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.footballiq.kids.FootballIQApp
import com.footballiq.kids.ui.academy.AcademyScreen
import com.footballiq.kids.ui.assessment.AssessmentScreen
import com.footballiq.kids.ui.exercise.ExerciseDetailScreen
import com.footballiq.kids.ui.home.HomeScreen
import com.footballiq.kids.ui.lesson.LessonDetailScreen
import com.footballiq.kids.ui.onboarding.OnboardingScreen
import com.footballiq.kids.ui.parent.ParentScreen
import com.footballiq.kids.ui.progress.ProgressScreen
import com.footballiq.kids.ui.session.SessionScreen
import com.footballiq.kids.ui.settings.SettingsScreen
import com.footballiq.kids.ui.skill.SkillDetailScreen

object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val ACADEMY = "academy"
    const val SKILL = "skill/{skillId}"
    const val LESSON = "lesson/{lessonId}"
    const val EXERCISE = "exercise/{exerciseId}"
    const val SESSION = "session"
    const val ASSESSMENT = "assessment/{assessmentId}"
    const val PROGRESS = "progress"
    const val PARENT = "parent"
    const val SETTINGS = "settings"

    fun skill(id: String) = "skill/$id"
    fun lesson(id: String) = "lesson/$id"
    fun exercise(id: String) = "exercise/$id"
    fun assessment(id: String) = "assessment/$id"
}

@Composable
fun FootballIQNavGraph() {
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as FootballIQApp
    val navController: NavHostController = rememberNavController()
    val container = app.container
    val startDestination = remember { if (app.container.profileRepository.hasProfileBlocking()) Routes.HOME else Routes.ONBOARDING }

    NavHost(navController = navController, startDestination = startDestination) {
        composable(Routes.ONBOARDING) {
            OnboardingScreen(
                container = container,
                onFinish = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.ONBOARDING) { inclusive = true }
                    }
                },
            )
        }
        composable(Routes.HOME) {
            HomeScreen(
                container = container,
                onStartSession = { navController.navigate(Routes.SESSION) },
                onOpenAcademy = { navController.navigate(Routes.ACADEMY) },
                onOpenExercise = { navController.navigate(Routes.exercise(it)) },
                onOpenLesson = { navController.navigate(Routes.lesson(it)) },
                onOpenProgress = { navController.navigate(Routes.PROGRESS) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
            )
        }
        composable(Routes.ACADEMY) {
            AcademyScreen(
                container = container,
                onBack = { navController.popBackStack() },
                onOpenSkill = { navController.navigate(Routes.skill(it)) },
            )
        }
        composable(
            Routes.SKILL,
            arguments = listOf(navArgument("skillId") { type = NavType.StringType }),
        ) { entry ->
            val skillId = entry.arguments?.getString("skillId") ?: return@composable
            SkillDetailScreen(
                container = container,
                skillId = skillId,
                onBack = { navController.popBackStack() },
                onOpenLesson = { navController.navigate(Routes.lesson(it)) },
                onOpenAssessment = { navController.navigate(Routes.assessment(it)) },
            )
        }
        composable(
            Routes.LESSON,
            arguments = listOf(navArgument("lessonId") { type = NavType.StringType }),
        ) { entry ->
            val lessonId = entry.arguments?.getString("lessonId") ?: return@composable
            LessonDetailScreen(
                container = container,
                lessonId = lessonId,
                onBack = { navController.popBackStack() },
                onOpenExercise = { navController.navigate(Routes.exercise(it)) },
            )
        }
        composable(
            Routes.EXERCISE,
            arguments = listOf(navArgument("exerciseId") { type = NavType.StringType }),
        ) { entry ->
            val exerciseId = entry.arguments?.getString("exerciseId") ?: return@composable
            ExerciseDetailScreen(
                container = container,
                exerciseId = exerciseId,
                onBack = { navController.popBackStack() },
                onStartSession = { navController.navigate(Routes.SESSION) },
            )
        }
        composable(Routes.SESSION) {
            SessionScreen(
                container = container,
                onFinished = { navController.navigate(Routes.HOME) { popUpTo(Routes.HOME) { inclusive = false } } },
                onOpenExercise = { navController.navigate(Routes.exercise(it)) },
            )
        }
        composable(
            Routes.ASSESSMENT,
            arguments = listOf(navArgument("assessmentId") { type = NavType.StringType }),
        ) { entry ->
            val assessmentId = entry.arguments?.getString("assessmentId") ?: return@composable
            AssessmentScreen(
                container = container,
                assessmentId = assessmentId,
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
            )
        }
        composable(Routes.PROGRESS) {
            ProgressScreen(
                container = container,
                onBack = { navController.popBackStack() },
                onOpenParent = { navController.navigate(Routes.PARENT) },
            )
        }
        composable(Routes.PARENT) {
            ParentScreen(
                container = container,
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                container = container,
                onBack = { navController.popBackStack() },
                onProfileDeleted = {
                    navController.navigate(Routes.ONBOARDING) { popUpTo(0) { inclusive = true } }
                },
            )
        }
    }
}
