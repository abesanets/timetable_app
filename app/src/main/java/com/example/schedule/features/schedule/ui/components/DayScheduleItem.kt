package com.example.schedule.features.schedule.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.schedule.data.models.BuildingId
import com.example.schedule.data.models.DaySchedule
import com.example.schedule.data.models.Lesson
import com.example.schedule.features.schedule.utils.ScheduleUtils
import java.text.SimpleDateFormat
import java.util.*

private val HEADER_DATE_REGEX = Regex("""\d{2}\.\d{2}\.\d{4}""")

@Composable
fun DayScheduleItem(
    day: DaySchedule,
    fullDay: DaySchedule = day,
    selectedSubgroup: Int = 0,
    isToday: Boolean = false,
    isNext: Boolean = false,
    building: BuildingId? = null,
    refreshTrigger: Int = 0,
    modifier: Modifier = Modifier,
    onLessonClick: (Lesson) -> Unit = {}
) {
    val statusLabel = remember(day, isToday, isNext, refreshTrigger, building) {
        when {
            isToday -> ScheduleUtils.getLiveStatusForToday(day, building)
            isNext -> {
                try {
                    val dateFormat = SimpleDateFormat("dd.MM.yyyy", Locale("ru"))
                    val dateStr = HEADER_DATE_REGEX.find(day.dayDate)?.value ?: day.dayDate.substringAfter(",").trim()
                    val dayDate = dateFormat.parse(dateStr)

                    val today = Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }

                    val target = Calendar.getInstance().apply {
                        time = dayDate ?: return@remember "Следующий"
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }

                    val diffInDays = ((target.timeInMillis - today.timeInMillis) / (1000 * 60 * 60 * 24)).toInt()

                    when (diffInDays) {
                        1 -> "Завтра"
                        2 -> "Послезавтра"
                        else -> "Следующий"
                    }
                } catch (e: Exception) {
                    "Следующий"
                }
            }
            else -> null
        }
    }

    val filteredLessonsByNumber = remember(day.lessons) {
        day.lessons.associateBy { it.lessonNumber }
    }

    val sourceLessons = if (fullDay.lessons.isNotEmpty()) fullDay.lessons else day.lessons

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            Text(
                text = day.dayDate,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )

            AnimatedContent(
                targetState = statusLabel,
                transitionSpec = {
                    fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                },
                label = "day_status_badge"
            ) { label ->
                if (label != null) {
                    Surface(
                        shape = CircleShape,
                        color = if (isToday)
                            MaterialTheme.colorScheme.primaryContainer
                        else
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isToday)
                                MaterialTheme.colorScheme.onPrimaryContainer
                            else
                                MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            maxLines = 1
                        )
                    }
                }
            }
        }

        if (sourceLessons.isNotEmpty()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                sourceLessons.forEachIndexed { index, baseLesson ->
                    key(baseLesson.lessonNumber) {
                        val filteredLesson = filteredLessonsByNumber[baseLesson.lessonNumber]
                        val isVisible = filteredLesson != null

                        // Preserve last visible lesson content during exit animation
                        var displayedLesson by remember { mutableStateOf(filteredLesson ?: baseLesson) }
                        if (filteredLesson != null) {
                            displayedLesson = filteredLesson
                        }

                        AnimatedVisibility(
                            visible = isVisible,
                            enter = expandVertically(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            ) + fadeIn(tween(200)),
                            exit = shrinkVertically(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMedium
                                )
                            ) + fadeOut(tween(140))
                        ) {
                            Box(
                                modifier = Modifier.padding(
                                    bottom = if (index < sourceLessons.lastIndex) 6.dp else 0.dp
                                )
                            ) {
                                LessonItem(
                                    lesson = displayedLesson,
                                    isHighlighted = isToday || isNext,
                                    onClick = { onLessonClick(displayedLesson) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
