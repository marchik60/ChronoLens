package com.chronolens.app.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.chronolens.app.engine.LocalRetroEngine
import com.chronolens.app.model.*
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChronoAppScreen(
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val deviceSpecs = remember { LocalRetroEngine.inspectDevice(context) }

    // Состояния навигации и данных
    var currentStep by remember { mutableIntStateOf(0) } // 0 = Радар эпох, 1 = Сводка, 2 = Камера/Результат
    var useEraMode by remember { mutableStateOf(false) }
    var selectedYear by remember { mutableIntStateOf(1912) }
    var selectedEra by remember { mutableStateOf(AvailableEras[3]) }
    var selectedRadius by remember { mutableStateOf(SearchRadius.RADIUS_5) }

    // Геолокация
    var coordsText by remember { mutableStateOf("55.8545° с.ш., 38.4418° в.д.") }
    var placeName by remember { mutableStateOf("Центральная часть города") }
    var isLocating by remember { mutableStateOf(false) }

    // Монетизация, реклама и суточный лимит только на тяжёлую перерисовку
    var isProSubscribed by remember { mutableStateOf(false) }
    var proCredits by remember { mutableIntStateOf(40) }
    val maxDailyDeepAds = 2
    var usedDailyDeepAds by remember { mutableIntStateOf(0) }
    var adDialogState by remember { mutableStateOf<AdProgressState?>(null) }
    var limitReachedMessage by remember { mutableStateOf<String?>(null) }
    var showPaywallDialog by remember { mutableStateOf(false) }

    // Отчёт и фото
    var currentReport by remember { mutableStateOf<HistoricalReport?>(null) }
    var originalBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var generatedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var sliderPosition by remember { mutableFloatStateOf(0.5f) }

    @SuppressLint("MissingPermission")
    fun fetchGps() {
        isLocating = true
        val fusedClient = LocationServices.getFusedLocationProviderClient(context)
        fusedClient.lastLocation.addOnSuccessListener { loc ->
            isLocating = false
            if (loc != null) {
                coordsText = String.format("%.4f° с.ш., %.4f° в.д.", loc.latitude, loc.longitude)
                placeName = "Текущая точка GPS (±${loc.accuracy.roundToInt()} м)"
            } else {
                placeName = "Демо-локация (GPS в помещении)"
            }
        }.addOnFailureListener {
            isLocating = false
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        if (perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            fetchGps()
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bmp ->
        if (bmp != null) {
            originalBitmap = bmp
            generatedBitmap = null
        }
    }

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) fetchGps()
    }

    fun buildHistoricalReport(): HistoricalReport {
        val activeYear = if (useEraMode) selectedEra.defaultYear else selectedYear
        val periodStr = if (useEraMode) "${selectedEra.title} (${selectedEra.yearRange})" else "$activeYear год"
        val radiusNote = when (selectedRadius) {
            SearchRadius.EXACT -> "непосредственно в точке съёмки"
            SearchRadius.RADIUS_5 -> "в радиусе 5 км от вашей позиции"
            SearchRadius.RADIUS_10 -> "в радиусе 10 км (уезд и окрестности)"
        }
        return HistoricalReport(
            locationTitle = "$placeName • $coordsText",
            periodLabel = periodStr,
            summary = "В $periodStr $radiusNote располагалась историческая застройка и торговый тракт. " +
                "По архивным справочникам здесь проходила мощёная булыжником улица с двухэтажными купеческими домами, " +
                "лавочными вывесками и деревянными тротуарами. Вместо современного транспорта по дороге двигались конные повозки и редкие экипажи.",
            nearbyFacts = listOf(
                "320 м к северу — сохранившийся фундамент торговых рядов конца XIX века",
                "1.4 км к востоку — старый почтовый тракт и переправа через реку",
                "4.2 км — бывшая текстильная слобода и водонапорная башня"
            ),
            archivePhotos = listOf(
                ArchivePhotoStub("Вид на центральную площадь", activeYear - 4, 280, "Архив PastVu"),
                ArchivePhotoStub("Торговая улица после дождя", activeYear + 3, 640, "Краеведческий фонд"),
                ArchivePhotoStub("Панорама со стороны тракта", activeYear - 11, 1850, "WikiData Geo")
            )
        )
    }

    fun triggerGeneration(tier: GenerationTier) {
        val src = originalBitmap ?: createDemoStreetBitmap().also { originalBitmap = it }
        val activeYear = if (useEraMode) selectedEra.defaultYear else selectedYear

        if (isProSubscribed) {
            if (tier == GenerationTier.DEEP_RECONSTRUCT) {
                if (proCredits <= 0) {
                    limitReachedMessage = "Месячные PRO-кредиты перерисовки закончились. Докупите пакет или пользуйтесь безлимитной лёгкой генерацией."
                    return
                }
                proCredits -= 1
            }
            generatedBitmap = LocalRetroEngine.applyEraAtmosphere(
                src, activeYear, deepMode = (tier == GenerationTier.DEEP_RECONSTRUCT)
            )
            sliderPosition = 0.5f
            return
        }

        // Локальная лёгкая генерация — безлимитно за 1 рекламу;
        // Тяжёлая GPU-перерисовка — строгий суточный лимит 2 раза в день за 2 рекламы
        if (tier == GenerationTier.DEEP_RECONSTRUCT && usedDailyDeepAds >= maxDailyDeepAds) {
            limitReachedMessage = "Дневной лимит тяжёлых ИИ-перерисовок ($maxDailyDeepAds из $maxDailyDeepAds) на сегодня исчерпан. " +
                "Вы можете продолжать безлимитно делать лёгкую ретро-генерацию за 1 рекламу или подключить PRO (40 перерисовок/мес без рекламы)."
            return
        }

        val totalAds = if (tier == GenerationTier.LIGHT_LOCAL) 1 else 2
        scope.launch {
            for (step in 1..totalAds) {
                adDialogState = AdProgressState(
                    currentAd = step,
                    totalAds = totalAds,
                    title = if (tier == GenerationTier.LIGHT_LOCAL)
                        "Лёгкая генерация атмосферы"
                    else
                        "Глубокая ИИ-перерисовка эпохи"
                )
                delay(2200) // Имитация Rewarded Video SDK (РСЯ / AppLovin)
            }
            adDialogState = null
            if (tier == GenerationTier.DEEP_RECONSTRUCT) {
                usedDailyDeepAds += 1
            }

            generatedBitmap = LocalRetroEngine.applyEraAtmosphere(
                src, activeYear, deepMode = (tier == GenerationTier.DEEP_RECONSTRUCT)
            )
            sliderPosition = 0.5f
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Explore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("ХроноКамера", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Text(
                                if (isProSubscribed) "PRO • Без рекламы ($proCredits кр.)"
                                else "Архивный проводник",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { showPaywallDialog = true }) {
                        Icon(
                            Icons.Default.WorkspacePremium,
                            contentDescription = "Подписка",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onToggleTheme) {
                        Icon(
                            if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = "Сменить тему"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Карточка геолокации и радиуса
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                Icons.Default.MyLocation,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(placeName, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(
                                    coordsText,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        FilledTonalButton(
                            onClick = {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(if (isLocating) "Поиск..." else "GPS", fontSize = 12.sp)
                        }
                    }

                    // Выбор радиуса 0 / 5 / 10 км
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SearchRadius.entries.forEach { radius ->
                            val selected = selectedRadius == radius
                            FilterChip(
                                selected = selected,
                                onClick = { selectedRadius = radius },
                                label = { Text(radius.label, fontSize = 11.sp) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 2. Селектор года или исторической эпохи
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Машина времени", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.background)
                                .padding(2.dp)
                        ) {
                            ModePill("Точный год", !useEraMode) { useEraMode = false }
                            ModePill("Эпохи", useEraMode) { useEraMode = true }
                        }
                    }

                    if (!useEraMode) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = {
                                selectedYear = (selectedYear - 10).coerceAtLeast(1700)
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }) {
                                Text("−10", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                text = "$selectedYear г.",
                                fontSize = 36.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 20.dp)
                            )
                            IconButton(onClick = {
                                selectedYear = (selectedYear + 10).coerceAtMost(2025)
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }) {
                                Text("+10", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            }
                        }
                        Slider(
                            value = selectedYear.toFloat(),
                            onValueChange = {
                                val next = it.roundToInt()
                                if (next != selectedYear) {
                                    selectedYear = next
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            },
                            valueRange = 1700f..2025f
                        )
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(AvailableEras) { era ->
                                val isSel = selectedEra.id == era.id
                                Card(
                                    modifier = Modifier
                                        .width(210.dp)
                                        .clickable { selectedEra = era },
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isSel)
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                        else
                                            MaterialTheme.colorScheme.background
                                    ),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                    )
                                ) {
                                    Column(Modifier.padding(12.dp)) {
                                        Text(
                                            era.yearRange,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(era.title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            era.atmosphereHint,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            currentReport = buildHistoricalReport()
                            currentStep = 1
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.HistoryEdu, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Узнать историю места (Бесплатно)", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // 3. Бесплатная историческая сводка и архивные кадры
            currentReport?.let { report ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Архивная справка • ${report.periodLabel}",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 14.sp
                            )
                            Text("БЕСПЛАТНО", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                        }

                        Text(report.summary, fontSize = 13.sp, lineHeight = 19.sp)

                        Text("Объекты рядом:", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        report.nearbyFacts.forEach { fact ->
                            Text(
                                "• $fact",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(report.archivePhotos) { photo ->
                                Box(
                                    modifier = Modifier
                                        .width(170.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.background)
                                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                                        .padding(10.dp)
                                ) {
                                    Column {
                                        Text(
                                            "${photo.year} г. • ${photo.distanceMeters} м",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(photo.title, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                        Text(
                                            photo.source,
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                        // 4. Блок съёмки и генерации «Было / Стало»
                        Text(
                            "Воссоздать это место по вашему фото",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Text(
                            "Сделайте снимок улицы или здания — ИИ перенесёт кадр в ${report.periodLabel} с опорой на найденные данные.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { cameraLauncher.launch(null) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (originalBitmap == null) "Снять фото" else "Переснять", fontSize = 12.sp)
                            }
                            if (originalBitmap == null) {
                                OutlinedButton(
                                    onClick = {
                                        originalBitmap = createDemoStreetBitmap()
                                        generatedBitmap = null
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Тест-кадр улицы", fontSize = 12.sp)
                                }
                            }
                        }

                        // Две кнопки монетизации: безлимитная локальная за 1 рекламу vs лимитированная тяжёлая за 2 рекламы
                        val deepLeft = (maxDailyDeepAds - usedDailyDeepAds).coerceAtLeast(0)

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { triggerGeneration(GenerationTier.LIGHT_LOCAL) },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary
                                )
                            ) {
                                Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (isProSubscribed) "Лёгкая генерация (Безлимит • Без рекламы)"
                                    else "Лёгкая генерация • За 1 рекламу (Безлимит)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Button(
                                onClick = { triggerGeneration(GenerationTier.DEEP_RECONSTRUCT) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Landscape, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (isProSubscribed) "Перерисовка эпохи Pro ($proCredits кр.)"
                                    else "Полная перерисовка • 2 рекламы (осталось $deepLeft/$maxDailyDeepAds)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // 5. Интерактивный слайдер «Было / Стало»
            if (originalBitmap != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                if (generatedBitmap != null) "Шторка «Было / Стало»" else "Исходный снимок",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                "ОЗУ: ${String.format("%.1f", deviceSpecs.totalRamGb)} ГБ",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        BeforeAfterComparisonBox(
                            before = originalBitmap!!,
                            after = generatedBitmap,
                            splitFraction = sliderPosition,
                            onSplitChange = { sliderPosition = it }
                        )
                    }
                }
            }
        }
    }

    // Диалог просмотра 1 или 2 рекламных роликов во время генерации
    adDialogState?.let { adState ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text(adState.title, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Рекламный блок ${adState.currentAd} из ${adState.totalAds}. " +
                            "Пока идёт ролик, нейросеть анализирует перспективу и готовит кадр эпохи..."
                    )
                    LinearProgressIndicator(
                        progress = { adState.currentAd.toFloat() / adState.totalAds.toFloat() },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {}
        )
    }

    // Диалог достижения дневного лимита тяжёлых перерисовок
    limitReachedMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { limitReachedMessage = null },
            title = { Text("Дневной лимит исчерпан", fontWeight = FontWeight.Bold) },
            text = { Text(msg) },
            confirmButton = {
                Button(onClick = {
                    limitReachedMessage = null
                    showPaywallDialog = true
                }) {
                    Text("Открыть PRO")
                }
            },
            dismissButton = {
                TextButton(onClick = { limitReachedMessage = null }) {
                    Text("Понятно")
                }
            }
        )
    }

    // Окно подписки 199 ₽/мес
    if (showPaywallDialog) {
        AlertDialog(
            onDismissRequest = { showPaywallDialog = false },
            title = { Text("ХроноКамера PRO • 199 ₽/мес", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("• Полное отключение всей рекламы")
                    Text("• Безлимитная локальная генерация атмосферы")
                    Text("• 40 кредитов глубокой ИИ-перерисовки зданий каждый месяц")
                    Text("• Сохранение коллажей «Было / Стало» в HD без водяного знака")
                }
            },
            confirmButton = {
                Button(onClick = {
                    isProSubscribed = true
                    proCredits = 40
                    showPaywallDialog = false
                }) {
                    Text("Подключить за 199 ₽")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPaywallDialog = false }) {
                    Text("Позже")
                }
            }
        )
    }
}

@Composable
private fun ModePill(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun BeforeAfterComparisonBox(
    before: Bitmap,
    after: Bitmap?,
    splitFraction: Float,
    onSplitChange: (Float) -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(260.dp)
            .clip(RoundedCornerShape(12.dp))
            .pointerInput(after) {
                if (after != null) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val fraction = (change.position.x / size.width).coerceIn(0.05f, 0.95f)
                        onSplitChange(fraction)
                    }
                }
            }
    ) {
        // Современный кадр (Стало)
        Image(
            bitmap = before.asImageBitmap(),
            contentDescription = "Сейчас",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        if (after != null) {
            // Исторический кадр (Было) слева от ползунка
            val clipWidth = maxWidth * splitFraction
            Box(
                modifier = Modifier
                    .width(clipWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp))
            ) {
                Image(
                    bitmap = after.asImageBitmap(),
                    contentDescription = "В прошлом",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(this@BoxWithConstraints.maxWidth)
                        .fillMaxHeight()
                )
            }

            // Вертикальная латунная линия-разделитель
            Box(
                modifier = Modifier
                    .offset(x = clipWidth - 1.5.dp)
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primary)
            )
            Box(
                modifier = Modifier
                    .offset(x = clipWidth - 14.dp, y = 116.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Text("↔", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
            }

            // Подписи углов
            Surface(
                color = Color.Black.copy(alpha = 0.6f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
            ) {
                Text("БЫЛО", color = Color(0xFFE2B05E), fontSize = 10.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
            }
            Surface(
                color = Color.Black.copy(alpha = 0.6f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
            ) {
                Text("СЕЙЧАС", color = Color.White, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
            }
        }
    }
}

private data class AdProgressState(
    val currentAd: Int,
    val totalAds: Int,
    val title: String
)

private fun createDemoStreetBitmap(): Bitmap {
    val bmp = Bitmap.createBitmap(640, 420, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val skyPaint = Paint().apply {
        shader = LinearGradient(0f, 0f, 0f, 240f, 0xFF4A7BB7.toInt(), 0xFFA6C8E8.toInt(), Shader.TileMode.CLAMP)
    }
    canvas.drawRect(0f, 0f, 640f, 240f, skyPaint)
    val roadPaint = Paint().apply { color = 0xFF3E4247.toInt() }
    canvas.drawRect(0f, 240f, 640f, 420f, roadPaint)
    val buildingPaint = Paint().apply { color = 0xFFD9C7B2.toInt() }
    canvas.drawRect(60f, 110f, 340f, 250f, buildingPaint)
    val roofPaint = Paint().apply { color = 0xFF7A3B2E.toInt() }
    canvas.drawRect(50f, 95f, 350f, 115f, roofPaint)
    return bmp
}
