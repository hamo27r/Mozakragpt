package com.mozakra.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.launch

@Composable
internal fun StudyResourcesScreen(arabic: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var university by remember { mutableStateOf("Alexandria University") }
    var faculty by remember { mutableStateOf("Faculty of Medicine") }
    var program by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("First year") }
    var subject by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf("lecture") }
    var resources by remember { mutableStateOf<List<StudyResource>>(emptyList()) }
    var catalog by remember { mutableStateOf<List<StudyResource>>(emptyList()) }
    var catalogSearched by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    suspend fun refreshSubmissions(showError: Boolean = true) {
        runCatching { StudyResourceClient.mySubmissions(context) }
            .onSuccess { resources = it }
            .onFailure {
                if (showError) message = it.localizedMessage ?: "Could not load submissions."
            }
    }

    LaunchedEffect(Unit) {
        busy = true
        refreshSubmissions()
        busy = false
    }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(if (arabic) "مكتبة مواد الطلاب" else "Student resource library",
            color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        Text(
            if (arabic) "شارك رابطًا آمنًا (HTTPS) لمادة دراسية، وحدد الجامعة والكلية والبرنامج والفرقة. المشاركة تُراجع قبل نشرها."
            else "Share an HTTPS study link and identify its university, faculty, program and year. Submissions are reviewed before publication.",
            color = Color(0xFFAAB7CC), fontSize = 13.sp
        )
        @Composable fun field(value: String, onValue: (String) -> Unit, label: String, singleLine: Boolean = true) {
            OutlinedTextField(
                value = value, onValueChange = onValue, label = { Text(label) },
                modifier = Modifier.fillMaxWidth(), singleLine = singleLine,
                minLines = if (singleLine) 1 else 3
            )
        }
        field(title, { title = it }, if (arabic) "عنوان المادة" else "Resource title")
        field(description, { description = it }, if (arabic) "وصف مختصر" else "Short description", false)
        field(university, { university = it }, if (arabic) "الجامعة" else "University")
        field(faculty, { faculty = it }, if (arabic) "الكلية" else "Faculty")
        field(program, { program = it }, if (arabic) "البرنامج الدراسي (اختياري)" else "Program (optional)")
        field(year, { year = it }, if (arabic) "الفرقة الدراسية" else "Academic year")
        field(subject, { subject = it }, if (arabic) "المادة" else "Subject")
        field(url, { url = it }, if (arabic) "رابط HTTPS للمادة" else "HTTPS resource link")
        Text(if (arabic) "نوع المادة" else "Resource type", color = Color.White, fontWeight = FontWeight.SemiBold)
        val kinds = listOf(
            "lecture" to if (arabic) "محاضرة" else "Lecture",
            "summary" to if (arabic) "ملخص" else "Summary",
            "question_bank" to if (arabic) "بنك أسئلة" else "Question bank",
            "flashcards" to if (arabic) "فلاش كارد" else "Flashcards",
            "exam" to if (arabic) "امتحان" else "Exam",
            "reference" to if (arabic) "مرجع" else "Reference",
            "other" to if (arabic) "أخرى" else "Other"
        )
        kinds.forEach { (value, label) ->
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                RadioButton(selected = kind == value, onClick = { kind = value })
                Text(label, color = Color.White)
            }
        }
        Button(
            onClick = {
                scope.launch {
                    busy = true
                    message = null
                    val submission = StudyResourceSubmission(
                        title, description, kind, university, faculty,
                        program = program, academicYear = year, subject = subject, sourceUrl = url
                    )
                    runCatching { StudyResourceClient.submit(context, submission) }
                        .onSuccess {
                            message = if (arabic) "تم إرسال المادة للمراجعة. لن تظهر قبل الموافقة." else "Submitted for moderation. It will not be public until approved."
                            title = ""; description = ""; subject = ""; url = ""
                            // A refresh failure must not overwrite the successful submission confirmation.
                            refreshSubmissions(showError = false)
                        }
                        .onFailure { message = it.localizedMessage ?: "Submission failed." }
                    busy = false
                }
            },
            enabled = !busy && title.isNotBlank() && subject.isNotBlank() && url.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (busy) if (arabic) "جارٍ الإرسال..." else "Submitting..." else if (arabic) "إرسال للمراجعة" else "Submit for review") }

        OutlinedButton(onClick = {
            scope.launch {
                busy = true
                message = null
                refreshSubmissions()
                busy = false
            }
        }, modifier = Modifier.fillMaxWidth(), enabled = !busy) {
            Text(if (arabic) "تحديث مشاركاتي" else "Refresh my submissions")
        }
        message?.let { Text(it, color = Color(0xFF9CC4FF), fontSize = 13.sp) }
        Text(if (arabic) "المواد المعتمدة" else "Approved resources",
            color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        OutlinedButton(
            onClick = {
                scope.launch {
                    busy = true
                    message = null
                    catalogSearched = false
                    runCatching {
                        StudyResourceClient.approvedCatalog(context, university, faculty, program, year, subject)
                    }.onSuccess { catalog = it; catalogSearched = true }
                        .onFailure { message = it.localizedMessage ?: "Could not load approved resources." }
                    busy = false
                }
            },
            enabled = !busy && subject.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (arabic) "عرض المواد المعتمدة للمادة" else "Browse approved resources") }
        catalog.forEach { resource ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = .07f))
            ) {
                Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(resource.title, color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text(resource.description, color = Color(0xFFAAB7CC), fontSize = 12.sp)
                    resource.sourceUrl?.let { link ->
                        TextButton(onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)))
                            }.onFailure {
                                message = if (arabic) "تعذر فتح الرابط." else "Could not open this link."
                            }
                        }) { Text(if (arabic) "فتح المادة" else "Open resource") }
                    }
                }
            }
        }
        if (catalog.isEmpty()) {
            Text(
                if (catalogSearched) {
                    if (arabic) "لا توجد مواد معتمدة مطابقة لهذه البيانات حاليًا." else "No approved resources match these academic filters yet."
                } else {
                    if (arabic) "أدخل المادة ثم اضغط عرض المواد المعتمدة." else "Enter a subject, then browse approved resources."
                },
                color = Color(0xFFAAB7CC), fontSize = 12.sp
            )
        }
        Text(if (arabic) "مشاركاتي" else "My submissions",
            color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        resources.forEach { resource ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = .07f))
            ) {
                Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(resource.title, color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("${resource.subject} · ${resource.academicYear}" + if (resource.program.isNotBlank()) " · ${resource.program}" else "", color = Color(0xFFAAB7CC), fontSize = 12.sp)
                    Text(
                        when (resource.status) {
                            "approved" -> if (arabic) "تمت الموافقة" else "Approved"
                            "rejected" -> if (arabic) "لم تتم الموافقة — يمكنك إرسال نسخة جديدة" else "Not approved — you may submit a new version"
                            "needs_changes" -> if (arabic) "تحتاج تعديلات — أرسل نسخة جديدة بعد مراجعة الملاحظة" else "Changes requested — submit a new version after reviewing the note"
                            else -> if (arabic) "قيد المراجعة" else "Pending review"
                        },
                        color = if (resource.status == "approved") Color(0xFF78E2C0) else Color(0xFFFFD18A),
                        fontSize = 12.sp
                    )
                    if (resource.moderationNote.isNotBlank()) {
                        Text(resource.moderationNote, color = Color(0xFFAAB7CC), fontSize = 12.sp)
                    }
                }
            }
        }
        if (resources.isEmpty()) {
            Text(if (arabic) "لم ترسل أي مواد بعد." else "You have not submitted any resources yet.",
                color = Color(0xFFAAB7CC), fontSize = 13.sp)
        }
    }
}
