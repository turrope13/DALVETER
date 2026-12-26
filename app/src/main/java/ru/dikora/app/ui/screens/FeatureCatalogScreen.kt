package ru.dikora.app.ui.screens

import ru.dikora.app.ui.theme.DalveterAssetIcon
import ru.dikora.app.ui.theme.DalveterIconKey
import ru.dikora.app.ui.theme.DalveterStyledIcon
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.LocalAppearanceIconStyle
import ru.dikora.app.data.appearance.AppearanceCardShape
import ru.dikora.app.data.appearance.AppearanceBadgeStyle
import ru.dikora.app.data.appearance.AppearanceDensity
import ru.dikora.app.data.appearance.AppearanceIconStyle
import ru.dikora.app.R
import ru.dikora.app.ui.theme.DikoraNatureMark
import ru.dikora.app.ui.theme.DikoraScrimTokens
import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.DikoraPalette
import ru.dikora.app.ui.theme.DikoraPrimaryButton
import ru.dikora.app.ui.theme.DikoraSecondaryButton
import ru.dikora.app.ui.theme.DikoraCard
import ru.dikora.app.ui.theme.DikoraClickableCard
import ru.dikora.app.data.core.SmartTaskKind
import ru.dikora.app.data.core.WorkspaceShortcut
import ru.dikora.app.ui.theme.DikoraSectionHeading
import ru.dikora.app.ui.theme.DikoraEmptyState
import ru.dikora.app.ui.theme.DikoraStateKind
import ru.dikora.app.ui.theme.dikoraEntrance
import ru.dikora.app.ui.theme.DikoraQuickAction
import ru.dikora.app.ui.theme.DikoraQuickActionsRow
import ru.dikora.app.ui.theme.DikoraStateView
import ru.dikora.app.ui.theme.DikoraPageHeading
import ru.dikora.app.ui.theme.DikoraAssetImage
import ru.dikora.app.ui.theme.StatusBadge
import ru.dikora.app.ui.theme.ActionCard
import ru.dikora.app.ui.theme.AppHeader
import ru.dikora.app.ui.theme.SectionHeader
import ru.dikora.app.ui.theme.ModuleCard
import ru.dikora.app.ui.theme.InformationBanner
import ru.dikora.app.ui.theme.PineTreeIcon
import ru.dikora.app.ui.theme.LeafIcon
import ru.dikora.app.ui.theme.StatusBadgeTone
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import java.util.Calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import ru.dikora.app.data.core.HomeAction
import ru.dikora.app.data.core.requiresAttention
import ru.dikora.app.data.core.visibleHomePriorities
import ru.dikora.app.ui.theme.dikoraTileColumns
import ru.dikora.app.ui.theme.stackDikoraSection
import ru.dikora.app.data.core.HomeContext
import ru.dikora.app.data.core.HomeOutingMode
import ru.dikora.app.data.core.homeOutingMode
import ru.dikora.app.ui.theme.DikoraStatusPanel
import ru.dikora.app.ui.theme.DikoraStatusTone
import ru.dikora.app.data.core.prioritizeHome
import ru.dikora.app.data.core.WorkspaceHealth
import ru.dikora.app.data.core.WorkspaceModule
import ru.dikora.app.data.core.workspaceState
import ru.dikora.app.data.core.reviewOfflineRecords
import ru.dikora.app.data.core.homeEvidenceCount
import ru.dikora.app.data.core.homeSafetySignal
import ru.dikora.app.data.core.homeFieldPlanTarget
import ru.dikora.app.data.planner.plannedExpeditionEnd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Backpack
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Water
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dikora.app.AppTab
import ru.dikora.app.LogoMark
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.ai.AiAnswer
import ru.dikora.app.data.ai.AiRepository
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.data.community.CommunityDraftStatus
import ru.dikora.app.data.community.CommunityLoadResult
import ru.dikora.app.data.community.CommunityRepository
import ru.dikora.app.data.TripEntry
import ru.dikora.app.data.TripKind
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.PlaceLoadResult
import ru.dikora.app.data.PlaceRepository
import ru.dikora.app.data.PlaceVisitLoadResult
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.data.gear.GearLoadResult
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.journal.JournalRepository
import ru.dikora.app.data.journal.OutingEntity
import ru.dikora.app.data.weather.WeatherPreviewGap
import ru.dikora.app.data.journal.OutingKind
import ru.dikora.app.data.journal.OutingStatus
import ru.dikora.app.data.knowledge.KnowledgeLoadResult
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.planner.PlannerGearPreparationLoadResult
import ru.dikora.app.data.planner.PlannerGearPreparationStore
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.PlannerPlan
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.planner.PlannerStatus
import ru.dikora.app.data.safety.SafetyLoadResult
import ru.dikora.app.data.safety.SafetyPlan
import ru.dikora.app.data.safety.SafetyPlanStatus
import ru.dikora.app.data.safety.SafetyRepository
import ru.dikora.app.data.weather.WeatherForecast
import ru.dikora.app.data.weather.WeatherLoadResult
import ru.dikora.app.data.weather.WeatherObservation
import ru.dikora.app.data.weather.WeatherRepository
import kotlinx.coroutines.Dispatchers
import androidx.compose.material3.AssistChip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.withContext
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale


@Composable
fun FeatureCatalogScreen(
    onBack: () -> Unit,
    onOpenGear: () -> Unit,
    onOpenPlanner: () -> Unit,
    onOpenKnowledge: () -> Unit,
    onOpenSafety: () -> Unit,
    onOpenWeather: () -> Unit = {},
    onOpenCommunity: () -> Unit = {},
    onOpenAi: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onOpenJournal: () -> Unit = {},
    onOpenFieldMode: () -> Unit = {},
    onOpenPlaces: () -> Unit = {},
    onOpenOfflineCenter: () -> Unit = {},
    onOpenBackupCenter: () -> Unit = {},
    onOpenControlCenter: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    onSearchPersonalData: (String) -> Unit = {}
) {
    var searchQuery by remember { mutableStateOf("") }

    val capabilities = remember(
        onOpenJournal, onOpenFieldMode, onOpenPlaces, onOpenOfflineCenter,
        onOpenGear, onOpenPlanner, onOpenKnowledge, onOpenAi,
        onOpenWeather, onOpenSafety, onOpenCommunity, onOpenBackupCenter,
        onOpenControlCenter, onOpenProfile
    ) {
        listOf(
            // 1. Выезды и дневник
            CatalogItem(
                title = "Дневник выездов",
                subtitle = "Запись выездов, трофеи, заметки и история",
                moduleTag = "JOURNAL",
                group = "Выезды и дневник",
                icon = Icons.Rounded.Explore,
                imageAssetPath = "visual/fishing.webp",
                keywords = listOf("выезд", "рыбалка", "охота", "дневник", "журнал", "трофеи", "улов", "journal", "начать рыбалку", "запись", "дневник охоты", "дневник рыбалки", "записи выездов"),
                action = onOpenJournal
            ),
            CatalogItem(
                title = "Полевой режим",
                subtitle = "Быстрая фиксация событий прямо на воде или в лесу",
                moduleTag = "FIELD MODE",
                group = "Выезды и дневник",
                icon = Icons.Rounded.Terrain,
                imageAssetPath = "visual/hunting.webp",
                keywords = listOf("полевой режим", "поле", "активный выезд", "field mode", "быстрая запись", "событие"),
                action = onOpenFieldMode
            ),
            CatalogItem(
                title = "История и статистика",
                subtitle = "Все прошлые выезды, хронология и сводка",
                moduleTag = "JOURNAL",
                group = "Выезды и дневник",
                icon = Icons.Rounded.History,
                imageAssetPath = "visual/diary.webp",
                keywords = listOf("история", "статистика", "выезды", "архив", "прошлые выезды", "хронология"),
                action = onOpenJournal
            ),

            // 2. Карта и места
            CatalogItem(
                title = "Карта и личные места",
                subtitle = "Сохранённые точки стоянок, глубин, берегов и троп",
                moduleTag = "MAP",
                group = "Карта и места",
                icon = Icons.Rounded.Place,
                imageAssetPath = "visual/map.webp",
                keywords = listOf("места", "карта", "точка", "координаты", "добавить место", "сохранить точку", "стоянка", "водоем", "map", "gps"),
                action = onOpenPlaces
            ),
            CatalogItem(
                title = "Офлайн-карты",
                subtitle = "Загрузка и проверка пакетов территорий без интернета",
                moduleTag = "OFFLINE",
                group = "Карта и места",
                icon = Icons.Rounded.CloudOff,
                imageAssetPath = "visual/routes.webp",
                keywords = listOf("офлайн карты", "офлайн", "пакеты карт", "загрузка карт", "карты без интернета"),
                action = onOpenOfflineCenter
            ),

            // 3. Снаряжение
            CatalogItem(
                title = "Каталог снаряжения",
                subtitle = "Спиннинги, катушки, приманки, палатки и уход",
                moduleTag = "GEAR",
                group = "Снаряжение",
                icon = Icons.Rounded.Build,
                imageAssetPath = "visual/gear.webp",
                keywords = listOf("снаряжение", "вещи", "спиннинг", "катушка", "блесна", "приманка", "инвентарь", "gear", "посмотреть снаряжение", "что взять с собой", "собрать рюкзак", "рюкзак", "экипировка", "сбор снаряжения", "комплект снаряжения"),
                action = onOpenGear
            ),

            // 4. Планирование
            CatalogItem(
                title = "Планировщик поездок",
                subtitle = "Планы выездов, чек-листы и сбор экипировки",
                moduleTag = "PLANNER",
                group = "Планирование",
                icon = Icons.Rounded.CalendarMonth,
                imageAssetPath = "visual/planner.webp",
                keywords = listOf("план", "поездка", "планирование", "чек-лист", "запланировать поездку", "подготовка", "planner", "задачи", "план поездки", "собрать рюкзак", "сбор экипировки"),
                action = onOpenPlanner
            ),

            // 5. Справочник
            CatalogItem(
                title = "Справочник и определители",
                subtitle = "Виды рыб, птиц, животных, правила ловли и безопасность",
                moduleTag = "KNOWLEDGE",
                group = "Справочник",
                icon = Icons.AutoMirrored.Rounded.MenuBook,
                imageAssetPath = "visual/encyclopedia.webp",
                keywords = listOf("справочник", "энциклопедия", "рыбы", "щука", "окунь", "судак", "птицы", "животные", "следы", "правила", "knowledge", "найти статью о щуке", "справочник рыб", "определитель рыб", "рыбы россии"),
                action = onOpenKnowledge
            ),

            // 6. Погода
            CatalogItem(
                title = "Погода и наблюдения",
                subtitle = "Дневник погодных условий, давление, температура и ветер",
                moduleTag = "WEATHER",
                group = "Погода",
                icon = Icons.Rounded.Cloud,
                imageAssetPath = "visual/weather.webp",
                keywords = listOf("погода", "прогноз", "ветер", "температура", "давление", "осадки", "weather", "открыть прогноз"),
                action = onOpenWeather
            ),

            // 7. Безопасность
            CatalogItem(
                title = "План безопасности",
                subtitle = "Контрольное время возвращения, памятки и чеклисты",
                moduleTag = "SAFETY",
                group = "Безопасность",
                icon = Icons.Rounded.Security,
                imageAssetPath = "visual/safety.webp",
                keywords = listOf("безопасность", "план возвращения", "контрольное время", "памятка", "чеклист безопасности", "safety", "sos"),
                action = onOpenSafety
            ),

            // 8. Помощник
            CatalogItem(
                title = "Локальный помощник",
                subtitle = "Анализ записей устройства и ответы по справочнику",
                moduleTag = "INTELLIGENCE",
                group = "Помощник",
                icon = Icons.Rounded.AutoAwesome,
                imageAssetPath = null,
                keywords = listOf("помощник", "ai", "intelligence", "вопрос", "совет", "что взять на рыбалку", "поиск"),
                action = onOpenAi
            ),

            // 9. Сообщество
            CatalogItem(
                title = "Сообщество и публикации",
                subtitle = "Локальные черновики отчётов и профиль путешественника",
                moduleTag = "COMMUNITY",
                group = "Сообщество",
                icon = Icons.Rounded.Person,
                imageAssetPath = "images/community_hero.jpg",
                keywords = listOf("сообщество", "community", "публикация", "отчет", "черновик", "материалы"),
                action = onOpenCommunity
            ),

            // 10. Управление приложением
            CatalogItem(
                title = "Офлайн-центр",
                subtitle = "Статус локальных данных, кеша и пакетов территорий",
                moduleTag = "OFFLINE",
                group = "Управление приложением",
                icon = Icons.Rounded.CloudOff,
                imageAssetPath = null,
                keywords = listOf("офлайн центр", "offline center", "кеш", "пакеты", "состояние сети"),
                action = onOpenOfflineCenter
            ),
            CatalogItem(
                title = "Резервное копирование",
                subtitle = "Создание локального архива данных и проверка целостности",
                moduleTag = "BACKUP",
                group = "Управление приложением",
                icon = Icons.Rounded.CloudUpload,
                imageAssetPath = null,
                keywords = listOf("бэкап", "резервная копия", "сделать резервную копию", "архив", "экспорт", "backup"),
                action = onOpenBackupCenter
            ),
            CatalogItem(
                title = "Центр управления",
                subtitle = "Единый пульт контроля хранилищ и модулей",
                moduleTag = "CONTROL",
                group = "Управление приложением",
                icon = Icons.Rounded.Settings,
                imageAssetPath = null,
                keywords = listOf("центр управления", "контрольный центр", "control center", "пульт"),
                action = onOpenControlCenter
            ),
            CatalogItem(
                title = "Профиль и приватность",
                subtitle = "Настройки конфиденциальности и локальные согласия",
                moduleTag = "PROFILE",
                group = "Управление приложением",
                icon = Icons.Rounded.Lock,
                imageAssetPath = null,
                keywords = listOf("профиль", "настройки", "приватность", "конфиденциальность", "согласия"),
                action = onOpenProfile
            )
        )
    }

    val groupDescriptions = remember {
        mapOf(
            "Выезды и дневник" to "Запись выездов на охоту и рыбалку, полевой режим и история",
            "Карта и места" to "Личные точки, стоянки, спуски лодок, глубины и координаты",
            "Снаряжение" to "Инвентарь, готовые комплекты и отметки обслуживания",
            "Планирование" to "Подготовка поездок, маршруты, даты и чек-листы экипировки",
            "Справочник" to "Офлайн-энциклопедия: виды рыб, птиц, зверей, следы и правила",
            "Погода" to "Фактические наблюдения на водоёме и сохранённые прогнозы",
            "Безопасность" to "Контрольное время возвращения, памятки ЧС и правила выживания",
            "Помощник" to "Локальный помощник: поиск по записям и справочнику без интернета",
            "Сообщество" to "Личные черновики полевых отчётов и путевые заметки",
            "Управление приложением" to "Резервные копии, автономный режим, хранилища и приватность"
        )
    }

    val cleanQuery = searchQuery.trim().lowercase(Locale.ROOT).replace('ё', 'е')
    val queryWords = cleanQuery.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length >= 3 }
    val filteredCapabilities = if (cleanQuery.isBlank()) capabilities else {
        capabilities.filter { item ->
            val titleNorm = item.title.lowercase(Locale.ROOT).replace('ё', 'е')
            val subNorm = item.subtitle.lowercase(Locale.ROOT).replace('ё', 'е')
            val tagNorm = item.moduleTag.lowercase(Locale.ROOT)
            titleNorm.contains(cleanQuery) || subNorm.contains(cleanQuery) || tagNorm.contains(cleanQuery) ||
                item.keywords.any { kw ->
                    val kwNorm = kw.lowercase(Locale.ROOT).replace('ё', 'е')
                    kwNorm.contains(cleanQuery) || cleanQuery.contains(kwNorm) ||
                        (queryWords.isNotEmpty() && queryWords.any { word -> kwNorm.contains(word) || word.contains(kwNorm) })
                }
        }
    }

    FeatureCatalogChrome(onBack = onBack) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            label = { Text("Найти функцию") },
            placeholder = { Text("Например: добавить место, снаряжение, прогноз…") },
            singleLine = true,
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = if (searchQuery.isNotBlank()) ({
                IconButton(onClick = { searchQuery = "" }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Очистить")
                }
            }) else null
        )

        DikoraPrimaryButton(
            onClick = {
                if (searchQuery.isNotBlank()) onSearchPersonalData(searchQuery)
                else onOpenSearch()
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null)
            Text(if (searchQuery.isNotBlank()) "  Искать «$searchQuery» в личных записях" else "  Глобальный поиск по всем записям")
        }

        Spacer(Modifier.height(DikoraTokens.spaceMedium))

        if (cleanQuery.isNotBlank()) {
            Text(
                "Найдено функций: ${filteredCapabilities.size}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(8.dp))
            if (filteredCapabilities.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = DikoraTokens.cardRadius,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            "По запросу «$searchQuery» функция не найдена.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Возможно, это название статьи, трофея, сохранённой точки или снаряжения в твоём личном архиве.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                        )
                        Button(onClick = { onSearchPersonalData(searchQuery) }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Search, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Искать в личных записях и дневнике")
                        }
                    }
                }
            } else {
                filteredCapabilities.forEach { item ->
                    CatalogCapabilityCard(
                        title = item.title,
                        subtitle = item.subtitle,
                        moduleTag = item.moduleTag,
                        icon = item.icon,
                        imageAssetPath = item.imageAssetPath,
                        onClick = item.action
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
        } else {
            val grouped = capabilities.groupBy { it.group }
            grouped.forEach { (groupName, items) ->
                Column(Modifier.padding(top = 18.dp, bottom = 6.dp)) {
                    Text(
                        groupName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    groupDescriptions[groupName]?.let { desc ->
                        Text(
                            desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
                items.forEach { item ->
                    CatalogCapabilityCard(
                        title = item.title,
                        subtitle = item.subtitle,
                        moduleTag = item.moduleTag,
                        icon = item.icon,
                        imageAssetPath = item.imageAssetPath,
                        onClick = item.action
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
        }

        Spacer(Modifier.height(DikoraTokens.spaceLarge))
    }
}

private data class CatalogItem(
    val title: String,
    val subtitle: String,
    val moduleTag: String,
    val group: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val imageAssetPath: String? = null,
    val keywords: List<String>,
    val action: () -> Unit
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CatalogCapabilityCard(
    title: String,
    subtitle: String,
    moduleTag: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    imageAssetPath: String? = null,
    onClick: () -> Unit
) {
    DikoraClickableCard(onClick = onClick) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(DikoraTokens.spaceMedium)) {
            val density = LocalDensity.current
            val measurer = rememberTextMeasurer()
            val badgeStyle = MaterialTheme.typography.labelSmall.copy(
                letterSpacing = 0.sp, fontWeight = FontWeight.Bold
            )
            // FlowRow can move a badge off the title line, but it still receives
            // only the width left between the artwork and arrow. Measure the
            // complete unwrapped badge at the actual font before choosing that lane.
            val badgeTextWidth = measurer.measure(
                AnnotatedString(moduleTag), style = badgeStyle, softWrap = false, maxLines = 1
            ).size.width
            val badgePaddingWidth = with(density) { 2 * 6.dp.roundToPx() }
            val peerWidth = if (constraints.hasBoundedWidth) {
                constraints.maxWidth - with(density) {
                    44.dp.roundToPx() + 12.dp.roundToPx() + 20.dp.roundToPx()
                }
            } else Int.MAX_VALUE
            val fullWidthBadge = badgeTextWidth.toLong() + badgePaddingWidth > peerWidth.toLong()
            val moduleBadge: @Composable (Modifier) -> Unit = { modifier ->
                Surface(
                    modifier = modifier,
                    shape = RoundedCornerShape(4.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                ) {
                    Text(
                        moduleTag,
                        style = badgeStyle,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (imageAssetPath != null) {
                        DikoraAssetImage(
                            assetPath = imageAssetPath,
                            contentDescription = title,
                            modifier = Modifier.size(44.dp),
                            shape = DikoraTokens.subtleRadius,
                            fallbackIcon = icon
                        )
                    } else {
                        Box(
                            Modifier.size(44.dp).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Column(Modifier.padding(start = 12.dp).weight(1f)) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(title, modifier = Modifier.align(Alignment.CenterVertically),
                                fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyLarge)
                            if (!fullWidthBadge) moduleBadge(Modifier.align(Alignment.CenterVertically))
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
                }
                // The card still owns the sole click action. Only if the measured
                // full badge cannot fit the peer lane, use the whole inner card width.
                // No forced maxLines or smaller text: still grows naturally if an
                // exceptionally narrow viewport cannot fit even this complete badge.
                if (fullWidthBadge) moduleBadge(Modifier.align(Alignment.Start))
            }
        }
    }
}

@Composable
private fun OutdoorHero(onStart: () -> Unit) {
    Box(Modifier.fillMaxWidth().heightIn(min = DikoraTokens.heroMinimumHeight).clip(DikoraTokens.heroRadius)) {
        OutdoorLandscape(Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent, DikoraPalette.OverlayInk.copy(alpha = 0.85f)))))
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(DikoraTokens.spaceMedium)) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = DikoraPalette.ForestGreen.copy(alpha = 0.75f)
            ) {
                Text(
                    "ПОДГОТОВКА К ВЫЕЗДУ",
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = DikoraPalette.SoftIvory,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp
                )
            }
            Spacer(Modifier.height(4.dp))
            Text("Новый выезд", style = MaterialTheme.typography.headlineSmall, color = Color.White, fontWeight = FontWeight.Bold)
            Text("Сохрани детали и вернись к ним позже.", style = MaterialTheme.typography.bodySmall, color = DikoraPalette.SoftIvory)
            Spacer(Modifier.height(DikoraTokens.spaceSmall))
            DikoraPrimaryButton(
                onClick = onStart,
                modifier = Modifier.fillMaxWidth(),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = DikoraPalette.WarmIvory,
                    contentColor = DikoraPalette.ForestGreen
                )
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(DikoraTokens.spaceSmall))
                Text("Начать выезд", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun OutdoorLandscape(modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(listOf(DikoraPalette.LandscapeSky, DikoraPalette.LandscapeHorizon, DikoraPalette.NatureGreen)))
        drawCircle(DikoraPalette.LandscapeSun.copy(alpha = 0.82f), radius = 25.dp.toPx(), center = androidx.compose.ui.geometry.Offset(w * 0.77f, h * 0.26f))
        val farRidge = androidx.compose.ui.graphics.Path().apply {
            moveTo(0f, h * 0.64f)
            cubicTo(w * 0.20f, h * 0.41f, w * 0.25f, h * 0.58f, w * 0.44f, h * 0.49f)
            cubicTo(w * 0.63f, h * 0.38f, w * 0.76f, h * 0.61f, w, h * 0.42f)
            lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(farRidge, Brush.linearGradient(listOf(DikoraPalette.LandscapeRidge, DikoraPalette.NatureGreen), start = androidx.compose.ui.geometry.Offset(0f, h * 0.42f), end = androidx.compose.ui.geometry.Offset(w, h)))
        val nearRidge = androidx.compose.ui.graphics.Path().apply {
            moveTo(0f, h * 0.73f)
            cubicTo(w * 0.28f, h * 0.56f, w * 0.43f, h * 0.81f, w * 0.64f, h * 0.65f)
            cubicTo(w * 0.80f, h * 0.54f, w * 0.90f, h * 0.67f, w, h * 0.58f)
            lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(nearRidge, Brush.linearGradient(listOf(DikoraPalette.LandscapeForest, DikoraPalette.ForestGreen), start = androidx.compose.ui.geometry.Offset(w * 0.2f, h * 0.55f), end = androidx.compose.ui.geometry.Offset(w * 0.8f, h)))
    }
}
