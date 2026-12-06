package app.yeomyeong.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.navArgument
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import app.yeomyeong.alarm.Scheduler
import app.yeomyeong.data.Store
import app.yeomyeong.lock.LockController

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        Scheduler.rescheduleAll(this)
        if (Store.lock.value.active) LockController.resume(this)
        setContent { YeomyeongTheme { App() } }
    }
}

/** 화면으로 돌아올 때마다 권한 상태를 다시 읽는다. */
@Composable
fun rememberPerms(): Perms {
    val context = LocalContext.current
    var perms by remember { mutableStateOf(Perms.read(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { perms = Perms.read(context) }
    return perms
}

object Routes {
    const val HOME = "home"
    const val SETUP = "setup"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val TARGET_NEW = "newtarget?replace={replace}"
    const val TARGET = "target/{id}"
    const val ALARM = "alarm/{id}"
    fun targetNew(replace: String? = null) = if (replace == null) "newtarget" else "newtarget?replace=$replace"
    fun target(id: String) = "target/$id"
    fun alarm(id: String?) = "alarm/${id ?: "new"}"
}

@Composable
private fun App() {
    val nav = rememberNavController()
    val start = if (Store.setupSeen && Perms.read(LocalContext.current).lockReady) Routes.HOME else Routes.SETUP
    Box(Modifier.fillMaxSize().background(Palette.Night)) {
        NavHost(navController = nav, startDestination = start) {
            composable(Routes.SETUP) {
                SetupScreen(onDone = {
                    Store.setupSeen = true
                    if (!nav.popBackStack(Routes.HOME, inclusive = false)) {
                        nav.navigate(Routes.HOME) { popUpTo(Routes.SETUP) { inclusive = true } }
                    }
                })
            }
            composable(Routes.HOME) { HomeScreen(nav) }
            composable(Routes.HISTORY) { HistoryScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.SETTINGS) { SettingsScreen(nav) }
            composable(
                Routes.TARGET_NEW,
                arguments = listOf(navArgument("replace") { type = NavType.StringType; nullable = true; defaultValue = null }),
            ) { entry ->
                TargetNewScreen(
                    replaceId = entry.arguments?.getString("replace"),
                    onBack = { nav.popBackStack() },
                    onSaved = { nav.popBackStack() },
                )
            }
            composable(Routes.TARGET) { entry ->
                TargetDetailScreen(entry.arguments?.getString("id") ?: "", nav)
            }
            composable(Routes.ALARM) { entry ->
                val id = entry.arguments?.getString("id")
                AlarmEditScreen(if (id == "new") null else id, nav)
            }
        }
    }
}
