package com.mozakra.app

import com.mozakra.app.ui.glass.LiquidGlassSurface
import com.mozakra.app.ui.glass.ExhaleGlassPageSheet
import com.mozakra.app.ui.glass.ExhaleGlassSettingsGroup
import com.mozakra.app.ui.glass.ExhaleGlassSettingsItem
import com.mozakra.app.ui.glass.ExhaleGlassDialog
import com.mozakra.app.ui.glass.ExhaleGlassCircleButton
import com.mozakra.app.ui.glass.glassPlate
import com.mozakra.app.ui.glass.LocalGlassIntensity
import com.mozakra.app.ui.glass.LocalGlassReducedTransparency
import com.mozakra.app.ui.glass.LocalLiquidGlassBackdrop
import com.mozakra.app.ui.glass.backdrop.backdrops.LocalBackdropNestingDepth
import com.mozakra.app.ui.glass.material.GlassRole
import com.mozakra.app.ui.glass.backdrop.backdrops.rememberLayerBackdrop
import com.mozakra.app.ui.glass.backdrop.backdrops.layerBackdrop
import androidx.compose.ui.graphics.layer.drawLayer
import com.mozakra.app.ui.motion.MotionTokens
import androidx.compose.animation.core.animateFloatAsState

import android.os.Bundle
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import android.content.Intent
import android.provider.OpenableColumns
import android.speech.tts.TextToSpeech
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import android.net.Uri
import android.os.Handler
import android.os.Looper
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Night = Color(0xFF070B16)
private val Ice = Color(0xFF9CC4FF)
private val Aqua = Color(0xFF75E4F4)
private val Violet = Color(0xFFAA96FF)
private val Mint = Color(0xFF78E2C0)
private val Muted = Color(0xFFAAB7CC)
private val White = Color(0xFFF5F8FF)

private fun label(ar: String, en: String, arabic: Boolean) = if (arabic) ar else en

private fun recordStudyActivity(context: Context, activityType: String) {
    val prefs = context.getSharedPreferences("study_community", Context.MODE_PRIVATE)
    val today = java.time.LocalDate.now().toEpochDay()
    val existing = prefs.getStringSet("activity_days", emptySet())
        ?.mapNotNull { it.toLongOrNull() }?.toSet().orEmpty()
    val updated = StudyActivityTracker.recordDay(existing, today)
    prefs.edit().putStringSet("activity_days", updated.map { it.toString() }.toSet()).apply()

    // Sync points only after the student has explicitly joined or created a cloud group.
    if (prefs.getBoolean("cloud_group_sync_enabled", false)) {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching {
                StudyGroupClient.list(context.applicationContext).forEach { group ->
                    StudyGroupClient.recordActivity(context.applicationContext, group.groupId, activityType)
                }
            }
        }
    }
}

private fun loadTopicPerformance(prefs: android.content.SharedPreferences): Map<String, TopicPerformance> =
    prefs.getStringSet("topics", emptySet()).orEmpty().associateWith { topic ->
        TopicPerformance(
            attempts = prefs.getInt("attempts_$topic", 0).coerceAtLeast(0),
            correct = prefs.getInt("correct_$topic", 0).coerceAtLeast(0)
        )
    }

private data class PdfReadResult(
    val text: String,
    val ocrUnavailable: Boolean
)

private fun extractPlainText(context: Context, uri: Uri): PdfReadResult {
    val output = StringBuilder()
    val input = context.contentResolver.openInputStream(uri)
        ?: throw IllegalStateException("Unable to open this text file.")
    input.use { stream ->
        InputStreamReader(stream, Charsets.UTF_8).buffered().use { reader ->
            val buffer = CharArray(4096)
            var remaining = 100_000
            while (remaining > 0) {
                val count = reader.read(buffer, 0, minOf(buffer.size, remaining))
                if (count < 0) break
                output.append(buffer, 0, count)
                remaining -= count
            }
        }
    }
    return PdfReadResult(
        preparePlainTextSource(output.toString()),
        ocrUnavailable = false
    )
}

private fun ensureArabicTessdata(context: Context): File {
    val dataRoot = File(context.filesDir, "tesseract")
    val tessdataDir = File(dataRoot, "tessdata")
    val modelFile = File(tessdataDir, "ara.traineddata")
    if (modelFile.exists() && modelFile.length() > 100_000L) return dataRoot

    if (!tessdataDir.exists() && !tessdataDir.mkdirs()) {
        throw IllegalStateException("Could not create the OCR data directory.")
    }
    val temporaryFile = File(tessdataDir, "ara.traineddata.download")
    val connection = (URL("https://raw.githubusercontent.com/tesseract-ocr/tessdata_fast/main/ara.traineddata")
        .openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 30_000
        instanceFollowRedirects = true
        requestMethod = "GET"
    }
    try {
        connection.connect()
        if (connection.responseCode !in 200..299) {
            throw IllegalStateException("Arabic OCR model download failed (HTTP ${connection.responseCode}).")
        }
        val expectedLength = connection.contentLengthLong
        if (expectedLength > 20_000_000L) {
            throw IllegalStateException("Arabic OCR model is larger than expected.")
        }
        connection.inputStream.use { input ->
            FileOutputStream(temporaryFile).use { output ->
                val buffer = ByteArray(8192)
                var totalBytes = 0L
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    totalBytes += count
                    if (totalBytes > 20_000_000L) {
                        throw IllegalStateException("Arabic OCR model exceeds the 20 MB download limit.")
                    }
                    output.write(buffer, 0, count)
                }
            }
        }
        if (temporaryFile.length() < 100_000L ||
            (expectedLength > 0L && temporaryFile.length() != expectedLength)) {
            throw IllegalStateException("Arabic OCR model download was incomplete.")
        }
        if (modelFile.exists() && !modelFile.delete()) {
            throw IllegalStateException("Could not replace the previous OCR model.")
        }
        if (!temporaryFile.renameTo(modelFile)) {
            throw IllegalStateException("Could not install the Arabic OCR model.")
        }
    } finally {
        connection.disconnect()
        if (temporaryFile.exists()) temporaryFile.delete()
    }
    return dataRoot
}

private fun extractPdfText(context: Context, uri: Uri): PdfReadResult {
    PDFBoxResourceLoader.init(context.applicationContext)
    val output = StringBuilder()
    var ocrUnavailable = false
    var arabicOcr: TessBaseAPI? = null
    val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    val descriptor = runCatching {
        context.contentResolver.openFileDescriptor(uri, "r")
    }.getOrNull()
    val renderer = runCatching {
        descriptor?.let { PdfRenderer(it) }
    }.getOrNull()

    try {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Unable to open this PDF.")
        input.use { stream ->
            PDDocument.load(stream).use { document ->
                val stripper = PDFTextStripper()
                for (pageNumber in 1..document.numberOfPages) {
                    stripper.startPage = pageNumber
                    stripper.endPage = pageNumber
                    var pageText = stripper.getText(document).trim()
                    var usedOcr = false

                    if (pageText.isBlank()) {
                        val renderedText = runCatching {
                            val pdfPage = renderer?.openPage(pageNumber - 1)
                                ?: throw IllegalStateException("PDF page renderer is unavailable.")
                            pdfPage.use { page ->
                                val longestSide = maxOf(page.width, page.height).coerceAtLeast(1)
                                val renderScale = minOf(2f, 2048f / longestSide.toFloat())
                                val bitmap = Bitmap.createBitmap(
                                    (page.width * renderScale).toInt().coerceAtLeast(1),
                                    (page.height * renderScale).toInt().coerceAtLeast(1),
                                    Bitmap.Config.ARGB_8888
                                )
                                try {
                                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                    val latinText = runCatching {
                                        Tasks.await(recognizer.process(InputImage.fromBitmap(bitmap, 0))).text.trim()
                                    }.getOrDefault("")
                                    val arabicText = runCatching {
                                        val tess = arabicOcr ?: TessBaseAPI().also { api ->
                                            val dataRoot = ensureArabicTessdata(context.applicationContext)
                                            if (!api.init(dataRoot.absolutePath + File.separator, "ara")) {
                                                api.recycle()
                                                throw IllegalStateException("Could not initialize Arabic OCR.")
                                            }
                                            arabicOcr = api
                                        }
                                        tess.setImage(bitmap)
                                        tess.getUTF8Text().orEmpty().trim()
                                    }.onFailure {
                                        ocrUnavailable = true
                                    }.getOrDefault("")
                                    val hasArabic = arabicText.count { it in '\u0600'..'\u06FF' } >= 4
                                    listOf(latinText, arabicText.takeIf { hasArabic })
                                        .filterNotNull().filter { it.isNotBlank() }.distinct()
                                        .joinToString("\n")
                                } finally {
                                    bitmap.recycle()
                                }
                            }
                        }
                        if (renderedText.isSuccess) {
                            pageText = renderedText.getOrNull().orEmpty().trim()
                            usedOcr = pageText.isNotBlank()
                        } else {
                            ocrUnavailable = true
                        }
                    }

                    if (pageText.isNotBlank()) {
                        output.append("\n[صفحة ").append(pageNumber).append("]")
                        if (usedOcr) output.append("[OCR]")
                        output.append("\n").append(pageText).append("\n")
                    }
                    if (output.length >= 30000) break
                }
            }
        }
    } finally {
        runCatching { renderer?.close() }
        runCatching { descriptor?.close() }
        runCatching { recognizer.close() }
        runCatching { arabicOcr?.recycle() }
    }
    return PdfReadResult(output.toString().take(30000), ocrUnavailable)
}

private fun decodeImageForOcr(context: Context, uri: Uri): Bitmap {
    // Read dimensions first so very large camera photos are not decoded at full size.
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        ?: throw IllegalStateException("Could not inspect the selected image.")
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
        throw IllegalStateException("The selected file is not a supported image.")
    }

    // 2560px keeps text readable for OCR while limiting memory use on phones.
    val maxDimension = 2560
    var sampleSize = 1
    while (maxOf(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize) > maxDimension) {
        sampleSize *= 2
    }
    val options = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    return context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, options)
    } ?: throw IllegalStateException("Could not decode the selected image.")
}

private fun extractImageText(context: Context, uri: Uri): PdfReadResult {
    val bitmap = decodeImageForOcr(context, uri)
    val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    var tess: TessBaseAPI? = null
    var arabicUnavailable = false
    return try {
        val latinText = runCatching {
            Tasks.await(recognizer.process(InputImage.fromBitmap(bitmap, 0))).text.trim()
        }.getOrDefault("")
        val arabicText = runCatching {
            val api = TessBaseAPI().also {
                val root = ensureArabicTessdata(context.applicationContext)
                if (!it.init(root.absolutePath + File.separator, "ara")) {
                    it.recycle()
                    throw IllegalStateException("Could not initialize Arabic OCR.")
                }
                tess = it
            }
            api.setImage(bitmap)
            api.getUTF8Text().orEmpty().trim()
        }.onFailure { arabicUnavailable = true }.getOrDefault("")
        val hasArabic = arabicText.count { it in '\u0600'..'\u06FF' } >= 3
        val combined = listOf(latinText, arabicText.takeIf { hasArabic })
            .filterNotNull().filter { it.isNotBlank() }.distinct().joinToString("\n")
        PdfReadResult(if (combined.isBlank()) "" else "[صفحة 1][OCR]\n$combined", arabicUnavailable)
    } finally {
        runCatching { recognizer.close() }
        runCatching { tess?.recycle() }
        bitmap.recycle()
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(7, 11, 22)
        window.navigationBarColor = android.graphics.Color.rgb(7, 11, 22)
        setContent { MozakraApp() }
    }
}

@Composable
private fun MozakraApp() {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var route by remember { mutableStateOf("home") }
    val appSettingsPrefs = remember { context.getSharedPreferences("app_settings", Context.MODE_PRIVATE) }
    var arabic by remember { mutableStateOf(appSettingsPrefs.getBoolean("arabic", true)) }
    var glassIntensity by remember {
        mutableFloatStateOf(appSettingsPrefs.getFloat("glass_intensity", 0.35f).coerceIn(0f, 1f))
    }
    var reduceGlassTransparency by remember {
        mutableStateOf(appSettingsPrefs.getBoolean("reduce_glass_transparency", false))
    }
    var flashIndex by remember { mutableIntStateOf(0) }
    var showFlashAnswer by remember { mutableStateOf(false) }
    val reviewPrefs = remember { context.getSharedPreferences("flashcard_review", Context.MODE_PRIVATE) }
    var flashDueTimes by remember {
        mutableStateOf((0 until flashQuestions.size).associateWith { reviewPrefs.getLong("due_$it", 0L) })
    }
    val plannerPrefs = remember { context.getSharedPreferences("study_planner", Context.MODE_PRIVATE) }
    val defaultPlannerTasks = listOf(
        "Review Anatomy lecture",
        "Solve 20 Physiology questions",
        "Review flashcards",
        "Read Biochemistry summary"
    )
    var plannerTasks by remember {
        mutableStateOf(plannerPrefs.getString("tasks", null)?.split("\n")
            ?.filter { it.isNotBlank() } ?: defaultPlannerTasks)
    }
    var completedTasks by remember {
        mutableStateOf(plannerPrefs.getStringSet("completed", emptySet())?.toSet() ?: emptySet())
    }
    var plannerAiPlan by remember { mutableStateOf(plannerPrefs.getString("ai_plan", "").orEmpty()) }
    var plannerAiBusy by remember { mutableStateOf(false) }
    var plannerAiError by remember { mutableStateOf<String?>(null) }
    val quizStatsPrefs = remember { context.getSharedPreferences("quiz_stats", Context.MODE_PRIVATE) }
    var quizAttempts by remember { mutableIntStateOf(quizStatsPrefs.getInt("attempts", 0)) }
    var quizCorrect by remember { mutableIntStateOf(quizStatsPrefs.getInt("correct", 0)) }
    val topicStatsPrefs = remember { context.getSharedPreferences("quiz_topic_stats", Context.MODE_PRIVATE) }
    var topicPerformance by remember { mutableStateOf(loadTopicPerformance(topicStatsPrefs)) }
    var quizAnswer by remember { mutableIntStateOf(-1) }
    var quizChecked by remember { mutableStateOf(false) }
    var quizIndex by remember { mutableIntStateOf(0) }
    val missedQuizPrefs = remember { context.getSharedPreferences("quiz_missed", Context.MODE_PRIVATE) }
    var missedQuestionIds by remember {
        mutableStateOf(missedQuizPrefs.getStringSet("question_ids", emptySet())
            ?.mapNotNull { it.toIntOrNull() }?.toSet() ?: emptySet())
    }
    var quizOrder by remember { mutableStateOf(quizQuestions.indices.toList()) }
    var activeQuizQuestions by remember { mutableStateOf(quizQuestions) }
    var sourceQuizActive by remember { mutableStateOf(false) }
    var sourceQuizMessage by remember { mutableStateOf<String?>(null) }
    var reviewingMissed by remember { mutableStateOf(false) }
    var chatText by remember { mutableStateOf("") }
    var chatSent by remember { mutableStateOf(false) }
    var pdfAnswer by remember { mutableStateOf("") }
    var pdfSummary by remember { mutableStateOf("") }
    var pdfQuestions by remember { mutableStateOf("") }
    var pdfExamAnalysis by remember { mutableStateOf("") }
    var pdfAudioLesson by remember { mutableStateOf("") }
    var pdfAiBusy by remember { mutableStateOf(false) }
    var pdfAiError by remember { mutableStateOf<String?>(null) }
    var selectedPdf by remember { mutableStateOf<String?>(null) }
    var pdfText by remember { mutableStateOf("") }
    var pdfLoading by remember { mutableStateOf(false) }
    var pdfError by remember { mutableStateOf<String?>(null) }
    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pdfText = ""
            pdfAnswer = ""
            pdfSummary = ""
            pdfQuestions = ""
            pdfExamAnalysis = ""
            pdfAudioLesson = ""
            chatSent = false
            pdfError = null
            pdfLoading = true
            // Keep access to the chosen document after the picker closes or the app restarts.
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val displayName = runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (column >= 0) cursor.getString(column) else null
                        } else null
                    }
            }.getOrNull()
            val lectureTitle = displayName?.takeIf { it.isNotBlank() } ?: "study-document.pdf"
            selectedPdf = lectureTitle
            Thread {
                val result = runCatching {
                    extractPdfText(context.applicationContext, uri)
                }
                val librarySaveError = result.getOrNull()?.takeIf { it.text.isNotBlank() }?.let { readResult ->
                    runCatching {
                        LocalLectureLibrary.save(context.applicationContext, lectureTitle, readResult.text, "application/pdf")
                    }.exceptionOrNull()?.message
                }
                Handler(Looper.getMainLooper()).post {
                    pdfLoading = false
                    result.onSuccess { readResult ->
                        pdfText = readResult.text
                        if (readResult.ocrUnavailable) {
                            pdfError = "Some scanned pages could not be read. Arabic OCR downloads its language model the first time and needs an internet connection for that initial setup."
                        } else if (readResult.text.isBlank()) {
                            pdfError = "No readable text was found in this PDF. Scanned pages may need clearer images."
                        }
                        if (librarySaveError != null) {
                            pdfError = listOfNotNull(pdfError, "Library save: $librarySaveError").joinToString("\n")
                        }
                    }.onFailure {
                        pdfError = it.localizedMessage ?: "Could not read this PDF."
                    }
                }
            }.start()
        } else {
            selectedPdf = null
            pdfText = ""
            pdfLoading = false
            pdfError = null
        }
    }

    val textPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pdfText = ""
            pdfAnswer = ""
            pdfSummary = ""
            pdfQuestions = ""
            pdfExamAnalysis = ""
            pdfAudioLesson = ""
            pdfSummary = ""
            pdfExamAnalysis = ""
            chatSent = false
            pdfError = null
            pdfLoading = true
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val lectureTitle = runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (column >= 0) cursor.getString(column) else null
                        } else null
                    }
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: "study-notes.txt"
            selectedPdf = lectureTitle
            Thread {
                val result = runCatching {
                    val mimeType = context.contentResolver.getType(uri)
                    val extracted = StudyDocumentImporter.read(
                        context.applicationContext, uri, lectureTitle, mimeType
                    )
                    PdfReadResult(preparePlainTextSource(extracted), ocrUnavailable = false)
                }
                val librarySaveError = result.getOrNull()?.takeIf { it.text.isNotBlank() }?.let { readResult ->
                    runCatching {
                        LocalLectureLibrary.save(context.applicationContext, lectureTitle, readResult.text, context.contentResolver.getType(uri) ?: "text/plain")
                    }.exceptionOrNull()?.message
                }
                Handler(Looper.getMainLooper()).post {
                    pdfLoading = false
                    result.onSuccess { readResult ->
                        pdfText = readResult.text
                        if (readResult.text.isBlank()) {
                            pdfError = "The selected text file is empty."
                        }
                        if (librarySaveError != null) {
                            pdfError = listOfNotNull(pdfError, "Library save: $librarySaveError").joinToString("\n")
                        }
                    }.onFailure { pdfError = it.localizedMessage ?: "Could not read this text file." }
                }
            }.start()
        }
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pdfText = ""
            pdfAnswer = ""
            pdfSummary = ""
            pdfQuestions = ""
            pdfExamAnalysis = ""
            pdfAudioLesson = ""
            pdfSummary = ""
            chatSent = false
            pdfError = null
            pdfLoading = true
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val displayName = runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (column >= 0) cursor.getString(column) else null
                        } else null
                    }
            }.getOrNull()
            val imageTitle = displayName?.takeIf { it.isNotBlank() } ?: "study-image"
            selectedPdf = imageTitle
            Thread {
                val result = runCatching { extractImageText(context.applicationContext, uri) }
                val librarySaveError = result.getOrNull()?.takeIf { it.text.isNotBlank() }?.let { readResult ->
                    runCatching {
                        LocalLectureLibrary.save(
                            context.applicationContext,
                            imageTitle,
                            readResult.text,
                            context.contentResolver.getType(uri) ?: "image/*"
                        )
                    }.exceptionOrNull()?.localizedMessage
                }
                Handler(Looper.getMainLooper()).post {
                    pdfLoading = false
                    result.onSuccess { readResult ->
                        pdfText = readResult.text
                        if (readResult.text.isBlank()) {
                            pdfError = "لم يتم العثور على نص واضح في الصورة. جرّب صورة أوضح."
                        } else if (readResult.ocrUnavailable) {
                            pdfError = "تم استخراج النص المتاح، لكن قد لا يكون OCR العربي جاهزًا بعد."
                        }
                        if (librarySaveError != null) {
                            pdfError = listOfNotNull(pdfError, "Library save: $librarySaveError").joinToString("\n")
                        }
                    }.onFailure { pdfError = it.localizedMessage ?: "Could not read this image." }
                }
            }.start()
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = Ice, secondary = Aqua, background = Night)) {
        CompositionLocalProvider(
            LocalLayoutDirection provides if (arabic) LayoutDirection.Rtl else LayoutDirection.Ltr,
            LocalGlassIntensity provides glassIntensity,
            LocalGlassReducedTransparency provides reduceGlassTransparency
        ) {
            // Record only the animated background as the optical source.
            // Glass surfaces sample this layer, so blur/refraction bend the pixels
            // behind each surface instead of rendering a translucent flat tint.
            val glassBackdrop = rememberLayerBackdrop()
            // The dock samples the actual page content, while page panels keep the clean ambient source.
            val pageBackdrop = rememberLayerBackdrop {
                // Composite the ambient artwork with the page subtree before glass samples it.
                // Without this base layer, transparent gaps in the page are sampled as empty pixels.
                drawLayer(glassBackdrop.graphicsLayer)
                drawContent()
            }
            Box(Modifier.fillMaxSize().background(Night)) {
                Box(Modifier.matchParentSize().layerBackdrop(glassBackdrop)) {
                    CompositionLocalProvider(LocalBackdropNestingDepth provides (LocalBackdropNestingDepth.current + 1)) {
                        AmbientBackdrop()
                    }
                }
                // Page surfaces sample the independent ambient capture, never the page
                // capture that is currently recording their own RenderNodes.
                CompositionLocalProvider(
                    LocalLiquidGlassBackdrop provides glassBackdrop
                ) {
                val mainTab = route in listOf("home", "library", "progress", "settings")
                Scaffold(
                    containerColor = Color.Transparent,
                    bottomBar = {
                        if (mainTab) {
                            CompositionLocalProvider(
                                LocalLiquidGlassBackdrop provides pageBackdrop,
                                LocalBackdropNestingDepth provides (LocalBackdropNestingDepth.current + 1)
                            ) {
                                FloatingNavigation(route, arabic) { route = it }
                            }
                        }
                    }
                ) { insets ->
                    Column(
                        Modifier.fillMaxSize()
                            .padding(bottom = insets.calculateBottomPadding())
                            .layerBackdrop(pageBackdrop)
                    ) {
                        CompositionLocalProvider(LocalBackdropNestingDepth provides (LocalBackdropNestingDepth.current + 1)) {
                        if (route !in listOf("home", "library", "progress", "settings")) {
                            GlassPanel(
                                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                                materialRole = GlassRole.Header
                            ) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ExhaleGlassCircleButton(onClick = { route = "home" }, size = 40.dp) {
                                        Icon(Icons.Rounded.ArrowBack, null, tint = White)
                                    }
                                    Text(
                                        when (route) {
                                            "pdf" -> label("اسأل ملفك", "Ask your PDF", arabic)
                                            "flashcards" -> label("فلاش كارد", "Flashcards", arabic)
                                            "quiz" -> label("اختبر نفسك", "Self-test", arabic)
                                            "planner" -> label("خطة المذاكرة", "Study plan", arabic)
                                            "tutor" -> label("المعلم الذكي", "AI tutor", arabic)
                                            "groups" -> label("مجتمع المذاكرة", "Study community", arabic)
                                            "compare" -> label("قارن محاضرتين", "Compare lectures", arabic)
                                            "notes" -> label("ملاحظاتي", "My notes", arabic)
                                            "focus" -> label("مؤقت التركيز", "Focus timer", arabic)
                                            "mycards" -> label("بطاقاتي", "My flashcards", arabic)
                                            "languages" -> label("تعلم اللغات", "Language learning", arabic)
                                            "resources" -> label("مكتبة مواد الطلاب", "Student resources", arabic)
                                            "profile" -> label("حسابي", "My account", arabic)
                                            else -> "Mozakra"
                                        },
                                        color = White, fontSize = 18.sp, fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        AnimatedContent(
                            targetState = route,
                            transitionSpec = {
                                if (initialState in setOf("home", "library", "progress", "settings") &&
                                    targetState in setOf("home", "library", "progress", "settings")) {
                                    androidx.compose.animation.EnterTransition.None togetherWith
                                        androidx.compose.animation.ExitTransition.None
                                } else {
                                    fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                                }
                            },
                            label = "exhale-page-transition"
                        ) { destination ->
                        when (destination) {
                            "home" -> HomeScreen(arabic, Modifier.weight(1f), { route = it })
                            "library" -> LibraryScreen(arabic, Modifier.weight(1f), { route = it }) { lecture ->
                                runCatching { LocalLectureLibrary.read(context, lecture) }
                                    .onSuccess { text ->
                                        selectedPdf = lecture.title
                                        pdfText = text
                                        pdfSummary = ""
                                        pdfExamAnalysis = ""
                                        pdfAnswer = ""
                                        chatText = ""
                                        chatSent = false
                                        pdfError = null
                                        route = "pdf"
                                    }
                                    .onFailure {
                                        android.widget.Toast.makeText(
                                            context,
                                            label("تعذر فتح المحاضرة المحفوظة", "Could not open saved lecture", arabic),
                                            android.widget.Toast.LENGTH_LONG
                                        ).show()
                                    }
                            }
                            "progress" -> ProgressScreen(
                                arabic, Modifier.weight(1f), completedTasks.size, plannerTasks.size,
                                (0 until flashQuestions.size).count { reviewPrefs.getBoolean("reviewed_$it", false) }, quizAttempts, quizCorrect,
                                topicPerformance
                            )
                            "settings" -> SettingsScreen(
                                arabic, Modifier.weight(1f), glassIntensity,
                                {
                                    arabic = it
                                    appSettingsPrefs.edit().putBoolean("arabic", it).apply()
                                },
                                {
                                    glassIntensity = it
                                    appSettingsPrefs.edit().putFloat("glass_intensity", it).apply()
                                },
                                { route = "profile" },
                                reduceGlassTransparency,
                                {
                                    reduceGlassTransparency = it
                                    appSettingsPrefs.edit().putBoolean("reduce_glass_transparency", it).apply()
                                }
                            )
                            "flashcards" -> FlashcardsScreen(
                                arabic, flashIndex, showFlashAnswer, flashDueTimes[flashIndex] ?: 0L,
                                { showFlashAnswer = !showFlashAnswer },
                                { flashIndex = (flashIndex + 1) % flashQuestions.size; showFlashAnswer = false },
                                { intervalMillis ->
                                    recordStudyActivity(context, "flashcard")
                                    val dueAt = System.currentTimeMillis() + intervalMillis
                                    reviewPrefs.edit()
                                        .putLong("due_$flashIndex", dueAt)
                                        .putBoolean("reviewed_$flashIndex", true)
                                        .apply()
                                    flashDueTimes = flashDueTimes + (flashIndex to dueAt)
                                    flashIndex = (flashIndex + 1) % flashQuestions.size
                                    showFlashAnswer = false
                                }
                            )
                            "quiz" -> QuizScreen(
                                arabic, quizIndex, quizOrder, activeQuizQuestions, pdfText, quizAnswer, quizChecked,
                                if (sourceQuizActive) 0 else missedQuestionIds.size, reviewingMissed,
                                sourceQuizActive, sourceQuizMessage,
                                onGenerateSourceQuiz = {
                                    val generated = SourceQuizEngine.generate(pdfText)
                                    if (generated.isEmpty()) {
                                        sourceQuizMessage = if (arabic)
                                            "لم نعثر على جمل كافية أو مصطلحات مناسبة في الملف لإنشاء اختبار موثوق."
                                        else "Not enough suitable source sentences or terms were found to build a reliable quiz."
                                    } else {
                                        activeQuizQuestions = generated.map { item ->
                                            val answerIndex = item.options.indexOf(item.correctAnswer)
                                            QuizQuestion(
                                                questionArabic = item.prompt,
                                                questionEnglish = item.prompt,
                                                optionsArabic = item.options,
                                                optionsEnglish = item.options,
                                                correctIndex = answerIndex,
                                                explanationArabic = "المصدر: صفحة ${item.page}. السؤال مبني على جملة من ملفك.",
                                                explanationEnglish = "Source: page ${item.page}. This question is based on a sentence in your document.",
                                                sourcePage = item.page
                                            )
                                        }
                                        quizOrder = activeQuizQuestions.indices.toList()
                                        sourceQuizActive = true
                                        sourceQuizMessage = if (arabic)
                                            "تم إنشاء ${generated.size} سؤالًا من محتوى الملف."
                                        else "${generated.size} questions generated from your document."
                                        reviewingMissed = false
                                        quizIndex = 0
                                        quizAnswer = -1
                                        quizChecked = false
                                    }
                                },
                                { quizAnswer = it; quizChecked = false },
                                {
                                    if (!quizChecked) {
                                        recordStudyActivity(context, "quiz")
                                        val questionId = quizOrder[quizIndex]
                                        val currentQuestion = activeQuizQuestions[questionId]
                                        val wasCorrect = quizAnswer == currentQuestion.correctIndex
                                        topicPerformance = StudyAnalytics.recordAttempt(
                                            topicPerformance, currentQuestion.topic, wasCorrect
                                        )
                                        val topicResult = topicPerformance.getValue(currentQuestion.topic)
                                        topicStatsPrefs.edit()
                                            .putStringSet("topics", topicPerformance.keys)
                                            .putInt("attempts_${currentQuestion.topic}", topicResult.attempts)
                                            .putInt("correct_${currentQuestion.topic}", topicResult.correct)
                                            .apply()
                                        quizAttempts += 1
                                        if (wasCorrect) {
                                            quizCorrect += 1
                                            if (!sourceQuizActive) missedQuestionIds = missedQuestionIds - questionId
                                        } else if (!sourceQuizActive) {
                                            missedQuestionIds = missedQuestionIds + questionId
                                        }
                                        if (!sourceQuizActive) {
                                            missedQuizPrefs.edit().putStringSet(
                                                "question_ids", missedQuestionIds.map { it.toString() }.toSet()
                                            ).apply()
                                        }
                                        quizStatsPrefs.edit()
                                            .putInt("attempts", quizAttempts)
                                            .putInt("correct", quizCorrect)
                                            .apply()
                                    }
                                    quizChecked = true
                                },
                                {
                                    if (quizIndex >= quizOrder.lastIndex) {
                                        activeQuizQuestions = quizQuestions
                                        sourceQuizActive = false
                                        sourceQuizMessage = null
                                        quizOrder = quizQuestions.indices.toList()
                                        reviewingMissed = false
                                        quizIndex = 0
                                    } else {
                                        quizIndex += 1
                                    }
                                    quizAnswer = -1
                                    quizChecked = false
                                },
                                {
                                    if (missedQuestionIds.isNotEmpty()) {
                                        quizOrder = missedQuestionIds.sorted()
                                        reviewingMissed = true
                                        quizIndex = 0
                                        quizAnswer = -1
                                        quizChecked = false
                                    }
                                },
                                {
                                    activeQuizQuestions = quizQuestions
                                    sourceQuizActive = false
                                    sourceQuizMessage = null
                                    quizOrder = quizQuestions.indices.toList()
                                    reviewingMissed = false
                                    quizIndex = 0
                                    quizAnswer = -1
                                    quizChecked = false
                                }
                            )
                            "planner" -> PlannerScreen(
                                arabic, plannerTasks, completedTasks,
                                topicPerformance = topicPerformance,
                                aiPlan = plannerAiPlan,
                                aiBusy = plannerAiBusy,
                                aiError = plannerAiError,
                                onGenerateAiPlan = { source ->
                                    if (!plannerAiBusy) {
                                        plannerAiBusy = true
                                        plannerAiError = null
                                        coroutineScope.launch {
                                            runCatching {
                                                StudyAssistantClient.run(
                                                    context, StudyAssistantTask.STUDY_PLAN, source,
                                                    if (arabic) "ar" else "en"
                                                ).answer
                                            }.onSuccess {
                                                plannerAiPlan = it
                                                plannerPrefs.edit().putString("ai_plan", it).apply()
                                                recordStudyActivity(context, "planner")
                                            }.onFailure {
                                                plannerAiError = it.localizedMessage ?: "Could not generate the AI study plan."
                                            }
                                            plannerAiBusy = false
                                        }
                                    }
                                },
                                onToggle = { task, checked ->
                                    if (checked) recordStudyActivity(context, "planner")
                                    completedTasks = if (checked) completedTasks + task else completedTasks - task
                                    plannerPrefs.edit().putStringSet("completed", completedTasks).apply()
                                },
                                onAdd = { task ->
                                    if (task.isNotBlank() && task !in plannerTasks) {
                                        plannerTasks = plannerTasks + task.trim()
                                        plannerPrefs.edit().putString("tasks", plannerTasks.joinToString("\n")).apply()
                                    }
                                },
                                onRemove = { task ->
                                    plannerTasks = plannerTasks - task
                                    completedTasks = completedTasks - task
                                    plannerPrefs.edit()
                                        .putString("tasks", plannerTasks.joinToString("\n"))
                                        .putStringSet("completed", completedTasks)
                                        .apply()
                                },
                                onReplaceGeneratedPlan = { generated ->
                                    val retained = plannerTasks.filterNot { it.startsWith("[AUTO_PLAN] ") }
                                    val nextTasks = retained + generated
                                    val nextCompleted = completedTasks.intersect(retained.toSet())
                                    plannerTasks = nextTasks
                                    completedTasks = nextCompleted
                                    plannerPrefs.edit()
                                        .putString("tasks", nextTasks.joinToString("\n"))
                                        .putStringSet("completed", nextCompleted)
                                        .apply()
                                }
                            )
                            "pdf" -> AskPdfScreen(
                                arabic, chatText,
                                { chatText = it; chatSent = false; pdfAnswer = ""; pdfAiError = null },
                                chatSent,
                                {
                                    if (!pdfAiBusy) {
                                        recordStudyActivity(context, "lecture")
                                        pdfAiBusy = true
                                        pdfAiError = null
                                        coroutineScope.launch {
                                            runCatching {
                                                StudyAssistantClient.run(
                                                    context, StudyAssistantTask.TUTOR, pdfText,
                                                    if (arabic) "ar" else "en", chatText
                                                ).answer
                                            }.onSuccess { answer -> pdfAnswer = answer; chatSent = true }
                                             .onFailure { error -> pdfAiError = error.localizedMessage ?: "AI service is unavailable." }
                                            pdfAiBusy = false
                                        }
                                    }
                                },
                                selectedPdf, pdfText, pdfLoading, pdfError, pdfAnswer,
                                pdfSummary, pdfQuestions, pdfExamAnalysis, pdfAudioLesson, pdfAiBusy, pdfAiError,
                                {
                                    if (!pdfAiBusy) {
                                        pdfAiBusy = true
                                        pdfAiError = null
                                        coroutineScope.launch {
                                            runCatching {
                                                StudyAssistantClient.run(
                                                    context, StudyAssistantTask.SUMMARY, pdfText,
                                                    if (arabic) "ar" else "en"
                                                ).answer
                                            }.onSuccess { pdfSummary = it }
                                             .onFailure { pdfAiError = it.localizedMessage ?: "AI service is unavailable." }
                                            pdfAiBusy = false
                                        }
                                    }
                                },
                                {
                                    if (!pdfAiBusy) {
                                        pdfAiBusy = true
                                        pdfAiError = null
                                        coroutineScope.launch {
                                            runCatching {
                                                StudyAssistantClient.run(
                                                    context, StudyAssistantTask.QUESTIONS, pdfText,
                                                    if (arabic) "ar" else "en"
                                                ).answer
                                            }.onSuccess { pdfQuestions = it }
                                             .onFailure { pdfAiError = it.localizedMessage ?: "AI service is unavailable." }
                                            pdfAiBusy = false
                                        }
                                    }
                                },
                                {
                                    if (!pdfAiBusy) {
                                        pdfAiBusy = true
                                        pdfAiError = null
                                        coroutineScope.launch {
                                            runCatching {
                                                StudyAssistantClient.run(
                                                    context, StudyAssistantTask.EXAM_ANALYSIS, pdfText,
                                                    if (arabic) "ar" else "en"
                                                ).answer
                                            }.onSuccess { pdfExamAnalysis = it }
                                             .onFailure { pdfAiError = it.localizedMessage ?: "AI service is unavailable." }
                                            pdfAiBusy = false
                                        }
                                    }
                                },
                                {
                                    if (!pdfAiBusy) {
                                        pdfAiBusy = true
                                        pdfAiError = null
                                        coroutineScope.launch {
                                            runCatching {
                                                StudyAssistantClient.run(
                                                    context, StudyAssistantTask.AUDIO_LESSON, pdfText,
                                                    if (arabic) "ar" else "en"
                                                ).answer
                                            }.onSuccess { pdfAudioLesson = it }
                                             .onFailure { pdfAiError = it.localizedMessage ?: "AI audio lesson is unavailable." }
                                            pdfAiBusy = false
                                        }
                                    }
                                },
                                { imagePicker.launch(arrayOf("image/*")) },
                                { textPicker.launch(arrayOf("text/plain", "text/markdown", "text/*", "text/html", "text/rtf", "application/rtf", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "application/vnd.openxmlformats-officedocument.presentationml.presentation", "text/csv")) }
                            ) { pdfPicker.launch(arrayOf("application/pdf")) }
                            "tutor" -> TutorScreen(arabic) { route = it }
                            "groups" -> GroupsScreen(arabic)
                            "compare" -> CompareLecturesScreen(arabic)
                            "notes" -> NotesScreen(arabic)
                            "focus" -> FocusTimerScreen(arabic)
                            "mycards" -> MyFlashcardsScreen(arabic, pdfText)
                            "languages" -> LanguageLearningScreen(arabic, Modifier.weight(1f))
                            "resources" -> StudyResourcesScreen(arabic, Modifier.weight(1f))
                            "profile" -> ProfileScreen(arabic)
                            else -> HomeScreen(arabic, Modifier.weight(1f), { route = it })
                        }
                        }
                        }
                    }
                }
                }
            }
        }
    }
}

@Composable
private fun AmbientBackdrop() {
    // Slow, restrained light drift gives the captured backdrop real changing detail
    // for the glass blur/refraction to react to without distracting from content.
    val transition = rememberInfiniteTransition(label = "ambient-glass-light")
    val drift by transition.animateFloat(
        initialValue = -22f,
        targetValue = 22f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 10_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ambient-light-drift"
    )
    val counterDrift by transition.animateFloat(
        initialValue = 16f,
        targetValue = -16f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 13_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ambient-light-counter-drift"
    )

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.offset(x = (-100f + drift).dp, y = 70.dp).size(280.dp).background(
            Brush.radialGradient(listOf(Ice.copy(.22f), Color.Transparent)), CircleShape))
        Box(Modifier.align(Alignment.TopEnd).offset(x = (100f + counterDrift).dp, y = 250.dp).size(300.dp).background(
            Brush.radialGradient(listOf(Violet.copy(.20f), Color.Transparent)), CircleShape))
        Box(Modifier.align(Alignment.BottomCenter).offset(x = drift.dp, y = 110.dp).size(280.dp).background(
            Brush.radialGradient(listOf(Aqua.copy(.15f), Color.Transparent)), CircleShape))
    }
}

@Composable
private fun GlassPanel(
    modifier: Modifier = Modifier,
    materialRole: GlassRole = GlassRole.Pill,
    content: @Composable ColumnScope.() -> Unit
) {
    LiquidGlassSurface(modifier = modifier, materialRole = materialRole, content = content)
}

@Composable
private fun ScreenColumn(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(17.dp),
        content = content
    )
}

@Composable
private fun FloatingNavigation(route: String, arabic: Boolean, onNavigate: (String) -> Unit) {
    val backdrop = LocalLiquidGlassBackdrop.current
    val plates = remember { com.mozakra.app.ui.glass.GlassPlates() }
    val dockModifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)

    if (backdrop != null) {
        com.mozakra.app.ui.glass.GlassPlatesLayout(
            plates = plates,
            backdrop = backdrop,
            modifier = dockModifier
        ) {
            FloatingNavigationSurface(
                route = route,
                arabic = arabic,
                onNavigate = onNavigate,
                modifier = Modifier.fillMaxWidth(),
                useGlassPlates = true
            )
        }
    } else {
        FloatingNavigationSurface(
            route = route,
            arabic = arabic,
            onNavigate = onNavigate,
            modifier = dockModifier,
            useGlassPlates = false
        )
    }
}

@Composable
private fun FloatingNavigationSurface(
    route: String,
    arabic: Boolean,
    onNavigate: (String) -> Unit,
    modifier: Modifier,
    useGlassPlates: Boolean
) {
    LiquidGlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(25.dp),
        contentPadding = 0.dp,
        dockMaterial = true
    ) {
        NavigationBar(
            modifier = Modifier.fillMaxWidth(),
            containerColor = Color.Transparent,
            tonalElevation = 0.dp
        ) {
            val entries = listOf(
                Triple("home", Icons.Rounded.Home, label("الرئيسية", "Home", arabic)),
                Triple("library", Icons.Rounded.MenuBook, label("المكتبة", "Library", arabic)),
                Triple("progress", Icons.Rounded.Insights, label("إنجازي", "Progress", arabic)),
                Triple("settings", Icons.Rounded.Settings, label("الإعدادات", "Settings", arabic))
            )
            entries.forEach { (key, icon, title) ->
                val selected = route == key
                val iconScale by animateFloatAsState(
                    targetValue = if (selected) 1.12f else 1f,
                    animationSpec = MotionTokens.tabPuck(),
                    label = "exhale-tab-puck"
                )
                val lensVisibility by animateFloatAsState(
                    targetValue = if (selected) 1f else 0f,
                    animationSpec = MotionTokens.tabPuck(),
                    label = "exhale-tab-lens"
                )
                NavigationBarItem(
                    selected = selected,
                    onClick = { onNavigate(key) },
                    icon = {
                        Box(
                            modifier = Modifier.size(width = 48.dp, height = 38.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (lensVisibility > 0.01f && useGlassPlates) {
                                CompositionLocalProvider(
                                    com.mozakra.app.ui.glass.LocalGlassPlateFade provides { lensVisibility }
                                ) {
                                    Box(
                                        Modifier
                                            .size(width = 46.dp, height = 36.dp)
                                            .glassPlate(
                                                shape = RoundedCornerShape(18.dp),
                                                role = GlassRole.Lens
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            icon,
                                            contentDescription = title,
                                            tint = Ice,
                                            modifier = Modifier.graphicsLayer {
                                                scaleX = iconScale
                                                scaleY = iconScale
                                            }
                                        )
                                    }
                                }
                            } else if (lensVisibility > 0.01f) {
                                LiquidGlassSurface(
                                    modifier = Modifier
                                        .size(width = 46.dp, height = 36.dp)
                                        .graphicsLayer {
                                            alpha = lensVisibility
                                            val scale = 0.86f + 0.14f * lensVisibility
                                            scaleX = scale
                                            scaleY = scale
                                        },
                                    shape = RoundedCornerShape(18.dp),
                                    contentPadding = 0.dp,
                                    materialRole = GlassRole.Lens
                                ) {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Icon(
                                            icon,
                                            contentDescription = title,
                                            tint = Ice,
                                            modifier = Modifier.graphicsLayer {
                                                scaleX = iconScale
                                                scaleY = iconScale
                                            }
                                        )
                                    }
                                }
                            } else {
                                Icon(
                                    icon,
                                    contentDescription = title,
                                    tint = Muted,
                                    modifier = Modifier.graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                                )
                            }
                        }
                    },
                    label = { Text(title, fontSize = 10.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Ice, selectedTextColor = Ice,
                        indicatorColor = Color.Transparent,
                        unselectedIconColor = Muted, unselectedTextColor = Muted
                    )
                )
            }
        }
    }
}

@Composable
private fun HomeScreen(arabic: Boolean, modifier: Modifier = Modifier, open: (String) -> Unit) {
    ScreenColumn(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(label("أهلاً بيك 👋", "Welcome back 👋", arabic), color = Muted, fontSize = 14.sp)
                Text(label("جاهز تحقق هدفك؟", "Ready for your next goal?", arabic),
                    color = White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            }
            Box(Modifier.size(48.dp).clip(CircleShape)
                .background(Brush.linearGradient(listOf(Ice.copy(.5f), Violet.copy(.42f))))
                .border(1.dp, Color.White.copy(.35f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Person, null, tint = White)
            }
        }
        GlassPanel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(label("هدفك اليوم", "Today's goal", arabic), color = Muted, fontSize = 13.sp)
                    Text(label("خطوة صغيرة كل يوم", "Small steps, every day", arabic),
                        color = White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text(label("ابدأ بمهمة واحدة وخلّي تقدمك يتسجل تلقائيًا", "Start with one task and let your progress track automatically", arabic),
                        color = Muted, fontSize = 12.sp)
                }
                Box(Modifier.size(76.dp).clip(CircleShape)
                    .background(Color.White.copy(.06f))
                    .border(1.dp, Aqua.copy(.35f), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Flag, null, tint = Aqua, modifier = Modifier.size(30.dp))
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label("كمّل مذاكرتك", "Continue learning", arabic),
                color = White, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(label("عرض الكل", "View all", arabic), color = Ice, fontSize = 12.sp,
                modifier = Modifier.clickable { open("library") })
        }
        GlassPanel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(52.dp).clip(RoundedCornerShape(17.dp))
                    .background(Ice.copy(.16f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Biotech, null, tint = Ice, modifier = Modifier.size(27.dp))
                }
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Text("Biochemistry", color = White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    Text("Carbohydrates · 35 min", color = Muted, fontSize = 12.sp)
                }
                Icon(Icons.Rounded.ChevronRight, null, tint = Ice)
            }
            Spacer(Modifier.height(15.dp))
            Button(onClick = { open("library") }, modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Ice.copy(.18f), contentColor = White)) {
                Text(label("كمّل من حيث توقفت", "Continue studying", arabic))
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Rounded.ArrowForward, null)
            }
        }
        Text(label("أدوات المذاكرة", "Study tools", arabic), color = White,
            fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ToolTile(label("اسأل ملفك", "Ask your PDF", arabic), Icons.Rounded.PictureAsPdf, Modifier.weight(1f)) { open("pdf") }
            ToolTile(label("فلاش كارد", "Flashcards", arabic), Icons.Rounded.Style, Modifier.weight(1f)) { open("flashcards") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ToolTile(label("اختبر نفسك", "Self-test", arabic), Icons.Rounded.Quiz, Modifier.weight(1f)) { open("quiz") }
            ToolTile(label("خطة مذاكرة", "Study plan", arabic), Icons.Rounded.CalendarMonth, Modifier.weight(1f)) { open("planner") }
        }
        GlassPanel(Modifier.fillMaxWidth().clickable { open("languages") }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Language, tint = Ice, contentDescription = null, modifier = Modifier.size(29.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(label("تعلم اللغات", "Language learning", arabic), color = White, fontWeight = FontWeight.Bold)
                    Text(label("إنجليزي · فرنساوي · ألماني · عربي", "English · French · German · Arabic", arabic), color = Muted, fontSize = 12.sp)
                }
                Icon(Icons.Rounded.ChevronRight, tint = Ice, contentDescription = null)
            }
        }
        GlassPanel(Modifier.fillMaxWidth().clickable { open("resources") }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.MenuBook, tint = Ice, contentDescription = null, modifier = Modifier.size(27.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(label("مكتبة مواد الطلاب", "Student resources", arabic), color = White, fontWeight = FontWeight.Bold)
                    Text(label("شارك مذكراتك وروابط المحاضرات بعد مراجعتها", "Share notes and lecture links after moderation", arabic), color = Muted, fontSize = 12.sp)
                }
                Icon(Icons.Rounded.ChevronRight, tint = Ice, contentDescription = null)
            }
        }
        GlassPanel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AutoAwesome, tint = Violet, contentDescription = null, modifier = Modifier.size(27.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(label("Mozakra Intelligence", "Mozakra Intelligence", arabic),
                        color = White, fontWeight = FontWeight.Bold)
                    Text(label("مساعدك لتنظيم رحلة التعلم", "Your learning companion", arabic),
                        color = Muted, fontSize = 12.sp)
                }
                Icon(Icons.Rounded.ChevronRight, tint = Ice, contentDescription = null)
            }
            Spacer(Modifier.height(12.dp))
            Button(onClick = { open("tutor") }, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Violet.copy(.2f)),
                shape = RoundedCornerShape(15.dp)) {
                Text(label("افتح المعلم الذكي", "Open AI tutor", arabic), color = White)
            }
        }
        GlassPanel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Groups, tint = Mint, contentDescription = null)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(label("ذاكر مع مجتمعك", "Study with your community", arabic),
                        color = White, fontWeight = FontWeight.SemiBold)
                    Text(label("مجموعات وتحديات ومشاركة", "Groups, challenges and sharing", arabic),
                        color = Muted, fontSize = 12.sp)
                }
                Text(label("افتح", "Open", arabic), color = Ice,
                    modifier = Modifier.clickable { open("groups") })
            }
        }
    }
}

@Composable
private fun ToolTile(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector,
                     modifier: Modifier = Modifier, onClick: () -> Unit) {
    GlassPanel(modifier.clickable(onClick = onClick)) {
        Icon(icon, null, tint = Aqua, modifier = Modifier.size(26.dp))
        Spacer(Modifier.height(12.dp))
        Text(title, color = White, fontWeight = FontWeight.Medium, fontSize = 13.sp)
    }
}

@Composable
private fun LibraryScreen(
    arabic: Boolean,
    modifier: Modifier = Modifier,
    openRoute: (String) -> Unit,
    onOpenLecture: (SavedLecture) -> Unit
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    val lectures = remember {
        mutableStateListOf<SavedLecture>().apply {
            addAll(LocalLectureLibrary.list(context))
        }
    }
    ScreenColumn(modifier) {
        Text(label("مكتبتك الدراسية", "Your study library", arabic),
            color = White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text(label("محاضراتك المستوردة محفوظة محليًا ويمكنك فتحها مرة أخرى.", "Imported lectures are saved locally and can be reopened anytime.", arabic),
            color = Muted, fontSize = 13.sp)
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text(label("ابحث عن محاضرة...", "Search saved lectures...", arabic), color = Muted) },
            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Muted) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = White, unfocusedTextColor = White,
                focusedBorderColor = Ice, unfocusedBorderColor = Color.White.copy(.2f),
                cursorColor = Ice
            ),
            shape = RoundedCornerShape(18.dp)
        )
        GlassPanel(Modifier.fillMaxWidth().clickable { openRoute("pdf") }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CloudUpload, null, tint = Aqua, modifier = Modifier.size(30.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(label("أضف محاضرة أو ملف", "Add a lecture or file", arabic),
                        color = White, fontWeight = FontWeight.Bold)
                    Text(label("PDF أو ملف نصي — يتم حفظ النص المستخرج داخل التطبيق", "PDF or text file — extracted text is saved inside the app", arabic),
                        color = Muted, fontSize = 12.sp)
                }
                Icon(Icons.Rounded.Add, null, tint = Ice)
            }
        }
        val filtered = lectures.filter { it.title.contains(query.trim(), ignoreCase = true) }
        Text(label("المحاضرات المحفوظة (${lectures.size})", "Saved lectures (${lectures.size})", arabic),
            color = White, fontWeight = FontWeight.Bold)
        if (filtered.isEmpty()) {
            GlassPanel(Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.MenuBook, null, tint = Muted, modifier = Modifier.size(28.dp))
                Text(
                    if (lectures.isEmpty()) label(
                        "لسه مفيش محاضرات محفوظة. أضف PDF أو ملفًا نصيًا عشان يظهر هنا.",
                        "No saved lectures yet. Add a PDF or text file to see it here.",
                        arabic
                    ) else label("لا توجد محاضرات تطابق البحث.", "No lectures match your search.", arabic),
                    color = Muted, fontSize = 13.sp
                )
            }
        } else {
            filtered.forEach { lecture ->
                GlassPanel(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
                                .background(Aqua.copy(.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.MenuBook, null, tint = Aqua)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(
                            Modifier.weight(1f).clickable { onOpenLecture(lecture) },
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(lecture.title, color = White, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${lecture.wordCount} " + label("كلمة", "words", arabic) +
                                    " · " + java.text.DateFormat.getDateInstance().format(java.util.Date(lecture.createdAtMillis)),
                                color = Muted, fontSize = 11.sp
                            )
                            Text(label("اضغط لفتح المحاضرة", "Tap to open lecture", arabic),
                                color = Ice, fontSize = 11.sp)
                        }
                        ExhaleGlassCircleButton(onClick = {
                            if (LocalLectureLibrary.delete(context, lecture.id)) {
                                lectures.remove(lecture)
                            } else {
                                android.widget.Toast.makeText(
                                    context,
                                    label("تعذر حذف المحاضرة", "Could not delete lecture", arabic),
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            }
                        }, size = 36.dp) {
                            Icon(Icons.Rounded.DeleteOutline,
                                contentDescription = label("حذف", "Delete", arabic), tint = Muted)
                        }
                    }
                }
            }
        }
        Text(label(
            "المحتوى المحفوظ نص مستخرج من الملف؛ احتفظ بنسختك الأصلية من PDF أو الصور.",
            "Saved content is extracted text; keep your original PDF or image files.",
            arabic
        ), color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun ProgressScreen(
    arabic: Boolean,
    modifier: Modifier = Modifier,
    completedTasks: Int,
    taskTotal: Int,
    reviewedCards: Int,
    quizAttempts: Int,
    quizCorrect: Int,
    topicPerformance: Map<String, TopicPerformance>
) {
    val context = LocalContext.current
    val focusPrefs = remember { context.getSharedPreferences("focus_timer", Context.MODE_PRIVATE) }
    val focusSessions = focusPrefs.getInt("sessions", 0)
    val focusMinutes = focusPrefs.getInt("total_minutes", 0)
    val accuracy = if (quizAttempts == 0) 0 else (quizCorrect * 100 / quizAttempts)
    ScreenColumn(modifier) {
        Text(label("إنجازك وتقدمك", "Your progress", arabic),
            color = White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text(label("أرقام محسوبة من نشاطك المحفوظ على الجهاز", "Metrics calculated from your activity saved on this device", arabic),
            color = Muted, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard(label("مهام مكتملة", "Tasks completed", arabic), "$completedTasks / $taskTotal",
                Icons.Rounded.CheckCircle, Modifier.weight(1f))
            StatCard(label("بطاقات راجعتها", "Cards reviewed", arabic), "$reviewedCards / ${flashQuestions.size}",
                Icons.Rounded.Style, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard(label("محاولات الاختبار", "Quiz attempts", arabic), "$quizAttempts",
                Icons.Rounded.Quiz, Modifier.weight(1f))
            StatCard(label("دقة الإجابات", "Answer accuracy", arabic), "$accuracy%",
                Icons.Rounded.Insights, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard(label("دقائق التركيز", "Focus minutes", arabic), "$focusMinutes",
                Icons.Rounded.Timer, Modifier.weight(1f))
            StatCard(label("جلسات مكتملة", "Focus sessions", arabic), "$focusSessions",
                Icons.Rounded.TrackChanges, Modifier.weight(1f))
        }
        GlassPanel(Modifier.fillMaxWidth()) {
            Text(label("ملخص نشاطك", "Activity summary", arabic),
                color = White, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Text(label("المهام المنجزة", "Completed tasks", arabic), color = Muted, fontSize = 12.sp)
            LinearProgressIndicator(progress = { completedTasks / taskTotal.coerceAtLeast(1).toFloat() },
                modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                color = Aqua, trackColor = Color.White.copy(.1f))
            Spacer(Modifier.height(16.dp))
            Text(label("البطاقات التي حددت لها موعد مراجعة", "Flashcards with a scheduled review", arabic),
                color = Muted, fontSize = 12.sp)
            LinearProgressIndicator(progress = { reviewedCards / flashQuestions.size.toFloat() },
                modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                color = Violet, trackColor = Color.White.copy(.1f))
        }
        GlassPanel(Modifier.fillMaxWidth()) {
            Text(label("الأداء حسب المادة", "Performance by topic", arabic),
                color = White, fontWeight = FontWeight.Bold)
            val weakest = StudyAnalytics.weakestTopics(topicPerformance, 5)
            if (weakest.isEmpty()) {
                Text(label("ابدأ حل الاختبارات لتجميع بيانات كل مادة.", "Complete quizzes to build topic-level performance data.", arabic),
                    color = Muted, fontSize = 12.sp)
            } else {
                weakest.forEach { (topic, performance) ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(topic, color = White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("${performance.correct} / ${performance.attempts} correct",
                                color = Muted, fontSize = 11.sp)
                        }
                        Text("${performance.accuracyPercent}%",
                            color = if (performance.accuracyPercent < 60) Violet else Aqua,
                            fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        GlassPanel(Modifier.fillMaxWidth()) {
            Text(label("رادار الفجوات المعرفية", "Knowledge Gap Radar", arabic),
                color = White, fontWeight = FontWeight.Bold)
            Text(label("الاستنتاجات مبنية على محاولاتك المحفوظة؛ المحاولات القليلة لا تكفي للحكم.",
                "Insights use your saved attempts; a small sample is not enough for a firm conclusion.", arabic),
                color = Muted, fontSize = 11.sp)
            val radarInsights = KnowledgeGapRadar.analyze(topicPerformance).take(5)
            if (radarInsights.isEmpty()) {
                Text(label("ابدأ اختبارًا لتكوين أول خريطة للفجوات.", "Take a quiz to build your first topic radar.", arabic),
                    color = Muted, fontSize = 12.sp)
            } else {
                radarInsights.forEach { insight ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(insight.topic, modifier = Modifier.weight(1f),
                                color = White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(when (insight.state) {
                                TopicStudyState.REPEATED_MISCONCEPTION -> label("محتاج تأسيس", "Concept gap", arabic)
                                TopicStudyState.NEEDS_REVIEW -> label("مراجعة", "Review", arabic)
                                TopicStudyState.MASTERED_BY_ATTEMPTS -> label("أداء قوي حسب المحاولات", "Strong performance by attempts", arabic)
                                TopicStudyState.NOT_STUDIED -> label("لم يُدرس", "Not studied", arabic)
                            }, color = if (insight.state == TopicStudyState.REPEATED_MISCONCEPTION) Violet else Aqua,
                                fontSize = 11.sp)
                        }
                        Text("${insight.accuracyPercent}% · ${insight.evidenceLabel}",
                            color = Muted, fontSize = 10.sp)
                        Text(label("الخطوة التالية: ", "Next step: ", arabic) + insight.suggestedAction,
                            color = White.copy(alpha = .8f), fontSize = 11.sp)
                    }
                }
            }
        }
        GlassPanel(Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.AutoAwesome, null, tint = Violet)
            Spacer(Modifier.height(8.dp))
            Text(label("تحليل نقاط القوة والضعف", "Strengths and weaknesses", arabic),
                color = White, fontWeight = FontWeight.Bold)
            Text(
                if (quizAttempts == 0)
                    label("حل الاختبار الأول ليظهر ملخص دقتك هنا.", "Complete your first quiz to see an accuracy summary here.", arabic)
                else
                    label("أجبت إجابة صحيحة في $quizCorrect من أصل $quizAttempts محاولة.", "You answered correctly in $quizCorrect out of $quizAttempts attempts.", arabic),
                color = Muted, fontSize = 12.sp
            )
            if (quizAttempts > 0) {
                Text(label("الدقة الحالية: $accuracy%", "Current accuracy: $accuracy%", arabic),
                    color = Aqua, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun StatCard(title: String, value: String,
                     icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier) {
    GlassPanel(modifier) {
        Icon(icon, null, tint = Aqua)
        Spacer(Modifier.height(10.dp))
        Text(value, color = White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(title, color = Muted, fontSize = 11.sp)
    }
}

private val flashQuestions = listOf(
    "What is the main function of mitochondria?" to "ATP production through cellular respiration.",
    "Which bond links amino acids?" to "The peptide bond.",
    "What is the functional unit of the kidney?" to "The nephron.",
    "Which cells produce myelin in the CNS?" to "Oligodendrocytes."
)

@Composable
private fun FlashcardsScreen(
    arabic: Boolean,
    index: Int,
    showAnswer: Boolean,
    dueAt: Long,
    toggle: () -> Unit,
    next: () -> Unit,
    review: (Long) -> Unit
) {
    val dueNow = dueAt <= System.currentTimeMillis()
    val dueLabel = if (dueNow) label("مستحقة للمراجعة الآن", "Due for review now", arabic)
        else label("تمت مراجعتها مسبقًا", "Already scheduled for review", arabic)
    ScreenColumn {
        Text("${index + 1} / ${flashQuestions.size}", color = Aqua, fontWeight = FontWeight.Bold)
        Text(dueLabel, color = if (dueNow) Mint else Muted, fontSize = 12.sp)
        GlassPanel(Modifier.fillMaxWidth().heightIn(min = 270.dp).clickable { toggle() }) {
            Text(label("بطاقة مذاكرة", "Flashcard", arabic), color = Muted, fontSize = 13.sp)
            Spacer(Modifier.height(28.dp))
            Text(if (arabic) listOf("ما الوظيفة الأساسية للميتوكوندريا؟", "ما الرابطة التي تصل الأحماض الأمينية؟", "ما الوحدة الوظيفية للكلية؟", "ما الخلايا التي تنتج الميالين في الجهاز العصبي المركزي؟")[index]
                else flashQuestions[index].first,
                color = White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(26.dp))
            AnimatedVisibility(showAnswer) {
                Column {
                    Divider(color = Color.White.copy(.16f))
                    Spacer(Modifier.height(18.dp))
                    Text(if (arabic) listOf("إنتاج ATP من خلال التنفس الخلوي.", "الرابطة الببتيدية.", "النفرون.", "الخلايا قليلة التغصن (Oligodendrocytes).")[index]
                        else flashQuestions[index].second,
                        color = Aqua, fontSize = 17.sp)
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(label("اضغط على البطاقة لإظهار الإجابة", "Tap the card to reveal the answer", arabic),
                color = Muted, fontSize = 11.sp)
        }
        Button(onClick = toggle, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
            Text(if (showAnswer) label("إخفاء الإجابة", "Hide answer", arabic)
                else label("إظهار الإجابة", "Show answer", arabic))
        }
        if (showAnswer) {
            Text(label("قيّم استيعابك لتحديد موعد المراجعة القادمة", "Rate your recall to schedule the next review", arabic),
                color = Muted, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { review(10 * 60 * 1000L) }, modifier = Modifier.weight(1f)) {
                    Text(label("صعبة · 10 د", "Hard · 10m", arabic), color = White)
                }
                Button(onClick = { review(24 * 60 * 60 * 1000L) }, modifier = Modifier.weight(1f)) {
                    Text(label("جيدة · يوم", "Good · 1 day", arabic))
                }
            }
            OutlinedButton(onClick = { review(3 * 24 * 60 * 60 * 1000L) },
                modifier = Modifier.fillMaxWidth()) {
                Text(label("سهلة · 3 أيام", "Easy · 3 days", arabic), color = Aqua)
            }
        }
        OutlinedButton(onClick = next, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
            Text(label("تخطي للبطاقة التالية", "Skip to next card", arabic), color = White)
            Icon(Icons.Rounded.ArrowForward, null, tint = White)
        }
    }
}

private data class QuizQuestion(
    val questionArabic: String,
    val questionEnglish: String,
    val optionsArabic: List<String>,
    val optionsEnglish: List<String>,
    val correctIndex: Int,
    val explanationArabic: String,
    val explanationEnglish: String,
    val sourcePage: String? = null,
    val topic: String = "General"
)

private val quizQuestions = listOf(
    QuizQuestion(
        "ما الوظيفة الأساسية للميتوكوندريا؟", "What is the main function of mitochondria?",
        listOf("إنتاج الطاقة ATP", "تخزين المعلومات الوراثية", "تصنيع البروتين", "تكوين الغشاء الخلوي"),
        listOf("ATP production", "Genetic information storage", "Protein synthesis", "Cell membrane formation"),
        0, "الميتوكوندريا موقع رئيسي لإنتاج ATP عبر التنفس الخلوي.",
        "Mitochondria are a major site of ATP production through cellular respiration.",
        topic = "Cell Biology"
    ),
    QuizQuestion(
        "أي عضية مسؤولة عن تصنيع البروتين؟", "Which organelle is responsible for protein synthesis?",
        listOf("جهاز جولجي", "الريبوسومات", "الليسوسومات", "الميتوكوندريا"),
        listOf("Golgi apparatus", "Ribosomes", "Lysosomes", "Mitochondria"),
        1, "الريبوسومات تترجم mRNA لتكوين سلاسل عديد الببتيد.",
        "Ribosomes translate mRNA to build polypeptide chains.",
        topic = "Cell Biology"
    ),
    QuizQuestion(
        "ما الوحدة الوظيفية الأساسية للكلية؟", "What is the functional unit of the kidney?",
        listOf("الحويصلة الهوائية", "العصبون", "النفرون", "الفصيص الكبدي"),
        listOf("Alveolus", "Neuron", "Nephron", "Hepatic lobule"),
        2, "النفرون هو الوحدة التي ترشح الدم وتساهم في تكوين البول.",
        "The nephron is the functional unit that filters blood and forms urine.",
        topic = "Physiology"
    ),
    QuizQuestion(
        "أي نوع من الروابط يصل الأحماض الأمينية؟", "Which bond links amino acids?",
        listOf("رابطة هيدروجينية", "رابطة أيونية", "رابطة جليكوسيدية", "رابطة ببتيدية"),
        listOf("Hydrogen bond", "Ionic bond", "Glycosidic bond", "Peptide bond"),
        3, "الرابطة الببتيدية تتكون بين مجموعة الكربوكسيل ومجموعة الأمين.",
        "A peptide bond forms between the carboxyl and amino groups.",
        topic = "Biochemistry"
    ),
    QuizQuestion(
        "أي خلايا تكوّن الميالين في الجهاز العصبي المركزي؟", "Which cells form myelin in the CNS?",
        listOf("خلايا شوان", "الخلايا قليلة التغصن", "الخلايا النجمية", "الخلايا الدبقية الصغيرة"),
        listOf("Schwann cells", "Oligodendrocytes", "Astrocytes", "Microglia"),
        1, "الخلايا قليلة التغصن تكوّن الميالين في المركزي، وخلايا شوان في الطرفي.",
        "Oligodendrocytes form myelin in the CNS; Schwann cells do so in the PNS.",
        topic = "Neurohistology"
    ),
    QuizQuestion(
        "ما الشكل المميز لكرات الدم الحمراء الطبيعية؟", "What is the typical shape of a normal red blood cell?",
        listOf("كروية بالكامل", "مكعبة", "قرص ثنائي التقعر", "مغزلية"),
        listOf("Perfectly spherical", "Cuboidal", "Biconcave disc", "Spindle-shaped"),
        2, "الشكل ثنائي التقعر يزيد مساحة السطح ويساعد على مرونة الخلية.",
        "The biconcave shape increases surface area and helps cell flexibility.",
        topic = "Histology"
    ),
    QuizQuestion(
        "ما التركيب الذي يربط خلايا عضلة القلب ميكانيكيًا وكهربائيًا؟", "What structure connects cardiac muscle cells mechanically and electrically?",
        listOf("الأقراص المقحمة", "الزغيبات الدقيقة", "الأهداب", "الغشاء القاعدي"),
        listOf("Intercalated discs", "Microvilli", "Cilia", "Basement membrane"),
        0, "الأقراص المقحمة تحتوي وصلات تساعد على تماسك الخلايا وانتقال الإشارات.",
        "Intercalated discs contain junctions that support adhesion and electrical coupling.",
        topic = "Histology"
    ),
    QuizQuestion(
        "ما المرحلة الجنينية التي تسبق الانغراس عادةً؟", "Which embryonic stage normally precedes implantation?",
        listOf("اللاقحة فقط", "الجاسترولا", "النيورولا", "الكيسة الأريمية"),
        listOf("Zygote only", "Gastrula", "Neurula", "Blastocyst"),
        3, "تصل الكيسة الأريمية إلى بطانة الرحم وتبدأ عملية الانغراس.",
        "The blastocyst reaches the uterine lining and begins implantation.",
        topic = "Embryology"
    ),
    QuizQuestion(
        "كيف تعمل الإنزيمات على سرعة التفاعل؟", "How do enzymes increase reaction rates?",
        listOf("ترفع طاقة التنشيط", "تخفض طاقة التنشيط", "تستهلك النواتج", "تغير الاتزان النهائي"),
        listOf("Raise activation energy", "Lower activation energy", "Consume products", "Change the final equilibrium"),
        1, "الإنزيمات تخفض طاقة التنشيط دون أن تُستهلك في التفاعل.",
        "Enzymes lower activation energy without being consumed by the reaction.",
        topic = "Biochemistry"
    ),
    QuizQuestion(
        "أي عملية تنقل الجزيئات مع تدرج التركيز دون استهلاك ATP مباشرة؟", "Which process moves molecules down a concentration gradient without directly using ATP?",
        listOf("النقل النشط الأولي", "الإخراج الخلوي", "الانتشار البسيط", "مضخة الصوديوم والبوتاسيوم"),
        listOf("Primary active transport", "Exocytosis", "Simple diffusion", "Sodium-potassium pump"),
        2, "الانتشار البسيط نقل سلبي يحدث مع تدرج التركيز.",
        "Simple diffusion is passive transport down a concentration gradient.",
        topic = "Physiology"
    )
)

@Composable
private fun QuizScreen(
    arabic: Boolean,
    questionIndex: Int,
    questionOrder: List<Int>,
    questions: List<QuizQuestion>,
    sourceDocumentText: String,
    answer: Int,
    checked: Boolean,
    missedCount: Int,
    reviewingMissed: Boolean,
    sourceQuizActive: Boolean,
    sourceQuizMessage: String?,
    onGenerateSourceQuiz: () -> Unit,
    select: (Int) -> Unit,
    check: () -> Unit,
    next: () -> Unit,
    retryMissed: () -> Unit,
    restartAll: () -> Unit
) {
    if (questions.isEmpty() || questionOrder.isEmpty()) return
    val question = questions[questionOrder[questionIndex]]
    val options = if (arabic) question.optionsArabic else question.optionsEnglish
    val correct = answer == question.correctIndex
    val recoveredSource = if (checked && !correct && question.sourcePage == null) {
        QuestionSourceRecovery.find(
            if (arabic) question.questionArabic else question.questionEnglish,
            if (arabic) question.explanationArabic else question.explanationEnglish,
            sourceDocumentText
        )
    } else null
    ScreenColumn {
        Text(label(
            if (reviewingMissed) "مراجعة الأسئلة الغلط" else if (sourceQuizActive) "اختبار من ملفك" else "اختبار سريع · Biology",
            if (reviewingMissed) "Review missed questions" else if (sourceQuizActive) "Quiz from your document" else "Quick test · Biology",
            arabic
        ), color = Aqua, fontSize = 13.sp)
        if (sourceDocumentText.isNotBlank()) {
            OutlinedButton(onClick = onGenerateSourceQuiz, modifier = Modifier.fillMaxWidth()) {
                Text(label("إنشاء اختبار من ملف PDF", "Generate quiz from PDF", arabic), color = White)
            }
        }
        sourceQuizMessage?.let { Text(it, color = Aqua, fontSize = 12.sp) }
        question.sourcePage?.let {
            Text(label("مرجع السؤال: صفحة $it", "Question source: page $it", arabic), color = Muted, fontSize = 12.sp)
        }
        Text(label("السؤال ${questionIndex + 1} من ${questionOrder.size}", "Question ${questionIndex + 1} of ${questionOrder.size}", arabic),
            color = Muted, fontSize = 12.sp)
        if (missedCount > 0 && !reviewingMissed) {
            Text(label("${missedCount} سؤال محتاج مراجعة", "${missedCount} questions to review", arabic),
                color = Violet, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        LinearProgressIndicator(
            progress = { (questionIndex + if (checked) 1 else 0).toFloat() / questionOrder.size.coerceAtLeast(1) },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
            color = Aqua, trackColor = Color.White.copy(.1f)
        )
        GlassPanel(Modifier.fillMaxWidth()) {
            Spacer(Modifier.height(8.dp))
            Text(if (arabic) question.questionArabic else question.questionEnglish,
                color = White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        options.forEachIndexed { index, option ->
            GlassPanel(Modifier.fillMaxWidth().clickable(enabled = !checked) { select(index) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = answer == index, onClick = { if (!checked) select(index) },
                        colors = RadioButtonDefaults.colors(selectedColor = Aqua, unselectedColor = Muted))
                    Text(option, color = White, modifier = Modifier.weight(1f))
                }
            }
        }
        if (checked) {
            GlassPanel(Modifier.fillMaxWidth()) {
                Text(
                    if (correct) label("إجابة صحيحة! ممتاز", "Correct! Great job", arabic)
                    else label("الإجابة الصحيحة: ${options[question.correctIndex]}", "Correct answer: ${options[question.correctIndex]}", arabic),
                    color = if (correct) Mint else Aqua, fontWeight = FontWeight.Bold
                )
                Text(if (arabic) question.explanationArabic else question.explanationEnglish,
                    color = Muted, fontSize = 13.sp)
                if (!correct && question.sourcePage == null) {
                    if (recoveredSource != null) {
                        Divider(color = Color.White.copy(alpha = .14f))
                        Text(label("مكان المعلومة في ملفك", "Related passage in your document", arabic),
                            color = Aqua, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        Text(label("صفحة ${recoveredSource.page}", "Page ${recoveredSource.page}", arabic),
                            color = White, fontSize = 12.sp)
                        Text(recoveredSource.excerpt, color = Muted, fontSize = 12.sp)
                        Text(label("تطابق نصي تقريبي · ثقة المطابقة ${recoveredSource.confidence}٪",
                            "Approximate text match · match score ${recoveredSource.confidence}%", arabic),
                            color = Muted, fontSize = 10.sp)
                        Text(label("راجع الفقرة ثم حاول شرح الفكرة بكلماتك.",
                            "Review the passage, then explain the concept in your own words.", arabic),
                            color = Aqua, fontSize = 11.sp)
                    } else if (sourceDocumentText.isNotBlank()) {
                        Text(label("لم أجد فقرة مرتبطة بدرجة كافية في ملفك؛ لن أخمّن رقم الصفحة.",
                            "No sufficiently related passage was found in your document, so no page is guessed.", arabic),
                            color = Muted, fontSize = 11.sp)
                    }
                }
            }
            Button(onClick = next, modifier = Modifier.fillMaxWidth()) {
                Text(label(
                    if (questionIndex == questionOrder.lastIndex) "إنهاء المراجعة" else "السؤال التالي",
                    if (questionIndex == questionOrder.lastIndex) "Finish review" else "Next question",
                    arabic
                ))
            }
            if (questionIndex == questionOrder.lastIndex) {
                if (reviewingMissed) {
                    OutlinedButton(onClick = restartAll, modifier = Modifier.fillMaxWidth()) {
                        Text(label("العودة للاختبار الكامل", "Return to full quiz", arabic), color = White)
                    }
                } else if (missedCount > 0) {
                    OutlinedButton(onClick = retryMissed, modifier = Modifier.fillMaxWidth()) {
                        Text(label("راجع الأسئلة الغلط (${missedCount})", "Retry missed questions (${missedCount})", arabic), color = Aqua)
                    }
                }
            }
        } else {
            Button(onClick = check, enabled = answer >= 0, modifier = Modifier.fillMaxWidth()) {
                Text(label("تأكيد الإجابة", "Check answer", arabic))
            }
        }
    }
}

@Composable
private fun PlannerScreen(
    arabic: Boolean,
    tasks: List<String>,
    completed: Set<String>,
    onToggle: (String, Boolean) -> Unit,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
    onReplaceGeneratedPlan: (List<String>) -> Unit,
    aiPlan: String,
    aiBusy: Boolean,
    aiError: String?,
    onGenerateAiPlan: (String) -> Unit,
    topicPerformance: Map<String, TopicPerformance> = emptyMap()
) {
    var newTask by remember { mutableStateOf("") }
    var planDays by remember { mutableStateOf("7") }
    var minutesPerDay by remember { mutableStateOf("90") }
    var minutesPerTopic by remember { mutableStateOf("30") }
    val plannerPrefs = LocalContext.current.getSharedPreferences("study_planner", Context.MODE_PRIVATE)
    val taskPriorities = remember {
        mutableStateMapOf<String, String>().apply {
            tasks.filterNot { it.startsWith("[AUTO_PLAN] ") }.forEach { task ->
                put(task, plannerPrefs.getString("priority_$task", "3") ?: "3")
            }
        }
    }
    val taskWeaknesses = remember {
        mutableStateMapOf<String, String>().apply {
            tasks.filterNot { it.startsWith("[AUTO_PLAN] ") }.forEach { task ->
                put(task, plannerPrefs.getString("weakness_$task", "3") ?: "3")
            }
        }
    }
    var planError by remember { mutableStateOf<String?>(null) }
    val defaultArabic = mapOf(
        "Review Anatomy lecture" to "مراجعة محاضرة Anatomy",
        "Solve 20 Physiology questions" to "حل 20 سؤال Physiology",
        "Review flashcards" to "مراجعة Flashcards",
        "Read Biochemistry summary" to "قراءة ملخص Biochemistry"
    )
    ScreenColumn {
        Text(label("خطة المذاكرة", "Study planner", arabic),
            color = White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        GlassPanel(Modifier.fillMaxWidth()) {
            Text("${completed.size} / ${tasks.size}", color = Aqua,
                fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text(label("مهام مكتملة", "Tasks completed", arabic), color = Muted, fontSize = 12.sp)
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { completed.size / tasks.size.coerceAtLeast(1).toFloat() },
                modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                color = Aqua, trackColor = Color.White.copy(.1f)
            )
        }
        GlassPanel(Modifier.fillMaxWidth()) {
            Text(label("إنشاء جدول موزّع تلقائيًا", "Build a balanced study schedule", arabic),
                color = White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(label(
                "سيستخدم مهامك الحالية فقط، ويمكنك تحديد وقت كل مهمة وساعات المذاكرة اليومية. مهامك الأصلية لن تُحذف.",
                "Uses your existing tasks. Set an estimated duration per task and your daily study budget. Original tasks are preserved.",
                arabic
            ), color = Muted, fontSize = 12.sp)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = planDays, onValueChange = { planDays = it.filter(Char::isDigit).take(2); planError = null },
                    modifier = Modifier.weight(1f), singleLine = true,
                    label = { Text(label("عدد الأيام", "Days", arabic)) },
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = White, unfocusedTextColor = White,
                        focusedBorderColor = Ice, unfocusedBorderColor = Color.White.copy(.2f))
                )
                OutlinedTextField(
                    value = minutesPerDay, onValueChange = { minutesPerDay = it.filter(Char::isDigit).take(3); planError = null },
                    modifier = Modifier.weight(1f), singleLine = true,
                    label = { Text(label("دقيقة يوميًا", "Minutes/day", arabic)) },
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = White, unfocusedTextColor = White,
                        focusedBorderColor = Ice, unfocusedBorderColor = Color.White.copy(.2f))
                )
            }
            OutlinedTextField(
                value = minutesPerTopic,
                onValueChange = { minutesPerTopic = it.filter(Char::isDigit).take(3); planError = null },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                label = { Text(label("المدة التقديرية لكل مهمة بالدقائق", "Estimated minutes per task", arabic)) },
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = White, unfocusedTextColor = White,
                    focusedBorderColor = Ice, unfocusedBorderColor = Color.White.copy(.2f))
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    val sourceTasks = tasks.filterNot { it.startsWith("[AUTO_PLAN] ") }
                    val days = planDays.toIntOrNull()
                    val dailyMinutes = minutesPerDay.toIntOrNull()
                    val topicMinutes = minutesPerTopic.toIntOrNull()
                    planError = runCatching {
                        require(sourceTasks.isNotEmpty()) {
                            if (arabic) "أضف مهامًا أولًا حتى نبني الجدول." else "Add study tasks before building a schedule."
                        }
                        require(days != null && dailyMinutes != null && topicMinutes != null) {
                            if (arabic) "أدخل أرقامًا صحيحة في كل الحقول." else "Enter valid numbers in every field."
                        }
                        require(sourceTasks.all { task ->
                            ((taskPriorities[task] ?: "3").toIntOrNull()?.let { it in 1..5 } == true) &&
                                ((taskWeaknesses[task] ?: "3").toIntOrNull()?.let { it in 1..5 } == true)
                        }) {
                            if (arabic) "الأولوية ومستوى الضعف لكل مهمة يجب أن يكونا من 1 إلى 5." else "Each task's priority and weakness must be from 1 to 5."
                        }
                        val plan = AdaptiveStudyPlanEngine.build(
                            sourceTasks.map { task ->
                                StudyTopic(
                                    task, topicMinutes!!,
                                    priority = (taskPriorities[task] ?: "3").toInt(),
                                    weakness = (taskWeaknesses[task] ?: "3").toInt()
                                )
                            },
                            topicPerformance,
                            days!!, dailyMinutes!!
                        )
                        require(plan.isNotEmpty()) {
                            if (arabic) "لم يتم إنشاء مهام. راجع بيانات الخطة." else "No tasks were generated. Check the plan settings."
                        }
                        onReplaceGeneratedPlan(plan.map { item ->
                            "[AUTO_PLAN] " + if (arabic) {
                                "اليوم ${item.dayIndex + 1}: ${item.title} — ${item.durationMinutes} دقيقة"
                            } else {
                                "Day ${item.dayIndex + 1}: ${item.title} — ${item.durationMinutes} min"
                            }
                        })
                        null
                    }.exceptionOrNull()?.let { error ->
                        error.message ?: if (arabic) "تعذر إنشاء الخطة." else "Could not build the schedule."
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(label("إنشاء / تحديث الجدول", "Generate / refresh schedule", arabic)) }
            planError?.let { Text(it, color = Color(0xFFFFB4AB), fontSize = 12.sp) }
            OutlinedButton(
                onClick = {
                    val sourceTasks = tasks.filterNot { it.startsWith("[AUTO_PLAN] ") }
                    val days = planDays.toIntOrNull()
                    val dailyMinutes = minutesPerDay.toIntOrNull()
                    if (sourceTasks.isEmpty()) {
                        planError = if (arabic) "أضف مهامك أولًا." else "Add your study tasks first."
                    } else if (days == null || days !in 1..30 || dailyMinutes == null || dailyMinutes !in 15..600) {
                        planError = if (arabic) "حدد من 1 إلى 30 يومًا و15 إلى 600 دقيقة يوميًا." else "Choose 1–30 days and 15–600 minutes per day."
                    } else if (sourceTasks.any { task ->
                        val priority = (taskPriorities[task] ?: "3").toIntOrNull()
                        val weakness = (taskWeaknesses[task] ?: "3").toIntOrNull()
                        priority == null || priority !in 1..5 || weakness == null || weakness !in 1..5
                    }) {
                        planError = if (arabic) "الأولوية والضعف يجب أن يكونا من 1 إلى 5 لكل مهمة." else "Priority and weakness must be from 1 to 5 for every task."
                    } else {
                        val source = buildString {
                            appendLine("Create a study timetable for ${days} days, with a maximum of ${dailyMinutes} study minutes per day.")
                            appendLine("Estimated duration per task: ${minutesPerTopic.toIntOrNull()?.coerceIn(5, 240) ?: 30} minutes.")
                            appendLine("Student tasks, priority and weakness scores (1=low, 5=high):")
                            sourceTasks.forEach { task ->
                                appendLine("- $task | priority ${taskPriorities[task] ?: "3"}/5 | weakness ${taskWeaknesses[task] ?: "3"}/5")
                            }
                            appendLine("Distribute all feasible tasks realistically. Do not invent subjects, topics or exam dates.")
                        }
                        onGenerateAiPlan(source)
                    }
                },
                enabled = !aiBusy,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (aiBusy) CircularProgressIndicator(Modifier.size(18.dp), color = Aqua, strokeWidth = 2.dp)
                else Icon(Icons.Rounded.AutoAwesome, null)
                Spacer(Modifier.width(8.dp))
                Text(label("أنشئ خطة ذكية بالذكاء الاصطناعي", "Generate AI study plan", arabic))
            }
            if (aiBusy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Aqua)
            aiError?.let { Text(it, color = Color(0xFFFFB4AB), fontSize = 12.sp) }
        }
        if (aiPlan.isNotBlank()) {
            GlassPanel(Modifier.fillMaxWidth()) {
                Text(label("خطة المذاكرة الذكية", "AI study plan", arabic),
                    color = Aqua, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(aiPlan, color = White, fontSize = 13.sp)
                Text(label("الخطة اقتراح قابل للتعديل؛ راجع توزيع الوقت قبل الالتزام به.",
                    "This is an editable suggestion; review the time allocation before following it.",
                    arabic), color = Muted, fontSize = 11.sp)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = newTask,
                onValueChange = { newTask = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = { Text(label("مهمة جديدة...", "Add a study task...", arabic), color = Muted) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = White, unfocusedTextColor = White,
                    focusedBorderColor = Ice, unfocusedBorderColor = Color.White.copy(.2f),
                    cursorColor = Ice
                ),
                shape = RoundedCornerShape(16.dp)
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = { onAdd(newTask.trim()); newTask = "" },
                enabled = newTask.isNotBlank()
            ) { Icon(Icons.Rounded.Add, contentDescription = label("إضافة", "Add", arabic)) }
        }
        tasks.forEach { task ->
            val visibleTask = task.removePrefix("[AUTO_PLAN] ")
            GlassPanel(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = task in completed,
                            onCheckedChange = { onToggle(task, it) },
                            colors = CheckboxDefaults.colors(checkedColor = Aqua, uncheckedColor = Muted)
                        )
                        Text(
                            if (arabic) defaultArabic[visibleTask] ?: visibleTask else visibleTask,
                            color = White,
                            modifier = Modifier.weight(1f)
                        )
                        ExhaleGlassCircleButton(
                            onClick = { onRemove(task) },
                            size = 34.dp,
                            fallbackColor = Color.White.copy(alpha = 0.07f)
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = label("حذف المهمة", "Delete task", arabic),
                                tint = Muted)
                        }
                    }
                    if (!task.startsWith("[AUTO_PLAN] ")) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = taskPriorities[task] ?: "3",
                                onValueChange = {
                                    val value = it.filter(Char::isDigit).take(1)
                                    taskPriorities[task] = value
                                    plannerPrefs.edit().putString("priority_$task", value).apply()
                                },
                                modifier = Modifier.weight(1f), singleLine = true,
                                label = { Text(label("الأولوية 1–5", "Priority 1–5", arabic)) },
                                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = White, unfocusedTextColor = White,
                                    focusedBorderColor = Ice, unfocusedBorderColor = Color.White.copy(.2f))
                            )
                            OutlinedTextField(
                                value = taskWeaknesses[task] ?: "3",
                                onValueChange = {
                                    val value = it.filter(Char::isDigit).take(1)
                                    taskWeaknesses[task] = value
                                    plannerPrefs.edit().putString("weakness_$task", value).apply()
                                },
                                modifier = Modifier.weight(1f), singleLine = true,
                                label = { Text(label("الضعف 1–5", "Weakness 1–5", arabic)) },
                                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = White, unfocusedTextColor = White,
                                    focusedBorderColor = Ice, unfocusedBorderColor = Color.White.copy(.2f))
                            )
                        }
                    }
                }
            }
        }
        Text(label("مهامك محفوظة على هذا الجهاز ويمكنك تعديلها في أي وقت.",
            "Your tasks are saved on this device and can be edited anytime.", arabic),
            color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun AskPdfScreen(arabic: Boolean, value: String, onValue: (String) -> Unit,
                         sent: Boolean, onSend: () -> Unit, selectedPdf: String?,
                         pdfText: String, pdfLoading: Boolean, pdfError: String?, pdfAnswer: String?,
                         pdfSummary: String, pdfQuestions: String, pdfExamAnalysis: String, pdfAudioLesson: String,
                         aiBusy: Boolean, aiError: String?,
                         onSummarize: () -> Unit, onGenerateQuestions: () -> Unit, onAnalyzeExam: () -> Unit,
                         onGenerateAudioLesson: () -> Unit,
                         onPickImage: () -> Unit, onPickText: () -> Unit, onPickPdf: () -> Unit) {
    val context = LocalContext.current
    var ttsReady by remember { mutableStateOf(false) }
    val textToSpeech = remember(context) {
        TextToSpeech(context) { status -> ttsReady = status == TextToSpeech.SUCCESS }
    }
    DisposableEffect(textToSpeech) {
        onDispose {
            textToSpeech.stop()
            textToSpeech.shutdown()
        }
    }
    ScreenColumn {
        GlassPanel(Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.PictureAsPdf, null, tint = Aqua, modifier = Modifier.size(34.dp))
            Spacer(Modifier.height(10.dp))
            Text(label("اسأل محاضرتك", "Ask your lecture", arabic), color = White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(label("ارفع محاضرتك أو امتحانًا سابقًا، واسأل عنه، أو أنشئ ملخصًا وأسئلة وحلل نمط الامتحان والصعوبة مع أرقام الصفحات.", "Upload a lecture or past exam to ask questions, create a structured summary, generate MCQs, and analyze exam style and difficulty with page references.", arabic),
                color = Muted, fontSize = 13.sp)
            Spacer(Modifier.height(14.dp))
            OutlinedButton(onClick = onPickPdf, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.PictureAsPdf, null)
                Spacer(Modifier.width(8.dp))
                Text(label("اختيار ملف PDF", "Choose PDF", arabic))
            }
            OutlinedButton(onClick = onPickImage, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Image, null)
                Spacer(Modifier.width(8.dp))
                Text(label("استخراج النص من صورة", "Extract text from image", arabic))
            }
            OutlinedButton(onClick = onPickText, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Description, null)
                Spacer(Modifier.width(8.dp))
                Text(label("اختيار ملف دراسة", "Choose TXT, DOCX, PPTX, HTML, RTF, or CSV", arabic))
            }
            if (selectedPdf != null) {
                Spacer(Modifier.height(8.dp))
                Text(label("تم اختيار الملف: $selectedPdf", "Selected file: $selectedPdf", arabic), color = Mint, fontSize = 12.sp)
            }
            if (pdfLoading) {
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(Modifier.fillMaxWidth(), color = Aqua)
                Text(label("جاري قراءة محتوى الملف...", "Reading document text...", arabic), color = Muted, fontSize = 12.sp)
            }
            if (pdfText.isNotBlank()) {
                val sourcePages = Regex("\\[صفحة (\\d+)\\]").findAll(pdfText)
                    .mapNotNull { it.groupValues.getOrNull(1)?.toIntOrNull() }
                    .distinct().count()
                val ocrPages = Regex("\\[OCR\\]").findAll(pdfText).count()
                Spacer(Modifier.height(12.dp))
                Text(label("تم استخراج ${pdfText.length} حرف · ${sourcePages} صفحة · صفحات OCR: ${ocrPages}", "${pdfText.length} characters · ${sourcePages} pages · scanned OCR pages: ${ocrPages}", arabic),
                    color = Mint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(label("معاينة من بداية الملف:", "Preview from the beginning:", arabic), color = Ice, fontSize = 11.sp)
                Text(pdfText.take(1800), color = Muted, fontSize = 12.sp, maxLines = 9, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                OutlinedButton(
                    onClick = {
                        val languageResult = textToSpeech.setLanguage(if (arabic) Locale("ar") else Locale.US)
                        if (languageResult == TextToSpeech.LANG_MISSING_DATA ||
                            languageResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                            textToSpeech.language = Locale.getDefault()
                        }
                        splitTextForSpeech(pdfText.replace(Regex("\\[صفحة \\d+\\]"), "").replace("[OCR]", "")).forEachIndexed { index, chunk ->
                            textToSpeech.speak(
                                chunk,
                                if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD,
                                null,
                                "mozakra-lecture-$index"
                            )
                        }
                    },
                    enabled = ttsReady && pdfText.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Headphones, null)
                    Spacer(Modifier.width(8.dp))
                    Text(label("استمع للمحاضرة كاملة", "Listen to full lecture", arabic))
                }
                OutlinedButton(
                    onClick = { textToSpeech.stop() },
                    enabled = ttsReady && pdfText.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.StopCircle, null)
                    Spacer(Modifier.width(8.dp))
                    Text(label("إيقاف الصوت", "Stop audio", arabic))
                }
            }
            if (pdfError != null) {
                Spacer(Modifier.height(8.dp))
                Text(pdfError, color = Color(0xFFFFB4AB), fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = onSummarize,
                enabled = pdfText.length >= 40 && !pdfLoading && !aiBusy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.AutoAwesome, null)
                Spacer(Modifier.width(8.dp))
                Text(label("إنشاء ملخص ذكي من المحاضرة", "Generate AI study summary", arabic))
            }
            OutlinedButton(
                onClick = onGenerateQuestions,
                enabled = pdfText.length >= 40 && !pdfLoading && !aiBusy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Quiz, null)
                Spacer(Modifier.width(8.dp))
                Text(label("إنشاء 5 أسئلة امتحان من المحاضرة", "Generate 5 exam questions", arabic))
            }
            OutlinedButton(
                onClick = onAnalyzeExam,
                enabled = pdfText.length >= 40 && !pdfLoading && !aiBusy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Analytics, null)
                Spacer(Modifier.width(8.dp))
                Text(label("حلل نمط الامتحان ومستوى الصعوبة", "Analyze past-exam style and difficulty", arabic))
            }
            OutlinedButton(
                onClick = onGenerateAudioLesson,
                enabled = pdfText.length >= 40 && !pdfLoading && !aiBusy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Headphones, null)
                Spacer(Modifier.width(8.dp))
                Text(label("حوّل المحاضرة إلى درس صوتي", "Create an audio lesson", arabic))
            }
            if (aiBusy) {
                LinearProgressIndicator(Modifier.fillMaxWidth(), color = Aqua)
                Text(label("الذكاء الاصطناعي بيجهز النتيجة...", "AI is preparing your result...", arabic), color = Muted, fontSize = 12.sp)
            }
            if (aiError != null) {
                Text(aiError, color = Color(0xFFFFB4AB), fontSize = 12.sp)
            }
            if (pdfAudioLesson.isNotBlank()) {
                GlassPanel(Modifier.fillMaxWidth()) {
                    Text(label("الدرس الصوتي", "Audio lesson", arabic),
                        color = Aqua, fontWeight = FontWeight.Bold)
                    Text(pdfAudioLesson, color = White, fontSize = 13.sp)
                    Button(
                        onClick = {
                            val languageResult = textToSpeech.setLanguage(if (arabic) Locale("ar") else Locale.US)
                            if (languageResult == TextToSpeech.LANG_MISSING_DATA ||
                                languageResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                                textToSpeech.language = Locale.getDefault()
                            }
                            splitTextForSpeech(pdfAudioLesson).forEachIndexed { index, chunk ->
                                textToSpeech.speak(
                                    chunk,
                                    if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD,
                                    null,
                                    "mozakra-audio-lesson-$index"
                                )
                            }
                        },
                        enabled = ttsReady,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null)
                        Spacer(Modifier.width(8.dp))
                        Text(label("استمع للدرس", "Play audio lesson", arabic))
                    }
                    OutlinedButton(
                        onClick = { textToSpeech.stop() },
                        enabled = ttsReady,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.StopCircle, null)
                        Spacer(Modifier.width(8.dp))
                        Text(label("إيقاف الدرس", "Stop lesson", arabic))
                    }
                    Text(label("النص الصوتي مولّد من المحاضرة، والصوت يُقرأ بمحرك النطق الموجود على جهازك.",
                        "The lesson script is generated from your lecture and spoken by your device's text-to-speech engine.", arabic),
                        color = Muted, fontSize = 11.sp)
                }
            }
            if (pdfExamAnalysis.isNotBlank()) {
                GlassPanel(Modifier.fillMaxWidth()) {
                    Text(label("تحليل نمط الامتحان والصعوبة", "Exam style and difficulty analysis", arabic),
                        color = Aqua, fontWeight = FontWeight.Bold)
                    Text(pdfExamAnalysis, color = White, fontSize = 13.sp)
                }
            }
            if (pdfQuestions.isNotBlank()) {
                GlassPanel(Modifier.fillMaxWidth()) {
                    Text(label("أسئلة امتحان من مصدرك", "Source-grounded exam questions", arabic), color = Aqua, fontWeight = FontWeight.Bold)
                    Text(pdfQuestions, color = White, fontSize = 13.sp)
                }
            }
            if (pdfSummary.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                GlassPanel(Modifier.fillMaxWidth()) {
                    Text(label("ملخص ذكي من المحاضرة", "AI study summary", arabic),
                        color = Aqua, fontWeight = FontWeight.Bold)
                    Text(pdfSummary, color = White, fontSize = 13.sp)
                    Button(
                        onClick = {
                            val languageResult = textToSpeech.setLanguage(if (arabic) Locale("ar") else Locale.US)
                            if (languageResult == TextToSpeech.LANG_MISSING_DATA ||
                                languageResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                                textToSpeech.language = Locale.getDefault()
                            }
                            textToSpeech.speak(pdfSummary, TextToSpeech.QUEUE_FLUSH, null, "mozakra-summary")
                        },
                        enabled = ttsReady,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.VolumeUp, contentDescription = label("استمع للملخص", "Listen to summary", arabic))
                        Spacer(Modifier.width(8.dp))
                        Text(label("استمع للملخص", "Listen to summary", arabic))
                    }
                    Text(label("يمكنك الاستماع إلى الملخص باستخدام محرك تحويل النص إلى كلام الموجود على جهازك.", "Listen using your device text-to-speech engine.", arabic),
                        color = Muted, fontSize = 11.sp)
                }
            }
        }
        OutlinedTextField(value = value, onValueChange = onValue, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(label("اكتب سؤالك هنا...", "Type your question...", arabic), color = Muted) },
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = White, unfocusedTextColor = White,
                focusedBorderColor = Ice, unfocusedBorderColor = Color.White.copy(.2f)))
        Button(onClick = onSend, enabled = value.isNotBlank() && pdfText.length >= 40 && !pdfLoading && !aiBusy, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.Send, null)
            Spacer(Modifier.width(8.dp))
            Text(label("إرسال السؤال", "Send question", arabic))
        }
        if (sent) GlassPanel(Modifier.fillMaxWidth()) {
            Text(label("إجابة الذكاء الاصطناعي من المحاضرة", "AI answer grounded in your lecture", arabic),
                color = Aqua, fontWeight = FontWeight.Bold)
            Text(pdfAnswer.orEmpty(), color = White, fontSize = 13.sp)
            Text(label("الإجابة مبنية على النص المرفوع، مع الإشارة إلى أرقام الصفحات المتاحة في المصدر.", "This answer is grounded in the uploaded source and uses available page markers.", arabic),
                color = Muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun CompareLecturesScreen(arabic: Boolean) {
    val context = LocalContext.current
    var firstName by remember { mutableStateOf<String?>(null) }
    var secondName by remember { mutableStateOf<String?>(null) }
    var firstText by remember { mutableStateOf("") }
    var secondText by remember { mutableStateOf("") }
    var firstLoading by remember { mutableStateOf(false) }
    var secondLoading by remember { mutableStateOf(false) }
    var firstError by remember { mutableStateOf<String?>(null) }
    var secondError by remember { mutableStateOf<String?>(null) }
    var comparison by remember { mutableStateOf<LectureComparison?>(null) }

    fun loadDocument(uri: Uri, first: Boolean) {
        if (first) {
            firstLoading = true
            firstError = null
            firstText = ""
            firstName = null
        } else {
            secondLoading = true
            secondError = null
            secondText = ""
            secondName = null
        }
        comparison = null
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val name = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (index >= 0) cursor.getString(index) else null
                    } else null
                }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: label("ملف دراسي", "Study document", arabic)

        Thread {
            val result = runCatching {
                val mime = context.contentResolver.getType(uri).orEmpty()
                if (mime == "application/pdf" || name.endsWith(".pdf", ignoreCase = true)) {
                    extractPdfText(context.applicationContext, uri)
                } else {
                    extractPlainText(context.applicationContext, uri)
                }
            }
            Handler(Looper.getMainLooper()).post {
                if (first) {
                    firstLoading = false
                    result.onSuccess {
                        firstName = name
                        firstText = it.text
                        if (it.text.isBlank()) firstError = label("لم يتم العثور على نص قابل للمقارنة.", "No readable text was found.", arabic)
                        else if (it.ocrUnavailable) firstError = label("بعض الصفحات المصورة لم تُقرأ. راجع الملف قبل الاعتماد على المقارنة.", "Some scanned pages could not be read. Check the source before relying on the comparison.", arabic)
                    }.onFailure { firstError = it.localizedMessage ?: label("تعذر قراءة الملف.", "Could not read the file.", arabic) }
                } else {
                    secondLoading = false
                    result.onSuccess {
                        secondName = name
                        secondText = it.text
                        if (it.text.isBlank()) secondError = label("لم يتم العثور على نص قابل للمقارنة.", "No readable text was found.", arabic)
                        else if (it.ocrUnavailable) secondError = label("بعض الصفحات المصورة لم تُقرأ. راجع الملف قبل الاعتماد على المقارنة.", "Some scanned pages could not be read. Check the source before relying on the comparison.", arabic)
                    }.onFailure { secondError = it.localizedMessage ?: label("تعذر قراءة الملف.", "Could not read the file.", arabic) }
                }
            }
        }.start()
    }

    val firstPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) loadDocument(uri, true)
    }
    val secondPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) loadDocument(uri, false)
    }

    ScreenColumn {
        Text(label("قارن محاضرتين", "Compare two lectures", arabic),
            color = White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(label(
            "ارفع ملفين PDF أو TXT لاكتشاف الموضوعات المشتركة والنقاط الموجودة في كل محاضرة، مع الاحتفاظ بأرقام الصفحات.",
            "Choose two PDF or TXT files to find shared topics and document-specific terms, with page references.",
            arabic
        ), color = Muted, fontSize = 13.sp)

        GlassPanel(Modifier.fillMaxWidth()) {
            Text(label("المحاضرة الأولى", "First lecture", arabic), color = White, fontWeight = FontWeight.Bold)
            Text(firstName ?: label("لم يتم اختيار ملف", "No file selected", arabic), color = if (firstName == null) Muted else Aqua, fontSize = 13.sp)
            if (firstLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
            firstError?.let { Text(it, color = Violet, fontSize = 12.sp) }
            OutlinedButton(onClick = { firstPicker.launch(arrayOf("application/pdf", "text/plain", "text/markdown")) },
                modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.UploadFile, null)
                Spacer(Modifier.width(8.dp))
                Text(label("اختيار الملف الأول", "Choose first file", arabic))
            }
        }

        GlassPanel(Modifier.fillMaxWidth()) {
            Text(label("المحاضرة الثانية", "Second lecture", arabic), color = White, fontWeight = FontWeight.Bold)
            Text(secondName ?: label("لم يتم اختيار ملف", "No file selected", arabic), color = if (secondName == null) Muted else Aqua, fontSize = 13.sp)
            if (secondLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
            secondError?.let { Text(it, color = Violet, fontSize = 12.sp) }
            OutlinedButton(onClick = { secondPicker.launch(arrayOf("application/pdf", "text/plain", "text/markdown")) },
                modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.UploadFile, null)
                Spacer(Modifier.width(8.dp))
                Text(label("اختيار الملف الثاني", "Choose second file", arabic))
            }
        }

        Button(
            onClick = { comparison = LectureComparisonEngine.compare(firstText, secondText) },
            enabled = firstText.isNotBlank() && secondText.isNotBlank() && !firstLoading && !secondLoading,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.CompareArrows, null)
            Spacer(Modifier.width(8.dp))
            Text(label("ابدأ المقارنة", "Compare lectures", arabic))
        }

        comparison?.let { result ->
            GlassPanel(Modifier.fillMaxWidth()) {
                Text(label("نسبة تشابه المصطلحات", "Term overlap", arabic),
                    color = White, fontWeight = FontWeight.Bold)
                Text("${result.overlapPercent}%", color = Aqua, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                LinearProgressIndicator(
                    progress = { result.overlapPercent / 100f },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                    color = Mint, trackColor = Color.White.copy(.12f)
                )
                ComparisonTermSection(label("موضوعات مشتركة", "Shared topics", arabic), result.sharedTopics)
                ComparisonTermSection(label("موجودة في المحاضرة الأولى فقط", "Only in lecture one", arabic), result.firstOnlyTopics)
                ComparisonTermSection(label("موجودة في المحاضرة الثانية فقط", "Only in lecture two", arabic), result.secondOnlyTopics)
            }
            if (result.firstEvidence.isNotEmpty()) ComparisonEvidenceCard(
                label("شواهد من المحاضرة الأولى", "Evidence from lecture one", arabic), result.firstEvidence, arabic
            )
            if (result.secondEvidence.isNotEmpty()) ComparisonEvidenceCard(
                label("شواهد من المحاضرة الثانية", "Evidence from lecture two", arabic), result.secondEvidence, arabic
            )
            Text(label(
                "المقارنة محلية وتعتمد على تداخل المصطلحات والجمل المستخرجة، وليست حكمًا على تطابق المعنى العلمي. راجع النص الأصلي، خصوصًا الصفحات التي تعتمد على OCR.",
                "This is an offline lexical comparison of extracted terms and sentences, not a semantic assessment. Verify the original documents, especially OCR pages.",
                arabic
            ), color = Muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun ComparisonTermSection(title: String, terms: List<String>) {
    Text(title, color = White, fontWeight = FontWeight.SemiBold)
    Text(
        terms.takeIf { it.isNotEmpty() }?.joinToString(" · ") ?: "—",
        color = Aqua, fontSize = 13.sp
    )
}

@Composable
private fun ComparisonEvidenceCard(title: String, evidence: List<ComparisonEvidence>, arabic: Boolean) {
    GlassPanel(Modifier.fillMaxWidth()) {
        Text(title, color = White, fontWeight = FontWeight.Bold)
        evidence.forEach { item ->
            Text(label("صفحة ${item.page}", "Page ${item.page}", arabic), color = Aqua, fontSize = 11.sp)
            Text(item.text, color = White, fontSize = 13.sp)
        }
    }
}

@Composable
private fun TutorScreen(arabic: Boolean, onNavigate: (String) -> Unit) {
    ScreenColumn {
        GlassPanel(Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.AutoAwesome, null, tint = Violet, modifier = Modifier.size(34.dp))
            Spacer(Modifier.height(10.dp))
            Text("Mozakra Intelligence", color = White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(label("المعلم الذكي يشرح محاضرتك ويجيب عن أسئلتك اعتمادًا على المصدر، ويجهز ملخصًا وأسئلة امتحان مع أرقام الصفحات.", "Ask the AI tutor about an imported lecture, generate a source-grounded summary, or create exam questions with page references.", arabic),
                color = Muted, fontSize = 13.sp)
        }
        Button(
            onClick = { onNavigate("pdf") },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.AutoAwesome, null)
            Spacer(Modifier.width(8.dp))
            Text(label("ابدأ المعلم الذكي", "Open AI tutor", arabic))
        }
        val tools = listOf(
            Triple(label("اسأل عن محاضرتك", "Ask your lecture", arabic), Icons.Rounded.Psychology, "pdf"),
            Triple(label("أنشئ اختبارًا", "Create a test", arabic), Icons.Rounded.Quiz, "quiz"),
            Triple(label("راجع البطاقات", "Review flashcards", arabic), Icons.Rounded.Style, "flashcards"),
            Triple(label("نظّم خطة مذاكرتك", "Plan your study", arabic), Icons.Rounded.CalendarMonth, "planner"),
            Triple(label("اكتب ملاحظاتك", "Write study notes", arabic), Icons.Rounded.Edit, "notes"),
            Triple(label("مؤقت التركيز", "Focus timer", arabic), Icons.Rounded.Timer, "focus"),
            Triple(label("أنشئ بطاقاتك بنفسك", "Create your own flashcards", arabic), Icons.Rounded.Style, "mycards"),
            Triple(label("قارن محاضرتين", "Compare two lectures", arabic), Icons.Rounded.CompareArrows, "compare")
        )
        tools.forEach { (title, icon, destination) ->
            GlassPanel(Modifier.fillMaxWidth().clickable { onNavigate(destination) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, null, tint = Aqua)
                    Spacer(Modifier.width(12.dp))
                    Text(title, color = White, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Icon(Icons.Rounded.ArrowForward, null, tint = Muted)
                }
            }
        }
        Text(label("ملاحظة: ارفع المحاضرة أولًا لاستخدام إجابات المعلم الذكي والملخص والأسئلة. الخدمات السحابية تحتاج إعداد Firebase؛ وتظل أدوات المذاكرة المحلية متاحة.", "Import a lecture first to use AI answers, summaries and exam questions. Cloud services require Firebase setup; offline study tools remain available.", arabic),
            color = Muted, fontSize = 12.sp)
    }
}



@Composable
private fun MyFlashcardsScreen(arabic: Boolean, sourceText: String) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("my_flashcards", Context.MODE_PRIVATE) }
    var cards by remember {
        mutableStateOf(runCatching {
            val array = JSONArray(prefs.getString("cards", "[]"))
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val front = item.optString("front").trim()
                val back = item.optString("back").trim()
                if (front.isBlank() || back.isBlank()) null else UserFlashcard(
                    front, back, item.optLong("dueAt", 0L), item.optInt("intervalDays", 0),
                    item.optInt("repetitions", 0), item.optDouble("easeFactor", 2.5)
                )
            }
        }.getOrDefault(emptyList()))
    }
    var front by remember { mutableStateOf("") }
    var back by remember { mutableStateOf("") }
    var editingIndex by remember { mutableIntStateOf(-1) }
    var reviewMode by remember { mutableStateOf(false) }
    var reviewIndex by remember { mutableIntStateOf(0) }
    var revealed by remember { mutableStateOf(false) }
    var reviewedCount by remember { mutableIntStateOf(prefs.getInt("reviewed_count", 0)) }
    var sourceGenerationMessage by remember { mutableStateOf<String?>(null) }

    fun persist(updated: List<UserFlashcard>) {
        val array = JSONArray()
        updated.forEach { card ->
            array.put(JSONObject().put("front", card.front).put("back", card.back)
                .put("dueAt", card.dueAt).put("intervalDays", card.intervalDays)
                .put("repetitions", card.repetitions).put("easeFactor", card.easeFactor))
        }
        prefs.edit().putString("cards", array.toString()).apply()
        cards = updated
        if (updated.isEmpty()) {
            reviewMode = false
            reviewIndex = 0
            revealed = false
        } else if (reviewIndex >= updated.size) {
            reviewIndex = updated.lastIndex
        }
    }

    fun clearEditor() {
        front = ""
        back = ""
        editingIndex = -1
    }

    val exportFlashcardsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val backup = JSONObject().put("formatVersion", 1).put("cards", JSONArray().apply {
                cards.forEach { card ->
                    put(JSONObject()
                        .put("front", card.front)
                        .put("back", card.back)
                        .put("dueAt", card.dueAt)
                        .put("intervalDays", card.intervalDays)
                        .put("repetitions", card.repetitions)
                        .put("easeFactor", card.easeFactor))
                }
            })
            val result = runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                    it.write(backup.toString(2))
                } ?: throw IllegalStateException("Could not open the selected file.")
            }
            android.widget.Toast.makeText(
                context,
                if (result.isSuccess) label("تم تصدير البطاقات", "Flashcards exported", arabic)
                else label("تعذر تصدير البطاقات", "Could not export flashcards", arabic),
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
    }
    val importFlashcardsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val result = runCatching {
                val input = context.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("Could not read the selected file.")
                val raw = input.use { stream ->
                    val output = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val count = stream.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= 2 * 1024 * 1024) {
                            "Flashcard backup exceeds the 2 MB import limit."
                        }
                        output.write(buffer, 0, count)
                    }
                    output.toString(Charsets.UTF_8.name())
                }
                val root = JSONObject(raw)
                require(root.optInt("formatVersion", -1) == 1) { "Unsupported flashcard backup version." }
                val array = root.optJSONArray("cards") ?: throw IllegalArgumentException("No cards found in backup.")
                require(array.length() in 1..5000) { "Flashcard backup must contain between 1 and 5,000 cards." }
                val importedKeys = mutableSetOf<String>()
                val imported = (0 until array.length()).mapNotNull { index ->
                    val item = array.optJSONObject(index) ?: return@mapNotNull null
                    val itemFront = item.optString("front").trim()
                    val itemBack = item.optString("back").trim()
                    if (itemFront.isBlank() || itemBack.isBlank() ||
                        itemFront.length > 10_000 || itemBack.length > 10_000) return@mapNotNull null
                    val normalizedFront = normalizeStudyText(itemFront)
                    if (normalizedFront.isBlank() || !importedKeys.add(normalizedFront)) return@mapNotNull null
                    UserFlashcard(
                        itemFront, itemBack, item.optLong("dueAt", 0L).coerceAtLeast(0L),
                        item.optInt("intervalDays", 0).coerceIn(0, 3650),
                        item.optInt("repetitions", 0).coerceIn(0, 100_000),
                        item.optDouble("easeFactor", 2.5).coerceIn(1.3, 2.8)
                    )
                }
                require(imported.isNotEmpty()) { "The backup contains no valid flashcards." }
                imported
            }
            result.onSuccess { imported ->
                val existing = cards.map { normalizeStudyText(it.front) }.toSet()
                val additions = imported.filter { normalizeStudyText(it.front) !in existing }
                if (additions.isNotEmpty()) persist(additions + cards)
                android.widget.Toast.makeText(
                    context,
                    label("تم استيراد ${additions.size} بطاقة جديدة", "Imported ${additions.size} new cards", arabic),
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }.onFailure {
                android.widget.Toast.makeText(
                    context,
                    label("ملف النسخة الاحتياطية غير صالح", "Invalid flashcard backup", arabic),
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    ScreenColumn {
        Text(label("بطاقاتي التعليمية", "My flashcards", arabic),
            color = White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(label("اكتب السؤال في الأمام والإجابة في الخلف، وراجعهم وقت ما تحب.",
            "Write a question on the front and its answer on the back, then review whenever you want.", arabic),
            color = Muted, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { exportFlashcardsLauncher.launch("Mozakra-flashcards.json") },
                enabled = cards.isNotEmpty(),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.FileDownload, null)
                Spacer(Modifier.width(6.dp))
                Text(label("تصدير", "Export", arabic))
            }
            OutlinedButton(
                onClick = { importFlashcardsLauncher.launch(arrayOf("application/json", "text/*")) },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.FileUpload, null)
                Spacer(Modifier.width(6.dp))
                Text(label("استيراد", "Import", arabic))
            }
        }
        if (sourceText.isNotBlank()) {
            GlassPanel(Modifier.fillMaxWidth()) {
                Text(label("إنشاء بطاقات من المحاضرة الحالية", "Generate cards from the current lecture", arabic),
                    color = White, fontWeight = FontWeight.Bold)
                Text(label("بطاقات إكمال جملة من النص المستخرج، مع رقم الصفحة في الإجابة.", "Cloze cards generated from extracted text, with the source page in each answer.", arabic),
                    color = Muted, fontSize = 12.sp)
                Button(onClick = {
                    val generated = SourceFlashcardEngine.generate(sourceText, arabic = arabic)
                    val existing = cards.map { normalizeStudyText(it.front) }.toSet()
                    val additions = generated.filter { normalizeStudyText(it.front) !in existing }
                        .map { UserFlashcard(it.front, it.back) }
                    if (additions.isNotEmpty()) {
                        persist(additions + cards)
                        sourceGenerationMessage = label(
                            "تمت إضافة ${additions.size} بطاقة من المحاضرة.",
                            "Added ${additions.size} cards from the lecture.", arabic
                        )
                    } else {
                        sourceGenerationMessage = label(
                            "لم نعثر على بطاقات جديدة مناسبة، أو أن البطاقات موجودة بالفعل.",
                            "No new suitable cards were found, or these cards already exist.", arabic
                        )
                    }
                }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.AutoAwesome, null)
                    Spacer(Modifier.width(8.dp))
                    Text(label("ولّد بطاقات من الملف", "Generate from document", arabic))
                }
                sourceGenerationMessage?.let { Text(it, color = Aqua, fontSize = 12.sp) }
            }
        } else {
            Text(label("افتح محاضرة من شاشة «اسأل ملفك» أولًا لتوليد بطاقات من مصدرها.",
                "Open a lecture in Ask your PDF first to generate source-based cards.", arabic),
                color = Muted, fontSize = 11.sp)
        }
        if (cards.isNotEmpty()) {
            GlassPanel(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${cards.size}", color = Aqua, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        Text(label("بطاقة محفوظة", "Saved cards", arabic), color = Muted, fontSize = 12.sp)
                        Text(label("${cards.count { it.dueAt <= System.currentTimeMillis() }} مستحقة للمراجعة",
                            "${cards.count { it.dueAt <= System.currentTimeMillis() }} due for review", arabic),
                            color = Mint, fontSize = 11.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("$reviewedCount", color = Mint, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Text(label("مراجعة مكتملة", "Reviews completed", arabic), color = Muted, fontSize = 12.sp)
                    }
                }
                Button(
                    onClick = {
                        cards = cards.sortedBy { it.dueAt }
                        reviewMode = true
                        reviewIndex = 0
                        revealed = false
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Style, null)
                    Spacer(Modifier.width(8.dp))
                    Text(label("ابدأ مراجعة البطاقات", "Start reviewing", arabic))
                }
            }
        }
        if (reviewMode && cards.isNotEmpty()) {
            val current = cards[reviewIndex.coerceIn(cards.indices)]
            GlassPanel(Modifier.fillMaxWidth().heightIn(min = 230.dp).clickable {
                revealed = !revealed
            }) {
                Text("${reviewIndex + 1} / ${cards.size}",
                    color = Aqua, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(20.dp))
                Text(label(if (revealed) "الإجابة" else "السؤال",
                    if (revealed) "Answer" else "Question", arabic),
                    color = Muted, fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                Text(if (revealed) current.back else current.front,
                    color = White, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(18.dp))
                Text(label("اضغط على البطاقة لقلبها", "Tap the card to flip it", arabic),
                    color = Muted, fontSize = 11.sp)
            }
            Button(onClick = { revealed = !revealed }, modifier = Modifier.fillMaxWidth()) {
                Text(label(if (revealed) "إظهار السؤال" else "إظهار الإجابة",
                    if (revealed) "Show question" else "Show answer", arabic))
            }
            Text(label("حدد مستوى تذكرك لتحديد موعد المراجعة القادمة",
                "Rate your recall to schedule the next review", arabic), color = Muted, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    Triple(label("صعبة", "Again", arabic), 0, Color(0xFFFFB4AB)),
                    Triple(label("متوسطة", "Hard", arabic), 1, Color(0xFFFFD18A)),
                    Triple(label("جيدة", "Good", arabic), 2, Aqua),
                    Triple(label("سهلة", "Easy", arabic), 3, Mint)
                ).forEach { (rating, grade, tint) ->
                    OutlinedButton(
                        onClick = {
                            recordStudyActivity(context, "flashcard")
                            val updated = cards.toMutableList()
                            val schedule = SpacedRepetition.schedule(
                                rating = grade,
                                nowMillis = System.currentTimeMillis(),
                                previousIntervalDays = current.intervalDays,
                                previousRepetitions = current.repetitions,
                                previousEaseFactor = current.easeFactor
                            )
                            updated[reviewIndex] = current.copy(
                                dueAt = schedule.dueAt,
                                intervalDays = schedule.intervalDays,
                                repetitions = schedule.repetitions,
                                easeFactor = schedule.easeFactor
                            )
                            persist(updated)
                            reviewedCount += 1
                            prefs.edit().putInt("reviewed_count", reviewedCount).apply()
                            reviewIndex = (reviewIndex + 1) % cards.size
                            revealed = false
                        },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
                    ) { Text(rating, color = tint, fontSize = 12.sp) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        reviewIndex = if (reviewIndex == 0) cards.lastIndex else reviewIndex - 1
                        revealed = false
                    },
                    modifier = Modifier.weight(1f)
                ) { Text(label("السابقة", "Previous", arabic), color = White) }
                OutlinedButton(
                    onClick = {
                        reviewIndex = (reviewIndex + 1) % cards.size
                        revealed = false
                    },
                    modifier = Modifier.weight(1f)
                ) { Text(label("تخطي", "Skip", arabic), color = White) }
            }
            TextButton(onClick = { reviewMode = false; revealed = false },
                modifier = Modifier.fillMaxWidth()) {
                Text(label("إنهاء المراجعة", "Finish review", arabic), color = Muted)
            }
        }

        GlassPanel(Modifier.fillMaxWidth()) {
            Text(label(if (editingIndex >= 0) "تعديل البطاقة" else "إنشاء بطاقة جديدة",
                if (editingIndex >= 0) "Edit flashcard" else "Create a flashcard", arabic),
                color = Aqua, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = front,
                onValueChange = { front = it },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                label = { Text(label("السؤال / وجه البطاقة", "Question / Front", arabic)) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = White, unfocusedTextColor = White,
                    focusedBorderColor = Ice, unfocusedBorderColor = Color.White.copy(.2f),
                    focusedLabelColor = Ice, unfocusedLabelColor = Muted, cursorColor = Ice
                )
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = back,
                onValueChange = { back = it },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                label = { Text(label("الإجابة / ظهر البطاقة", "Answer / Back", arabic)) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = White, unfocusedTextColor = White,
                    focusedBorderColor = Ice, unfocusedBorderColor = Color.White.copy(.2f),
                    focusedLabelColor = Ice, unfocusedLabelColor = Muted, cursorColor = Ice
                )
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = {
                    val updated = cards.toMutableList()
                    val card = if (editingIndex in updated.indices) {
                        updated[editingIndex].copy(front = front.trim(), back = back.trim())
                    } else UserFlashcard(front.trim(), back.trim())
                    if (editingIndex in updated.indices) updated[editingIndex] = card
                    else updated.add(0, card)
                    persist(updated)
                    clearEditor()
                },
                enabled = front.isNotBlank() && back.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Save, null)
                Spacer(Modifier.width(8.dp))
                Text(label(if (editingIndex >= 0) "حفظ التعديل" else "حفظ البطاقة",
                    if (editingIndex >= 0) "Save changes" else "Save flashcard", arabic))
            }
            if (editingIndex >= 0) {
                TextButton(onClick = { clearEditor() }, modifier = Modifier.fillMaxWidth()) {
                    Text(label("إلغاء", "Cancel", arabic), color = Muted)
                }
            }
        }

        if (cards.isEmpty()) {
            GlassPanel(Modifier.fillMaxWidth()) {
                Text(label("لسه ما أنشأتش بطاقات. ابدأ بأول سؤال وإجابته.",
                    "No custom cards yet. Add your first question and answer.", arabic),
                    color = Muted, fontSize = 14.sp)
            }
        } else {
            Text(label("كل البطاقات", "All flashcards", arabic),
                color = White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            cards.forEachIndexed { index, card ->
                GlassPanel(Modifier.fillMaxWidth()) {
                    Text(card.front, color = White, fontWeight = FontWeight.SemiBold)
                    Text(card.back, color = Muted, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        IconButton(onClick = {
                            front = card.front
                            back = card.back
                            editingIndex = index
                            reviewMode = false
                        }) {
                            Icon(Icons.Rounded.Edit,
                                contentDescription = label("تعديل", "Edit", arabic), tint = Aqua)
                        }
                        IconButton(onClick = {
                            persist(cards.filterIndexed { itemIndex, _ -> itemIndex != index })
                            if (editingIndex == index) clearEditor()
                            else if (editingIndex > index) editingIndex -= 1
                        }) {
                            Icon(Icons.Rounded.Delete,
                                contentDescription = label("حذف", "Delete", arabic), tint = Muted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusTimerScreen(arabic: Boolean) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("focus_timer", Context.MODE_PRIVATE) }
    var selectedMinutes by remember { mutableIntStateOf(prefs.getInt("selected_minutes", 25).coerceIn(15, 45)) }
    var endAtMillis by remember { mutableLongStateOf(prefs.getLong("end_at", 0L)) }
    var remainingSeconds by remember {
        mutableIntStateOf(
            if (endAtMillis > 0L) ((endAtMillis - System.currentTimeMillis() + 999L) / 1000L)
                .coerceIn(0L, selectedMinutes * 60L).toInt()
            else prefs.getInt("remaining_seconds", selectedMinutes * 60).coerceIn(0, selectedMinutes * 60)
        )
    }
    var isRunning by remember { mutableStateOf(endAtMillis > System.currentTimeMillis()) }
    var sessions by remember { mutableIntStateOf(prefs.getInt("sessions", 0)) }
    var totalMinutes by remember { mutableIntStateOf(prefs.getInt("total_minutes", 0)) }

    fun persistTimer() {
        prefs.edit()
            .putInt("selected_minutes", selectedMinutes)
            .putInt("remaining_seconds", remainingSeconds)
            .putLong("end_at", endAtMillis)
            .apply()
    }

    fun finishSession() {
        recordStudyActivity(context, "focus")
        isRunning = false
        endAtMillis = 0L
        sessions += 1
        totalMinutes += selectedMinutes
        remainingSeconds = selectedMinutes * 60
        prefs.edit()
            .putInt("sessions", sessions)
            .putInt("total_minutes", totalMinutes)
            .putInt("remaining_seconds", remainingSeconds)
            .putLong("end_at", 0L)
            .apply()
    }

    LaunchedEffect(isRunning, endAtMillis) {
        if (endAtMillis > 0L) {
            if (endAtMillis <= System.currentTimeMillis()) {
                finishSession()
            } else if (isRunning) {
                while (isRunning && endAtMillis > 0L) {
                    val left = ((endAtMillis - System.currentTimeMillis() + 999L) / 1000L)
                        .coerceAtLeast(0L).toInt()
                    remainingSeconds = left
                    prefs.edit().putInt("remaining_seconds", left).apply()
                    if (left == 0) {
                        finishSession()
                        break
                    }
                    delay(500L)
                }
            }
        }
    }

    val timeText = String.format(Locale.US, "%02d:%02d",
        remainingSeconds / 60, remainingSeconds % 60)
    val progress = remainingSeconds / (selectedMinutes * 60f)

    ScreenColumn {
        Text(label("جلسة تركيز بدون تشتيت", "A distraction-free focus session", arabic),
            color = White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        Text(label("اختار مدة مناسبة، ابدأ المذاكرة، وخد راحة بعد انتهاء الجلسة.",
            "Choose a duration, focus on studying, then take a break when the session ends.", arabic),
            color = Muted, fontSize = 13.sp)
        GlassPanel(Modifier.fillMaxWidth()) {
            Text(label("مدة الجلسة", "Session length", arabic),
                color = Aqua, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()) {
                listOf(15, 25, 45).forEach { minutes ->
                    FilterChip(
                        selected = selectedMinutes == minutes,
                        onClick = {
                            if (!isRunning) {
                                selectedMinutes = minutes
                                remainingSeconds = minutes * 60
                                persistTimer()
                            }
                        },
                        label = { Text("$minutes ${label("دقيقة", "min", arabic)}") },
                        enabled = !isRunning
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(timeText, color = White, fontSize = 54.sp, fontWeight = FontWeight.Bold)
            }
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                color = Aqua,
                trackColor = Color.White.copy(.12f)
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    if (isRunning) {
                        when (val pauseResult = FocusTimerEngine.pause(
                            endAtMillis = endAtMillis,
                            nowMillis = System.currentTimeMillis(),
                            maximumSeconds = selectedMinutes * 60
                        )) {
                            FocusTimerEngine.PauseResult.Completed -> finishSession()
                            is FocusTimerEngine.PauseResult.Paused -> {
                                remainingSeconds = pauseResult.remainingSeconds
                                isRunning = false
                                endAtMillis = 0L
                                persistTimer()
                            }
                        }
                    } else {
                        endAtMillis = System.currentTimeMillis() + remainingSeconds * 1000L
                        isRunning = true
                        persistTimer()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null)
                Spacer(Modifier.width(8.dp))
                Text(label(if (isRunning) "إيقاف مؤقت" else "ابدأ التركيز",
                    if (isRunning) "Pause" else "Start focus", arabic))
            }
            OutlinedButton(
                onClick = {
                    isRunning = false
                    endAtMillis = 0L
                    remainingSeconds = selectedMinutes * 60
                    persistTimer()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Refresh, null)
                Spacer(Modifier.width(8.dp))
                Text(label("إعادة ضبط الجلسة", "Reset session", arabic), color = White)
            }
        }
        GlassPanel(Modifier.fillMaxWidth()) {
            Text(label("إحصائيات تركيزك على هذا الجهاز", "Your focus stats on this device",
                arabic), color = White, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("$sessions", color = Aqua, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Text(label("جلسة مكتملة", "Sessions completed", arabic),
                        color = Muted, fontSize = 12.sp)
                }
                Column(Modifier.weight(1f)) {
                    Text("$totalMinutes", color = Mint, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Text(label("دقيقة تركيز", "Focus minutes", arabic),
                        color = Muted, fontSize = 12.sp)
                }
            }
        }
        Text(label("يُستعاد الوقت الصحيح عند الرجوع للتطبيق حتى لو انتقلت لشاشة أخرى أو أُغلق التطبيق. لا يرسل المؤقت إشعارات بعد الإغلاق.",
            "The timer restores the correct remaining time when you return, even after leaving the screen or closing the app. It does not send notifications after closure.", arabic),
            color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun GroupsScreen(arabic: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("study_community", Context.MODE_PRIVATE) }
    val todayEpochDay = java.time.LocalDate.now().toEpochDay()
    var challengeStartDay by remember {
        mutableLongStateOf(prefs.getLong("challenge_start_day", -1L).let { saved ->
            if (saved >= 0L) saved else todayEpochDay.also {
                prefs.edit().putLong("challenge_start_day", it).apply()
            }
        })
    }
    val activityDays = remember {
        prefs.getStringSet("activity_days", emptySet())
            ?.mapNotNull { it.toLongOrNull() }?.toSet().orEmpty()
    }
    val completedDays = StudyActivityTracker.completedChallengeDays(challengeStartDay, activityDays)
    var groupName by remember { mutableStateOf("") }
    var inviteCode by remember { mutableStateOf("") }
    var myGroups by remember { mutableStateOf(emptyList<StudyGroupSummary>()) }
    var groupError by remember { mutableStateOf<String?>(null) }
    var inviteToShare by remember { mutableStateOf<String?>(null) }
    var selectedGroup by remember { mutableStateOf<StudyGroupSummary?>(null) }
    var groupPosts by remember { mutableStateOf(emptyList<StudyGroupPost>()) }
    var groupLeaderboard by remember { mutableStateOf(emptyList<StudyGroupLeaderboardEntry>()) }
    var postDraft by remember { mutableStateOf("") }
    var detailsBusy by remember { mutableStateOf(false) }
    var reportTarget by remember { mutableStateOf<StudyGroupPost?>(null) }
    var reportReason by remember { mutableStateOf("spam") }
    var reportDetails by remember { mutableStateOf("") }
    var reportBusy by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    fun refreshGroups() {
        if (busy) return
        busy = true
        groupError = null
        scope.launch {
            runCatching { StudyGroupClient.list(context) }
                .onSuccess { myGroups = it }
                .onFailure { groupError = it.localizedMessage ?: "Could not load your study groups." }
            busy = false
        }
    }

    fun openGroup(group: StudyGroupSummary) {
        selectedGroup = group
        groupPosts = emptyList()
        groupLeaderboard = emptyList()
        detailsBusy = true
        scope.launch {
            val postsResult = runCatching { StudyGroupClient.posts(context, group.groupId) }
            val leaderboardResult = runCatching { StudyGroupClient.leaderboard(context, group.groupId) }
            if (selectedGroup?.groupId == group.groupId) {
                postsResult.onSuccess { groupPosts = it }
                    .onFailure { groupError = it.localizedMessage ?: "Could not load group posts." }
                leaderboardResult.onSuccess { groupLeaderboard = it }
                    .onFailure { groupError = it.localizedMessage ?: "Could not load the leaderboard." }
            }
            detailsBusy = false
        }
    }

    ScreenColumn {
        Text(label("مجتمع المذاكرة", "Study community", arabic),
            color = White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        GlassPanel(Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.Groups, null, tint = Mint, modifier = Modifier.size(34.dp))
            Spacer(Modifier.height(10.dp))
            Text(label("مجموعات مذاكرة خاصة بدعوة", "Private invite-only study groups", arabic),
                color = White, fontWeight = FontWeight.Bold, fontSize = 19.sp)
            Text(label("أنشئ مجموعة وشارك رمز الدعوة مع زملائك، أو انضم لمجموعة باستخدام رمز وصل إليك.",
                "Create a group and share its invite code with classmates, or join a group using a code you received.", arabic),
                color = Muted, fontSize = 13.sp)
            OutlinedTextField(
                value = groupName, onValueChange = { groupName = it.take(60) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(label("اسم المجموعة", "Group name", arabic)) },
                singleLine = true
            )
            Button(
                onClick = {
                    if (!busy) {
                        busy = true; groupError = null; inviteToShare = null
                        scope.launch {
                            runCatching { StudyGroupClient.create(context, groupName) }
                                .onSuccess { created ->
                                    prefs.edit().putBoolean("cloud_group_sync_enabled", true).apply()
                                    groupName = ""
                                    inviteToShare = created.inviteCode
                                    myGroups = runCatching { StudyGroupClient.list(context) }.getOrDefault(myGroups)
                                }
                                .onFailure { groupError = it.localizedMessage ?: "Could not create the group." }
                            busy = false
                        }
                    }
                },
                enabled = groupName.trim().length >= 3 && !busy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Add, null)
                Spacer(Modifier.width(8.dp))
                Text(label("إنشاء مجموعة", "Create group", arabic))
            }
            OutlinedTextField(
                value = inviteCode, onValueChange = { inviteCode = it.filter { c -> c.isLetterOrDigit() }.take(12).uppercase() },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(label("رمز الدعوة المكوّن من 12 حرفًا", "12-character invite code", arabic)) },
                singleLine = true
            )
            OutlinedButton(
                onClick = {
                    if (!busy) {
                        busy = true; groupError = null
                        scope.launch {
                            runCatching { StudyGroupClient.join(context, inviteCode) }
                                .onSuccess {
                                    prefs.edit().putBoolean("cloud_group_sync_enabled", true).apply()
                                    inviteCode = ""
                                    myGroups = runCatching { StudyGroupClient.list(context) }.getOrDefault(myGroups)
                                }
                                .onFailure { groupError = it.localizedMessage ?: "Could not join the group." }
                            busy = false
                        }
                    }
                },
                enabled = inviteCode.length == 12 && !busy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.GroupAdd, null)
                Spacer(Modifier.width(8.dp))
                Text(label("انضمام باستخدام الرمز", "Join with invite code", arabic))
            }
            OutlinedButton(onClick = { refreshGroups() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Refresh, null)
                Spacer(Modifier.width(8.dp))
                Text(label("تحديث مجموعاتي", "Refresh my groups", arabic))
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Aqua)
            if (groupError != null) Text(groupError!!, color = Color(0xFFFFB4AB), fontSize = 12.sp)
            if (inviteToShare != null) {
                Text(label("رمز الدعوة: $inviteToShare", "Invite code: $inviteToShare", arabic),
                    color = Mint, fontWeight = FontWeight.Bold)
                Button(onClick = {
                    val message = label("انضم لمجموعة المذاكرة على Mozakra. رمز الدعوة: $inviteToShare",
                        "Join my Mozakra study group. Invite code: $inviteToShare", arabic)
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"; putExtra(Intent.EXTRA_TEXT, message)
                    }
                    context.startActivity(Intent.createChooser(sendIntent, label("مشاركة الدعوة", "Share invitation", arabic)))
                }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Share, null)
                    Spacer(Modifier.width(8.dp))
                    Text(label("مشاركة رمز الدعوة", "Share invite code", arabic))
                }
            }
        }
        myGroups.forEach { group ->
            GlassPanel(Modifier.fillMaxWidth()) {
                Text(group.name, color = White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                if (group.description.isNotBlank()) Text(group.description, color = Muted, fontSize = 12.sp)
                Text(label("${group.memberCount} أعضاء", "${group.memberCount} members", arabic), color = Aqua, fontSize = 12.sp)
                OutlinedButton(
                    onClick = { openGroup(group) },
                    enabled = !detailsBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Forum, null)
                    Spacer(Modifier.width(8.dp))
                    Text(label("فتح المجموعة", "Open group", arabic))
                }
                OutlinedButton(
                    onClick = {
                        if (!busy) {
                            busy = true
                            scope.launch {
                                runCatching {
                                    if (group.owner) StudyGroupClient.close(context, group.groupId)
                                    else StudyGroupClient.leave(context, group.groupId)
                                }.onSuccess { myGroups = runCatching { StudyGroupClient.list(context) }.getOrDefault(emptyList()) }
                                 .onFailure { groupError = it.localizedMessage ?: "Could not update group membership." }
                                busy = false
                            }
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.ExitToApp, null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (group.owner) label("إغلاق المجموعة", "Close group", arabic)
                        else label("مغادرة المجموعة", "Leave group", arabic))
                }
            }
        }
        selectedGroup?.let { group ->
            GlassPanel(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(group.name, color = White, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                    ExhaleGlassCircleButton(
                        onClick = { selectedGroup = null },
                        size = 36.dp,
                        fallbackColor = Color.White.copy(alpha = 0.08f)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = label("إغلاق", "Close", arabic), tint = Muted)
                    }
                }
                Text(
                    label("منشورات المجموعة", "Group feed", arabic),
                    color = Aqua, fontWeight = FontWeight.SemiBold
                )
                OutlinedTextField(
                    value = postDraft,
                    onValueChange = { postDraft = it.take(4000) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(label("اكتب ملاحظة للمجموعة", "Write a group post", arabic)) },
                    minLines = 2,
                    maxLines = 5
                )
                Button(
                    onClick = {
                        if (!busy && postDraft.isNotBlank()) {
                            busy = true
                            scope.launch {
                                runCatching {
                                    StudyGroupClient.createPost(context, group.groupId, postDraft)
                                    StudyGroupClient.posts(context, group.groupId)
                                }.onSuccess {
                                    groupPosts = it
                                    postDraft = ""
                                }.onFailure {
                                    groupError = it.localizedMessage ?: "Could not publish your post."
                                }
                                busy = false
                            }
                        }
                    },
                    enabled = postDraft.isNotBlank() && !busy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Send, null)
                    Spacer(Modifier.width(8.dp))
                    Text(label("نشر", "Post", arabic))
                }
                OutlinedButton(
                    onClick = { openGroup(group) },
                    enabled = !detailsBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Refresh, null)
                    Spacer(Modifier.width(8.dp))
                    Text(label("تحديث المنشورات والترتيب", "Refresh feed and leaderboard", arabic))
                }
                if (detailsBusy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Aqua)
                if (groupPosts.isEmpty() && !detailsBusy) {
                    Text(
                        label("لا توجد منشورات بعد. ابدأ أول نقاش في المجموعة.", "No posts yet. Start the first discussion.", arabic),
                        color = Muted, fontSize = 12.sp
                    )
                }
                groupPosts.forEach { post ->
                    GlassPanel(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(post.authorName, color = Mint, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                            if (post.postType == "announcement") {
                                Text(label("إعلان", "Announcement", arabic), color = Violet, fontSize = 11.sp)
                            }
                        }
                        Text(post.body, color = White, fontSize = 14.sp)
                        if (post.createdAt.isNotBlank()) {
                            Text(post.createdAt, color = Muted, fontSize = 10.sp)
                        }
                        TextButton(
                            onClick = {
                                reportTarget = post
                                reportReason = "spam"
                                reportDetails = ""
                            },
                            enabled = !reportBusy
                        ) {
                            Text(label("إبلاغ عن المنشور", "Report post", arabic), color = Muted, fontSize = 12.sp)
                        }
                    }
                }
                Divider(color = Color.White.copy(alpha = .12f))
                Text(label("لوحة الصدارة", "Leaderboard", arabic), color = Aqua, fontWeight = FontWeight.SemiBold)
                if (groupLeaderboard.isEmpty() && !detailsBusy) {
                    Text(label("لم يتم تسجيل نقاط بعد.", "No points recorded yet.", arabic), color = Muted, fontSize = 12.sp)
                }
                groupLeaderboard.forEachIndexed { index, entry ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${index + 1}. ${entry.displayName}", color = White, fontSize = 13.sp)
                        Text("${entry.points} pts · ${entry.streak} days", color = Mint, fontSize = 12.sp)
                    }
                }
                if (groupError != null) Text(groupError!!, color = Color(0xFFFFB4AB), fontSize = 12.sp)
            }
        }

        reportTarget?.let { post ->
            ExhaleGlassDialog(
                onDismissRequest = { if (!reportBusy) reportTarget = null },
                title = { Text(label("الإبلاغ عن منشور", "Report post", arabic)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            label("اختر سبب البلاغ:", "Choose a reason:", arabic),
                            color = Muted,
                            fontSize = 12.sp
                        )
                        listOf(
                            "spam" to label("رسائل مزعجة", "Spam", arabic),
                            "harassment" to label("مضايقة أو إساءة", "Harassment", arabic),
                            "unsafe" to label("محتوى غير آمن", "Unsafe content", arabic),
                            "misinformation" to label("معلومات مضللة", "Misinformation", arabic),
                            "other" to label("سبب آخر", "Other", arabic)
                        ).forEach { (value, title) ->
                            TextButton(
                                onClick = { reportReason = value },
                                enabled = !reportBusy
                            ) {
                                Text(
                                    (if (reportReason == value) "✓ " else "") + title,
                                    color = if (reportReason == value) Aqua else White
                                )
                            }
                        }
                        OutlinedTextField(
                            value = reportDetails,
                            onValueChange = { reportDetails = it.take(500) },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(label("تفاصيل إضافية (اختياري)", "Additional details (optional)", arabic)) },
                            minLines = 2,
                            maxLines = 4
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = !reportBusy,
                        onClick = {
                            reportBusy = true
                            scope.launch {
                                runCatching {
                                    StudyGroupClient.reportPost(context, post.postId, reportReason, reportDetails)
                                }.onSuccess {
                                    groupError = label("تم إرسال البلاغ للمراجعة.", "Report submitted for review.", arabic)
                                    reportTarget = null
                                    reportDetails = ""
                                }.onFailure {
                                    groupError = it.localizedMessage ?: label("تعذر إرسال البلاغ.", "Could not submit report.", arabic)
                                }
                                reportBusy = false
                            }
                        }
                    ) { Text(label("إرسال البلاغ", "Submit report", arabic)) }
                },
                dismissButton = {
                    TextButton(
                        enabled = !reportBusy,
                        onClick = { reportTarget = null }
                    ) { Text(label("إلغاء", "Cancel", arabic)) }
                }
            )
        }

        GlassPanel(Modifier.fillMaxWidth()) {
            Text(label("تحدي 7 أيام مذاكرة", "7-day study challenge", arabic),
                color = White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(label(
                "يُحتسب اليوم تلقائيًا عند حل سؤال أو مراجعة بطاقة أو إكمال مهمة أو جلسة تركيز أو حفظ ملاحظة.",
                "A day is recorded automatically when you answer a quiz, review a card, complete a task or focus session, or save a note.",
                arabic
            ), color = Muted, fontSize = 11.sp)
            Text(label("${completedDays.size} من 7 أيام مكتملة", "${completedDays.size} of 7 days completed", arabic),
                color = Aqua, fontSize = 13.sp)
            LinearProgressIndicator(
                progress = { completedDays.size / 7f },
                modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                color = Mint, trackColor = Color.White.copy(.1f)
            )
            (0..6).forEach { offset ->
                val day = offset + 1
                val isComplete = offset in completedDays
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (isComplete) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (isComplete) Mint else Muted
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        if (arabic) "اليوم $day · ${if (isComplete) "تم تسجيل مذاكرة" else "سجّل نشاطًا دراسيًا"}"
                        else "Day $day · ${if (isComplete) "Study activity recorded" else "Complete a study activity"}",
                        color = if (isComplete) Mint else White
                    )
                }
            }
            OutlinedButton(
                onClick = {
                    challengeStartDay = todayEpochDay
                    prefs.edit().putLong("challenge_start_day", todayEpochDay).apply()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Refresh, null)
                Spacer(Modifier.width(8.dp))
                Text(label("ابدأ التحدي من جديد", "Restart challenge", arabic))
            }
            OutlinedButton(
                onClick = {
                    val message = if (arabic)
                        "أنا أنفذ تحدي Mozakra للمذاكرة لمدة 7 أيام. أنجزت ${completedDays.size} من 7 أيام. انضم وابدأ تحديك!"
                    else
                        "I'm doing the 7-day Mozakra study challenge. I've completed ${completedDays.size} of 7 days. Join me and start your challenge!"
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, message)
                    }
                    context.startActivity(Intent.createChooser(sendIntent, label("مشاركة التحدي", "Share challenge", arabic)))
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Share, null)
                Spacer(Modifier.width(8.dp))
                Text(label("مشاركة تقدم التحدي", "Share challenge progress", arabic))
            }
        }
    }
}

private data class StudyNote(val title: String, val body: String)

private data class UserFlashcard(
    val front: String,
    val back: String,
    val dueAt: Long = 0L,
    val intervalDays: Int = 0,
    val repetitions: Int = 0,
    val easeFactor: Double = 2.5
)


@Composable
private fun NotesScreen(arabic: Boolean) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("study_notes", Context.MODE_PRIVATE) }
    var notes by remember {
        mutableStateOf(runCatching {
            val array = JSONArray(prefs.getString("notes", "[]"))
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val body = item.optString("body").trim()
                if (body.isBlank()) null else StudyNote(item.optString("title"), body)
            }
        }.getOrDefault(emptyList()))
    }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var editingIndex by remember { mutableIntStateOf(-1) }

    val exportNotesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            val exportText = notes.joinToString("\n\n------------------------------\n\n") { note ->
                "${note.title}\n\n${note.body}"
            }
            val saved = runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
                    writer.write(exportText)
                } ?: throw IllegalStateException("Could not open the selected file.")
            }
            android.widget.Toast.makeText(
                context,
                if (saved.isSuccess) label("تم تصدير الملاحظات", "Notes exported", arabic)
                else label("تعذر تصدير الملاحظات", "Could not export notes", arabic),
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun persist(updated: List<StudyNote>) {
        val array = JSONArray()
        updated.forEach { note ->
            array.put(JSONObject().put("title", note.title).put("body", note.body))
        }
        prefs.edit().putString("notes", array.toString()).apply()
        if (updated.size > notes.size) recordStudyActivity(context, "note")
        notes = updated
    }

    fun clearEditor() {
        title = ""
        body = ""
        editingIndex = -1
    }

    val visibleNotes = notes.withIndex().filter { (_, note) ->
        val query = searchQuery.trim()
        query.isBlank() || note.title.contains(query, ignoreCase = true) ||
            note.body.contains(query, ignoreCase = true)
    }

    ScreenColumn {
        Text(label("ملاحظاتي الدراسية", "My study notes", arabic),
            color = White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text(label("أنشئ ملاحظاتك وعدّلها وابحث فيها. تظل محفوظة على هذا الجهاز فقط.",
            "Create, edit and search your notes. They stay on this device only.", arabic),
            color = Muted, fontSize = 13.sp)
        if (notes.isNotEmpty()) {
            OutlinedButton(
                onClick = { exportNotesLauncher.launch("Mozakra-study-notes.txt") },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.FileDownload, null)
                Spacer(Modifier.width(8.dp))
                Text(label("تصدير كل الملاحظات", "Export all notes", arabic))
            }
        }
        GlassPanel(Modifier.fillMaxWidth()) {
            if (editingIndex >= 0) {
                Text(label("تعديل الملاحظة", "Edit note", arabic),
                    color = Aqua, fontWeight = FontWeight.Bold)
            }
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(label("عنوان الملاحظة", "Note title", arabic)) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = White, unfocusedTextColor = White,
                    focusedBorderColor = Ice, unfocusedBorderColor = Color.White.copy(.2f),
                    focusedLabelColor = Ice, unfocusedLabelColor = Muted, cursorColor = Ice
                )
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = body,
                onValueChange = { body = it },
                modifier = Modifier.fillMaxWidth(),
                minLines = 4,
                maxLines = 8,
                label = { Text(label("اكتب أهم النقاط هنا...", "Write your key points here...", arabic)) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = White, unfocusedTextColor = White,
                    focusedBorderColor = Ice, unfocusedBorderColor = Color.White.copy(.2f),
                    focusedLabelColor = Ice, unfocusedLabelColor = Muted, cursorColor = Ice
                )
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = {
                    val cleanBody = body.trim()
                    val cleanTitle = title.trim().ifBlank { cleanBody.lineSequence().first().take(48) }
                    val updated = notes.toMutableList()
                    if (editingIndex in updated.indices) {
                        updated[editingIndex] = StudyNote(cleanTitle, cleanBody)
                    } else {
                        updated.add(0, StudyNote(cleanTitle, cleanBody))
                    }
                    persist(updated)
                    clearEditor()
                },
                enabled = body.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Save, null)
                Spacer(Modifier.width(8.dp))
                Text(label(if (editingIndex >= 0) "حفظ التعديل" else "حفظ الملاحظة",
                    if (editingIndex >= 0) "Save changes" else "Save note", arabic))
            }
            if (editingIndex >= 0) {
                TextButton(onClick = { clearEditor() }, modifier = Modifier.fillMaxWidth()) {
                    Text(label("إلغاء التعديل", "Cancel editing", arabic), color = Muted)
                }
            }
        }

        if (notes.isNotEmpty()) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Aqua) },
                placeholder = { Text(label("ابحث في الملاحظات...", "Search notes...", arabic)) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = White, unfocusedTextColor = White,
                    focusedBorderColor = Ice, unfocusedBorderColor = Color.White.copy(.2f),
                    focusedPlaceholderColor = Muted, unfocusedPlaceholderColor = Muted,
                    cursorColor = Ice
                )
            )
        }

        if (notes.isEmpty()) {
            GlassPanel(Modifier.fillMaxWidth()) {
                Text(label("لسه مفيش ملاحظات. اكتب أول ملخص أو نقطة مهمة هنا.",
                    "No notes yet. Save your first summary or key point here.", arabic),
                    color = Muted, fontSize = 14.sp)
            }
        } else {
            Text(label("الملاحظات المحفوظة (${visibleNotes.size})", "Saved notes (${visibleNotes.size})", arabic),
                color = White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            if (visibleNotes.isEmpty()) {
                GlassPanel(Modifier.fillMaxWidth()) {
                    Text(label("مفيش ملاحظات مطابقة للبحث.", "No notes match your search.", arabic),
                        color = Muted, fontSize = 14.sp)
                }
            }
            visibleNotes.forEach { indexed ->
                val index = indexed.index
                val note = indexed.value
                GlassPanel(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(note.title.ifBlank { label("بدون عنوان", "Untitled", arabic) },
                            color = White, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f))
                        ExhaleGlassCircleButton(onClick = {
                            title = note.title
                            body = note.body
                            editingIndex = index
                        }, size = 36.dp) {
                            Icon(Icons.Rounded.Edit,
                                contentDescription = label("تعديل", "Edit", arabic), tint = Aqua)
                        }
                        ExhaleGlassCircleButton(onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, note.title)
                                putExtra(Intent.EXTRA_TEXT, note.title + "\n\n" + note.body)
                            }
                            context.startActivity(Intent.createChooser(
                                shareIntent, label("مشاركة الملاحظة", "Share note", arabic)
                            ))
                        }, size = 36.dp) {
                            Icon(Icons.Rounded.Share,
                                contentDescription = label("مشاركة", "Share", arabic), tint = Mint)
                        }
                        ExhaleGlassCircleButton(onClick = {
                            persist(notes.filterIndexed { i, _ -> i != index })
                            if (editingIndex == index) clearEditor()
                            else if (editingIndex > index) editingIndex -= 1
                        }, size = 36.dp) {
                            Icon(Icons.Rounded.Delete,
                                contentDescription = label("حذف", "Delete", arabic), tint = Muted)
                        }
                    }
                    Text(note.body, color = Muted, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
private fun AcademicProfileField(
    value: String,
    onValueChange: (String) -> Unit,
    arabicLabel: String,
    englishLabel: String,
    arabic: Boolean
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(label(arabicLabel, englishLabel, arabic)) },
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = White, unfocusedTextColor = White,
            focusedBorderColor = Ice, unfocusedBorderColor = Color.White.copy(.2f),
            focusedLabelColor = Ice, unfocusedLabelColor = Muted, cursorColor = Ice
        )
    )
}

@Composable
private fun AcademicProfileSettings(arabic: Boolean) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("academic_profile", Context.MODE_PRIVATE) }
    var university by remember { mutableStateOf(prefs.getString("university", "").orEmpty()) }
    var faculty by remember { mutableStateOf(prefs.getString("faculty", "").orEmpty()) }
    var program by remember { mutableStateOf(prefs.getString("program", "").orEmpty()) }
    var academicYear by remember { mutableStateOf(prefs.getString("year", "").orEmpty()) }
    var semester by remember { mutableStateOf(prefs.getString("semester", "").orEmpty()) }
    var module by remember { mutableStateOf(prefs.getString("module", "").orEmpty()) }
    var subject by remember { mutableStateOf(prefs.getString("subject", "").orEmpty()) }
    var saved by remember { mutableStateOf(false) }

    GlassPanel(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.School, null, tint = Aqua)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(label("بياناتك الدراسية", "Academic profile", arabic),
                    color = White, fontWeight = FontWeight.Bold)
                Text(label("تُحفظ على هذا الجهاز وتساعدك على تنظيم موادك.", "Saved on this device to organize your study context.", arabic),
                    color = Muted, fontSize = 12.sp)
            }
        }
        AcademicProfileField(university, { university = it; saved = false }, "الجامعة", "University", arabic)
        AcademicProfileField(faculty, { faculty = it; saved = false }, "الكلية", "Faculty", arabic)
        AcademicProfileField(program, { program = it; saved = false }, "البرنامج أو التخصص", "Program or major", arabic)
        AcademicProfileField(academicYear, { academicYear = it; saved = false }, "السنة الدراسية", "Academic year", arabic)
        AcademicProfileField(semester, { semester = it; saved = false }, "الفصل الدراسي", "Semester", arabic)
        AcademicProfileField(module, { module = it; saved = false }, "الموديل أو المرحلة", "Module or block", arabic)
        AcademicProfileField(subject, { subject = it; saved = false }, "المادة الحالية", "Current subject", arabic)
        Button(
            onClick = {
                prefs.edit()
                    .putString("university", university.trim())
                    .putString("faculty", faculty.trim())
                    .putString("program", program.trim())
                    .putString("year", academicYear.trim())
                    .putString("semester", semester.trim())
                    .putString("module", module.trim())
                    .putString("subject", subject.trim())
                    .apply()
                saved = true
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.Save, null)
            Spacer(Modifier.width(8.dp))
            Text(label("حفظ البيانات الدراسية", "Save academic profile", arabic))
        }
        if (saved) {
            Text(label("تم الحفظ على هذا الجهاز.", "Saved on this device.", arabic),
                color = Mint, fontSize = 12.sp)
        }
    }
}

@Composable
private fun LocalBackupSettings(arabic: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingBackup by remember { mutableStateOf<LocalBackupSnapshot?>(null) }
    var backupError by remember { mutableStateOf<String?>(null) }
    var cloudSyncBusy by remember { mutableStateOf(false) }
    var cloudSyncMessage by remember { mutableStateOf<String?>(null) }

    fun createBackupJson(): String {
        val stores = LocalBackupCodec.allowedStores.associateWith { name ->
            context.getSharedPreferences(name, Context.MODE_PRIVATE).all
        }
        return LocalBackupCodec.encode(stores, LocalLectureLibrary.exportForBackup(context))
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val result = runCatching { createBackupJson() }.mapCatching { json ->
                context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
                    it.write(json)
                } ?: throw IllegalStateException("Could not open the selected file.")
            }
            android.widget.Toast.makeText(
                context,
                if (result.isSuccess) label("تم إنشاء النسخة الاحتياطية", "Backup created", arabic)
                else label("تعذر إنشاء النسخة الاحتياطية", "Could not create backup", arabic),
                android.widget.Toast.LENGTH_LONG
            ).show()
            backupError = result.exceptionOrNull()?.message
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val result = runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                    val output = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(8 * 1024)
                    var total = 0
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= LocalBackupCodec.MAX_BACKUP_BYTES) {
                            "Backup is larger than the 25 MB local backup limit."
                        }
                        output.write(buffer, 0, count)
                    }
                    output.toByteArray()
                } ?: throw IllegalStateException("Could not read the selected file.")
                LocalBackupCodec.decode(bytes.toString(Charsets.UTF_8))
            }
            result.onSuccess {
                pendingBackup = it
                backupError = null
            }.onFailure {
                backupError = it.message ?: "Invalid backup file."
            }
        }
    }

    fun applyStores(stores: Map<String, Map<String, *>>): Boolean {
        return stores.all { (name, values) ->
            val editor = context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear()
            values.forEach { (key, value) ->
                when (value) {
                    is String -> editor.putString(key, value)
                    is Boolean -> editor.putBoolean(key, value)
                    is Int -> editor.putInt(key, value)
                    is Long -> editor.putLong(key, value)
                    is Float -> editor.putFloat(key, value)
                    is Set<*> -> editor.putStringSet(key, value.filterIsInstance<String>().toSet())
                    else -> throw IllegalArgumentException("Unsupported backup value.")
                }
            }
            editor.commit()
        }
    }

    GlassPanel(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Backup, null, tint = Aqua)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(label("نسخة احتياطية لبياناتك", "Local data backup", arabic),
                    color = White, fontWeight = FontWeight.Bold)
                Text(label(
                    "احفظ المحاضرات المستخرجة والملاحظات والبطاقات والخطة والتقدم والإعدادات في ملف واحد.",
                    "Save extracted lecture text, notes, flashcards, planner tasks, progress and academic settings in one file.",
                    arabic
                ), color = Muted, fontSize = 12.sp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { exportLauncher.launch("Mozakra-backup.json") },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.FileDownload, null)
                Spacer(Modifier.width(5.dp))
                Text(label("تصدير", "Export", arabic))
            }
            OutlinedButton(
                onClick = { importLauncher.launch(arrayOf("application/json", "text/*")) },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.FileUpload, null)
                Spacer(Modifier.width(5.dp))
                Text(label("استعادة", "Restore", arabic))
            }
        }
        Text(label(
            "النسخة تشمل نصوص المحاضرات المستخرجة، ولا تشمل ملفات PDF الأصلية. الاستعادة تستبدل البيانات المحلية المشمولة.",
            "The backup includes extracted lecture text, not original PDF files. Restore replaces the included local app data.",
            arabic
        ), color = Muted, fontSize = 11.sp)
        backupError?.let { Text(it, color = Color(0xFFFFB4AB), fontSize = 12.sp) }
    }

    GlassPanel(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.CloudSync, null, tint = Aqua)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(label("نسخة احتياطية سحابية", "Cloud backup", arabic),
                    color = White, fontWeight = FontWeight.Bold)
                Text(label(
                    "احفظ بيانات مذاكرتك على السحابة المرتبطة بجلسة حسابك الحالية، واستعدها عند الحاجة. حد النسخة السحابية 5 ميجابايت.",
                    "Save your study data to the cloud under your current account session and restore it later. Cloud backup limit: 5 MB.",
                    arabic
                ), color = Muted, fontSize = 12.sp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = {
                    if (!cloudSyncBusy) {
                        cloudSyncBusy = true
                        cloudSyncMessage = null
                        scope.launch {
                            runCatching { StudySyncClient.push(context, createBackupJson()) }
                                .onSuccess {
                                    cloudSyncMessage = label("تم رفع النسخة السحابية بنجاح.", "Cloud backup uploaded successfully.", arabic)
                                }
                                .onFailure {
                                    cloudSyncMessage = it.localizedMessage ?: label("تعذر رفع النسخة.", "Could not upload backup.", arabic)
                                }
                            cloudSyncBusy = false
                        }
                    }
                },
                enabled = !cloudSyncBusy,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.CloudUpload, null)
                Spacer(Modifier.width(5.dp))
                Text(label("رفع", "Upload", arabic))
            }
            OutlinedButton(
                onClick = {
                    if (!cloudSyncBusy) {
                        cloudSyncBusy = true
                        cloudSyncMessage = null
                        scope.launch {
                            runCatching { StudySyncClient.pull(context) }
                                .onSuccess { json ->
                                    if (json == null) {
                                        cloudSyncMessage = label("لا توجد نسخة سحابية محفوظة بعد.", "No cloud backup was found.", arabic)
                                    } else {
                                        runCatching { LocalBackupCodec.decode(json) }
                                            .onSuccess {
                                                pendingBackup = it
                                                cloudSyncMessage = label("تم العثور على نسخة. راجع التأكيد قبل الاستعادة.", "Backup found. Review the confirmation before restoring.", arabic)
                                            }
                                            .onFailure {
                                                cloudSyncMessage = it.localizedMessage ?: label("النسخة السحابية غير صالحة.", "Cloud backup is invalid.", arabic)
                                            }
                                    }
                                }
                                .onFailure {
                                    cloudSyncMessage = it.localizedMessage ?: label("تعذر تحميل النسخة.", "Could not download backup.", arabic)
                                }
                            cloudSyncBusy = false
                        }
                    }
                },
                enabled = !cloudSyncBusy,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.CloudDownload, null)
                Spacer(Modifier.width(5.dp))
                Text(label("استعادة", "Restore", arabic))
            }
        }
        if (cloudSyncBusy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Aqua)
        cloudSyncMessage?.let { Text(it, color = if (it.contains("تعذر") || it.contains("Could not")) Color(0xFFFFB4AB) else Mint, fontSize = 12.sp) }
    }

    pendingBackup?.let { backup ->
        ExhaleGlassDialog(
            onDismissRequest = { pendingBackup = null },
            title = { Text(label("تأكيد استعادة النسخة", "Confirm backup restore", arabic)) },
            text = {
                Text(label(
                    "الملف يحتوي على ${backup.entryCount} عنصرًا و${backup.lectureLibrary?.size ?: 0} محاضرة محفوظة. استعادة النسخة ستحل محل البيانات المحلية الحالية المشمولة. هل تريد المتابعة؟",
                    "This file contains ${backup.entryCount} entries and ${backup.lectureLibrary?.size ?: 0} saved lectures. Restoring replaces the included local app data. Continue?",
                    arabic
                ))
            },
            confirmButton = {
                TextButton(onClick = {
                    val previous = backup.stores.keys.associateWith { name ->
                        context.getSharedPreferences(name, Context.MODE_PRIVATE).all
                    }
                    val previousLibrary = if (backup.lectureLibrary != null)
                        LocalLectureLibrary.exportForBackup(context) else null
                    val restored = runCatching {
                        if (!applyStores(backup.stores)) throw IllegalStateException("Could not restore app preferences.")
                        backup.lectureLibrary?.let { LocalLectureLibrary.restoreFromBackup(context, it) }
                        true
                    }.getOrDefault(false)
                    if (!restored) {
                        applyStores(previous)
                        previousLibrary?.let { oldLibrary ->
                            runCatching { LocalLectureLibrary.restoreFromBackup(context, oldLibrary) }
                        }
                        backupError = label(
                            "فشلت الاستعادة؛ تمت محاولة إعادة البيانات السابقة.",
                            "Restore failed; the previous data was rolled back where possible.",
                            arabic
                        )
                    } else {
                        backupError = null
                        android.widget.Toast.makeText(
                            context,
                            label("تمت الاستعادة. سيعاد تشغيل الشاشة لتحديث البيانات.", "Restore complete. The screen will reload to refresh data.", arabic),
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                        pendingBackup = null
                        (context as? ComponentActivity)?.recreate()
                    }
                }) { Text(label("استعادة البيانات", "Restore data", arabic)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingBackup = null }) {
                    Text(label("إلغاء", "Cancel", arabic))
                }
            }
        )
    }
}


@Composable
private fun StudyReminderSettings(arabic: Boolean) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(StudyReminderAlarm.PREFS, Context.MODE_PRIVATE) }
    var enabled by remember { mutableStateOf(prefs.getBoolean("enabled", false)) }
    var hour by remember { mutableIntStateOf(prefs.getInt("hour", 20).coerceIn(0, 23)) }
    var minute by remember { mutableIntStateOf(prefs.getInt("minute", 0).coerceIn(0, 59)) }

    fun saveReminder(isEnabled: Boolean, selectedHour: Int = hour, selectedMinute: Int = minute) {
        prefs.edit()
            .putBoolean("enabled", isEnabled)
            .putInt("hour", selectedHour)
            .putInt("minute", selectedMinute)
            .apply()
        enabled = isEnabled
        hour = selectedHour
        minute = selectedMinute
        if (isEnabled) StudyReminderAlarm.scheduleNext(context) else StudyReminderAlarm.cancel(context)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            saveReminder(true)
        } else {
            android.widget.Toast.makeText(
                context,
                label("يجب السماح بالإشعارات لتفعيل التذكير.", "Allow notifications to enable reminders.", arabic),
                android.widget.Toast.LENGTH_LONG
            ).show()
        }
    }

    GlassPanel(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.NotificationsActive, null, tint = Aqua)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(label("تذكير المذاكرة اليومي", "Daily study reminder", arabic),
                    color = White, fontWeight = FontWeight.Bold)
                Text(label("إشعار محلي في الوقت الذي تختاره.", "A local notification at the time you choose.", arabic),
                    color = Muted, fontSize = 12.sp)
            }
            Switch(
                checked = enabled,
                onCheckedChange = { checked ->
                    if (checked && android.os.Build.VERSION.SDK_INT >= 33 &&
                        !StudyReminderAlarm.isNotificationAllowed(context)) {
                        permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        saveReminder(checked)
                    }
                }
            )
        }
        OutlinedButton(
            onClick = {
                android.app.TimePickerDialog(
                    context,
                    { _, selectedHour, selectedMinute ->
                        saveReminder(enabled, selectedHour, selectedMinute)
                    },
                    hour,
                    minute,
                    false
                ).show()
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.Schedule, null)
            Spacer(Modifier.width(8.dp))
            Text(label("وقت التذكير: %02d:%02d".format(hour, minute),
                "Reminder time: %02d:%02d".format(hour, minute), arabic))
        }
        Text(label(
            "التذكير يعمل على هذا الجهاز فقط، وموعد الإشعار تقريبي وقد يتأخر حسب وضع توفير الطاقة.",
            "Reminders run on this device only. Delivery time is approximate and may be delayed by battery optimization.",
            arabic
        ), color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun SettingsScreen(arabic: Boolean, modifier: Modifier = Modifier,
                           glassIntensity: Float, setArabic: (Boolean) -> Unit,
                           setGlassIntensity: (Float) -> Unit, openProfile: () -> Unit,
                           reduceGlassTransparency: Boolean, setReduceGlassTransparency: (Boolean) -> Unit) {
    var showLicenseSheet by remember { mutableStateOf(false) }
    ScreenColumn(modifier) {
        Text(label("الإعدادات", "Settings", arabic), color = White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        AcademicProfileSettings(arabic)
        LocalBackupSettings(arabic)
        StudyReminderSettings(arabic)
        GlassPanel(Modifier.fillMaxWidth().clickable { openProfile() }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Person, null, tint = Aqua)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(label("الحساب الشخصي", "Personal account", arabic), color = White, fontWeight = FontWeight.SemiBold)
                    Text(label("إدارة بياناتك وملفك", "Manage your profile", arabic), color = Muted, fontSize = 12.sp)
                }
                Icon(Icons.Rounded.ChevronRight, null, tint = Muted)
            }
        }
        GlassPanel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Language, null, tint = Aqua)
                Spacer(Modifier.width(12.dp))
                Text(label("لغة التطبيق", "App language", arabic), color = White, modifier = Modifier.weight(1f))
                Text(if (arabic) "العربية" else "English", color = Ice)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(selected = arabic, onClick = { setArabic(true) }, label = { Text("العربية") })
                FilterChip(selected = !arabic, onClick = { setArabic(false) }, label = { Text("English") })
            }
        }
        GlassPanel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.VisibilityOff, null, tint = Aqua)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(label("تقليل شفافية الزجاج", "Reduce glass transparency", arabic), color = White)
                    Text(
                        label("وضع وصول مبسط يقلل التمويه والانكسار مع الحفاظ على وضوح الواجهة.", "Accessibility option that reduces blur and refraction while keeping the interface clear.", arabic),
                        color = Muted, fontSize = 12.sp
                    )
                }
                Switch(checked = reduceGlassTransparency, onCheckedChange = setReduceGlassTransparency)
            }
        }
        GlassPanel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.WaterDrop, null, tint = Aqua)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(label("قوة تأثير الزجاج", "Glass intensity", arabic), color = White)
                    Text(
                        label("تحكم في الزجاج من الشفاف للمُعتّم؛ الإعداد الافتراضي 35٪.", "Tune glass from clear to tinted; Exhale default is 35%.", arabic),
                        color = Muted, fontSize = 12.sp
                    )
                }
                Text("${(glassIntensity * 100).toInt()}%", color = Ice, fontWeight = FontWeight.SemiBold)
            }
            Slider(
                value = glassIntensity,
                onValueChange = setGlassIntensity,
                valueRange = 0f..1f,
                steps = 9
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(label("شفاف", "Clear", arabic), color = Muted, fontSize = 11.sp)
                TextButton(onClick = { setGlassIntensity(0.35f) }) {
                    Text(label("إعادة ضبط Exhale", "Reset Exhale default", arabic))
                }
                Text(label("مُعتّم", "Tinted", arabic), color = Muted, fontSize = 11.sp)
            }
        }
        ExhaleGlassSettingsGroup(
            title = label("معلومات وإعدادات إضافية", "More information", arabic),
            items = listOf(
                ExhaleGlassSettingsItem(
                    leading = { Icon(Icons.Rounded.Notifications, null, tint = Aqua) },
                    title = { Text(label("التنبيهات والتذكيرات", "Notifications and reminders", arabic), color = White, fontWeight = FontWeight.SemiBold) },
                    description = { Text(label("يمكنك ضبط التذكير اليومي من القسم الموجود أعلى الإعدادات.", "Configure the daily reminder in the section above.", arabic), color = Muted, fontSize = 12.sp) }
                ),
                ExhaleGlassSettingsItem(
                    leading = { Icon(Icons.Rounded.Palette, null, tint = Aqua) },
                    title = { Text(label("المظهر والتأثيرات الزجاجية", "Appearance and glass effects", arabic), color = White, fontWeight = FontWeight.SemiBold) },
                    description = { Text(label("يتحكم الشريط في التمويه والصبغة والانكسار وحافة الضوء معًا.", "The slider controls frost, tint, refraction and rim light together.", arabic), color = Muted, fontSize = 12.sp) }
                ),
                ExhaleGlassSettingsItem(
                    leading = { Icon(Icons.Rounded.Security, null, tint = Aqua) },
                    title = { Text(label("الخصوصية والأمان", "Privacy and security", arabic), color = White, fontWeight = FontWeight.SemiBold) },
                    description = { Text(label("بيانات المذاكرة محفوظة محليًا، ويمكنك ربط حساب الضيف ببريدك من صفحة الملف الشخصي، وإنشاء نسخة احتياطية سحابية يدويًا.", "Study data is stored locally. You can link your guest account to an email in Profile and create a manual cloud backup.", arabic), color = Muted, fontSize = 12.sp) }
                ),
                ExhaleGlassSettingsItem(
                    leading = { Icon(Icons.Rounded.HelpOutline, null, tint = Aqua) },
                    title = { Text(label("المساعدة والدعم", "Help and support", arabic), color = White, fontWeight = FontWeight.SemiBold) },
                    description = { Text(label("قناة الدعم داخل التطبيق غير متاحة حاليًا.", "In-app support is not available yet.", arabic), color = Muted, fontSize = 12.sp) }
                )
            )
        )
        GlassPanel(Modifier.fillMaxWidth().clickable { showLicenseSheet = true }) {
            Text(label("تراخيص ومصادر مفتوحة", "Open-source licenses", arabic),
                color = White, fontWeight = FontWeight.SemiBold)
            Text(
                label(
                    "تتضمن واجهة الزجاج مكونات مقتبسة ومعدلة من Exhale / Convx بترخيص GNU GPL-3.0، إلى جانب مكتبة Backdrop بترخيص Apache-2.0. نصوص التراخيص وإشعارات النسب موجودة ضمن ملفات التطبيق.",
                    "The glass UI includes adapted components from Exhale / Convx under GNU GPL-3.0, alongside Backdrop under Apache-2.0. License texts and attribution notices are bundled with the app.",
                    arabic
                ),
                color = Muted, fontSize = 12.sp
            )
        }
        Text("Mozakra · Native Android · 0.2.0", color = Muted, fontSize = 11.sp)
    }
    if (showLicenseSheet) {
        ExhaleGlassPageSheet(
            onDismissRequest = { showLicenseSheet = false },
            title = { Text(label("التراخيص ومصادر الواجهة", "UI licenses and sources", arabic), color = White, fontSize = 20.sp, fontWeight = FontWeight.Bold) },
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(label("Exhale / Convx — GNU GPL-3.0", "Exhale / Convx — GNU GPL-3.0", arabic), color = Ice, fontWeight = FontWeight.SemiBold)
                    Text(label("تم تكييف بعض مكونات الزجاج من Exhale مع واجهة Mozakra ونظام الرسم الموجود بها. المصدر الأصلي محفوظ كـ submodule مثبت على commit محدد، وإشعارات النسب والترخيص مرفقة بالمشروع.", "Selected Exhale glass components were adapted to Mozakra's UI and rendering system. The upstream source is preserved as a pinned submodule, with attribution and license notices included in the project.", arabic), color = Muted, fontSize = 13.sp)
                    Text(label("Backdrop — Apache-2.0", "Backdrop — Apache-2.0", arabic), color = Ice, fontWeight = FontWeight.SemiBold)
                    Text(label("محرك التقاط الخلفية والمؤثرات المستخدم في طبقة الزجاج لديه إشعارات ترخيص منفصلة محفوظة في ملفات المشروع.", "The backdrop capture and effects engine used by the glass layer has its own license notices preserved in the project files.", arabic), color = Muted, fontSize = 13.sp)
                }
            },
            actions = { TextButton(onClick = { showLicenseSheet = false }) { Text(label("إغلاق", "Close", arabic), color = Aqua) } }
        )
    }
}

@Composable
private fun ProfileScreen(arabic: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var displayName by remember { mutableStateOf("") }
    var isAnonymous by remember { mutableStateOf(true) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf<String?>(null) }
    var messageIsError by remember { mutableStateOf(false) }
    var confirmSignIn by remember { mutableStateOf(false) }
    var ambassadorInvite by remember { mutableStateOf<AmbassadorInvite?>(null) }
    var redeemInviteCode by remember { mutableStateOf("") }

    fun showMessage(value: String, error: Boolean = false) {
        message = value
        messageIsError = error
    }

    LaunchedEffect(Unit) {
        runCatching { UserProfileClient.get(context) }
            .onSuccess {
                displayName = it.displayName
                isAnonymous = it.isAnonymous
            }
            .onFailure {
                showMessage(it.localizedMessage ?: label("تعذر تحميل الحساب.", "Could not load your account.", arabic), true)
            }
        runCatching { AmbassadorClient.get(context) }
            .onSuccess { ambassadorInvite = it }
            .onFailure { showMessage(it.localizedMessage ?: label("تعذر تحميل رمز الدعوة.", "Could not load invite code.", arabic), true) }
        loading = false
    }

    ScreenColumn {
        Box(
            Modifier.size(78.dp).clip(CircleShape)
                .background(Brush.linearGradient(listOf(Ice.copy(.5f), Violet.copy(.4f)))),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Person, null, tint = White, modifier = Modifier.size(38.dp))
        }
        Text(label("حسابك في Mozakra", "Your Mozakra account", arabic),
            color = White, fontSize = 23.sp, fontWeight = FontWeight.Bold)

        GlassPanel(Modifier.fillMaxWidth()) {
            Text(label("ملفك الشخصي", "Your profile", arabic),
                color = White, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it.take(60); message = null },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(label("الاسم الظاهر", "Display name", arabic)) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = White, unfocusedTextColor = White,
                    focusedBorderColor = Ice, unfocusedBorderColor = Color.White.copy(.2f),
                    focusedLabelColor = Ice, unfocusedLabelColor = Muted, cursorColor = Ice
                )
            )
            Button(
                onClick = {
                    if (!busy && displayName.isNotBlank()) {
                        busy = true
                        message = null
                        scope.launch {
                            runCatching { UserProfileClient.update(context, displayName) }
                                .onSuccess {
                                    displayName = it.displayName
                                    isAnonymous = it.isAnonymous
                                    showMessage(label("تم حفظ الاسم على حسابك.", "Profile name saved.", arabic))
                                }
                                .onFailure {
                                    showMessage(it.localizedMessage ?: label("تعذر حفظ الاسم.", "Could not save profile.", arabic), true)
                                }
                            busy = false
                        }
                    }
                },
                enabled = !busy && displayName.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Save, null)
                Spacer(Modifier.width(8.dp))
                Text(label("حفظ الاسم", "Save name", arabic))
            }
            if (loading || busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Aqua)
            message?.let {
                Text(it, color = if (messageIsError) Color(0xFFFFB4AB) else Mint, fontSize = 12.sp)
            }
        }

        GlassPanel(Modifier.fillMaxWidth()) {
            Text(label("حالة الحساب", "Account status", arabic),
                color = White, fontWeight = FontWeight.Bold)
            Text(
                if (isAnonymous)
                    label("حساب ضيف — بياناتك مرتبطة بجلسة هذا التطبيق حاليًا.",
                        "Guest account — your account is currently tied to this app session.", arabic)
                else
                    label("حساب دائم مرتبط بالبريد الإلكتروني.",
                        "Permanent account linked to an email address.", arabic),
                color = Aqua, fontSize = 13.sp
            )
            if (isAnonymous) {
                Text(
                    label(
                        "اربط حساب الضيف ببريدك وكلمة مرور للاحتفاظ بنفس الحساب وبياناته، واستخدامه على جهاز آخر بعد تأكيد البريد.",
                        "Link this guest account to an email and password. This preserves the same account and its data for use on another device after email confirmation.",
                        arabic
                    ),
                    color = Muted, fontSize = 12.sp
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it.take(254); message = null },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(label("البريد الإلكتروني", "Email address", arabic)) }
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it.take(128); message = null },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    label = { Text(label("كلمة المرور (8 أحرف على الأقل)", "Password (at least 8 characters)", arabic)) }
                )
                Button(
                    onClick = {
                        if (!busy) {
                            busy = true
                            message = null
                            messageIsError = false
                            scope.launch {
                                runCatching {
                                    SupabaseAuthSession.linkCurrentGuestToEmail(context, email, password)
                                }.onSuccess { linkResult ->
                                    password = ""
                                    showMessage(
                                        if (linkResult.confirmationRequired)
                                            label(
                                                "أرسلنا رسالة تأكيد إلى ${linkResult.email}. افتحها لإكمال ربط الحساب، ولا تحذف التطبيق قبل التأكيد.",
                                                "A confirmation email was sent to ${linkResult.email}. Open it to finish linking, and keep the app installed until you confirm.",
                                                arabic
                                            )
                                        else label("تم ربط الحساب بالبريد الإلكتروني.", "Your account is now linked to your email.", arabic)
                                    )
                                    runCatching { UserProfileClient.get(context) }
                                        .onSuccess {
                                            displayName = it.displayName
                                            isAnonymous = it.isAnonymous
                                        }
                                }.onFailure {
                                    showMessage(it.localizedMessage ?: label("تعذر ربط الحساب.", "Could not link account.", arabic), true)
                                }
                                busy = false
                            }
                        }
                    },
                    enabled = !busy && email.isNotBlank() && password.length >= 8,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Link, null)
                    Spacer(Modifier.width(8.dp))
                    Text(label("ربط حساب الضيف بالبريد", "Link guest account", arabic))
                }
            } else {
                Text(
                    label(
                        "يمكنك تسجيل الدخول بهذا البريد على جهاز آخر لاستعادة حسابك وبيانات المزامنة.",
                        "Sign in with this email on another device to access your account and synced data.",
                        arabic
                    ),
                    color = Muted, fontSize = 12.sp
                )
            }
            OutlinedButton(
                onClick = { confirmSignIn = true },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Login, null)
                Spacer(Modifier.width(8.dp))
                Text(label("تسجيل الدخول بحساب موجود", "Sign in to an existing account", arabic))
            }
        }

        GlassPanel(Modifier.fillMaxWidth()) {
            Text(label("سفير المذاكرة", "Study ambassador", arabic),
                color = White, fontWeight = FontWeight.Bold)
            Text(
                label("شارك رمز الدعوة مع زملائك، وتابع عدد الحسابات التي انضمت من خلالك.",
                    "Share your invite code with classmates and track how many accounts joined through it.", arabic),
                color = Muted, fontSize = 12.sp
            )
            if (ambassadorInvite == null) {
                Button(
                    onClick = {
                        if (!busy) {
                            busy = true
                            scope.launch {
                                runCatching { AmbassadorClient.create(context) }
                                    .onSuccess { ambassadorInvite = it; showMessage(label("تم إنشاء رمز الدعوة.", "Invite code created.", arabic)) }
                                    .onFailure { showMessage(it.localizedMessage ?: label("تعذر إنشاء رمز الدعوة.", "Could not create invite code.", arabic), true) }
                                busy = false
                            }
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(label("إنشاء رمز الدعوة", "Create invite code", arabic)) }
            } else {
                Text(ambassadorInvite!!.code,
                    color = Ice, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                    letterSpacing = 3.sp)
                Text(label("عدد المنضمين من خلالك: ${ambassadorInvite!!.referrals}",
                    "Successful referrals: ${ambassadorInvite!!.referrals}", arabic),
                    color = Mint, fontSize = 13.sp)
            }
            Divider(color = Color.White.copy(.12f))
            OutlinedTextField(
                value = redeemInviteCode,
                onValueChange = { redeemInviteCode = it.filter { c -> c.isLetterOrDigit() }.take(12).uppercase() },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(label("لديك رمز دعوة؟", "Have an invite code?", arabic)) }
            )
            OutlinedButton(
                onClick = {
                    if (!busy) {
                        busy = true
                        scope.launch {
                            runCatching { AmbassadorClient.redeem(context, redeemInviteCode) }
                                .onSuccess {
                                    redeemInviteCode = ""
                                    showMessage(label("تم تسجيل رمز الدعوة على حسابك.", "Invite code applied to your account.", arabic))
                                }
                                .onFailure { showMessage(it.localizedMessage ?: label("تعذر استخدام رمز الدعوة.", "Could not redeem invite code.", arabic), true) }
                            busy = false
                        }
                    }
                },
                enabled = !busy && redeemInviteCode.length == 12,
                modifier = Modifier.fillMaxWidth()
            ) { Text(label("تفعيل رمز الدعوة", "Redeem invite code", arabic)) }
        }

        GlassPanel(Modifier.fillMaxWidth()) {
            Text(label("حماية بياناتك", "Your data", arabic),
                color = White, fontWeight = FontWeight.Bold)
            Text(
                label(
                    "ربط البريد يحافظ على معرّف حساب الضيف نفسه. تسجيل الدخول بحساب مختلف يغيّر الحساب السحابي المستخدم، لكنه لا يحذف ملفاتك المحلية. راجع الحساب النشط قبل رفع نسخة احتياطية.",
                    "Linking email keeps the same guest user ID. Signing into a different account changes the cloud account, but does not delete local files. Check the active account before uploading a backup.",
                    arabic
                ),
                color = Muted, fontSize = 12.sp
            )
        }
    }

    if (confirmSignIn) {
        ExhaleGlassDialog(
            onDismissRequest = { if (!busy) confirmSignIn = false },
            title = { Text(label("تسجيل الدخول", "Sign in", arabic)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(label(
                        "سيتم استبدال جلسة الحساب الحالية بالحساب الذي تدخله. أدخل بيانات حسابك الدائم.",
                        "This replaces the current session with the account you enter. Use your permanent account credentials.",
                        arabic
                    ))
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it.take(254) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(label("البريد الإلكتروني", "Email address", arabic)) }
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it.take(128) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        label = { Text(label("كلمة المرور", "Password", arabic)) }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !busy && email.isNotBlank() && password.isNotBlank(),
                    onClick = {
                        confirmSignIn = false
                        busy = true
                        message = null
                        messageIsError = false
                        scope.launch {
                            runCatching {
                                SupabaseAuthSession.signInWithEmailPassword(context, email, password)
                            }.onSuccess {
                                password = ""
                                showMessage(label("تم تسجيل الدخول واستعادة الحساب.", "Signed in and restored your account.", arabic))
                                runCatching { UserProfileClient.get(context) }
                                    .onSuccess {
                                        isAnonymous = it.isAnonymous
                                        displayName = it.displayName
                                    }
                                    .onFailure {
                                        showMessage(
                                            label(
                                                "تم تسجيل الدخول، لكن تعذر تحميل الملف الشخصي الآن.",
                                                "Signed in, but the profile could not be loaded yet.",
                                                arabic
                                            ),
                                            true
                                        )
                                    }
                            }.onFailure {
                                showMessage(it.localizedMessage ?: label("فشل تسجيل الدخول.", "Sign-in failed.", arabic), true)
                            }
                            busy = false
                        }
                    }
                ) { Text(label("دخول", "Sign in", arabic)) }
            },
            dismissButton = {
                TextButton(onClick = { if (!busy) confirmSignIn = false }) {
                    Text(label("إلغاء", "Cancel", arabic))
                }
            }
        )
    }
}
