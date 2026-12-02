package com.example.schedule.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import com.example.schedule.R
import com.example.schedule.core.utils.TextUtils
import com.example.schedule.features.staff.data.StaffMember
import com.example.schedule.features.staff.data.StaffRepository
import com.example.schedule.data.models.GroupData
import com.example.schedule.data.models.Schedule
import com.example.schedule.data.network.*
import com.example.schedule.data.preferences.PreferencesManager
import com.example.schedule.features.alarms.ui.AlarmsScreen
import com.example.schedule.features.schedule.ui.HomeScreen
import com.example.schedule.features.schedule.ui.components.SearchSuggestion
import com.example.schedule.features.schedule.ui.components.SearchSuggestionsCard
import com.example.schedule.features.schedule.utils.ScheduleUtils
import com.example.schedule.features.settings.ui.SettingsScreen
import com.example.schedule.features.widget.ui.ScheduleWidget
import com.example.schedule.ui.navigation.Screen
import com.example.schedule.ui.theme.MaterialYouTheme
import com.example.schedule.BuildConfig
import com.example.schedule.features.update.data.AppUpdateInfo
import com.example.schedule.features.update.data.UpdateManager
import com.example.schedule.features.update.ui.UpdateBottomSheet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        setContent {
            MaterialYouTheme {
                ScheduleApp()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun ScheduleApp() {
    val context = LocalContext.current
    val preferencesManager = remember { PreferencesManager(context) }
    
    var groupInput by remember { mutableStateOf("88") }
    var loadedGroup by remember { mutableStateOf<String?>(null) }
    var schedule by remember { mutableStateOf<Schedule?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    
    val scope = rememberCoroutineScope()
    val fetcher = remember { ScheduleFetcher() }
    val parser = remember { ScheduleParser() }
    
    val selectedSubgroup by preferencesManager.selectedSubgroup.collectAsState(initial = 0)
    val quickSwitchOnlyTwo by preferencesManager.quickSwitchOnlyTwoSubgroups.collectAsState(initial = false)
    val showOtherSubgroupInDetails by preferencesManager.showOtherSubgroupInDetails.collectAsState(initial = false)
    
    val filteredSchedule = remember(schedule, selectedSubgroup) {
        schedule?.let { s ->
            ScheduleUtils.filterScheduleBySubgroup(s, selectedSubgroup)
        }
    }

    val updateManager = remember { UpdateManager(context) }
    var autoUpdateInfo by remember { mutableStateOf<AppUpdateInfo?>(null) }

    val staffRepository = remember { StaffRepository(preferencesManager) }
    var staffList by remember { mutableStateOf<List<StaffMember>>(emptyList()) }

    LaunchedEffect(Unit) {
        val cached = staffRepository.getCachedOnly()
        if (cached.isNotEmpty()) {
            staffList = cached
        }
        val fresh = staffRepository.getStaff()
        if (fresh.isNotEmpty()) {
            staffList = fresh
        }
    }

    LaunchedEffect(Unit) {
        try {
            val lastCheck = preferencesManager.lastUpdateCheckTime.first()
            val dismissedVersion = preferencesManager.dismissedUpdateVersion.first()
            val currentTime = System.currentTimeMillis()
            // Проверяем раз в 12 часов при запуске
            if (currentTime - lastCheck > 12 * 60 * 60 * 1000L) {
                val result = updateManager.checkForUpdate(BuildConfig.VERSION_NAME)
                preferencesManager.setLastUpdateCheckTime(currentTime)
                result.getOrNull()?.let { updateInfo ->
                    if (updateInfo.versionName != dismissedVersion) {
                        autoUpdateInfo = updateInfo
                    }
                }
            }
        } catch (e: Exception) {
            // Тихо игнорируем фоновую ошибку проверки обновлений
        }
    }

    LaunchedEffect(selectedSubgroup) {
        if (schedule == null) return@LaunchedEffect
        // Debounce and offload widget refresh to IO so subgroup transition animations stay smooth
        kotlinx.coroutines.delay(350)
        withContext(Dispatchers.IO) {
            try {
                val manager = androidx.glance.appwidget.GlanceAppWidgetManager(context)
                val ids = manager.getGlanceIds(ScheduleWidget::class.java)
                ids.forEach { glanceId ->
                    androidx.glance.appwidget.state.updateAppWidgetState(context, glanceId) { prefs ->
                        prefs.remove(androidx.datastore.preferences.core.stringPreferencesKey("cached_data"))
                    }
                    ScheduleWidget().update(context, glanceId)
                }
            } catch (e: Exception) {
                // Ignore widget update errors in UI
            }
        }
    }
    
    val loadSchedule: (String?) -> Unit = { overrideInput ->
        scope.launch {
            val rawInput = (overrideInput ?: groupInput).trim()
            if (rawInput.isBlank()) return@launch
            
            val isTeacher = (!rawInput.any { it.isDigit() } || rawInput.contains(".")) && !rawInput.matches(Regex("""\d+.*"""))
            val targetInput = if (isTeacher) rawInput else GroupData.normalizeQuery(rawInput)
            
            isLoading = true
            errorMessage = null
            
            try {
                val html = withContext(Dispatchers.IO) {
                    if (isTeacher) fetcher.fetchTeacherScheduleHtml(targetInput)
                    else fetcher.fetchScheduleHtml(targetInput)
                }
                val parsedSchedule = withContext(Dispatchers.Default) {
                    if (isTeacher) parser.parseTeacherSchedule(html, targetInput)
                    else parser.parse(html, targetInput)
                }
                schedule = parsedSchedule
                loadedGroup = targetInput
                if (!isTeacher) {
                    groupInput = targetInput
                }
                preferencesManager.saveLastGroup(targetInput)
                preferencesManager.saveSchedule(parsedSchedule)
            } catch (e: Exception) {
                errorMessage = when (e) {
                    is NoInternetException, is GroupNotFoundException, 
                    is TeacherNotFoundException, is ServerErrorException -> e.message
                    else -> "Ошибка: ${e.message}"
                }
            } finally {
                isLoading = false
            }
        }
    }
    
    LaunchedEffect(Unit) {
        preferencesManager.lastSchedule.first()?.let { cachedSchedule ->
            schedule = cachedSchedule
            loadedGroup = cachedSchedule.group
            groupInput = cachedSchedule.group
        }
        
        preferencesManager.lastGroup.first()?.let { savedGroup ->
            if (savedGroup.isNotBlank()) loadSchedule(savedGroup)
        }
    }
    
    val screens = remember { listOf(Screen.Home, Screen.Alarms, Screen.Settings) }
    val pagerState = rememberPagerState(pageCount = { screens.size })
    val selectedIndex = pagerState.currentPage
    val isHome = selectedIndex == 0

    val focusManager = LocalFocusManager.current
    val haptic = LocalHapticFeedback.current
    var isSearchFocused by remember { mutableStateOf(false) }
    val isImeVisible = WindowInsets.isImeVisible

    var showSubgroupSwitcher by remember { mutableStateOf(false) }
    var subgroupSwitcherKey by remember { mutableIntStateOf(0) }
    LaunchedEffect(subgroupSwitcherKey) {
        if (subgroupSwitcherKey > 0) {
            kotlinx.coroutines.delay(2200)
            showSubgroupSwitcher = false
        }
    }

    LaunchedEffect(isImeVisible) {
        if (!isImeVisible) {
            focusManager.clearFocus()
        }
    }

    LaunchedEffect(selectedIndex) {
        if (selectedIndex != 0) {
            focusManager.clearFocus()
        }
    }

    BackHandler(enabled = pagerState.currentPage != 0) {
        scope.launch {
            pagerState.animateScrollToPage(0)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { paddingValues ->
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !(isHome && (isSearchFocused || isImeVisible)),
                beyondBoundsPageCount = 2,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) { page ->
                when (screens[page]) {
                    Screen.Home -> {
                        HomeScreen(
                            groupInput = groupInput,
                            onGroupInputChange = { groupInput = it },
                            schedule = filteredSchedule,
                            fullSchedule = schedule,
                            selectedSubgroup = selectedSubgroup,
                            showOtherSubgroupInDetails = showOtherSubgroupInDetails,
                            errorMessage = errorMessage,
                            isLoading = isLoading,
                            loadSchedule = { loadSchedule(it) },
                            loadedGroup = loadedGroup,
                            staffList = staffList
                        )
                    }
                    Screen.Alarms -> AlarmsScreen()
                    Screen.Settings -> SettingsScreen()
                }
            }
        }

        val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
        val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val dockBottomPadding = maxOf(navBarBottom + 8.dp, imeBottom + 12.dp)

        // Gradient overlay for dock legibility without harsh cutoff
        AnimatedVisibility(
            visible = !isImeVisible,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(150)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                MaterialTheme.colorScheme.background.copy(alpha = 0.6f),
                                MaterialTheme.colorScheme.background.copy(alpha = 0.95f)
                            )
                        )
                    )
            )
        }

        // Smart Transforming Bottom Dock Bar
        val suggestions = remember(groupInput, staffList) {
            val query = groupInput.trim()
            if (query.isEmpty()) return@remember emptyList<SearchSuggestion>()
            
            val result = mutableListOf<SearchSuggestion>()
            
            val matchedGroups = GroupData.findGroups(query)
            matchedGroups.take(5).forEach { group ->
                result.add(SearchSuggestion.Group(group))
            }
            
            if (query.any { !it.isDigit() } || result.size < 3) {
                val matchedTeachers = staffList.filter { member ->
                    member.fullName.contains(query, ignoreCase = true) ||
                    member.position.contains(query, ignoreCase = true)
                }.take(5 - result.size)
                
                matchedTeachers.forEach { teacher ->
                    result.add(
                        SearchSuggestion.Teacher(
                            fullName = teacher.fullName,
                            shortName = TextUtils.toShortName(teacher.fullName),
                            position = teacher.position
                        )
                    )
                }
            }
            
            result.take(5)
        }
        
        var showSuggestions by remember { mutableStateOf(false) }
        LaunchedEffect(suggestions, isSearchFocused) {
            showSuggestions = isSearchFocused && suggestions.isNotEmpty()
        }

        val itemWidth = 50.dp
        val itemHeight = 44.dp
        val itemSpacing = 6.dp

        BoxWithConstraints(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = dockBottomPadding),
            contentAlignment = Alignment.Center
        ) {
            val maxDockWidth = maxWidth - 32.dp
            val compactDockWidth = (itemWidth * screens.size) + (itemSpacing * (screens.size - 1)) + 16.dp

            val dockWidth by animateDpAsState(
                targetValue = if (isHome) maxDockWidth else compactDockWidth,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "dock_width_spring"
            )

            val pillOffset by animateDpAsState(
                targetValue = (itemWidth + itemSpacing) * selectedIndex,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                ),
                label = "dock_pill_slide"
            )

            // Interactive segmented subgroup quick switcher pill
            AnimatedVisibility(
                visible = isHome && showSubgroupSwitcher && !(isSearchFocused && showSuggestions && suggestions.isNotEmpty()),
                enter = fadeIn(tween(180)) +
                    scaleIn(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        initialScale = 0.9f
                    ) +
                    slideInVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) { it / 2 },
                exit = fadeOut(tween(140)) +
                    scaleOut(tween(140), targetScale = 0.92f) +
                    slideOutVertically(tween(140)) { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 68.dp)
            ) {
                SubgroupQuickSwitcherPill(
                    selectedSubgroup = selectedSubgroup,
                    onlyTwoSubgroups = quickSwitchOnlyTwo,
                    onSelectSubgroup = { subgroup ->
                        if (subgroup != selectedSubgroup) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            scope.launch {
                                preferencesManager.setSelectedSubgroup(subgroup)
                            }
                        }
                        subgroupSwitcherKey++
                    }
                )
            }

            // Floating Suggestions Card
            AnimatedVisibility(
                visible = isHome && isSearchFocused && showSuggestions && suggestions.isNotEmpty(),
                enter = fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 3 },
                exit = fadeOut(tween(120)) + slideOutVertically(tween(120)) { it / 3 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 68.dp)
            ) {
                SearchSuggestionsCard(
                    suggestions = suggestions,
                    onGroupSelected = { group ->
                        groupInput = group.number
                        showSuggestions = false
                        focusManager.clearFocus()
                        loadSchedule(group.number)
                    },
                    onTeacherSelected = { teacher ->
                        groupInput = teacher.shortName
                        showSuggestions = false
                        focusManager.clearFocus()
                        loadSchedule(teacher.shortName)
                    },
                    modifier = Modifier.widthIn(max = maxDockWidth)
                )
            }

            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .width(dockWidth)
                    .height(58.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.98f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                tonalElevation = 2.dp,
                shadowElevation = 8.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    // Animated sliding background pill for screens other than Home
                    AnimatedVisibility(
                        visible = !isHome,
                        enter = fadeIn(tween(150)),
                        exit = fadeOut(tween(150))
                    ) {
                        Box(
                            modifier = Modifier
                                .offset(x = pillOffset)
                                .size(width = itemWidth, height = itemHeight)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondaryContainer)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left section: Search bar on Home, Home icon on other screens
                        Box(
                            modifier = Modifier
                                .height(itemHeight)
                                .then(
                                    if (isHome) Modifier.weight(1f)
                                    else Modifier.width(itemWidth)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            AnimatedContent(
                                targetState = isHome,
                                transitionSpec = {
                                    if (targetState) {
                                        (fadeIn(tween(220, delayMillis = 60)) + scaleIn(tween(220, delayMillis = 60), initialScale = 0.9f))
                                            .togetherWith(fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.9f))
                                    } else {
                                        (fadeIn(tween(180, delayMillis = 60)) + scaleIn(tween(180, delayMillis = 60), initialScale = 0.9f))
                                            .togetherWith(fadeOut(tween(100)) + scaleOut(tween(100), targetScale = 0.9f))
                                    }
                                },
                                label = "home_search_transition"
                            ) { onHome ->
                                if (onHome) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                            .border(
                                                1.dp,
                                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                                                CircleShape
                                            )
                                            .padding(start = 16.dp, end = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(modifier = Modifier.weight(1f)) {
                                            BasicTextField(
                                                value = groupInput,
                                                onValueChange = { groupInput = it },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .onFocusChanged { isSearchFocused = it.isFocused },
                                                enabled = !isLoading,
                                                singleLine = true,
                                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                                keyboardActions = KeyboardActions(
                                                    onSearch = {
                                                        focusManager.clearFocus()
                                                        loadSchedule(null)
                                                    }
                                                ),
                                                decorationBox = { innerTextField ->
                                                    if (groupInput.isEmpty()) {
                                                        Text(
                                                            "Группа или преподаватель",
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                                            maxLines = 1
                                                        )
                                                    }
                                                    innerTextField()
                                                }
                                            )
                                        }

                                        if (groupInput.isNotEmpty() && isSearchFocused) {
                                            IconButton(
                                                onClick = { groupInput = "" },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Clear,
                                                    contentDescription = "Очистить",
                                                    modifier = Modifier.size(16.dp),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }

                                        val isSearch = groupInput != loadedGroup
                                        val btnInteractionSource = remember { MutableInteractionSource() }
                                        val isBtnPressed by btnInteractionSource.collectIsPressedAsState()
                                        val btnScale by animateFloatAsState(
                                            targetValue = if (isBtnPressed) 0.86f else 1.0f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            ),
                                            label = "btn_scale"
                                        )

                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.secondaryContainer)
                                                .combinedClickable(
                                                    interactionSource = btnInteractionSource,
                                                    indication = null,
                                                    enabled = !isLoading,
                                                    onClick = {
                                                        if (groupInput.isNotBlank()) {
                                                            focusManager.clearFocus()
                                                            loadSchedule(null)
                                                        }
                                                    },
                                                    onLongClick = {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        val nextSubgroup = if (quickSwitchOnlyTwo) {
                                                            if (selectedSubgroup == 1) 2 else 1
                                                        } else {
                                                            when (selectedSubgroup) {
                                                                1 -> 2
                                                                2 -> 0
                                                                else -> 1
                                                            }
                                                        }
                                                        scope.launch {
                                                            preferencesManager.setSelectedSubgroup(nextSubgroup)
                                                        }
                                                        showSubgroupSwitcher = true
                                                        subgroupSwitcherKey++
                                                    }
                                                )
                                                .graphicsLayer {
                                                    scaleX = btnScale
                                                    scaleY = btnScale
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            val actionIconState = when {
                                                isLoading -> "loading"
                                                isSearch -> "search"
                                                else -> "refresh"
                                            }
                                            AnimatedContent(
                                                targetState = actionIconState,
                                                transitionSpec = {
                                                    (fadeIn(tween(180)) + scaleIn(
                                                        animationSpec = spring(
                                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                                            stiffness = Spring.StiffnessMedium
                                                        ),
                                                        initialScale = 0.65f
                                                    )).togetherWith(
                                                        fadeOut(tween(110)) + scaleOut(tween(110), targetScale = 0.65f)
                                                    )
                                                },
                                                label = "dock_action_icon"
                                            ) { iconState ->
                                                when (iconState) {
                                                    "loading" -> {
                                                        CircularProgressIndicator(
                                                            modifier = Modifier.size(18.dp),
                                                            strokeWidth = 2.dp,
                                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                                        )
                                                    }
                                                    "search" -> {
                                                        Icon(
                                                            painter = painterResource(R.drawable.ic_nav_search),
                                                            contentDescription = "Поиск",
                                                            modifier = Modifier.size(18.dp),
                                                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                                                        )
                                                    }
                                                    else -> {
                                                        Icon(
                                                            painter = painterResource(R.drawable.ic_nav_refresh),
                                                            contentDescription = "Обновить",
                                                            modifier = Modifier.size(18.dp),
                                                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    val homeScreen = Screen.Home
                                    val interactionSource = remember { MutableInteractionSource() }
                                    val isPressed by interactionSource.collectIsPressedAsState()
                                    val iconScale by animateFloatAsState(
                                        targetValue = if (isPressed) 0.82f else 1.0f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMedium
                                        ),
                                        label = "home_icon_scale"
                                    )

                                    Box(
                                        modifier = Modifier
                                            .size(width = itemWidth, height = itemHeight)
                                            .clip(CircleShape)
                                            .clickable(
                                                interactionSource = interactionSource,
                                                indication = null,
                                                onClick = {
                                                    scope.launch {
                                                        pagerState.animateScrollToPage(0)
                                                    }
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(homeScreen.iconRes),
                                            contentDescription = homeScreen.title,
                                            modifier = Modifier
                                                .size(24.dp)
                                                .graphicsLayer {
                                                    scaleX = iconScale
                                                    scaleY = iconScale
                                                },
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                                        )
                                    }
                                }
                            }
                        }

                        // Right section: Alarms, Settings (hides when search is active to give full width to input)
                        val remainingScreens = remember { listOf(Screen.Alarms, Screen.Settings) }
                        val isSearchActive = isHome && (isSearchFocused || isImeVisible)

                        AnimatedVisibility(
                            visible = !isSearchActive,
                            enter = fadeIn(tween(180, delayMillis = 60)) + expandHorizontally(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                ),
                                expandFrom = Alignment.End
                            ),
                            exit = fadeOut(tween(120)) + shrinkHorizontally(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMedium
                                ),
                                shrinkTowards = Alignment.End
                            )
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                remainingScreens.forEachIndexed { relIndex, screen ->
                                    val absIndex = relIndex + 1
                                    val isSelected = absIndex == selectedIndex
                                    val interactionSource = remember { MutableInteractionSource() }
                                    val isPressed by interactionSource.collectIsPressedAsState()

                                    val iconScale by animateFloatAsState(
                                        targetValue = if (isPressed) 0.82f else if (isSelected) 1.05f else 1.0f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMedium
                                        ),
                                        label = "nav_icon_scale_$absIndex"
                                    )

                                    val iconColor by animateColorAsState(
                                        targetValue = if (isSelected) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                                        },
                                        animationSpec = tween(durationMillis = 180),
                                        label = "nav_icon_tint_$absIndex"
                                    )

                                    Spacer(Modifier.width(itemSpacing))

                                    Box(
                                        modifier = Modifier
                                            .size(width = itemWidth, height = itemHeight)
                                            .clip(CircleShape)
                                            .clickable(
                                                interactionSource = interactionSource,
                                                indication = null,
                                                onClick = {
                                                    if (!isSelected) {
                                                        scope.launch {
                                                            pagerState.animateScrollToPage(absIndex)
                                                        }
                                                    }
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(screen.iconRes),
                                            contentDescription = screen.title,
                                            modifier = Modifier
                                                .size(24.dp)
                                                .graphicsLayer {
                                                    scaleX = iconScale
                                                    scaleY = iconScale
                                                },
                                            tint = iconColor
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        autoUpdateInfo?.let { updateInfo ->
            UpdateBottomSheet(
                updateInfo = updateInfo,
                currentVersionName = BuildConfig.VERSION_NAME,
                onDismiss = {
                    scope.launch {
                        preferencesManager.setDismissedUpdateVersion(updateInfo.versionName)
                    }
                    autoUpdateInfo = null
                }
            )
        }
    }
}

@Composable
private fun SubgroupQuickSwitcherPill(
    selectedSubgroup: Int,
    onlyTwoSubgroups: Boolean,
    onSelectSubgroup: (Int) -> Unit
) {
    val options = remember(onlyTwoSubgroups) {
        if (onlyTwoSubgroups) {
            listOf(1 to "1 подгр.", 2 to "2 подгр.")
        } else {
            listOf(1 to "1", 2 to "2", 0 to "Все")
        }
    }

    val segmentWidth = if (onlyTwoSubgroups) 84.dp else 60.dp
    val segmentHeight = 34.dp
    val selectedIdx = options.indexOfFirst { it.first == selectedSubgroup }.coerceAtLeast(0)

    val indicatorOffset by animateDpAsState(
        targetValue = segmentWidth * selectedIdx,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "subgroup_pill_offset"
    )

    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.98f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        tonalElevation = 4.dp,
        shadowElevation = 8.dp
    ) {
        Box(
            modifier = Modifier
                .padding(4.dp)
                .width(segmentWidth * options.size)
                .height(segmentHeight)
        ) {
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .size(width = segmentWidth, height = segmentHeight)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer)
            )

            Row(modifier = Modifier.fillMaxSize()) {
                options.forEach { (value, label) ->
                    val isSelected = value == selectedSubgroup
                    val textColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(160),
                        label = "subgroup_label_color_$value"
                    )

                    Box(
                        modifier = Modifier
                            .size(width = segmentWidth, height = segmentHeight)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onSelectSubgroup(value) }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = textColor,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
