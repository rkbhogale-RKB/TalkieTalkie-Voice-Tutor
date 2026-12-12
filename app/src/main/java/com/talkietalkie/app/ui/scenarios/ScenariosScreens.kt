package com.talkietalkie.app.ui.scenarios

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.talkietalkie.app.data.lessons.GuidedLesson
import com.talkietalkie.app.data.lessons.LessonItem
import com.talkietalkie.app.live.HelpLanguage
import com.talkietalkie.app.ui.theme.TalkieColors

@Composable
fun LessonsTabScreen(
    guidedLessons: List<GuidedLesson>,
    helpLanguage: HelpLanguage,
    onOpenGuidedLesson: (GuidedLesson) -> Unit,
    modifier: Modifier = Modifier
) {
    val levels = remember(guidedLessons) {
        listOf("All", "Basic", "Intermediate")
    }
    var selectedLevel by remember { mutableStateOf("All") }

    val filtered = remember(guidedLessons, selectedLevel) {
        if (selectedLevel == "All") guidedLessons else guidedLessons.filter { it.level == selectedLevel }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TalkieColors.Background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.AutoStories,
                        contentDescription = null,
                        tint = TalkieColors.IndigoPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Guided Lessons",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TalkieColors.TextPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = TalkieColors.EmeraldSoft
                    ) {
                        Text(
                            text = "${guidedLessons.size} Ready",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = TalkieColors.EmeraldSuccess,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "3-step learning: ${helpLanguage.shortLabel} grammar bite → 2-voice demo → practice",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TalkieColors.TextSecondary
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            levels.forEach { level ->
                val count = if (level == "All") guidedLessons.size else guidedLessons.count { it.level == level }
                FilterChip(
                    selected = selectedLevel == level,
                    onClick = { selectedLevel = level },
                    label = { Text("$level ($count)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = TalkieColors.IndigoSoft,
                        selectedLabelColor = TalkieColors.IndigoDeep
                    )
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = TalkieColors.IndigoSoft,
                    border = BorderStroke(1.dp, TalkieColors.IndigoPrimary.copy(alpha = 0.18f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.School,
                            contentDescription = null,
                            tint = TalkieColors.IndigoPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Learn Step by Step (No Pressure)",
                                style = MaterialTheme.typography.labelLarge,
                                color = TalkieColors.IndigoDeep
                            )
                            Text(
                                text = "Understand the rule in ${helpLanguage.displayName}, listen line-by-line to Male & Female voices, then try speaking.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TalkieColors.TextSecondary
                            )
                        }
                    }
                }
            }

            items(filtered, key = { it.id }) { lesson ->
                GuidedLessonCard(
                    lesson = lesson,
                    onClick = { onOpenGuidedLesson(lesson) }
                )
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun GuidedLessonCard(
    lesson: GuidedLesson,
    onClick: () -> Unit
) {
    val levelColors = difficultyColors(lesson.level)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = TalkieColors.Surface,
        border = BorderStroke(1.dp, TalkieColors.BorderLight)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(shape = RoundedCornerShape(8.dp), color = levelColors.first) {
                        Text(
                            text = lesson.level,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = levelColors.second,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(shape = RoundedCornerShape(8.dp), color = TalkieColors.IndigoSoft) {
                        Text(
                            text = lesson.topic,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = TalkieColors.IndigoDeep,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Surface(shape = RoundedCornerShape(50), color = TalkieColors.SurfaceMuted) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = null,
                            tint = TalkieColors.IndigoPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "3 Steps",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = TalkieColors.IndigoPrimary
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = lesson.title,
                style = MaterialTheme.typography.titleMedium,
                color = TalkieColors.TextPrimary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = lesson.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TalkieColors.TextSecondary
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Voices: ${lesson.maleName} (${lesson.maleVoice}) + ${lesson.femaleName} (${lesson.femaleVoice}) · ${lesson.dialogue.size} lines",
                style = MaterialTheme.typography.labelSmall,
                color = TalkieColors.IndigoPrimary
            )
        }
    }
}

@Composable
fun RoleplayTabScreen(
    roleplays: List<LessonItem>,
    helpLanguage: HelpLanguage,
    onStartDemoScenario: (LessonItem) -> Unit,
    modifier: Modifier = Modifier
) {
    ScenarioSectionScreen(
        title = "Roleplay",
        subtitle = "Day-to-day, interviews, office, admin & business",
        bannerTitle = "Roleplay Lab · 16 Scenarios Ready",
        bannerDescription = "Pick a category below! Basic scenes run 5–6 turns; Interview & Business scenes go 15–20+ turns with longer memory.",
        headerIcon = Icons.Rounded.TheaterComedy,
        items = roleplays,
        helpLanguage = helpLanguage,
        showCategoryChips = true,
        onStartDemoScenario = onStartDemoScenario,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScenarioSectionScreen(
    title: String,
    subtitle: String,
    bannerTitle: String,
    bannerDescription: String,
    headerIcon: ImageVector,
    items: List<LessonItem>,
    helpLanguage: HelpLanguage,
    showCategoryChips: Boolean,
    onStartDemoScenario: (LessonItem) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedItem by remember { mutableStateOf<LessonItem?>(null) }
    val categories = remember(items) {
        listOf("All") + items.map { it.category }.distinct()
    }
    var selectedCategory by remember { mutableStateOf("All") }

    val filteredItems = remember(items, selectedCategory) {
        if (selectedCategory == "All") items else items.filter { it.category == selectedCategory }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TalkieColors.Background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = headerIcon,
                        contentDescription = null,
                        tint = TalkieColors.IndigoPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = TalkieColors.TextPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = TalkieColors.AmberSoft,
                        border = BorderStroke(1.dp, TalkieColors.AmberWarn.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = "In Progress",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = TalkieColors.AmberWarn,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TalkieColors.TextSecondary
                )
            }
        }

        if (showCategoryChips && categories.size > 2) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { category ->
                    val count = if (category == "All") items.size else items.count { it.category == category }
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = category },
                        label = { Text("$category ($count)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TalkieColors.IndigoSoft,
                            selectedLabelColor = TalkieColors.IndigoDeep
                        )
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = TalkieColors.IndigoSoft,
                    border = BorderStroke(1.dp, TalkieColors.IndigoPrimary.copy(alpha = 0.18f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Construction,
                            contentDescription = null,
                            tint = TalkieColors.IndigoPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = bannerTitle,
                                style = MaterialTheme.typography.labelLarge,
                                color = TalkieColors.IndigoDeep
                            )
                            Text(
                                text = bannerDescription,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TalkieColors.TextSecondary
                            )
                        }
                    }
                }
            }

            items(filteredItems, key = { it.id }) { item ->
                ScenarioCard(
                    item = item,
                    onClick = {
                        if (!item.isComingSoon) {
                            selectedItem = item
                        }
                    }
                )
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    selectedItem?.let { item ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { selectedItem = null },
            sheetState = sheetState,
            containerColor = TalkieColors.Surface,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            ScenarioPrepSheet(
                item = item,
                helpLanguage = helpLanguage,
                onStartDemo = {
                    selectedItem = null
                    onStartDemoScenario(item)
                }
            )
        }
    }
}

@Composable
private fun ScenarioCard(
    item: LessonItem,
    onClick: () -> Unit
) {
    val diffColors = difficultyColors(item.difficulty)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (item.isComingSoon) 0.65f else 1f)
            .clip(RoundedCornerShape(20.dp))
            .clickable(enabled = !item.isComingSoon, onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = TalkieColors.Surface,
        border = BorderStroke(1.dp, TalkieColors.BorderLight)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = TalkieColors.IndigoSoft
                    ) {
                        Text(
                            text = item.track,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = TalkieColors.IndigoDeep,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = diffColors.first
                    ) {
                        Text(
                            text = item.difficulty,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = diffColors.second,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (item.isComingSoon) TalkieColors.SurfaceMuted else TalkieColors.EmeraldSoft
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (item.isComingSoon) Icons.Rounded.LockClock else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = if (item.isComingSoon) TalkieColors.TextSecondary else TalkieColors.EmeraldSuccess,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (item.isComingSoon) "Coming Soon" else item.turnRangeHint,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (item.isComingSoon) TalkieColors.TextSecondary else TalkieColors.EmeraldSuccess
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = item.scenarioTitle,
                style = MaterialTheme.typography.titleMedium,
                color = TalkieColors.TextPrimary
            )
            if (item.subtitle.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TalkieColors.TextSecondary
                )
            }
            if (item.openingVariations.size > 1 && !item.isComingSoon) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = TalkieColors.IndigoPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "${item.openingVariations.size} varied starts · ${item.durationHint}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TalkieColors.IndigoPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun ScenarioPrepSheet(
    item: LessonItem,
    helpLanguage: HelpLanguage,
    onStartDemo: () -> Unit
) {
    val diffColors = difficultyColors(item.difficulty)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = item.track,
                style = MaterialTheme.typography.labelLarge,
                color = TalkieColors.IndigoPrimary
            )
            Surface(shape = RoundedCornerShape(8.dp), color = diffColors.first) {
                Text(
                    text = "${item.difficulty} · ${item.turnRangeHint}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = diffColors.second,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        Text(
            text = item.scenarioTitle,
            style = MaterialTheme.typography.headlineSmall,
            color = TalkieColors.TextPrimary
        )
        Text(
            text = "Goal: ${item.userGoal}",
            style = MaterialTheme.typography.bodyMedium,
            color = TalkieColors.TextSecondary
        )
        Text(
            text = "Speaking with: ${item.persona}",
            style = MaterialTheme.typography.labelLarge,
            color = TalkieColors.TextPrimary
        )

        if (item.targetPhrases.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Helpful phrases to try",
                style = MaterialTheme.typography.labelLarge,
                color = TalkieColors.TextPrimary
            )
            item.targetPhrases.forEach { phrase ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = TalkieColors.Background,
                    border = BorderStroke(1.dp, TalkieColors.BorderLight)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = phrase.en,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = TalkieColors.TextPrimary
                        )
                        val hint = phrase.hintFor(helpLanguage)
                        if (hint.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = hint,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TalkieColors.TextSecondary
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        Button(
            onClick = onStartDemo,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = TalkieColors.IndigoPrimary)
        ) {
            Icon(Icons.Rounded.Mic, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Start Roleplay",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White
            )
        }
    }
}

private fun difficultyColors(difficulty: String): Pair<Color, Color> = when (difficulty.lowercase()) {
    "advanced" -> TalkieColors.CoralSoft to Color(0xFF9A3412)
    "intermediate" -> TalkieColors.AmberSoft to TalkieColors.AmberWarn
    else -> TalkieColors.EmeraldSoft to TalkieColors.EmeraldSuccess
}
