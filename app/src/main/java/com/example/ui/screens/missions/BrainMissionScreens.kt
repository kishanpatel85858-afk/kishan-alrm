package com.example.ui.screens.missions

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.missions.MathMissionGenerator
import com.example.missions.TypingMissionGenerator
import com.example.model.MissionDifficulty
import com.example.ui.components.CosmicBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientButton
import com.example.ui.components.PillChip
import com.example.ui.theme.LocalExtendedColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun MathChallengeScreen(
    difficulty: MissionDifficulty,
    questionCount: Int,
    onMissionCompleted: () -> Unit
) {
    val ext = LocalExtendedColors.current
    val scope = rememberCoroutineScope()
    val total = questionCount.coerceIn(1, 10)

    var solvedCount by remember { mutableIntStateOf(0) }
    var currentProblem by remember { mutableStateOf(MathMissionGenerator.generate(difficulty)) }
    var inputText by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val shakeOffset = remember { Animatable(0f) }

    fun submitAnswer() {
        val parsed = inputText.trim().toIntOrNull()
        if (parsed == currentProblem.answer) {
            errorMessage = null
            inputText = ""
            val next = solvedCount + 1
            if (next >= total) {
                solvedCount = total
                onMissionCompleted()
            } else {
                solvedCount = next
                currentProblem = MathMissionGenerator.generate(difficulty)
            }
        } else {
            errorMessage = "Incorrect answer — alarm stays active!"
            inputText = ""
            scope.launch {
                repeat(4) { i ->
                    shakeOffset.animateTo(if (i % 2 == 0) 18f else -18f, tween(45))
                }
                shakeOffset.animateTo(0f, tween(45))
            }
        }
    }

    CosmicBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PillChip(label = "Math Challenge • ${difficulty.label}", icon = Icons.Rounded.Calculate)
                    Text(
                        text = "$solvedCount / $total",
                        style = MaterialTheme.typography.titleMedium,
                        color = ext.accentSecondary
                    )
                }
                LinearProgressIndicator(
                    progress = { solvedCount.toFloat() / total },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = ext.accentSecondary
                )
            }

            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset { IntOffset(shakeOffset.value.roundToInt(), 0) },
                highlightBorder = true
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = currentProblem.prompt,
                        style = MaterialTheme.typography.displayMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("math_question_text")
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.background.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, ext.glassBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = inputText.ifBlank { "_" },
                            style = MaterialTheme.typography.headlineLarge,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .padding(vertical = 14.dp)
                                .testTag("math_answer_display")
                        )
                    }
                    if (errorMessage != null) {
                        Text(
                            text = errorMessage!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.testTag("math_error_text")
                        )
                    }
                }
            }

            // Custom Numeric Keypad for fast wake-up entry
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("-", "0", "DEL")
                )
                rows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        row.forEach { key ->
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(58.dp)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(16.dp))
                                    .testTag("math_key_$key")
                                    .clickable {
                                        when (key) {
                                            "DEL" -> if (inputText.isNotEmpty()) inputText = inputText.dropLast(1)
                                            "-" -> if (inputText.isEmpty()) inputText = "-"
                                            else -> if (inputText.length < 7) inputText += key
                                        }
                                    },
                                color = ext.glassSurface,
                                border = BorderStroke(1.dp, ext.glassBorder),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (key == "DEL") {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                            contentDescription = "Backspace"
                                        )
                                    } else {
                                        Text(
                                            text = key,
                                            style = MaterialTheme.typography.titleLarge
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                GradientButton(
                    text = "Verify Answer",
                    icon = Icons.Rounded.Check,
                    tag = "math_submit_btn",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { submitAnswer() }
                )
            }
        }
    }
}

@Composable
fun TypingChallengeScreen(
    difficulty: MissionDifficulty,
    phraseCount: Int,
    onMissionCompleted: () -> Unit
) {
    val ext = LocalExtendedColors.current
    val scope = rememberCoroutineScope()
    val phrases = remember(difficulty, phraseCount) {
        TypingMissionGenerator.pickPhrases(difficulty, phraseCount)
    }

    var currentIndex by remember { mutableIntStateOf(0) }
    var typedText by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val shakeOffset = remember { Animatable(0f) }

    val targetPhrase = phrases.getOrElse(currentIndex) { "I am awake" }

    fun verifyTyping() {
        if (typedText == targetPhrase) {
            errorMessage = null
            typedText = ""
            if (currentIndex + 1 >= phrases.size) {
                onMissionCompleted()
            } else {
                currentIndex++
            }
        } else {
            errorMessage = "Text does not match exactly (check capitalization & punctuation)"
            scope.launch {
                repeat(4) { i ->
                    shakeOffset.animateTo(if (i % 2 == 0) 14f else -14f, tween(45))
                }
                shakeOffset.animateTo(0f, tween(45))
            }
        }
    }

    CosmicBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PillChip(label = "Typing Focus • ${difficulty.label}", icon = Icons.Rounded.Keyboard)
                Text(
                    text = "${currentIndex + 1} / ${phrases.size}",
                    style = MaterialTheme.typography.titleMedium,
                    color = ext.accentSecondary
                )
            }

            LinearProgressIndicator(
                progress = { currentIndex.toFloat() / phrases.size.coerceAtLeast(1) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = ext.accentSecondary
            )

            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset { IntOffset(shakeOffset.value.roundToInt(), 0) },
                highlightBorder = true
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Type this exact sentence:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val annotated = buildAnnotatedString {
                        targetPhrase.forEachIndexed { idx, ch ->
                            val typedChar = typedText.getOrNull(idx)
                            val color = when {
                                typedChar == null -> MaterialTheme.colorScheme.onSurface
                                typedChar == ch -> ext.success
                                else -> MaterialTheme.colorScheme.error
                            }
                            withStyle(SpanStyle(color = color, fontWeight = FontWeight.SemiBold)) {
                                append(ch)
                            }
                        }
                    }
                    Text(
                        text = annotated,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.testTag("typing_target_text")
                    )
                }
            }

            OutlinedTextField(
                value = typedText,
                onValueChange = { newValue ->
                    // Prevent single-shot full paste bypass
                    if (newValue.length - typedText.length <= 2) {
                        typedText = newValue
                        errorMessage = null
                    } else {
                        errorMessage = "Paste disabled — type character by character"
                    }
                },
                label = { Text("Type phrase here") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("typing_input_field"),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { verifyTyping() })
            )

            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.testTag("typing_error_text")
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            GradientButton(
                text = "Submit Phrase",
                icon = Icons.Rounded.Check,
                tag = "typing_submit_btn",
                modifier = Modifier.fillMaxWidth(),
                onClick = { verifyTyping() }
            )
        }
    }
}

private data class MemoryCard(
    val id: Int,
    val pairId: Int,
    val icon: ImageVector,
    val isFaceUp: Boolean = false,
    val isMatched: Boolean = false
)

@Composable
fun MemoryChallengeScreen(
    difficulty: MissionDifficulty,
    pairsCount: Int,
    onMissionCompleted: () -> Unit
) {
    val ext = LocalExtendedColors.current
    val resolvedPairs = when (difficulty) {
        MissionDifficulty.EASY -> 6
        MissionDifficulty.MEDIUM -> 8
        MissionDifficulty.HARD -> 10
    }.coerceAtMost(pairsCount.coerceIn(4, 10))

    val iconPool = remember {
        listOf(
            Icons.Rounded.Bolt,
            Icons.Rounded.Star,
            Icons.Rounded.NightsStay,
            Icons.Rounded.RocketLaunch,
            Icons.Rounded.Diamond,
            Icons.Rounded.WbSunny,
            Icons.Rounded.Psychology,
            Icons.Rounded.Alarm,
            Icons.Rounded.AutoAwesome,
            Icons.Rounded.Waves
        )
    }

    var cards by remember(resolvedPairs) {
        val chosen = iconPool.take(resolvedPairs)
        val deck = chosen.flatMapIndexed { pairIdx, icon ->
            listOf(
                MemoryCard(id = pairIdx * 2, pairId = pairIdx, icon = icon),
                MemoryCard(id = pairIdx * 2 + 1, pairId = pairIdx, icon = icon)
            )
        }.shuffled()
        mutableStateOf(deck)
    }

    var selectedIndices by remember { mutableStateOf<List<Int>>(emptyList()) }
    var isChecking by remember { mutableStateOf(false) }
    var movesCount by remember { mutableIntStateOf(0) }

    val matchedPairs = cards.count { it.isMatched } / 2

    LaunchedEffect(selectedIndices) {
        if (selectedIndices.size == 2) {
            isChecking = true
            movesCount++
            val first = cards[selectedIndices[0]]
            val second = cards[selectedIndices[1]]
            if (first.pairId == second.pairId) {
                cards = cards.mapIndexed { idx, c ->
                    if (idx in selectedIndices) c.copy(isMatched = true, isFaceUp = true) else c
                }
                selectedIndices = emptyList()
                isChecking = false
                if (cards.all { it.isMatched }) {
                    delay(250L)
                    onMissionCompleted()
                }
            } else {
                delay(650L)
                cards = cards.mapIndexed { idx, c ->
                    if (idx in selectedIndices) c.copy(isFaceUp = false) else c
                }
                selectedIndices = emptyList()
                isChecking = false
            }
        }
    }

    CosmicBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PillChip(label = "Memory Matrix • ${difficulty.label}", icon = Icons.Rounded.GridView)
                Text(
                    text = "$matchedPairs / $resolvedPairs Pairs • $movesCount Moves",
                    style = MaterialTheme.typography.labelMedium,
                    color = ext.accentSecondary
                )
            }

            LinearProgressIndicator(
                progress = { matchedPairs.toFloat() / resolvedPairs.coerceAtLeast(1) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = ext.accentSecondary
            )

            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 8.dp),
                modifier = Modifier.weight(1f)
            ) {
                itemsIndexed(cards, key = { _, item -> item.id }) { index, card ->
                    val revealed = card.isFaceUp || card.isMatched
                    Surface(
                        modifier = Modifier
                            .aspectRatio(0.85f)
                            .clip(RoundedCornerShape(16.dp))
                            .testTag("memory_card_$index")
                            .clickable(enabled = !isChecking && !revealed && selectedIndices.size < 2) {
                                cards = cards.mapIndexed { i, c ->
                                    if (i == index) c.copy(isFaceUp = true) else c
                                }
                                selectedIndices = selectedIndices + index
                            },
                        shape = RoundedCornerShape(16.dp),
                        color = when {
                            card.isMatched -> ext.success.copy(alpha = 0.25f)
                            revealed -> ext.accentPrimary.copy(alpha = 0.30f)
                            else -> ext.glassSurface
                        },
                        border = BorderStroke(
                            width = 1.5.dp,
                            color = when {
                                card.isMatched -> ext.success
                                revealed -> ext.accentSecondary
                                else -> ext.glassBorder
                            }
                        )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (revealed) {
                                Icon(
                                    imageVector = card.icon,
                                    contentDescription = "Memory symbol",
                                    tint = if (card.isMatched) ext.success else ext.accentSecondary,
                                    modifier = Modifier.size(34.dp)
                                )
                            } else {
                                Text(
                                    text = "?",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
