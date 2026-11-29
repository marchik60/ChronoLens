package com.chronolens.app.model

data class HistoricalEra(
    val id: String,
    val title: String,
    val yearRange: String,
    val defaultYear: Int,
    val atmosphereHint: String
)

val AvailableEras = listOf(
    HistoricalEra("old_rus", "Допетровская эпоха", "до 1700 г.", 1650, "Деревянное зодчество, слободы, грунтовые тракты"),
    HistoricalEra("empire_18", "Российская империя XVIII в.", "1700–1800 гг.", 1775, "Уездные города, каменные храмы, гужевые повозки"),
    HistoricalEra("merchant_19", "Купеческий XIX век", "1801–1899 гг.", 1885, "Краснокирпичные мануфактуры, вывески с ятями, брусчатка"),
    HistoricalEra("silver_age", "Серебряный век", "1900–1917 гг.", 1912, "Первые трамваи, афишные тумбы, дагерротипы и сепия"),
    HistoricalEra("avant_garde", "Советский авангард", "1918–1940 гг.", 1934, "Конструктивизм, лозунги, ретро-автомобили ГАЗ-А"),
    HistoricalEra("thaw_60s", "Оттепель и 1960–70-е", "1955–1979 гг.", 1968, "Тёплая цветная плёнка «Свема», Волги ГАЗ-21, киоски Союзпечать"),
    HistoricalEra("late_ussr", "Поздний СССР и 1990-е", "1980–1999 гг.", 1989, "Выцветший Kodak, первые кооперативы, ламповая атмосфера")
)

enum class SearchRadius(val label: String, val km: Int) {
    EXACT("Точно здесь", 0),
    RADIUS_5("В радиусе 5 км", 5),
    RADIUS_10("В радиусе 10 км", 10)
}

enum class GenerationTier {
    LIGHT_LOCAL,     // За 1 рекламу (локально на смартфоне)
    DEEP_RECONSTRUCT // За 2 рекламы или Pro-кредиты (глубокая ИИ-перерисовка)
}

data class ArchivePhotoStub(
    val title: String,
    val year: Int,
    val distanceMeters: Int,
    val source: String
)

data class HistoricalReport(
    val locationTitle: String,
    val periodLabel: String,
    val summary: String,
    val nearbyFacts: List<String>,
    val archivePhotos: List<ArchivePhotoStub>
)
