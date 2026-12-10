package alrawdhi.musahafmadina.data.model

enum class ReadingThemeMode(val arabicLabel: String, val isDark: Boolean) {
    PARCHMENT("عاجي ناصع", false),
    SEPIA("ورق عتيق", false),
    MINT_BREEZE("نسيم زمردي", false),
    NIGHT("ليلي زمردي", true),
    MIDNIGHT_NAVY("سماء الليل", true),
    AMOLED_GOLD("ليلي فاحم", true)
}

enum class ReadingDisplayMode(val arabicLabel: String) {
    OFFICIAL_PAGES("صفحات مصحف المدينة"),
    FLEXIBLE_TEXT("النص المرن (تكبير الخط)")
}

enum class PageFrameStyle(val arabicLabel: String, val shortLabel: String) {
    NONE("الوضع الحالي (بدون برواز)", "بدون برواز"),
    CLASSIC_ORNATE("البرواز الكلاسيكي الفاخر", "برواز فاخر"),
    SLIM_ORNATE("البرواز النحيف (مساحة أوسع)", "برواز نحيف")
}

enum class AudioStorageMode(val arabicLabel: String, val subtitle: String) {
    DEVICE_DOWNLOADS_INTERNAL(
        "تنزيلات الجهاز للذاكرة الداخلية",
        "Download/القرآن الكريم - دقة HD (تبقى محفوظة عند حذف التطبيق)"
    ),
    DEVICE_DOWNLOADS_EXTERNAL(
        "تنزيلات الجهاز للذاكرة الخارجية",
        "مجلد Download على بطاقة الذاكرة SD أو مجلد خارجي مختار"
    ),
    APP_INTERNAL(
        "ملفات التطبيق الداخلية",
        "مجلد التطبيق الخاص داخل الهاتف (يُحذف عند إزالة التطبيق)"
    );

    companion object {
        fun fromStoredName(raw: String?): AudioStorageMode {
            return when (raw?.trim()) {
                DEVICE_DOWNLOADS_INTERNAL.name -> DEVICE_DOWNLOADS_INTERNAL
                DEVICE_DOWNLOADS_EXTERNAL.name, "EXTERNAL_APP", "CUSTOM_SAF" -> DEVICE_DOWNLOADS_EXTERNAL
                APP_INTERNAL.name, "INTERNAL" -> APP_INTERNAL
                else -> DEVICE_DOWNLOADS_INTERNAL
            }
        }
    }
}

enum class TafsirSource(val arabicTitle: String) {
    MUYASSAR("التفسير الميسر"),
    JALALAYN("تفسير الجلالين"),
    WORD_MEANINGS("معاني الكلمات (السراج)")
}

enum class ShareCardTheme(val arabicLabel: String) {
    PARCHMENT_GOLD("ورقي مُذهب"),
    EMERALD_NIGHT("زمردي ليلي"),
    ROYAL_IVORY("عاجي فاخر")
}

data class SurahInfo(
    val number: Int,
    val name: String,
    val isMeccan: Boolean,
    val ayahCount: Int,
    val startPage: Int
)

data class AyahRecord(
    val globalNumber: Int,
    val surah: Int,
    val ayah: Int,
    val page: Int,
    val juz: Int,
    val hizbQuarter: Int,
    val hasSajda: Boolean,
    val textUthmani: String,
    val textClean: String
)

data class AyahBound(
    val surah: Int,
    val ayah: Int,
    val minX: Int,
    val minY: Int,
    val maxX: Int,
    val maxY: Int
)

data class JuzInfo(
    val number: Int,
    val arabicName: String,
    val startSurah: Int,
    val startAyah: Int,
    val startPage: Int
)

data class ReciterInfo(
    val id: String,
    val arabicName: String,
    val styleLabel: String,
    val everyAyahFolder: String,
    val kbPerAyahEstimate: Int
)

object ReciterCatalog {
    val reciters = listOf(
        ReciterInfo(
            id = "alafasy",
            arabicName = "مشاري راشد العفاسي",
            styleLabel = "مرتل • 128 kbps",
            everyAyahFolder = "Alafasy_128kbps",
            kbPerAyahEstimate = 145
        ),
        ReciterInfo(
            id = "husary",
            arabicName = "محمود خليل الحصري",
            styleLabel = "مرتل • 64 kbps",
            everyAyahFolder = "Husary_64kbps",
            kbPerAyahEstimate = 92
        ),
        ReciterInfo(
            id = "husary_mujawwad",
            arabicName = "محمود خليل الحصري (مجود)",
            styleLabel = "مجود • 128 kbps",
            everyAyahFolder = "Husary_128kbps_Mujawwad",
            kbPerAyahEstimate = 165
        ),
        ReciterInfo(
            id = "husary_muallim",
            arabicName = "محمود خليل الحصري (المعلم)",
            styleLabel = "المعلم • 128 kbps",
            everyAyahFolder = "Husary_Muallim_128kbps",
            kbPerAyahEstimate = 155
        ),
        ReciterInfo(
            id = "abdulbasit",
            arabicName = "عبد الباسط عبد الصمد",
            styleLabel = "مرتل • 64 kbps",
            everyAyahFolder = "Abdul_Basit_Murattal_64kbps",
            kbPerAyahEstimate = 96
        ),
        ReciterInfo(
            id = "abdulbasit_hq",
            arabicName = "عبد الباسط عبد الصمد (جودة عالية)",
            styleLabel = "مرتل • 192 kbps",
            everyAyahFolder = "Abdul_Basit_Murattal_192kbps",
            kbPerAyahEstimate = 210
        ),
        ReciterInfo(
            id = "abdulbasit_mujawwad",
            arabicName = "عبد الباسط عبد الصمد (مجود)",
            styleLabel = "مجود • 128 kbps",
            everyAyahFolder = "Abdul_Basit_Mujawwad_128kbps",
            kbPerAyahEstimate = 165
        ),
        ReciterInfo(
            id = "minshawi",
            arabicName = "محمد صديق المنشاوي",
            styleLabel = "مرتل • 128 kbps",
            everyAyahFolder = "Minshawy_Murattal_128kbps",
            kbPerAyahEstimate = 152
        ),
        ReciterInfo(
            id = "minshawi_mujawwad",
            arabicName = "محمد صديق المنشاوي (مجود)",
            styleLabel = "مجود • 192 kbps",
            everyAyahFolder = "Minshawy_Mujawwad_192kbps",
            kbPerAyahEstimate = 210
        ),
        ReciterInfo(
            id = "muaiqly",
            arabicName = "ماهر المعيقلي",
            styleLabel = "مرتل • 128 kbps",
            everyAyahFolder = "MaherAlMuaiqly128kbps",
            kbPerAyahEstimate = 138
        ),
        ReciterInfo(
            id = "shuraym",
            arabicName = "سعود الشريم",
            styleLabel = "مرتل • 64 kbps",
            everyAyahFolder = "Saood_ash-Shuraym_64kbps",
            kbPerAyahEstimate = 84
        ),
        ReciterInfo(
            id = "sudais",
            arabicName = "عبد الرحمن السديس",
            styleLabel = "مرتل • 64 kbps",
            everyAyahFolder = "Abdurrahmaan_As-Sudais_64kbps",
            kbPerAyahEstimate = 86
        ),
        ReciterInfo(
            id = "ajamy",
            arabicName = "أحمد بن علي العجمي",
            styleLabel = "مرتل • 128 kbps",
            everyAyahFolder = "Ahmed_ibn_Ali_al-Ajamy_128kbps_ketaballah.net",
            kbPerAyahEstimate = 140
        ),
        ReciterInfo(
            id = "dossari",
            arabicName = "ياسر الدوسري",
            styleLabel = "مرتل • 128 kbps",
            everyAyahFolder = "Yasser_Ad-Dussary_128kbps",
            kbPerAyahEstimate = 142
        ),
        ReciterInfo(
            id = "qatami",
            arabicName = "ناصر القطامي",
            styleLabel = "مرتل • 128 kbps",
            everyAyahFolder = "Nasser_Alqatami_128kbps",
            kbPerAyahEstimate = 138
        ),
        ReciterInfo(
            id = "ghamadi",
            arabicName = "سعد الغامدي",
            styleLabel = "مرتل • 40 kbps",
            everyAyahFolder = "Ghamadi_40kbps",
            kbPerAyahEstimate = 62
        ),
        ReciterInfo(
            id = "shatri",
            arabicName = "أبو بكر الشاطري",
            styleLabel = "مرتل • 128 kbps",
            everyAyahFolder = "Abu_Bakr_Ash-Shaatree_128kbps",
            kbPerAyahEstimate = 140
        ),
        ReciterInfo(
            id = "hudhaify",
            arabicName = "علي بن عبد الرحمن الحذيفي",
            styleLabel = "مرتل • 64 kbps",
            everyAyahFolder = "Hudhaify_64kbps",
            kbPerAyahEstimate = 90
        ),
        ReciterInfo(
            id = "ayyoub",
            arabicName = "محمد أيوب",
            styleLabel = "مرتل • 128 kbps",
            everyAyahFolder = "Muhammad_Ayyoub_128kbps",
            kbPerAyahEstimate = 142
        ),
        ReciterInfo(
            id = "jaber",
            arabicName = "علي جابر",
            styleLabel = "مرتل • 64 kbps",
            everyAyahFolder = "Ali_Jaber_64kbps",
            kbPerAyahEstimate = 88
        ),
        ReciterInfo(
            id = "jibreel",
            arabicName = "محمد جبريل",
            styleLabel = "مرتل • 128 kbps",
            everyAyahFolder = "Muhammad_Jibreel_128kbps",
            kbPerAyahEstimate = 144
        ),
        ReciterInfo(
            id = "tablaway",
            arabicName = "محمد محمود الطبلاوي",
            styleLabel = "مرتل • 128 kbps",
            everyAyahFolder = "Mohammad_al_Tablaway_128kbps",
            kbPerAyahEstimate = 148
        ),
        ReciterInfo(
            id = "banna",
            arabicName = "محمود علي البنا",
            styleLabel = "مرتل • 32 kbps",
            everyAyahFolder = "mahmoud_ali_al_banna_32kbps",
            kbPerAyahEstimate = 52
        ),
        ReciterInfo(
            id = "mustafa_ismail",
            arabicName = "مصطفى إسماعيل",
            styleLabel = "مرتل • 48 kbps",
            everyAyahFolder = "Mustafa_Ismail_48kbps",
            kbPerAyahEstimate = 76
        ),
        ReciterInfo(
            id = "rifai",
            arabicName = "هاني الرفاعي",
            styleLabel = "مرتل • 192 kbps",
            everyAyahFolder = "Hani_Rifai_192kbps",
            kbPerAyahEstimate = 190
        ),
        ReciterInfo(
            id = "basfar",
            arabicName = "عبد الله بصفر",
            styleLabel = "مرتل • 192 kbps",
            everyAyahFolder = "Abdullah_Basfar_192kbps",
            kbPerAyahEstimate = 195
        ),
        ReciterInfo(
            id = "bukhatir",
            arabicName = "صلاح بو خاطر",
            styleLabel = "مرتل • 128 kbps",
            everyAyahFolder = "Salaah_AbdulRahman_Bukhatir_128kbps",
            kbPerAyahEstimate = 140
        ),
        ReciterInfo(
            id = "juhany",
            arabicName = "عبد الله عواد الجهني",
            styleLabel = "مرتل • 128 kbps",
            everyAyahFolder = "Abdullaah_3awwaad_Al-Juhaynee_128kbps",
            kbPerAyahEstimate = 136
        ),
        ReciterInfo(
            id = "qasim",
            arabicName = "عبد المحسن القاسم",
            styleLabel = "مرتل • 192 kbps",
            everyAyahFolder = "Muhsin_Al_Qasim_192kbps",
            kbPerAyahEstimate = 190
        ),
        ReciterInfo(
            id = "budair",
            arabicName = "صلاح البدير",
            styleLabel = "مرتل • 128 kbps",
            everyAyahFolder = "Salah_Al_Budair_128kbps",
            kbPerAyahEstimate = 138
        ),
        ReciterInfo(
            id = "matroud",
            arabicName = "عبد الله المطرود",
            styleLabel = "مرتل • 128 kbps",
            everyAyahFolder = "Abdullah_Matroud_128kbps",
            kbPerAyahEstimate = 140
        ),
        ReciterInfo(
            id = "akhdar",
            arabicName = "إبراهيم الأخضر",
            styleLabel = "مرتل • 32 kbps",
            everyAyahFolder = "Ibrahim_Akhdar_32kbps",
            kbPerAyahEstimate = 52
        ),
        ReciterInfo(
            id = "neana",
            arabicName = "أحمد نعينع",
            styleLabel = "مرتل • 128 kbps",
            everyAyahFolder = "Ahmed_Neana_128kbps",
            kbPerAyahEstimate = 142
        ),
        ReciterInfo(
            id = "abdul_kareem",
            arabicName = "محمد عبد الكريم",
            styleLabel = "مرتل • 128 kbps",
            everyAyahFolder = "Muhammad_AbdulKareem_128kbps",
            kbPerAyahEstimate = 140
        ),
        ReciterInfo(
            id = "tunaiji",
            arabicName = "خليفة الطنيجي",
            styleLabel = "مرتل • 64 kbps",
            everyAyahFolder = "khalefa_al_tunaiji_64kbps",
            kbPerAyahEstimate = 88
        ),
        ReciterInfo(
            id = "qahtanee",
            arabicName = "خالد عبد الله القحطاني",
            styleLabel = "مرتل • 192 kbps",
            everyAyahFolder = "Khaalid_Abdullaah_al-Qahtaanee_192kbps",
            kbPerAyahEstimate = 192
        ),
        ReciterInfo(
            id = "suesy",
            arabicName = "علي حجاج السويسي",
            styleLabel = "مرتل • 128 kbps",
            everyAyahFolder = "Ali_Hajjaj_AlSuesy_128kbps",
            kbPerAyahEstimate = 142
        ),
        ReciterInfo(
            id = "sahl_yassin",
            arabicName = "سهل ياسين",
            styleLabel = "مرتل • 128 kbps",
            everyAyahFolder = "Sahl_Yassin_128kbps",
            kbPerAyahEstimate = 138
        ),
        ReciterInfo(
            id = "aziz_alili",
            arabicName = "عزيز عليلي",
            styleLabel = "مرتل • 128 kbps",
            everyAyahFolder = "aziz_alili_128kbps",
            kbPerAyahEstimate = 140
        ),
        ReciterInfo(
            id = "yaser_salamah",
            arabicName = "ياسر سلامة",
            styleLabel = "مرتل • 128 kbps",
            everyAyahFolder = "Yaser_Salamah_128kbps",
            kbPerAyahEstimate = 138
        ),
        ReciterInfo(
            id = "akram_alaqimy",
            arabicName = "أكرم العلاقمي",
            styleLabel = "مرتل • 128 kbps",
            everyAyahFolder = "Akram_AlAlaqimy_128kbps",
            kbPerAyahEstimate = 140
        ),
        ReciterInfo(
            id = "abbad",
            arabicName = "فارس عباد",
            styleLabel = "مرتل • 64 kbps",
            everyAyahFolder = "Fares_Abbad_64kbps",
            kbPerAyahEstimate = 88
        ),
        ReciterInfo(
            id = "ayman_sowaid",
            arabicName = "أيمن رشدي سويد",
            styleLabel = "مرتل • 64 kbps",
            everyAyahFolder = "Ayman_Sowaid_64kbps",
            kbPerAyahEstimate = 92
        ),
        ReciterInfo(
            id = "parhizgar",
            arabicName = "شهريار برهيزكار",
            styleLabel = "مرتل • 48 kbps",
            everyAyahFolder = "Parhizgar_48kbps",
            kbPerAyahEstimate = 74
        ),
        ReciterInfo(
            id = "karim_mansoori",
            arabicName = "كريم منصوري",
            styleLabel = "مرتل • 40 kbps",
            everyAyahFolder = "Karim_Mansoori_40kbps",
            kbPerAyahEstimate = 64
        ),
        ReciterInfo(
            id = "warsh_dosary",
            arabicName = "إبراهيم الدوسري (ورش)",
            styleLabel = "رواية ورش • 128 kbps",
            everyAyahFolder = "warsh/warsh_ibrahim_aldosary_128kbps",
            kbPerAyahEstimate = 140
        ),
        ReciterInfo(
            id = "warsh_jazaery",
            arabicName = "ياسين الجزائري (ورش)",
            styleLabel = "رواية ورش • 64 kbps",
            everyAyahFolder = "warsh/warsh_yassin_al_jazaery_64kbps",
            kbPerAyahEstimate = 90
        ),
        ReciterInfo(
            id = "warsh_abdulbasit",
            arabicName = "عبد الباسط عبد الصمد (ورش)",
            styleLabel = "رواية ورش • 128 kbps",
            everyAyahFolder = "warsh/warsh_Abdul_Basit_128kbps",
            kbPerAyahEstimate = 146
        )
    )

    fun byId(id: String): ReciterInfo = reciters.firstOrNull { it.id == id } ?: reciters.first()
}

object JuzCatalog {
    val juzNames = listOf(
        "الجزء الأول", "الجزء الثاني", "الجزء الثالث", "الجزء الرابع", "الجزء الخامس",
        "الجزء السادس", "الجزء السابع", "الجزء الثامن", "الجزء التاسع", "الجزء العاشر",
        "الجزء الحادي عشر", "الجزء الثاني عشر", "الجزء الثالث عشر", "الجزء الرابع عشر", "الجزء الخامس عشر",
        "الجزء السادس عشر", "الجزء السابع عشر", "الجزء الثامن عشر", "الجزء التاسع عشر", "الجزء العشرون",
        "الجزء الحادي والعشرون", "الجزء الثاني والعشرون", "الجزء الثالث والعشرون", "الجزء الرابع والعشرون", "الجزء الخامس والعشرون",
        "الجزء السادس والعشرون", "الجزء السابع والعشرون", "الجزء الثامن والعشرون", "الجزء التاسع والعشرون", "الجزء الثلاثون"
    )
}
