package com.example.schedule.features.settings.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.schedule.data.preferences.PreferencesManager
import com.example.schedule.features.widget.ui.ScheduleWidgetReceiver
import com.example.schedule.features.widget.worker.WidgetUpdateScheduler
import kotlinx.coroutines.launch

import android.widget.Toast
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.res.painterResource
import com.example.schedule.BuildConfig
import com.example.schedule.R
import com.example.schedule.features.update.data.AppUpdateInfo
import com.example.schedule.features.update.data.UpdateManager
import com.example.schedule.features.update.ui.UpdateBottomSheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val preferencesManager = remember { PreferencesManager(context) }
    
    val scope = rememberCoroutineScope()
    val updateManager = remember { UpdateManager(context) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
    
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                title = {
                    Text(
                        "Настройки",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
            
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Подгруппа
                val selectedSubgroup by preferencesManager.selectedSubgroup.collectAsState(initial = 0)
                val quickSwitchOnlyTwo by preferencesManager.quickSwitchOnlyTwoSubgroups.collectAsState(initial = false)
                val showOtherSubgroupInDetails by preferencesManager.showOtherSubgroupInDetails.collectAsState(initial = false)
                var showSubgroupDialog by remember { mutableStateOf(false) }
                var showQuickSwitchDialog by remember { mutableStateOf(false) }
                
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showSubgroupDialog = true
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Моя подгруппа",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = when (selectedSubgroup) {
                                    0 -> "Все подгруппы"
                                    else -> "$selectedSubgroup подгруппа"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Режим быстрого переключения подгрупп
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showQuickSwitchDialog = true
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Быстрый переключатель",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (quickSwitchOnlyTwo) {
                                    "Только 1 и 2 подгруппы"
                                } else {
                                    "1, 2 и все подгруппы"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                val isOtherSubgroupOptionEnabled = selectedSubgroup != 0
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = isOtherSubgroupOptionEnabled) {
                                scope.launch {
                                    preferencesManager.setShowOtherSubgroupInDetails(!showOtherSubgroupInDetails)
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Вторая подгруппа в деталях",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isOtherSubgroupOptionEnabled) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                                }
                            )
                            Text(
                                text = if (isOtherSubgroupOptionEnabled) {
                                    "Показывать разделённые занятия другой подгруппы"
                                } else {
                                    "Доступно при выборе 1 или 2 подгруппы"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isOtherSubgroupOptionEnabled) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                                }
                            )
                        }

                        Switch(
                            checked = showOtherSubgroupInDetails && isOtherSubgroupOptionEnabled,
                            enabled = isOtherSubgroupOptionEnabled,
                            onCheckedChange = { checked ->
                                scope.launch {
                                    preferencesManager.setShowOtherSubgroupInDetails(checked)
                                }
                            }
                        )
                    }
                }
                
                if (showSubgroupDialog) {
                    AlertDialog(
                        onDismissRequest = { showSubgroupDialog = false },
                        title = { Text(text = "Выберите подгруппу") },
                        text = {
                            Column {
                                val options = listOf(
                                    0 to "Все подгруппы",
                                    1 to "1 подгруппа",
                                    2 to "2 подгруппа"
                                )
                                
                                options.forEach { (value, label) ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                scope.launch {
                                                    preferencesManager.setSelectedSubgroup(value)
                                                }
                                                showSubgroupDialog = false
                                            }
                                            .padding(vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(
                                            selected = (value == selectedSubgroup),
                                            onClick = null
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(text = label)
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { showSubgroupDialog = false }) {
                                Text("Отмена")
                            }
                        }
                    )
                }
                
                if (showQuickSwitchDialog) {
                    AlertDialog(
                        onDismissRequest = { showQuickSwitchDialog = false },
                        title = { Text(text = "Быстрый переключатель") },
                        text = {
                            Column {
                                val options = listOf(
                                    false to "1, 2 и все подгруппы",
                                    true to "Только 1 и 2 подгруппы"
                                )

                                options.forEach { (onlyTwo, label) ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                scope.launch {
                                                    preferencesManager.setQuickSwitchOnlyTwoSubgroups(onlyTwo)
                                                }
                                                showQuickSwitchDialog = false
                                            }
                                            .padding(vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(
                                            selected = (onlyTwo == quickSwitchOnlyTwo),
                                            onClick = null
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(text = label)
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { showQuickSwitchDialog = false }) {
                                Text("Отмена")
                            }
                        }
                    )
                }

                // Виджет
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    val appWidgetManager = android.appwidget.AppWidgetManager.getInstance(context)
                                    val myProvider = android.content.ComponentName(context, ScheduleWidgetReceiver::class.java)
                                    
                                    if (appWidgetManager.isRequestPinAppWidgetSupported) {
                                        appWidgetManager.requestPinAppWidget(myProvider, null, null)
                                    }
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Виджет на рабочий стол",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Нажмите, чтобы добавить",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                
                // Частота обновления виджета
                val widgetUpdateInterval by preferencesManager.widgetUpdateInterval.collectAsState(initial = 60L)
                val appWidgetManager = android.appwidget.AppWidgetManager.getInstance(context)
                val componentName = android.content.ComponentName(context, ScheduleWidgetReceiver::class.java)
                val widgetIds = appWidgetManager.getAppWidgetIds(componentName)
                val hasWidget = widgetIds.isNotEmpty()
                
                var showIntervalDialog by remember { mutableStateOf(false) }
                
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = hasWidget) {
                                showIntervalDialog = true
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Обновление виджета",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (hasWidget) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                            )
                            Text(
                                text = if (!hasWidget) "Виджет не добавлен" else when (widgetUpdateInterval) {
                                    0L -> "Отключено"
                                    15L -> "Каждые 15 минут"
                                    30L -> "Каждые 30 минут"
                                    60L -> "Каждый час"
                                    180L -> "Каждые 3 часа"
                                    360L -> "Каждые 6 часов"
                                    720L -> "Каждые 12 часов"
                                    1440L -> "Раз в сутки"
                                    else -> "$widgetUpdateInterval мин"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (hasWidget) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                            )
                        }
                    }
                }
                
                // Проверка обновлений
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isCheckingUpdate) {
                                isCheckingUpdate = true
                                scope.launch {
                                    val result = updateManager.checkForUpdate(BuildConfig.VERSION_NAME)
                                    isCheckingUpdate = false
                                    result.fold(
                                        onSuccess = { updateInfo ->
                                            if (updateInfo != null) {
                                                availableUpdate = updateInfo
                                            } else {
                                                Toast.makeText(
                                                    context,
                                                    "У вас установлена последняя версия (v${BuildConfig.VERSION_NAME})",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        },
                                        onFailure = { error ->
                                            Toast.makeText(
                                                context,
                                                "Не удалось проверить обновления: ${error.localizedMessage ?: "ошибка сети"}",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    )
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Проверить обновления",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Текущая версия: v${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (isCheckingUpdate) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_nav_refresh),
                                contentDescription = "Проверить обновления",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
                
                if (showIntervalDialog) {
                    AlertDialog(
                        onDismissRequest = { showIntervalDialog = false },
                        title = { Text(text = "Частота обновления") },
                        text = {
                            Column {
                                val options = listOf(
                                    0L to "Отключено (только вручную)",
                                    15L to "Каждые 15 минут",
                                    30L to "Каждые 30 минут",
                                    60L to "Каждый час",
                                    180L to "Каждые 3 часа",
                                    360L to "Каждые 6 часов",
                                    720L to "Каждые 12 часов",
                                    1440L to "Раз в сутки"
                                )
                                
                                options.forEach { (value, label) ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                scope.launch {
                                                    preferencesManager.setWidgetUpdateInterval(value)
                                                    WidgetUpdateScheduler.scheduleUpdate(context, value)
                                                }
                                                showIntervalDialog = false
                                            }
                                            .padding(vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(
                                            selected = (value == widgetUpdateInterval),
                                            onClick = null // Handled by Row clickable
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(text = label)
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { showIntervalDialog = false }) {
                                Text("Отмена")
                            }
                        }
                    )
                }

                availableUpdate?.let { updateInfo ->
                    UpdateBottomSheet(
                        updateInfo = updateInfo,
                        currentVersionName = BuildConfig.VERSION_NAME,
                        onDismiss = { availableUpdate = null }
                    )
                }
            }
        }
    }
}
