package com.mozakra.app

enum class LearningLanguage(val code: String, val nativeName: String, val flag: String) {
    ENGLISH("en", "English", "🇬🇧"),
    FRENCH("fr", "Français", "🇫🇷"),
    GERMAN("de", "Deutsch", "🇩🇪"),
    ARABIC("ar", "العربية", "🌙")
}

enum class LanguageLevel(val label: String) {
    A1("A1 · مبتدئ"), A2("A2 · أساسي"), B1("B1 · متوسط"),
    B2("B2 · فوق المتوسط"), C1("C1 · متقدم"), C2("C2 · إتقان")
}

enum class ArabicLearningTrack(val titleArabic: String, val titleEnglish: String) {
    NATIVE("العربية للناطقين بها", "Arabic for native speakers"),
    NON_NATIVE("العربية لغير الناطقين بها", "Arabic for non-native speakers")
}

enum class LanguageSkill(val arabic: String, val english: String) {
    VOCABULARY("مفردات", "Vocabulary"),
    GRAMMAR("قواعد", "Grammar"),
    CONVERSATION("محادثة", "Conversation"),
    LISTENING("استماع", "Listening"),
    READING("قراءة", "Reading"),
    WRITING("كتابة", "Writing")
}

data class LanguageLesson(
    val id: String,
    val language: LearningLanguage,
    val level: LanguageLevel,
    val skill: LanguageSkill,
    val titleArabic: String,
    val titleEnglish: String,
    val descriptionArabic: String,
    val descriptionEnglish: String,
    val examples: List<Pair<String, String>>,
    val arabicTrack: ArabicLearningTrack? = null,
    val durationMinutes: Int = 8
)

object LanguageLearningCatalog {
    val languages = LearningLanguage.entries

    val lessons: List<LanguageLesson> = listOf(
        lesson(LearningLanguage.ENGLISH, LanguageSkill.VOCABULARY, "التحيات والتعارف", "Greetings and introductions", "تعلم التحية وتقديم نفسك.", "Learn greetings and introduce yourself.", listOf("Hello" to "مرحبًا", "Good morning" to "صباح الخير", "My name is Ahmed." to "اسمي أحمد.")),
        lesson(LearningLanguage.ENGLISH, LanguageSkill.GRAMMAR, "ضمائر الفاعل وفعل be", "Subject pronouns and the verb be", "استخدم I وYou وHe مع am/is/are.", "Use I, You and He with am/is/are.", listOf("I am a student." to "أنا طالب.", "She is happy." to "هي سعيدة.", "They are ready." to "هم مستعدون.")),
        lesson(LearningLanguage.ENGLISH, LanguageSkill.CONVERSATION, "محادثة في أول لقاء", "Meeting someone for the first time", "تدرّب على سؤال الاسم والبلد والدراسة.", "Practice asking about names, countries and studies.", listOf("Where are you from?" to "من أين أنت؟", "I am from Egypt." to "أنا من مصر.", "Nice to meet you." to "سعيد بلقائك.")),
        lesson(LearningLanguage.FRENCH, LanguageSkill.VOCABULARY, "التحيات والتعارف", "Greetings and introductions", "تعلم التحيات الأساسية وتقديم نفسك.", "Learn basic greetings and introduce yourself.", listOf("Bonjour" to "مرحبًا / صباح الخير", "Bonsoir" to "مساء الخير", "Je m'appelle Ahmed." to "اسمي أحمد.")),
        lesson(LearningLanguage.FRENCH, LanguageSkill.GRAMMAR, "ضمائر الفاعل وفعل être", "Subject pronouns and être", "تعرف على الضمائر وتصريف être في الحاضر.", "Learn subject pronouns and present-tense être.", listOf("Je suis étudiant." to "أنا طالب.", "Tu es ici." to "أنت هنا.", "Elle est contente." to "هي سعيدة.")),
        lesson(LearningLanguage.FRENCH, LanguageSkill.CONVERSATION, "محادثة التعارف", "A first conversation", "اسأل عن الاسم والحال والبلد.", "Ask about names, wellbeing and countries.", listOf("Comment tu t'appelles ?" to "ما اسمك؟", "Ça va bien, merci." to "أنا بخير، شكرًا.", "Je viens d'Égypte." to "أنا من مصر.")),
        lesson(LearningLanguage.GERMAN, LanguageSkill.VOCABULARY, "التحيات والتعارف", "Greetings and introductions", "تعلم التحيات وتقديم نفسك بالألمانية.", "Learn greetings and introduce yourself in German.", listOf("Hallo" to "مرحبًا", "Guten Morgen" to "صباح الخير", "Ich heiße Ahmed." to "اسمي أحمد.")),
        lesson(LearningLanguage.GERMAN, LanguageSkill.GRAMMAR, "الضمائر وفعل sein", "Pronouns and the verb sein", "استخدم الضمائر مع تصريف sein.", "Use pronouns with the verb sein.", listOf("Ich bin Student." to "أنا طالب.", "Du bist hier." to "أنت هنا.", "Sie ist müde." to "هي متعبة.")),
        lesson(LearningLanguage.GERMAN, LanguageSkill.CONVERSATION, "محادثة التعارف", "A first conversation", "تدرّب على الاسم والبلد والسؤال عن الحال.", "Practice names, countries and asking how someone is.", listOf("Wie heißt du?" to "ما اسمك؟", "Wie geht es dir?" to "كيف حالك؟", "Ich komme aus Ägypten." to "أنا من مصر.")),
        lesson(LearningLanguage.ARABIC, LanguageSkill.VOCABULARY, "مفردات الحياة اليومية", "Everyday vocabulary", "مفردات أساسية من الحياة اليومية.", "Essential words for everyday life.", listOf("كتاب" to "Book", "مدرسة" to "School", "صديق" to "Friend"), ArabicLearningTrack.NATIVE),
        lesson(LearningLanguage.ARABIC, LanguageSkill.GRAMMAR, "الجملة الاسمية والفعلية", "Nominal and verbal sentences", "ميّز بين الجملة الاسمية والجملة الفعلية.", "Recognize nominal and verbal sentences.", listOf("الطالبُ مجتهدٌ." to "جملة اسمية تبدأ باسم.", "يقرأُ الطالبُ." to "جملة فعلية تبدأ بفعل.", "الجوُّ جميلٌ." to "جملة اسمية."), ArabicLearningTrack.NATIVE),
        lesson(LearningLanguage.ARABIC, LanguageSkill.READING, "قراءة وفهم فقرة قصيرة", "Reading a short paragraph", "اقرأ فقرة قصيرة واستخرج الفكرة الرئيسية.", "Read a short paragraph and identify its main idea.", listOf("العلم نور." to "Knowledge is light.", "أحب القراءة كل يوم." to "I love reading every day.", "نتعلم لنفهم العالم." to "We learn to understand the world."), ArabicLearningTrack.NATIVE),
        lesson(LearningLanguage.ARABIC, LanguageSkill.VOCABULARY, "الحروف والتحيات", "Alphabet and greetings", "ابدأ بالحروف والتحيات والكلمات الأساسية.", "Start with letters, greetings and essential words.", listOf("ا" to "Alif", "ب" to "Baa", "مرحبًا" to "Hello", "شكرًا" to "Thank you"), ArabicLearningTrack.NON_NATIVE),
        lesson(LearningLanguage.ARABIC, LanguageSkill.CONVERSATION, "التعارف باللغة العربية", "Introducing yourself in Arabic", "تعلم تقديم نفسك والسؤال عن الاسم.", "Learn to introduce yourself and ask for someone's name.", listOf("ما اسمك؟" to "What is your name?", "اسمي ..." to "My name is ...", "كيف حالك؟" to "How are you?"), ArabicLearningTrack.NON_NATIVE),
        lesson(LearningLanguage.ARABIC, LanguageSkill.GRAMMAR, "الضمائر الأساسية", "Basic pronouns", "تعرف على الضمائر العربية الشائعة.", "Learn common Arabic pronouns.", listOf("أنا" to "I", "أنتَ / أنتِ" to "You", "هو / هي" to "He / She"), ArabicLearningTrack.NON_NATIVE)
    )

    fun lessons(
        language: LearningLanguage,
        level: LanguageLevel,
        arabicTrack: ArabicLearningTrack = ArabicLearningTrack.NATIVE
    ): List<LanguageLesson> = lessons.filter {
        it.language == language && it.level == level &&
            (language != LearningLanguage.ARABIC || it.arabicTrack == arabicTrack)
    }

    fun progress(lessons: List<LanguageLesson>, completedIds: Set<String>): Int {
        if (lessons.isEmpty()) return 0
        return (lessons.count { it.id in completedIds } * 100) / lessons.size
    }

    private fun lesson(
        language: LearningLanguage, skill: LanguageSkill,
        titleAr: String, titleEn: String, descAr: String, descEn: String,
        examples: List<Pair<String, String>>,
        arabicTrack: ArabicLearningTrack? = null
    ) = LanguageLesson(
        id = "${language.code}_a1_${skill.name.lowercase()}_${arabicTrack?.name?.lowercase() ?: "general"}",
        language = language, level = LanguageLevel.A1, skill = skill,
        titleArabic = titleAr, titleEnglish = titleEn,
        descriptionArabic = descAr, descriptionEnglish = descEn,
        examples = examples,
        arabicTrack = arabicTrack
    )
}
