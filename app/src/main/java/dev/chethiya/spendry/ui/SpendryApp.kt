package dev.chethiya.spendry.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.chethiya.spendry.Model
import dev.chethiya.spendry.R
import dev.chethiya.spendry.Screen
import dev.chethiya.spendry.data.Entry
import kotlinx.coroutines.launch

val Smooth = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

@Composable
fun SpendryApp(model: Model) {
    val found by model.state.collectAsStateWithLifecycle()
    val state = found ?: return Box(Modifier.fillMaxSize().background(Color.Black))
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val snacks = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(model) { model.messages.collect { snacks.showSnackbar(it) } }
    // Leaving a page closes the keyboard at once. Only the search page opens with it.
    val keyboard = LocalSoftwareKeyboardController.current
    val top = model.screens.lastOrNull()
    LaunchedEffect(top, model.screens.size) { if (top != Screen.Search) keyboard?.hide() }
    BackHandler(model.screens.isNotEmpty()) { model.back() }
    BackHandler(model.screens.isEmpty() && tab != 0) { tab = 0 }

    val remove: (Entry) -> Unit = { entry ->
        model.remove(entry)
        model.back()
        scope.launch {
            snacks.currentSnackbarData?.dismiss()
            if (snacks.showSnackbar("Entry removed", "Undo", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) model.bringBack(entry)
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AnimatedContent(
            model.screens.lastOrNull() to model.screens.size, label = "page", contentKey = { (screen, depth) -> depth to screen?.let { it::class } },
            transitionSpec = {
                if (targetState.second > initialState.second) (slideInVertically(tween(320, easing = Smooth)) { it / 8 } + fadeIn(tween(200))) togetherWith fadeOut(tween(200))
                else fadeIn(tween(200)) togetherWith (slideOutVertically(tween(260, easing = Smooth)) { it / 8 } + fadeOut(tween(180)))
            },
        ) { (screen, _) ->
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                when (screen) {
                    null -> Column(Modifier.fillMaxSize().systemBarsPadding()) {
                        Box(Modifier.weight(1f)) {
                            when (tab) {
                                0 -> HomePage(state, model)
                                1 -> InsightsPage(state, model)
                                else -> BudgetsPage(state, model)
                            }
                            if (tab == 0) Box(
                                Modifier.align(Alignment.BottomEnd).padding(20.dp).size(68.dp).clip(CircleShape).background(Blue).clickable(role = Role.Button) { model.open(Screen.Edit(null)) }, Alignment.Center,
                            ) { Glyph(R.drawable.ic_ui_plus, "Add entry", 30.dp) }
                        }
                        Tabs(tab) { tab = it }
                    }
                    is Screen.Edit -> EditPage(state, screen.entry, onBack = model::back, onRemove = remove) { entry, every -> model.save(entry, every); model.back() }
                    Screen.Search -> SearchPage(state, model)
                    Screen.Settings -> SettingsPage(state, model)
                    Screen.Categories -> CategoriesPage(state, model)
                    is Screen.EditCategory -> EditCategoryPage(state, screen, model)
                }
            }
        }
        SnackbarHost(snacks, Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(bottom = if (model.screens.isEmpty()) 156.dp else 8.dp))
    }
}

@Composable
private fun Tabs(tab: Int, onTab: (Int) -> Unit) = Row(Modifier.fillMaxWidth().padding(12.dp, 6.dp), Arrangement.SpaceEvenly) {
    listOf(R.drawable.ic_ui_month to "Month", R.drawable.ic_ui_insights to "Insights", R.drawable.ic_ui_budget to "Budgets").forEachIndexed { i, (icon, name) ->
        val color = if (i == tab) Sky else Quiet
        Column(
            Modifier.weight(1f).clip(CircleShape).clickable { onTab(i) }.semantics(mergeDescendants = true) { selected = i == tab; role = Role.Tab }.padding(vertical = 7.dp), Arrangement.spacedBy(3.dp), Alignment.CenterHorizontally,
        ) {
            Glyph(icon, null, tint = color)
            Text(name, style = MaterialTheme.typography.labelMedium, color = color)
        }
    }
}

/** The frame of every page that lies over the main ones. */
@Composable
fun Page(title: String, onBack: () -> Unit, content: @Composable () -> Unit) = Column(Modifier.fillMaxSize().systemBarsPadding().navigationBarsPadding().imePadding()) {
    PageTop(title, onBack)
    content()
}
