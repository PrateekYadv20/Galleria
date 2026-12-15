package com.prateek.galleria.ui.search

import com.prateek.galleria.data.settings.GallerySettings
import com.prateek.galleria.ui.components.MediaOrderDialog
import com.prateek.galleria.ui.LocalAppContainer
import kotlin.math.roundToInt
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.prateek.galleria.data.MediaLists
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.data.model.MediaFilter
import com.prateek.galleria.data.model.MediaSource
import com.prateek.galleria.ui.appViewModel
import com.prateek.galleria.ui.components.ConvertGifDialog
import com.prateek.galleria.ui.components.DeleteConfirmDialog
import com.prateek.galleria.ui.components.EmptyState
import com.prateek.galleria.ui.components.GlassScaffold
import com.prateek.galleria.ui.components.GlassSegmentedBar
import com.prateek.galleria.ui.components.GlassSegmentedBarGap
import com.prateek.galleria.ui.components.GlassSegmentedBarHeight
import com.prateek.galleria.ui.components.GlassTopBar
import com.prateek.galleria.ui.components.GlassTopBarHeight
import com.prateek.galleria.ui.components.GridEntry
import com.prateek.galleria.ui.components.LoadingState
import com.prateek.galleria.ui.components.MediaGrid
import com.prateek.galleria.ui.components.MoveToFolderDialog
import com.prateek.galleria.ui.components.RenameSelectionDialog
import com.prateek.galleria.ui.components.plusBottom
import com.prateek.galleria.ui.components.rememberMediaActions
import com.prateek.galleria.ui.components.swipeBetweenTabs
import com.prateek.galleria.ui.components.systemBarsAndCutout
import com.prateek.galleria.ui.navigation.SearchRoute
import com.prateek.galleria.ui.selection.SelectionBarSwitcher
import com.prateek.galleria.ui.selection.SelectionMenu
import com.prateek.galleria.ui.selection.SelectionTopBar
import com.prateek.galleria.ui.selection.StandardSelectionActions
import com.prateek.galleria.ui.selection.rememberSelectionState
import com.prateek.galleria.ui.selection.selectionMenuItems
import com.prateek.galleria.ui.transition.LocalNavAnimatedVisibilityScope
import com.prateek.galleria.ui.transition.rememberRevealId
import com.prateek.galleria.util.step
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface SearchState {
    data object Idle : SearchState
    data object Loading : SearchState

    /** [source] is exactly the search that produced [media]; the viewer replays it. */
    data class Results(val source: MediaSource.Search, val media: List<Media>, val entries: List<GridEntry>) : SearchState
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class SearchViewModel(lists: MediaLists, private val handle: SavedStateHandle) : ViewModel() {
    private val route = handle.toRoute<SearchRoute>()

    /** Searching inside one album (or Favorites) only; null searches everything. */
    private val within: MediaSource? = route.within?.let(MediaSource::decode)

    /** What the field says it searches: "Search in Camera", or just "Search". */
    val hint: String = route.title?.let { "Search in $it" } ?: "Search"

    val query: StateFlow<String> = handle.getStateFlow(KEY_QUERY, "")
    val filter: StateFlow<MediaFilter> = handle.getStateFlow(KEY_FILTER, MediaFilter.ALL)

    fun setQuery(value: String) {
        handle[KEY_QUERY] = value
    }

    fun setFilter(value: MediaFilter) {
        handle[KEY_FILTER] = value
    }

    // Results come from the same MediaLists.observe(source) call the viewer makes,
    // so the grid and the viewer's swipe order can never disagree.
    val state: StateFlow<SearchState> = combine(query.debounce(120), filter) { q, f -> q.trim() to f }
        .distinctUntilChanged()
        .flatMapLatest { (q, f) ->
            if (q.isEmpty() && f == MediaFilter.ALL) {
                flowOf(SearchState.Idle)
            } else {
                val source = MediaSource.Search(q, f, within)
                // Grouped by folder when its Media Order says so (headers between folders).
                lists.observe(source).map { SearchState.Results(source, it.media, it.entries()) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchState.Loading)

    private companion object {
        const val KEY_QUERY = "q"
        const val KEY_FILTER = "f"
    }
}

@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onOpenMedia: (MediaSource, Media) -> Unit,
) {
    val vm = appViewModel { c, h -> SearchViewModel(c.mediaLists, h) }
    val query by vm.query.collectAsStateWithLifecycle()
    val filter by vm.filter.collectAsStateWithLifecycle()
    val state by vm.state.collectAsStateWithLifecycle()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val gridState = rememberLazyGridState()
    // The field focuses itself (and opens the keyboard) only when search is first opened, not
    // again when coming back from a photo or when a selection ends.
    var autoFocused by rememberSaveable { mutableStateOf(false) }
    val selection = rememberSelectionState()
    val actions = rememberMediaActions { confirmed -> if (confirmed) selection.clear() }
    val results = (state as? SearchState.Results)?.media.orEmpty()

    fun dismissKeyboard() {
        keyboard?.hide()
        focusManager.clearFocus()
    }
    LaunchedEffect(gridState.isScrollInProgress) {
        if (gridState.isScrollInProgress) keyboard?.hide()
    }
    LaunchedEffect(selection.isActive) {
        if (selection.isActive) dismissKeyboard()
    }

    // Opening, the search box grows out of the Search button at the top right to the whole bar
    // (and shrinks back into it on the way back), while the page itself fades in under it.
    val searchEntered = LocalNavAnimatedVisibilityScope.current?.transition?.animateFloat(
        transitionSpec = { spring(dampingRatio = 0.9f, stiffness = 380f) },
        label = "search-box",
    ) { if (it == EnterExitState.Visible) 1f else 0f }

    val selectedMedia = { results.filter { it.id in selection } }
    val settingsRepository = LocalAppContainer.current.settings
    val settings by settingsRepository.state.collectAsStateWithLifecycle()
    var orderOpen by rememberSaveable { mutableStateOf(false) }
    GlassScaffold(
        // Results and messages end above the keyboard instead of behind it.
        contentWindowInsets = WindowInsets.systemBarsAndCutout().union(WindowInsets.ime),
        topBar = {
            SelectionBarSwitcher(
                selecting = selection.isActive,
                selectionBar = {
                    SelectionTopBar(selection, total = results.size) {
                        StandardSelectionActions(selectedMedia, actions)
                    }
                },
            ) {
                SearchTopBar(
                    value = query,
                    hint = vm.hint,
                    onValueChange = vm::setQuery,
                    onSearch = { keyboard?.hide() },
                    onBack = onBack,
                    autoFocus = !autoFocused,
                    onAutoFocused = { autoFocused = true },
                    entered = { searchEntered?.value ?: 1f },
                    onOpenOrder = {
                        dismissKeyboard()
                        orderOpen = true
                    },
                )
            }
        },
        overlay = {
            // All / Photos / Videos / GIFs: the same floating bar as the Galleria page's, kept
            // above the keyboard while it is open.
            AnimatedVisibility(
                visible = !selection.isActive,
                enter = fadeIn(tween(200)) + slideInVertically(tween(250)) { it / 2 },
                exit = fadeOut(tween(150)) + slideOutVertically(tween(200)) { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(
                        WindowInsets.systemBarsAndCutout().union(WindowInsets.ime)
                            .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
                    )
                    .padding(start = 16.dp, end = 16.dp, bottom = GlassSegmentedBarGap),
            ) {
                GlassSegmentedBar(segments = FilterTabs, selected = filter, onSelect = vm::setFilter)
            }
            SelectionMenu(
                selection = selection,
                allIds = { results.mapTo(HashSet()) { it.id } },
                extra = { selectionMenuItems(selectedMedia, actions) },
            )
            DeleteConfirmDialog(actions)
            MoveToFolderDialog(actions)
            RenameSelectionDialog(actions)
            ConvertGifDialog(actions)
            // Search results' own order: any sort, grouped by folder or not at all.
            MediaOrderDialog(
                visible = orderOpen,
                view = settings.searchView,
                onApply = { chosen, _ -> settingsRepository.update { it.applySearchView(chosen) } },
                onDismiss = { orderOpen = false },
                groupings = GallerySettings.SEARCH_GROUPINGS,
            )
        },
    ) { scaffoldPadding ->
        // Room under the results for the All / Photos / Videos / GIFs bar.
        val padding = scaffoldPadding.plusBottom(GlassSegmentedBarHeight + GlassSegmentedBarGap * 2)
        // Swiping sideways across the page moves along All / Photos / Videos / GIFs.
        Box(
            Modifier
                .fillMaxSize()
                .swipeBetweenTabs(enabled = !selection.isActive) { step ->
                    FilterTabs.step(filter, step)?.let(vm::setFilter)
                },
        ) {
            when (val s = state) {
                SearchState.Loading -> LoadingState(padding)
                SearchState.Idle -> EmptyState(
                    padding,
                    "Search by name, type or date\ne.g. \"beach 2024\", \"videos\", \"march\", \"screenshots\"",
                )
                is SearchState.Results ->
                    if (s.entries.isEmpty()) {
                        EmptyState(padding, "No results")
                    } else {
                        val revealId = rememberRevealId(s.source)
                        MediaGrid(
                            revealId = revealId,
                            entries = s.entries,
                            contentPadding = padding,
                            state = gridState,
                            columns = settings.photoColumns,
                            onColumnsChange = { n -> settingsRepository.update { it.copy(photoColumns = n) } },
                            selection = selection,
                            onClick = { media ->
                                dismissKeyboard()
                                onOpenMedia(s.source, media)
                            },
                            header = {
                                Text(
                                    "${s.media.size} results",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            },
                        )
                    }
            }
        }
    }
}

/** The search page's tabs, in the order its bottom bar shows them. */
private val FilterTabs = listOf(
    MediaFilter.ALL to "All",
    MediaFilter.PHOTOS to "Photos",
    MediaFilter.VIDEOS to "Videos",
    MediaFilter.GIFS to "GIFs",
)

/**
 * The search box across the top bar, boxy like the rest of the app (the Settings search field's
 * corners and colour): back arrow, the field, and a clear button once something is typed; then
 * Media Order at the top right corner. [entered] 0 → 1 grows the box out of the Search button's
 * place (its right end, where the button was) to its full width as the page opens, and shrinks it
 * back as it closes.
 */
@Composable
private fun SearchTopBar(
    value: String,
    hint: String,
    onValueChange: (String) -> Unit,
    onSearch: () -> Unit,
    onBack: () -> Unit,
    autoFocus: Boolean,
    onAutoFocused: () -> Unit,
    entered: () -> Float,
    onOpenOrder: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        if (autoFocus) {
            focusRequester.requestFocus()
            onAutoFocused()
        }
    }
    val hintColor = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.systemBarsAndCutout().only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .height(GlassTopBarHeight)
            .padding(start = 12.dp, end = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .weight(1f)
                // As wide as the Search button at first, at its right end, then the whole way:
                // only the layout changes each frame, nothing recomposes.
                .layout { measurable, constraints ->
                    val full = constraints.maxWidth
                    val p = entered().coerceIn(0f, 1f)
                    val start = SearchButtonSize.roundToPx().coerceAtMost(full)
                    val width = (start + (full - start) * p).roundToInt()
                    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                    layout(full, placeable.height) { placeable.place(full - width, 0) }
                }
                .graphicsLayer { alpha = (entered() * 1.6f).coerceIn(0f, 1f) }
                .height(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    Text(hint, style = MaterialTheme.typography.bodyLarge, color = hintColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                )
            }
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Filled.Close, contentDescription = "Clear", tint = hintColor)
                }
            }
        }
        Spacer(Modifier.width(4.dp))
        IconButton(
            onClick = onOpenOrder,
            modifier = Modifier.graphicsLayer { alpha = entered().coerceIn(0f, 1f) },
        ) {
            Icon(Icons.AutoMirrored.Outlined.Sort, contentDescription = "Media Order")
        }
    }
}

/** The Search button the box grows out of (the top bar's icon buttons are this size). */
private val SearchButtonSize = 48.dp
