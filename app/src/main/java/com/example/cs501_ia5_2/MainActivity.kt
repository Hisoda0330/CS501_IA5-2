package com.example.cs501_ia5_2
// File: MainActivity.kt
// Jetpack Compose app demonstrating BottomNavigation with three screens:
// Notes, Tasks, Calendar. Uses sealed routes, stateful ViewModels, and
// navigation options: popUpTo(startDestination), launchSingleTop, restoreState.
// Includes simple animated transitions driven by a "from" nav argument.

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Note
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.*
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                App()
            }
        }
    }
}

// -------- Navigation setup --------
sealed class Dest(val route: String, val label: String, val icon: ImageVector) {
    data object Notes : Dest("notes?from={from}", "Notes", Icons.Filled.Note)
    data object Tasks : Dest("tasks?from={from}", "Tasks", Icons.Filled.Check)
    data object Calendar : Dest("calendar?from={from}", "Calendar", Icons.Filled.CalendarToday)

    companion object {
        val bottomItems = listOf(Notes, Tasks, Calendar)
        fun baseRouteOf(route: String?): String = when {
            route == null -> ""
            route.startsWith("notes") -> "notes"
            route.startsWith("tasks") -> "tasks"
            route.startsWith("calendar") -> "calendar"
            else -> route
        }
    }
}

@Composable
fun App() {
    val nav = rememberNavController()
    val backStackEntry by nav.currentBackStackEntryAsState()
    val currentRouteBase = Dest.baseRouteOf(backStackEntry?.destination?.route)

    Scaffold(
        bottomBar = {
            NavigationBar {
                Dest.Companion.bottomItems.forEach { dest ->
                val selected = currentRouteBase == dest.route.substringBefore("?")
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            val from = currentRouteBase
                            val target = dest.route.substringBefore("?") + "?from=$from"
                            nav.navigate(target) {
                                // keep a single instance per bottom tab and restore prior state
                                popUpTo(nav.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(dest.icon, contentDescription = dest.label) },
                        label = { Text(dest.label) }
                    )
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = "notes?from={from}",
            modifier = Modifier.padding(padding)
        ) {
            composable(
                route = Dest.Notes.route,
                arguments = listOf(navArgument("from") { defaultValue = "" })
            ) { entry ->
                val from = entry.arguments?.getString("from") ?: ""
                ScreenAnimatedContainer(from = from, to = "notes") {
                    NotesScreen()
                }
            }

            composable(
                route = Dest.Tasks.route,
                arguments = listOf(navArgument("from") { defaultValue = "" })
            ) { entry ->
                val from = entry.arguments?.getString("from") ?: ""
                ScreenAnimatedContainer(from = from, to = "tasks") {
                    TasksScreen()
                }
            }

            composable(
                route = Dest.Calendar.route,
                arguments = listOf(navArgument("from") { defaultValue = "" })
            ) { entry ->
                val from = entry.arguments?.getString("from") ?: ""
                ScreenAnimatedContainer(from = from, to = "calendar") {
                    CalendarScreen()
                }
            }
        }
    }
}

// -------- Simple cross-fade/slide animation driven by nav args --------
@OptIn(ExperimentalAnimationApi::class)
@Composable
fun ScreenAnimatedContainer(from: String, to: String, content: @Composable () -> Unit) {
    val dir = remember(from, to) { directionFor(from, to) }

    AnimatedContent(
        targetState = to,
        transitionSpec = {
            val slideIn = when (dir) {
                SlideDir.Left -> slideInHorizontally(
                    initialOffsetX = { it }, // slide from right to left
                    animationSpec = tween(durationMillis = 220)
                )
                SlideDir.Right -> slideInHorizontally(
                    initialOffsetX = { -it }, // slide from left to right
                    animationSpec = tween(durationMillis = 220)
                )
                SlideDir.Fade -> fadeIn(animationSpec = tween(durationMillis = 180))
            }

            val slideOut = when (dir) {
                SlideDir.Left -> slideOutHorizontally(
                    targetOffsetX = { -it },
                    animationSpec = tween(durationMillis = 220)
                )
                SlideDir.Right -> slideOutHorizontally(
                    targetOffsetX = { it },
                    animationSpec = tween(durationMillis = 220)
                )
                SlideDir.Fade -> fadeOut(animationSpec = tween(durationMillis = 180))
            }

            slideIn togetherWith slideOut
        },
        label = "screenAnim"
    ) {
        content()
    }
}

enum class SlideDir { Left, Right, Fade }

fun directionFor(from: String, to: String): SlideDir = when {
    from.isBlank() || from == to -> SlideDir.Fade
    from == "notes" && to == "tasks" -> SlideDir.Left
    from == "tasks" && to == "calendar" -> SlideDir.Left
    from == "notes" && to == "calendar" -> SlideDir.Left
    // reverse
    from == "tasks" && to == "notes" -> SlideDir.Right
    from == "calendar" && to == "tasks" -> SlideDir.Right
    from == "calendar" && to == "notes" -> SlideDir.Right
    else -> SlideDir.Fade
}

// -------- ViewModels and Screens --------
class NotesViewModel : ViewModel() {
    var text by mutableStateOf(TextFieldValue(""))
        private set
    private var _notes = mutableStateListOf<String>()
    val notes: List<String> get() = _notes

    fun onTextChange(v: TextFieldValue) { text = v }
    fun addNote() {
        val t = text.text.trim()
        if (t.isNotEmpty()) {
            _notes.add(0, t)
            text = TextFieldValue("")
        }
    }
}

@Composable
fun NotesScreen(vm: NotesViewModel = viewModel()) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Notes", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = vm.text,
            onValueChange = vm::onTextChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Type a note and press Add") }
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = vm::addNote) { Text("Add") }
        }
        Spacer(Modifier.height(16.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(vm.notes) { n ->
                ElevatedCard(Modifier.fillMaxWidth()) {
                    Text(n, Modifier.padding(16.dp))
                }
            }
        }
    }
}

// --- Tasks ---
data class TaskItem(val id: Int, val text: String, val done: Boolean)

class TasksViewModel : ViewModel() {
    private var nextId = 0
    var text by mutableStateOf(TextFieldValue(""))
        private set
    private val _tasks = mutableStateListOf<TaskItem>()
    val tasks: List<TaskItem> get() = _tasks

    fun onTextChange(v: TextFieldValue) { text = v }
    fun addTask() {
        val t = text.text.trim()
        if (t.isNotEmpty()) {
            _tasks.add(TaskItem(nextId++, t, false))
            text = TextFieldValue("")
        }
    }
    fun toggle(id: Int) {
        val idx = _tasks.indexOfFirst { it.id == id }
        if (idx >= 0) {
            val item = _tasks[idx]
            _tasks[idx] = item.copy(done = !item.done)
        }
    }
}

@Composable
fun TasksScreen(vm: TasksViewModel = viewModel()) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Tasks", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = vm.text,
            onValueChange = vm::onTextChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("New task…") }
        )
        Spacer(Modifier.height(8.dp))
        Button(onClick = vm::addTask) { Text("Add Task") }
        Spacer(Modifier.height(16.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(vm.tasks, key = { it.id }) { item ->
                ListItem(
                    headlineContent = { Text(item.text) },
                    leadingContent = {
                        Checkbox(checked = item.done, onCheckedChange = { vm.toggle(item.id) })
                    }
                )
                Divider()
            }
        }
    }
}

// --- Calendar (static placeholder) ---
class CalendarViewModel : ViewModel() {
    // placeholder
}

@Composable
fun CalendarScreen(vm: CalendarViewModel = viewModel()) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Calendar", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))
        Text("Static placeholder calendar view. Add real calendar later.")
    }
}

/*
I use AI to assist with code structure and syntax guidance during development and grammar fix of writeup. Specifically,
AI helped draft the initial MainActivity.kt file, including the BottomNavigation, NavHost, and AnimatedContent setup.
I manually revised the navigation logic, fixed dependency mismatches, and corrected function parameter usage
(such as initialOffsetX and targetOffsetX in animations).
The main misunderstanding occurred around Compose Navigation imports and sealed route handling.
The AI initially referenced androidx.navigation.compose functions without clarifying that the navigation-compose
dependency must be added. It also produced a minor error using Dest.companion instead of Dest.Companion. Both issues were identified
and fixed manually.
*/
