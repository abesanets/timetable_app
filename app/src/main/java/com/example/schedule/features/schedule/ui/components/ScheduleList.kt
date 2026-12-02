package com.example.schedule.features.schedule.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.schedule.core.utils.BuildingUtils
import com.example.schedule.data.models.DaySchedule
import com.example.schedule.data.models.Lesson
import com.example.schedule.data.models.Schedule
import com.example.schedule.features.schedule.utils.ScheduleUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

private val DAY_DATE_REGEX = Regex("""\d{2}\.\d{2}\.\d{4}""")

@Composable
fun ScheduleList(
    schedule: Schedule,
    fullSchedule: Schedule? = null,
    selectedSubgroup: Int = 0,
    onLessonClick: (String, Lesson) -> Unit = { _, _ -> }
) {
    // Состояние для принудительного обновления каждую минуту
    var refreshTrigger by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(60000)
            refreshTrigger++
        }
    }

    val building = remember(schedule.group) {
        BuildingUtils.getBuildingForGroup(schedule.group)
    }

    val todayString = remember(refreshTrigger) {
        SimpleDateFormat("dd.MM.yyyy", Locale("ru")).format(Calendar.getInstance().time)
    }

    // Вычисляем индекс активного дня
    val displayIndex = remember(schedule, refreshTrigger, building) {
        ScheduleUtils.findTodayIndex(schedule.days, building)
    }

    // Вычисляем, показываем ли мы "следующий" день
    val showingNext = remember(schedule, displayIndex, refreshTrigger) {
        ScheduleUtils.isShowingNextDay(schedule.days, displayIndex)
    }

    // Ключ структуры расписания (не меняется при переключении подгрупп)
    val scheduleStructureKey = remember(schedule.group, schedule.days.size, schedule.days.firstOrNull()?.dayDate) {
        "${schedule.group}_${schedule.days.size}_${schedule.days.firstOrNull()?.dayDate}"
    }

    val fullDaysByDate = remember(fullSchedule) {
        fullSchedule?.days?.associateBy { it.dayDate }.orEmpty()
    }

    val listState = rememberLazyListState()
    var hasInitialScrolled by remember(scheduleStructureKey) { mutableStateOf(false) }

    // Флаг завершения каскадного входа, чтобы при дальнейшем скролле карточки не задерживались
    var entranceCompleted by remember(scheduleStructureKey) { mutableStateOf(false) }
    LaunchedEffect(scheduleStructureKey) {
        delay(420)
        entranceCompleted = true
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val topPadding = statusBarTop + 12.dp
        val bottomPadding = navBarBottom + 80.dp
        val availableHeight = maxHeight - topPadding - bottomPadding

        val totalContentHeight = remember(schedule) {
            if (schedule.days.isEmpty()) 0.dp
            else {
                var total = 0.dp
                schedule.days.forEachIndexed { index, day ->
                    total += estimateDayHeight(day)
                    if (index > 0) total += 16.dp
                }
                total
            }
        }

        val extraSpace = remember(availableHeight, totalContentHeight) {
            maxOf(0.dp, availableHeight - totalContentHeight)
        }

        val dynamicTopPadding = topPadding + (extraSpace / 2)
        val dynamicBottomPadding = bottomPadding + (extraSpace / 2)

        val bottomSpacerHeight = remember(availableHeight, extraSpace) {
            if (extraSpace > 0.dp) 0.dp else availableHeight / 2
        }

        // Автоскролл срабатывает только при открытии/смене расписания, а не при смене подгруппы
        LaunchedEffect(scheduleStructureKey, availableHeight) {
            if (displayIndex in schedule.days.indices && extraSpace <= 0.dp) {
                val targetCenter = availableHeight / 2
                val activeDayHeight = estimateDayHeight(schedule.days[displayIndex])
                val targetTop = maxOf(0.dp, targetCenter - (activeDayHeight / 2))

                var distanceToItem = 0.dp
                for (i in 0 until displayIndex) {
                    distanceToItem += estimateDayHeight(schedule.days[i]) + 16.dp
                }

                val targetScrollDp = maxOf(0.dp, distanceToItem - targetTop)

                var accumulated = 0.dp
                var scrollIndex = 0
                var scrollOffsetDp = 0.dp

                for (i in schedule.days.indices) {
                    val itemH = estimateDayHeight(schedule.days[i]) + 16.dp
                    if (accumulated + itemH > targetScrollDp) {
                        scrollIndex = i
                        scrollOffsetDp = targetScrollDp - accumulated
                        break
                    }
                    accumulated += itemH
                }

                val scrollOffsetPx = with(density) { scrollOffsetDp.roundToPx() }

                if (!hasInitialScrolled) {
                    listState.scrollToItem(scrollIndex, scrollOffsetPx)
                    hasInitialScrolled = true
                } else {
                    listState.animateScrollToItem(scrollIndex, scrollOffsetPx)
                }

                // Точная подгонка по пикселям после первого рендера
                delay(60)
                val visibleItem = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == displayIndex }
                if (visibleItem != null) {
                    val viewportHeight = listState.layoutInfo.viewportEndOffset - listState.layoutInfo.viewportStartOffset
                    val itemCenter = visibleItem.offset + visibleItem.size / 2
                    val viewportCenter = listState.layoutInfo.viewportStartOffset + viewportHeight / 2
                    val delta = itemCenter - viewportCenter
                    if (kotlin.math.abs(delta) > 6) {
                        listState.scrollBy(delta.toFloat())
                    }
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = dynamicTopPadding,
                bottom = dynamicBottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            itemsIndexed(
                items = schedule.days,
                key = { _, day -> day.dayDate },
                contentType = { _, _ -> "day" }
            ) { index, day ->
                val dayDateStr = remember(day.dayDate) {
                    DAY_DATE_REGEX.find(day.dayDate)?.value ?: day.dayDate.substringAfter(",").trim()
                }
                val isDayToday = dayDateStr == todayString

                val isToday = index == displayIndex && isDayToday && !showingNext
                val isNext = index == displayIndex && showingNext
                val fullDay = fullDaysByDate[day.dayDate] ?: day

                val staggerOrder = kotlin.math.abs(index - displayIndex.coerceAtLeast(0)).coerceAtMost(4)

                StaggeredDayEntrance(
                    animationKey = scheduleStructureKey,
                    order = staggerOrder,
                    skipAnimation = entranceCompleted
                ) {
                    DayScheduleItem(
                        day = day,
                        fullDay = fullDay,
                        selectedSubgroup = selectedSubgroup,
                        isToday = isToday,
                        isNext = isNext,
                        building = building,
                        refreshTrigger = refreshTrigger,
                        onLessonClick = { lesson -> onLessonClick(day.dayDate, lesson) }
                    )
                }
            }

            if (bottomSpacerHeight > 0.dp) {
                item(key = "bottom_spacer") {
                    Spacer(modifier = Modifier.height(bottomSpacerHeight))
                }
            }
        }
    }
}

@Composable
private fun StaggeredDayEntrance(
    animationKey: String,
    order: Int,
    skipAnimation: Boolean,
    content: @Composable () -> Unit
) {
    val alpha = remember(animationKey) { Animatable(if (skipAnimation) 1f else 0f) }
    val offsetY = remember(animationKey) { Animatable(if (skipAnimation) 0f else 28f) }

    LaunchedEffect(animationKey) {
        if (skipAnimation) {
            alpha.snapTo(1f)
            offsetY.snapTo(0f)
        } else {
            delay(order * 40L)
            launch {
                alpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
                )
            }
            launch {
                offsetY.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
        }
    }

    Box(
        modifier = Modifier.graphicsLayer {
            this.alpha = alpha.value
            this.translationY = offsetY.value
        }
    ) {
        content()
    }
}

private fun estimateDayHeight(day: DaySchedule): Dp {
    var dayHeight = 36.dp
    if (day.lessons.isNotEmpty()) {
        dayHeight += 8.dp
        day.lessons.forEachIndexed { index, lesson ->
            val itemHeight = if (lesson.subgroups.size > 1) 78.dp else 66.dp
            dayHeight += itemHeight
            if (index > 0) dayHeight += 6.dp
        }
    }
    return dayHeight
}
