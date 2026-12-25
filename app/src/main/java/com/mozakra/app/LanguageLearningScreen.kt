package com.mozakra.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mozakra.app.ui.glass.LiquidGlassSurface

private val LanguageWhite = Color(0xFFF5F8FF)
private val LanguageMuted = Color(0xFFAAB7CC)
private val LanguageIce = Color(0xFF9CC4FF)
private val LanguageViolet = Color(0xFFAA96FF)

@Composable
fun LanguageLearningScreen(arabicUi: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("language_learning", android.content.Context.MODE_PRIVATE) }
    var selectedLanguage by remember { mutableStateOf(LearningLanguage.ENGLISH) }
    var selectedLevel by remember { mutableStateOf(LanguageLevel.A1) }
    var arabicTrack by remember { mutableStateOf(ArabicLearningTrack.NATIVE) }
    var completedIds by remember {
        mutableStateOf(prefs.getStringSet("completed_lessons", emptySet()).orEmpty().toSet())
    }
    var activeLesson by remember { mutableStateOf<LanguageLesson?>(null) }
    val lessons = remember(selectedLanguage, selectedLevel, arabicTrack) {
        LanguageLearningCatalog.lessons(selectedLanguage, selectedLevel, arabicTrack)
    }
    val progress = LanguageLearningCatalog.progress(lessons, completedIds)
    val ar = arabicUi

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        LiquidGlassSurface(modifier = Modifier.fillMaxWidth(), content = {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (ar) "رحلتك في تعلم اللغات" else "Your language journey",
                    color = LanguageWhite, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text(if (ar) "اختار اللغة وابدأ خطوة بخطوة." else "Choose a language and learn step by step.",
                    color = LanguageMuted, fontSize = 13.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Language, null, tint = LanguageIce)
                    Spacer(Modifier.width(8.dp))
                    Text(if (ar) "٤ لغات متاحة" else "4 languages available",
                        color = LanguageIce, fontWeight = FontWeight.SemiBold)
                }
            }
        })

        Text(if (ar) "اختار اللغة" else "Choose a language",
            color = LanguageWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        LearningLanguage.entries.chunked(2).forEach { rowLanguages ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowLanguages.forEach { language ->
                    val selected = selectedLanguage == language
                    LiquidGlassSurface(
                        modifier = Modifier.weight(1f).clickable {
                            selectedLanguage = language
                            activeLesson = null
                        },
                        content = {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(language.flag, fontSize = 25.sp)
                                Text(language.nativeName, color = LanguageWhite,
                                    fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(if (selected) (if (ar) "محددة" else "Selected") else (if (ar) "اختيار" else "Select"),
                                    color = if (selected) LanguageIce else LanguageMuted, fontSize = 12.sp)
                            }
                        }
                    )
                }
                if (rowLanguages.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        if (selectedLanguage == LearningLanguage.ARABIC) {
            Text(if (ar) "مسار تعلم العربية" else "Arabic learning track",
                color = LanguageWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ArabicLearningTrack.entries.forEach { track ->
                    FilterChip(selected = arabicTrack == track,
                        onClick = { arabicTrack = track; activeLesson = null },
                        label = { Text(if (ar) track.titleArabic else track.titleEnglish) })
                }
            }
        }

        Text(if (ar) "المستوى" else "Level",
            color = LanguageWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            LanguageLevel.entries.take(3).forEach { level ->
                FilterChip(selected = selectedLevel == level, onClick = { selectedLevel = level; activeLesson = null },
                    label = { Text(level.name) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            LanguageLevel.entries.drop(3).forEach { level ->
                FilterChip(selected = selectedLevel == level, onClick = { selectedLevel = level; activeLesson = null },
                    label = { Text(level.name) })
            }
        }

        if (lessons.isEmpty()) {
            LiquidGlassSurface(modifier = Modifier.fillMaxWidth(), content = {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(if (ar) "هذا المستوى قيد الإعداد" else "This level is being prepared",
                        color = LanguageWhite, fontWeight = FontWeight.Bold)
                    Text(if (ar) "المحتوى المتاح حاليًا يبدأ بمستوى A1، وسيتم توسيع المسارات تدريجيًا." else "Current lessons start at A1. More level-specific courses will be added progressively.",
                        color = LanguageMuted, fontSize = 13.sp)
                }
            })
        } else {
            LiquidGlassSurface(modifier = Modifier.fillMaxWidth(), content = {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (ar) "تقدمك في هذا المستوى" else "Your level progress",
                            color = LanguageWhite, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text("$progress%", color = LanguageIce, fontWeight = FontWeight.Bold)
                    }
                    LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth(),
                        color = LanguageIce, trackColor = Color.White.copy(alpha = .12f))
                    Text("${completedIds.count { id -> lessons.any { it.id == id } }} / ${lessons.size} " +
                        if (ar) "دروس مكتملة" else "lessons completed",
                        color = LanguageMuted, fontSize = 12.sp)
                }
            })
            Text(if (ar) "دروس المستوى A1" else "A1 lessons",
                color = LanguageWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            lessons.forEach { lesson ->
                val done = lesson.id in completedIds
                LiquidGlassSurface(modifier = Modifier.fillMaxWidth().clickable { activeLesson = lesson }, content = {
                    Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(if (ar) lesson.titleArabic else lesson.titleEnglish,
                                color = LanguageWhite, fontWeight = FontWeight.SemiBold)
                            Text(if (ar) lesson.skill.arabic else lesson.skill.english,
                                color = LanguageIce, fontSize = 12.sp)
                            Text(if (ar) lesson.descriptionArabic else lesson.descriptionEnglish,
                                color = LanguageMuted, fontSize = 12.sp)
                        }
                        Icon(if (done) Icons.Rounded.CheckCircle else Icons.Rounded.PlayArrow,
                            contentDescription = null, tint = if (done) Color(0xFF78E2C0) else LanguageIce)
                    }
                })
            }
        }

        activeLesson?.let { lesson ->
            val questions = remember(lesson.id) { LanguageQuizEngine.buildQuestions(lesson) }
            var quizIndex by remember(lesson.id) { mutableIntStateOf(0) }
            var selectedAnswer by remember(lesson.id) { mutableStateOf<String?>(null) }
            var answerChecked by remember(lesson.id) { mutableStateOf(false) }
            val question = questions.getOrNull(quizIndex)

            LiquidGlassSurface(modifier = Modifier.fillMaxWidth(), content = {
                Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    Text(if (ar) lesson.titleArabic else lesson.titleEnglish,
                        color = LanguageWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(if (ar) lesson.descriptionArabic else lesson.descriptionEnglish,
                        color = LanguageMuted, fontSize = 13.sp)
                    lesson.examples.forEach { (phrase, meaning) ->
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(phrase, color = LanguageWhite, fontWeight = FontWeight.SemiBold)
                            Text(meaning, color = LanguageIce, fontSize = 13.sp)
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = .14f))
                    Text(if (ar) "اختبر فهمك" else "Check your understanding",
                        color = LanguageWhite, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    if (question != null) {
                        Text(
                            (if (ar) "السؤال " else "Question ") + "${quizIndex + 1} / ${questions.size}",
                            color = LanguageIce, fontSize = 12.sp
                        )
                        Text(
                            if (ar) "اختر المعنى الصحيح:" else "Choose the correct meaning:",
                            color = LanguageMuted, fontSize = 13.sp
                        )
                        Text(question.prompt, color = LanguageWhite, fontSize = 19.sp,
                            fontWeight = FontWeight.Bold)
                        question.choices.forEach { choice ->
                            FilterChip(
                                selected = selectedAnswer == choice,
                                onClick = { if (!answerChecked) selectedAnswer = choice },
                                enabled = !answerChecked,
                                label = { Text(choice) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (answerChecked) {
                            val correct = LanguageQuizEngine.isCorrect(question, selectedAnswer)
                            Text(
                                if (correct) {
                                    if (ar) "إجابة صحيحة ✓" else "Correct answer ✓"
                                } else {
                                    (if (ar) "الإجابة الصحيحة: " else "Correct answer: ") + question.correctAnswer
                                },
                                color = if (correct) Color(0xFF78E2C0) else Color(0xFFFFB1A8),
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(question.explanation, color = LanguageMuted, fontSize = 12.sp)
                        }
                        Button(
                            onClick = {
                                if (!answerChecked) {
                                    answerChecked = true
                                } else if (quizIndex < questions.lastIndex) {
                                    quizIndex += 1
                                    selectedAnswer = null
                                    answerChecked = false
                                } else {
                                    completedIds = completedIds + lesson.id
                                    prefs.edit().putStringSet("completed_lessons", completedIds).apply()
                                    activeLesson = null
                                }
                            },
                            enabled = answerChecked || selectedAnswer != null,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                when {
                                    !answerChecked -> if (ar) "تحقق من الإجابة" else "Check answer"
                                    quizIndex < questions.lastIndex -> if (ar) "السؤال التالي" else "Next question"
                                    else -> if (ar) "إكمال الدرس" else "Complete lesson"
                                }
                            )
                        }
                    } else {
                        Text(if (ar) "لا توجد أسئلة لهذا الدرس بعد." else "No quiz questions are available for this lesson yet.",
                            color = LanguageMuted)
                    }
                }
            })
        }
    }
}
