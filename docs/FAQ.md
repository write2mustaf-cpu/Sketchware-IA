# الأسئلة الشائعة · Frequently Asked Questions

<div dir="rtl">

## التثبيت والتحديث · Installation and updates

**هل أحتاج إلى حاسوب؟**
لا. التطبيق يعمل بالكامل على الهاتف: التحرير والبناء والتثبيت.

**لماذا يرفض الهاتف تثبيت الملف؟**
غالباً لأن نسخة سابقة مثبّتة بمفتاح توقيع مختلف، أو لأن التثبيت من مصادر غير معروفة محظور في الإعدادات. أزل النسخة القديمة مع الاحتفاظ بنسخة احتياطية من مشاريعك، ثم أعد التثبيت.

**هل سأفقد مشاريعي عند التحديث؟**
لا، ما دام المفتاح والتوقيع متطابقين. احتفظ دائماً بنسخة احتياطية من مجلد مشاريعك قبل أي تحديث كبير.

**ما أقل إصدار أندرويد مدعوم؟**
أندرويد 8.0 (API 26).

## التنزيل · Downloads

**أي ملف APK أختار؟**
- `arm64-v8a` — معظم الهواتف الحديثة.
- `armeabi-v7a` — أجهزة 32-bit الأقدم.
- `x86_64` / `x86` — المحاكيات وأجهزة Chromebook.
- الملف متعدد المعماريات يعمل على الجميع بحجم أكبر.

**كيف أتحقق من سلامة الملف؟**
نزّل `SHA256SUMS.txt` من صفحة الإصدار نفسه ثم نفّذ `sha256sum -c SHA256SUMS.txt`. البصمات معروضة أيضاً في [مركز التنزيلات](DOWNLOADS.md).

**لماذا تختلف أحجام الملفات؟**
لأن كل ملف يحتوي مكتبات المعماريات المضمّنة فيه فقط. الملف الأصغر يعمل على جهاز واحد فقط.

## الذكاء الاصطناعي · AI features

**هل مفتاح الـ API آمن؟**
يُخزَّن مشفّراً على الجهاز ولا يُرسل إلى أي جهة غير مزوّد الخدمة الذي اخترته.

**هل أحتاج مفتاحاً مدفوعاً؟**
تحتاج مفتاحاً من المزوّد الذي تختاره. بعض المزوّدين يوفّرون حصة مجانية.

**هل تعمل الميزات دون إنترنت؟**
التحرير والبناء والبلوكات تعمل محلياً. ميزات الذكاء الاصطناعي السحابية تحتاج اتصالاً.

## البناء · Building

**فشل البناء برسالة عن الذاكرة**
ارفع ذاكرة Gradle عبر `GRADLE_OPTS="-Dorg.gradle.jvmargs=-Xmx5g"`، وأغلق التطبيقات الأخرى، وتأكد من توفّر مساحة كافية.

**فشل البناء بعد تحديث المكتبات**
نظّف مخرجات البناء: `./gradlew clean` ثم أعد المحاولة. راجع أيضاً [دليل البناء](BUILD.md).

**هل يمكنني بناء نسخة موقّعة بمفتاحي؟**
نعم. راجع قسم متغيّرات البيئة في [دليل البناء](BUILD.md).

</div>

---

## English

**Do I need a computer?**
No. Editing, building and installing all happen on the phone.

**Why does the install fail?**
Usually a signing-key mismatch with an already installed build, or the unknown-sources setting. Uninstall the old build (back up your projects first) and retry.

**Which APK should I pick?**
`arm64-v8a` for most modern phones, `armeabi-v7a` for older 32-bit devices, `x86_64`/`x86` for emulators. Multi-ABI files run anywhere at a larger size.

**How do I verify a download?**
Download `SHA256SUMS.txt` from the same release and run `sha256sum -c SHA256SUMS.txt`. Digests are also listed in the [download centre](DOWNLOADS.md).

**Is my API key safe?**
It is encrypted on device and only sent to the provider you selected.

**Do the AI features work offline?**
No — cloud AI needs a connection. Editing, blocks and builds are fully local.

**The build fails with an out-of-memory error.**
Raise Gradle memory with `GRADLE_OPTS="-Dorg.gradle.jvmargs=-Xmx5g"`, close other apps, and check free storage.

**Can I sign with my own key?**
Yes — see the environment variables section of the [build guide](BUILD.md).

**Is this an official Sketchware product?**
No. Sketchware IA is an independent project with no affiliation to Sketchware.

---

<p align="right"><a href="../README.md">← العودة إلى الصفحة الرئيسية · Back to README</a></p>
