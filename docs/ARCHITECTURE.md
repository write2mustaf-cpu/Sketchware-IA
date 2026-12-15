# خريطة الشيفرة · Architecture Map

<div dir="rtl">

هذا الدليل موجّه لمن يريد تعديل الكود: أين تعيش كل طبقة، وكيف يتحوّل مصدرٌ في `app/` إلى ملف APK على صفحة التنزيلات. الأرقام هنا محسوبة من الشجرة الفعلية للمستودع، لا مقدّرة.

</div>

A map for anyone modifying the code: where each layer lives, and how a source change travels from `app/` to an APK on the download page. Every number below is counted from the actual tree.

## المستودع · The repository

| المسار · Path | الدور · Purpose |
| --- | --- |
| `app/` | وحدة Android الوحيدة · The single Android module |
| `gradle/libs.versions.toml` | كتالوج الإصدارات · Version catalogue for every dependency |
| `gradle/wrapper/` | Gradle wrapper (9.8) — لا تعدّله يدوياً · do not edit by hand |
| `scripts/` | أدوات الفحوصات والتنزيلات التي يشغّلها CI · CI helpers |
| `docs/` | مركز التنزيلات، دليل البناء، الأسئلة الشائعة، الدعم · Docs |
| `assets/branding/` | الشعار والبانر وصورة المعاينة · Brand assets |
| `screenshots/` | لقطات حقيقية من التطبيق تستخدمها الواجهة · Real app screenshots |
| `tools/`, `atualizacao_game_engine_2d/` | أدوات مساعدة وأصول محرّك اللعبة · Helper tooling and game-engine assets |
| `settings.gradle` | اسم المشروع والمستودعات (google, mavenCentral, jitpack) |

## الطبقات · Layers

| الحزمة · Package | ملفات · Files | المسؤولية · Responsibility |
| --- | --- | --- |
| `pro.sketchware.chat` | 234 | طبقة الذكاء الاصطناعي: المزوّدون، التدفّق، الأدوات، سجلّ المحادثة · AI layer: providers, streaming, tool calls, history |
| `pro.sketchware.activities` | 81 | شاشات التطبيق (المحرّر، الإعدادات، المشاريع) · Screens |
| `pro.sketchware.editor` | 52 | محرّر الكود والمكوّنات · Code and component editor |
| `pro.sketchware.utility` | 34 | أدوات مشتركة: ملفات، سلاسل، أذونات · Shared helpers |
| `pro.sketchware.compiler` | 12 | محرّك البناء داخل الجهاز (AAPT2/D8/R8) · On-device build engine |
| `pro.sketchware.workspace` | 14 | إدارة المشاريع ومساحات العمل · Project and workspace management |
| `pro.sketchware.core`, `logic`, `beans`, `lib` | 17 · 12 · 6 · 21 | نماذج البيانات والمنطق المشترك · Models and shared logic |
| `pro.sketchware.ia` | 9 | نقاط الاتصال بين المحرّر والذكاء الاصطناعي · Glue between editor and AI |
| `com.besome.sketch` | 226 | شيفرة Sketchware الأصلية الموروثة (واجهة قديمة) · Legacy upstream UI |
| `dev.aldi.sayuti` | 40 | إضافات وامتدادات مجتمعية · Community extensions |

<div dir="rtl">

**قاعدة عملية:** الكود الجديد يذهب إلى `pro.sketchware.*`. حزمة `com.besome.sketch` موروثة من Sketchware الأصلي وتُترك كما هي إلا إذا كان التغيير يخصّها فعلاً — كل تعديل فيها يزيد مساحة المخاطرة في الواجهة القديمة.

</div>

**Rule of thumb:** new code belongs in `pro.sketchware.*`. `com.besome.sketch` is inherited upstream UI — leave it alone unless the change is genuinely about it.

## مسار التغيير · How a change reaches users

```
app/  ──►  Gradle build  ──►  CI checks  ──►  Release  ──►  Download centre  ──►  README
           assembleDebug     5 workflows     android.yml    downloads.yml        front page
```

1. **البناء · Build** — `./scripts/run_gradle.sh assembleDebug` ينتج `app/build/outputs/apk/debug/app-debug.apk`، ثم يتحقق `scripts/verify_apk.py` من أن الحزمة `pro.sketchware` ومستويات SDK لم تتغيّر.
2. **الفحوصات · Checks** — خمسة workflows: البنية، الاختبارات، Lint، جودة الشيفرة، البناء.
3. **الإصدار · Release** — `android.yml` يبني نسخة الإصدار ويطلق وسم `main-build-<run-id>-<attempt>-<sha>` مع ملفات APK لكل معمارية.
4. **مركز التنزيلات · Download centre** — `downloads.yml` يعمل بعد نجاح البناء، يتحقق من بصمات SHA-256 (`verify_release_assets.py`) ثم يعيد توليد `docs/DOWNLOADS.md` والكتلة المولّدة في README (`update_downloads.py`).
5. **الواجهة · Front page** — الشارات تقرأ حالة الـ workflows نفسها، فلا يمكن أن تعرض الواجهة حالة أفضل من الواقع.

## الموارد · Resources

`app/src/main/res` يحتوي 28 مجلداً، منها `values-ar` (العربية)، و`values-{hi,ru,tr,zh-rCN,pt-rBR}`، و`drawable-ldrtl` للاتجاه من اليمين لليسار.

<div dir="rtl">

لا تحذف مورداً بحجة أنه «غير مستخدم»: التطبيق يصل إلى الموارد بالاسم (`getIdentifier`) وقت التشغيل، وLint لا يرى ذلك. هذا أكبر مصدر لتحذيرات `UnusedResources` في المشروع، ومعظمها إيجابيات كاذبة.

</div>

Never delete a resource because lint calls it unused: the app resolves resources by name at runtime, so `UnusedResources` warnings here are mostly false positives.

## الاختبارات · Tests

91 ملف اختبار تحت `app/src/test/`, غالبيتها في `pro.sketchware.chat` (71) لأن طبقة الذكاء الاصطناعي هي الأكثر منطقاً وتغيّراً.

| المكان · Where | الاختبارات · Tests | النوع · Kind |
| --- | --- | --- |
| `app/src/test/java/pro/sketchware/chat/` | 71 | منطق المحادثة، التدفّق، الأدوات · Chat logic, streaming, tools |
| `app/src/test/java/pro/sketchware/{utility,compiler,blocks,…}` | 20 | وحدات مساعدة · Unit-level helpers |

<div dir="rtl">

أضف الاختبار في الحزمة نفسها التي تعدّلها. للسلوك غير المتزامن استخدم مساعد `await(...)` الموجود في اختبارات المحادثة بدل `Thread.sleep`.

</div>

Add tests in the same package you change. For async behaviour use the existing `await(...)` helper instead of `Thread.sleep`.

## الأدوات · Scripts

| السكربت · Script | ما يفعله · What it does | يُشغَّل من · Used by |
| --- | --- | --- |
| `run_gradle.sh` | يغلّف Gradle مع إعادة محاولة عند فشل الشبكة · Gradle wrapper with network retries | كل الـ workflows · all workflows |
| `check_project_structure.py` | يتأكد من وجود الـ wrapper والوحدات والملفات الأساسية | Build → structure |
| `repo_quality.py` | يتحقق من روابط README، وصحة YAML، ومطابقة الحزم لمساراتها | Code Quality |
| `summarize_lint_results.py` | يلخّص تقرير Lint حسب الفئة في ملخّص المهمة | Android Lint |
| `summarize_test_results.py` | يلخّص نتائج الاختبارات | Tests |
| `verify_apk.py` | يتحقق من هوية الـ APK (الحزمة، SDK، الإصدار، التوقيع) | Build |
| `check_links.py` | يتحقق من كل رابط خارجي في التوثيق أسبوعياً · Weekly check of every external doc link | Link check |
| `verify_release_assets.py` | يطابق بصمات SHA-256 المنشورة مع بصمات GitHub | Download Center |
| `update_downloads.py` | يولّد `docs/DOWNLOADS.md` وكتلة README من واجهة الإصدارات | Download Center |

## ما لا يُلمس · Do not touch

- `applicationId` و`namespace` — يجب أن يبقيا `pro.sketchware` (بوابة `verify_apk.py` تُفشل البناء عند أي تغيير).
- `gradle/wrapper/` — الترقية تحتاج اختبار بناء كامل.
- ملفات التوقيع (`*.keystore`) وأي بيانات اعتماد.
- مجلدات `build/` — مولّدة، لا تُرفع.

## مراجع · See also

- [دليل البناء · Build Guide](BUILD.md)
- [مركز التنزيلات · Download Centre](DOWNLOADS.md)
- [الأسئلة الشائعة · FAQ](FAQ.md)
- [المساهمة · Contributing](../CONTRIBUTING.md)
