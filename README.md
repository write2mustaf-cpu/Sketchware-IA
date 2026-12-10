<p align="center">
  <img src="assets/sketchware-ia-icon.png" width="150" alt="Sketchware IA">
</p>

<h1 align="center">Sketchware IA</h1>

<h3 align="center">
  بيئة تطوير Android متكاملة داخل هاتفك: Blocks وJava/Kotlin وذكاء اصطناعي.
</h3>

<p align="center">
  <a href="https://github.com/write2mustaf-cpu/Sketchware-IA/releases/tag/v9.7.24-preview-r91"><strong>تحميل أحدث إصدار</strong></a>
  ·
  <a href="#لقطات-الشاشات"><strong>لقطات الشاشات</strong></a>
  ·
  <a href="#المساهمة"><strong>المساهمة</strong></a>
  ·
  <a href="https://github.com/write2mustaf-cpu/Sketchware-IA/issues"><strong>الإبلاغ عن مشكلة</strong></a>
</p>

---

## أحدث إصدار — 9.7.24 Preview r91

إصدار يراجع ويوحّد أحجام عناصر التحكم في كل الشاشات على عرض **360dp**، مع إصلاح تداخل لوحة المنطق مع شريط الأدوات.

| النسخة | النوع | الحجم | التحميل |
|---|---|---:|---|
| Universal Debug | تعمل على جميع المعماريات | 183.1 MB | [تحميل](https://github.com/write2mustaf-cpu/Sketchware-IA/releases/download/v9.7.24-preview-r91/Sketchware-IA-r91-universal-debug.apk) |
| Universal Release | تعمل على جميع المعماريات | 137.1 MB | [تحميل](https://github.com/write2mustaf-cpu/Sketchware-IA/releases/download/v9.7.24-preview-r91/Sketchware-IA-r91-universal-release.apk) |
| ARM64 Release | أجهزة ARM64 فقط | 130.7 MB | [تحميل](https://github.com/write2mustaf-cpu/Sketchware-IA/releases/download/v9.7.24-preview-r91/Sketchware-IA-r91-arm64-v8a-release.apk) |
| ARMv7 Release | أجهزة ARMv7 فقط | 130.3 MB | [تحميل](https://github.com/write2mustaf-cpu/Sketchware-IA/releases/download/v9.7.24-preview-r91/Sketchware-IA-r91-armeabi-v7a-release.apk) |

- [كل ملفات الإصدار وملف التحقق checksums.txt](https://github.com/write2mustaf-cpu/Sketchware-IA/releases/tag/v9.7.24-preview-r91)
- [كل لقطات الشاشات — 332 لقطة](https://github.com/write2mustaf-cpu/Sketchware-IA/releases/download/v9.7.24-preview-r91/screens-360dp.zip)

---

## لقطات الشاشات

لقطات مولّدة عبر Robolectric بعرض **360dp** وكثافة **xhdpi**، وتعرض الحالة الافتراضية/الفارغة. تم تضخيم **332 تخطيطًا**، وتعذّر تضخيم 8 تخطيطات تحتوي Custom Views تحتاج بيئة جهاز. الفحص الآلي: **0 مخالفة** في أحجام عناصر التحكم أو التداخل عند 360dp.

<p align="center">
  <a href="screenshots/activity_icon_creator.png"><img src="screenshots/activity_icon_creator.png" width="24%" alt="منشئ الأيقونات"></a>
  <a href="screenshots/logic_editor.png"><img src="screenshots/logic_editor.png" width="24%" alt="محرر المنطق"></a>
  <a href="screenshots/dialog_ai_layout_generation.png"><img src="screenshots/dialog_ai_layout_generation.png" width="24%" alt="توليد الواجهة بالذكاء الاصطناعي"></a>
  <a href="screenshots/myprojects.png"><img src="screenshots/myprojects.png" width="24%" alt="قائمة المشاريع"></a>
</p>

<p align="center">
  <a href="screenshots/modified-1.png"><img src="screenshots/modified-1.png" width="100%" alt="مراجعة الشاشات المعدلة 1"></a>
</p>

<p align="center">
  <a href="screenshots/modified-2.png"><img src="screenshots/modified-2.png" width="100%" alt="مراجعة الشاشات المعدلة 2"></a>
</p>

<p align="center">
  <a href="screenshots/modified-3.png"><img src="screenshots/modified-3.png" width="100%" alt="مراجعة الشاشات المعدلة 3"></a>
</p>

<p align="center">
  <a href="screenshots/modified-4.png"><img src="screenshots/modified-4.png" width="100%" alt="مراجعة الشاشات المعدلة 4"></a>
</p>

<p align="center">
  <a href="screenshots/modified-5.png"><img src="screenshots/modified-5.png" width="100%" alt="مراجعة الشاشات المعدلة 5"></a>
</p>

- [عرض كل شاشة معدّلة على حدة داخل المستودع](screenshots/README.md)
- [تخطيطات لم تُضخَّم في بيئة JVM](screenshots/render-failures.txt)
- [تقرير مخالفات الأحجام والتداخل](screenshots/control-violations.txt)

### المقاسات الموحّدة

| العنصر | المقاس |
|---|---|
| الأزرار الأساسية/الثانوية | 40dp مرئي + 48dp مساحة لمس، نص 14sp |
| أزرار الأيقونات | 40dp مرئي + 48dp مساحة لمس، أيقونة 20dp |
| FAB | 48dp، أيقونة 20dp |
| حقول الإدخال | 52dp |
| البطاقات القابلة للنقر | 72dp أدنى، دائرة أيقونة 40dp |
| شريط التنقل السفلي | 64dp، أيقونة 24dp |

---

## ما هو Sketchware IA؟

Sketchware IA هو تطوير حديث لفكرة Sketchware: بيئة تطوير Android تعمل من الهاتف، وتجمع بين:

- محرر واجهات مرئي؛
- Blocks لبناء المنطق؛
- Java وKotlin للتخصيص المتقدم؛
- مساعد ذكاء اصطناعي للشرح والتوليد والإصلاح؛
- بناء وتوقيع APK على الجهاز نفسه؛
- مشروع مجتمعي مفتوح للمساهمات.

## المزايا

- **محرر مرئي:** تصميم الشاشات بالسحب والإفلات مع دعم `include` والمظاهر.
- **Blocks وJava/Kotlin:** بناء التطبيقات بصريًا أو بكود مخصص.
- **ذكاء اصطناعي:** توليد أكواد، شرح أخطاء البناء، اقتراح تحسينات، ومساعدة في إنشاء الميزات.
- **بناء محلي:** إنشاء APK وتجربته مباشرة من الهاتف.
- **دعم متعدد اللغات:** واجهة عربية أساسية مع عدة لغات إضافية.
- **تصميم موحّد:** أحجام وأزرار وحقول وبطاقات متناسقة على مختلف الشاشات.

## التثبيت

1. نزّل نسخة APK من قسم الإصدارات أعلاه.
2. اسمح بتثبيت التطبيقات من المصدر غير المعروف إن طلب Android ذلك.
3. افتح Sketchware IA وأنشئ مشروعك الأول.

> نزّل APKs فقط من صفحة الإصدارات الرسمية لهذا المستودع، وتأكد من ملف `checksums.txt`.

## البناء من المصدر

المتطلبات:

- JDK 17 أو أحدث؛
- Android SDK 35 أو أحدث؛
- Android Studio حديث أو Gradle متوافق.

```bash
git clone https://github.com/write2mustaf-cpu/Sketchware-IA.git
cd Sketchware-IA
./gradlew assembleDebug
```

على Windows:

```bat
gradlew.bat assembleDebug
```

لإنشاء نسخة release:

```bash
./gradlew assembleRelease
```

لإنشاء نسخة مخصصة لمعمارية واحدة:

```bash
./gradlew assembleRelease -PabiFilter=arm64-v8a
./gradlew assembleRelease -PabiFilter=armeabi-v7a
```

## بنية المشروع

```text
Sketchware-IA/
├── app/                  # كود تطبيق Android
├── assets/               # أيقونات وصور المشروع
├── screenshots/          # لقطات مراجعة الواجهة 360dp
├── gradle/               # إعدادات Gradle
├── scripts/              # سكربتات مساعدة
├── .github/              # workflows وقوالب المساهمة
├── build.gradle          # إعدادات البناء الرئيسية
├── settings.gradle       # تعريف الوحدات
├── CONTRIBUTING.md       # دليل المساهمة
├── CODE_OF_CONDUCT.md    # قواعد السلوك
├── LICENSE.md            # الرخصة وملاحظات الاستخدام
└── README.md             # هذه الصفحة
```

## المساهمة

المساهمات مرحّب بها في Android وJava وKotlin وUI/UX والذكاء الاصطناعي والتوثيق والاختبارات.

1. افتح [قائمة المشكلات](https://github.com/write2mustaf-cpu/Sketchware-IA/issues) واختر مهمة.
2. اعمل fork للمستودع.
3. أنشئ فرعًا واضح الاسم، مثل `feat/my-feature`.
4. أرسل Pull Request يشرح التغيير وطريقة اختباره.
5. أرفق لقطات شاشة عند وجود تغيير بصري.

اقرأ [CONTRIBUTING.md](CONTRIBUTING.md) قبل البدء.

## الأمان والتحقق

- نزّل APK فقط من [صفحة الإصدارات](https://github.com/write2mustaf-cpu/Sketchware-IA/releases) الرسمية.
- تحقق من SHA-256 باستخدام `checksums.txt` المرفق مع كل إصدار.
- لا تشارك مفاتيح التوقيع أو كلمات المرور أو رموز الوصول في Issues أو Pull Requests.
- أبلغ عن أي مشكلة أمنية عبر [Issues](https://github.com/write2mustaf-cpu/Sketchware-IA/issues) دون نشر بيانات حساسة.

## الرخصة

هذا المشروع **source-available** وليس open source تقليديًا. راجع [LICENSE.md](LICENSE.md) قبل إعادة استخدام الكود خارج هذا المستودع.

## المجتمع

Sketchware IA موجود لأن المجتمع ما زال يؤمن بإمكانية تطوير تطبيقات Android من الهاتف.

<p align="center">
  <a href="https://github.com/write2mustaf-cpu/Sketchware-IA/releases/tag/v9.7.24-preview-r91">تحميل أحدث إصدار</a>
  ·
  <a href="https://github.com/write2mustaf-cpu/Sketchware-IA/issues">الإبلاغ عن مشكلة</a>
  ·
  <a href="https://github.com/write2mustaf-cpu/Sketchware-IA/pulls">المساهمة</a>
</p>

<p align="center">
  صُنع بحب ❤️ بواسطة مجتمع Sketchware IA
</p>
