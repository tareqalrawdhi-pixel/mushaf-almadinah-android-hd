# دليل النشر على GitHub وتحديث موقع Vercel (quran-madinah-site)

هذا الدليل يحتوي على الأوامر الجاهزة لرفع تطبيق **«القرآن الكريم ـ دقة HD»** إلى مستودع GitHub مستقل، وإضافة التطبيق إلى موقع **مصحف المدينة المنورة** على Vercel كتطبيق مستقل بجانب **«القرآن الكريم ـ المدينة المنورة»**.

---

## 1. بيانات التوقيع الخاصة بالنسخة (Release Keystore) والمكان القابل للتنزيل

> **ملاحظة مهمة حول مكان الملف:** ملف `my-upload-key.jks` موجود في المجلد الرئيسي للمشروع ليستخدمه Gradle تلقائياً، ولكن متصفح الملفات يخفيه لأن `.gitignore` يستبعد ملفات `*.jks` لحمايتك من رفعها إلى GitHub العام.
>
> لذلك أنشأنا لك ملف **`my-upload-key-DOWNLOAD-AND-DELETE-BEFORE-PUSH.zip`** في المجلد الرئيسي للمشروع ليظهر لك مباشرة وتستطيع تنزيله بسهولة ويحتوي على `my-upload-key.jks` + ملف البيانات `KEYSTORE_CREDENTIALS.txt`.
>
> **تحذير أمني مهم:** بعد تنزيل الملف المضغوط وحفظه في جهازك الشخصي، **احذف `my-upload-key-DOWNLOAD-AND-DELETE-BEFORE-PUSH.zip` قبل تنفيذ `git add .` و `git push`** حتى لا يُرفع مفتاح التوقيع إلى المستودع العام.

- **مسار الملف في المشروع:** `my-upload-key.jks` (وأرشيف التنزيل: `my-upload-key-DOWNLOAD-AND-DELETE-BEFORE-PUSH.zip`)
- **الاسم المستعار (Key Alias):** `upload`
- **كلمة مرور المخزن والمفتاح (`STORE_PASSWORD` / `KEY_PASSWORD`):** `MushafHD#2026!Key`
- **بصمة SHA-1:** `6C:A3:E1:11:D4:32:11:89:A2:F4:5F:6E:59:3B:D7:89:EE:DE:19:D6`
- **بصمة SHA-256:** `02:2E:28:2C:59:96:62:55:F1:6F:EB:35:24:99:43:F3:AD:AF:B7:3B:71:4E:51:2F:48:F7:95:AD:8E:4A:D3:72`

لبناء ملف APK موقّع محلياً:
```bash
export STORE_PASSWORD="MushafHD#2026!Key"
export KEY_PASSWORD="MushafHD#2026!Key"
./gradlew :app:assembleRelease
```

---

## 2. خطوات رفع المشروع إلى GitHub (`mushaf-almadinah-hd-android`)

1. أنشئ مستودعاً عاماً جديداً في حسابك على GitHub باسم:
   **`mushaf-almadinah-hd-android`**
   (رابطه: `https://github.com/tareqalrawdhi-pixel/mushaf-almadinah-hd-android`)

2. احذف الملف المضغوط الخاص بالمفتاح بعد تنزيله، ثم نفّذ الأوامر التالية من مجلد المشروع:
```bash
rm -f my-upload-key-DOWNLOAD-AND-DELETE-BEFORE-PUSH.zip
git init
git add .
git commit -m "إطلاق تطبيق القرآن الكريم ـ دقة HD الإصدار 1.0.0"
git branch -M main
git remote add origin https://github.com/tareqalrawdhi-pixel/mushaf-almadinah-hd-android.git
git push -u origin main
```

3. لرفع ملف APK جاهز في **GitHub Releases**:
   - أنشئ وسماً (`Tag`): `v1.0.0`
   - ارفع ملف `app/build/outputs/apk/release/app-release.apk` وأعِد تسميته إلى:
     `MushafAlMadinahHD-v1.0.0-release.apk`
   - إذا كنت تستخدم GitHub Actions لبناء الإصدار تلقائياً، أضف هذه الأسرار في إعدادات المستودع (`Settings > Secrets and variables > Actions`):
     - `SIGNING_KEY_BASE64`: ناتج `base64 -w 0 my-upload-key.jks`
     - `STORE_PASSWORD`: `MushafHD#2026!Key`
     - `KEY_PASSWORD`: `MushafHD#2026!Key`

---

## 3. تعديل موقع الصفحة على Vercel (`quran-madinah-site`)

### أ) تحديث نقطة التحديثات `api/release-info`

يتحقق تطبيق **«القرآن الكريم ـ دقة HD»** من الرابط:
`https://quran-madinah-site.vercel.app/api/release-info?edition=hd`
بينما يبقى تطبيق **«القرآن الكريم ـ المدينة المنورة»** يقرأ الاستجابة الافتراضية (`apkDownloadUrl`, `tagName`, `releaseName`, `apkReady`) دون أي تداخل.

حدّث ملف `pages/api/release-info.js` (أو `app/api/release-info/route.ts`) ليصبح كالتالي:

```ts
// app/api/release-info/route.ts (Next.js App Router)
import { NextRequest, NextResponse } from 'next/server';

const RELEASES = {
  madinah: {
    edition: 'madinah',
    appName: 'القرآن الكريم ـ المدينة المنورة',
    applicationId: 'alrawdhi.musahafmadina',
    tagName: 'v1.0.3',
    releaseName: 'مصحف المدينة المنورة v1.0.3',
    version: '1.0.3',
    versionCode: 4,
    apkReady: true,
    apkDownloadUrl:
      'https://github.com/tareqalrawdhi-pixel/mushaf-almadinah-android/releases/download/v1.0.3/MushafAlMadinah-v1.0.3-release.apk',
    apkUrl:
      'https://github.com/tareqalrawdhi-pixel/mushaf-almadinah-android/releases/download/v1.0.3/MushafAlMadinah-v1.0.3-release.apk',
    releasesPageUrl:
      'https://github.com/tareqalrawdhi-pixel/mushaf-almadinah-android/releases',
  },
  hd: {
    edition: 'hd',
    appName: 'القرآن الكريم ـ دقة HD',
    applicationId: 'alrawdhi.musahafmadina.hd',
    tagName: 'v1.0.0',
    releaseName: 'القرآن الكريم ـ دقة HD v1.0.0',
    version: '1.0.0',
    versionCode: 1,
    apkReady: true,
    releaseNotes:
      'الإصدار الأول بدقة HD الفائقة، بدون إعلانات نهائياً، 6 ثيمات للقراءة، شارة أرباع وأحزاب عالية الوضوح، وحفظ دائم للتلاوات في مجلد التنزيلات.',
    apkDownloadUrl:
      'https://github.com/tareqalrawdhi-pixel/mushaf-almadinah-hd-android/releases/download/v1.0.0/MushafAlMadinahHD-v1.0.0-release.apk',
    apkUrl:
      'https://github.com/tareqalrawdhi-pixel/mushaf-almadinah-hd-android/releases/download/v1.0.0/MushafAlMadinahHD-v1.0.0-release.apk',
    releasesPageUrl:
      'https://github.com/tareqalrawdhi-pixel/mushaf-almadinah-hd-android/releases',
  },
};

export async function GET(req: NextRequest) {
  const edition = req.nextUrl.searchParams.get('edition');
  if (edition === 'hd') {
    return NextResponse.json(RELEASES.hd, {
      headers: { 'Cache-Control': 's-maxage=300, stale-while-revalidate' },
    });
  }
  return NextResponse.json(
    {
      ...RELEASES.madinah,
      hd: RELEASES.hd,
    },
    {
      headers: { 'Cache-Control': 's-maxage=300, stale-while-revalidate' },
    }
  );
}
```

### ب) صور العرض الحقيقية من التطبيق (`showcase/screenshots/`)

تم حذف الصور المولدة بالذكاء الاصطناعي واستبدالها بـ **16 لقطة شاشة حقيقية** من التطبيق نفسه داخل مجلد `showcase/screenshots/`:

| الملف | الوصف |
|---|---|
| `01_reader_parchment_frame_dock.jpg` | القارئ بالبرواز الفاخر وشريط الأدوات العائم |
| `02_reader_clean_ornate_frame.jpg` | وضع القراءة الصافي بالبرواز الزخرفي |
| `03_reader_clean_frameless.jpg` | وضع القراءة الصافي بملء الشاشة بدون برواز |
| `04_reader_night_emerald.jpg` | القراءة الليلية (ثيم ليلي زمردي) |
| `05_reader_sepia_antique.jpg` | القراءة الدافئة (ثيم ورق عتيق) |
| `06_reader_ayah_highlight_mint.jpg` | تظليل الآية أثناء التلاوة |
| `07_ayah_actions_tafsir_sheet.jpg` | قائمة الآية (التفسير، السراج، الملاحظة، المشاركة) |
| `08_audio_surah_picker_114.jpg` | اختيار السورة لتشغيل التلاوة (114 سورة) |
| `09_mushaf_index_and_search.jpg` | فهرس المصحف والبحث الشامل |
| `10_audio_downloads_screen.jpg` | شاشة تنزيل التلاوات والقراء أوفلاين |
| `11_reciters_directory_48.jpg` | دليل القراء (48 قارئاً) مع المفضلة |
| `12_audio_storage_persistent_sheet.jpg` | خيارات حفظ التلاوات في الذاكرة الداخلية أو الخارجية |
| `13_settings_theme_mint_breeze.jpg` | الإعدادات: ثيم نسيم زمردي النهاري |
| `14_settings_theme_emerald_night.jpg` | الإعدادات: ثيم ليلي زمردي |
| `15_settings_theme_night_sky.jpg` | الإعدادات: ثيم سماء الليل |
| `16_settings_theme_amoled_gold.jpg` | الإعدادات: ثيم ليلي فاحم |

انسخ الصور التي تختارها من `showcase/screenshots/` إلى `public/images/hd/` داخل مستودع `quran-madinah-site`، ثم أضف قسم المقارنة بين الإصدارين في الصفحة الرئيسية:

```tsx
<section id="editions" dir="rtl" className="grid gap-6 md:grid-cols-2 my-10">
  {/* البطاقة الأولى: القرآن الكريم ـ دقة HD */}
  <div id="hd-edition" className="rounded-3xl border-2 border-amber-500/60 bg-emerald-950/90 p-6 text-white shadow-xl">
    <div className="flex flex-wrap gap-2">
      <span className="inline-block rounded-full bg-amber-500/20 px-3 py-1 text-xs font-bold text-amber-300">
        الإصدار الجديد • دقة عالية HD
      </span>
      <span className="inline-block rounded-full bg-emerald-500/20 px-3 py-1 text-xs font-bold text-emerald-200">
        بدون إعلانات نهائياً
      </span>
    </div>
    <h2 className="mt-3 text-2xl font-bold">القرآن الكريم ـ دقة HD</h2>
    <p className="mt-2 text-sm text-emerald-100/90">
      رسم فائق الوضوح (HD)، خالي تماماً من الإعلانات، 6 ثيمات قراءة نهارية وليلية، التفسير الميسر والجلالين والسراج، و48 قارئاً مع حفظ دائم للتلاوات في تنزيلات الجهاز.
    </p>
    <div className="mt-4 grid grid-cols-3 gap-2">
      <img src="/images/hd/02_reader_clean_ornate_frame.jpg" alt="صفحة المصحف الشريف بدقة HD" className="rounded-xl object-cover aspect-[9/19]" />
      <img src="/images/hd/04_reader_night_emerald.jpg" alt="الوضع الليلي الزمردي في القراءة" className="rounded-xl object-cover aspect-[9/19]" />
      <img src="/images/hd/07_ayah_actions_tafsir_sheet.jpg" alt="التفسير ومعاني الكلمات" className="rounded-xl object-cover aspect-[9/19]" />
    </div>
    <div className="mt-5 flex flex-wrap gap-3">
      <a
        href="https://github.com/tareqalrawdhi-pixel/mushaf-almadinah-hd-android/releases/latest/download/MushafAlMadinahHD-v1.0.0-release.apk"
        className="rounded-xl bg-amber-500 px-5 py-3 text-sm font-bold text-emerald-950 hover:bg-amber-400"
      >
        تحميل نسخة دقة HD مباشرة (APK)
      </a>
    </div>
  </div>

  {/* البطاقة الثانية: القرآن الكريم ـ المدينة المنورة */}
  <div id="madinah-edition" className="rounded-3xl border border-emerald-700/40 bg-stone-50 p-6 text-emerald-950 shadow-md">
    <div className="flex flex-wrap gap-2">
      <span className="inline-block rounded-full bg-emerald-100 px-3 py-1 text-xs font-bold text-emerald-800">
        النسخة المعتمدة • رسم المصحف الآخر
      </span>
      <span className="inline-block rounded-full bg-stone-200 px-3 py-1 text-xs font-bold text-stone-700">
        بدون إعلانات
      </span>
    </div>
    <h2 className="mt-3 text-2xl font-bold">القرآن الكريم ـ المدينة المنورة</h2>
    <p className="mt-2 text-sm text-stone-700">
      تطبيق مصحف المدينة المنورة المستقل لمن يفضلون الخط والصفحات المعتمدة في النسخة الأولى، ويمكن تثبيته جنباً إلى جنب مع نسخة HD.
    </p>
    <div className="mt-5 flex flex-wrap gap-3">
      <a
        href="https://github.com/tareqalrawdhi-pixel/mushaf-almadinah-android/releases/latest/download/MushafAlMadinah-v1.0.3-release.apk"
        className="rounded-xl bg-emerald-800 px-5 py-3 text-sm font-bold text-white hover:bg-emerald-700"
      >
        تحميل القرآن الكريم ـ المدينة المنورة مباشرة (APK)
      </a>
    </div>
  </div>
</section>
```

---

## 4. رسالة دعائية جاهزة للنشر (واتساب ومنصات التواصل)

```text
📖 تطبيق «القرآن الكريم ـ دقة HD» للأندرويد — خالي تماماً من الإعلانات 🌿

تطبيق مصحف المدينة المنورة بصفحات عالية الدقة (HD) وتجربة قراءة هادئة ومركزة للعبادة بدون أي إعلانات أو إزعاج:

✨ أبرز المميزات:
• بدون إعلانات نهائياً ومجاني لوجه الله تعالى.
• صفحات المصحف بدقة HD فائقة الوضوح مع خيار التكبير والنص المرن.
• 6 ثيمات مريحة للعين (نهارية وليلية مثل الورق العتيق وليلي فاحم وسماء الليل).
• 48 قارئاً مع تنزيل السور والأجزاء أو المصحف كاملاً وحفظها في تنزيلات الجهاز لتعمل أوفلاين حتى بعد إعادة تثبيت التطبيق.
• التفسير الميسر وتفسير الجلالين ومعاني كلمات السراج وإشعارات الأرباع والأحزاب.
• فهرس شامل للسور والأجزاء والصفحات والبحث النصي والعلامات والملاحظات الشخصية.

📲 لتحميل النسختين («القرآن الكريم ـ دقة HD» و«القرآن الكريم ـ المدينة المنورة») من صفحتنا الرسمية:
https://quran-madinah-site.vercel.app/

🤲 أهدي هذا العمل إلى جميع المسلمين صدقة جارية
إلى والدي الحبيب والغالي، أسأل الله له الشفاء العاجل.
إلى روح والدتي، رحمها الله رحمة واسعة.
أسأل الله أن يجعل هذا العمل خالصًا لوجهه الكريم.
انشر التطبيق لنتشارك الأجر ولا تجعله يقف عندك 🤍
```
