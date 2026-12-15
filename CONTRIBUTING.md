# المساهمة في Sketchware IA · Contributing

<div dir="rtl">

شكراً لاهتمامك بالمساهمة. هذا المشروع ينمو عبر تحسينات دقيقة من المجتمع، وكل مساهمة متقنة تُبقي Sketchware حياً لمزيد من الناس.

</div>

Thank you for considering a contribution to Sketchware IA. This project grows through careful, community-driven improvements, and every solid contribution helps keep Sketchware alive for more people.

## طرق المساهمة · Ways to contribute

<div dir="rtl">

- إصلاح أخطاء أو انحدارات (regressions).
- تحسين الأداء أو الاستقرار أو تجربة الاستخدام.
- تحسين التوثيق وتهيئة المطورين الجدد.
- مراجعة طلبات الدمج وإعادة إنتاج البلاغات.
- اقتراح تحسينات محددة بمشكلة واضحة.

</div>

- Fix bugs or regressions.
- Improve performance, stability, or UX.
- Refine documentation and onboarding.
- Review pull requests and reproduce reported issues.
- Suggest focused improvements with a clear problem statement.

## قبل أن تبدأ · Before you start

<div dir="rtl">

1. اقرأ [README.md](README.md) لسياق المشروع وتعليمات البناء.
2. ابحث في Issues وPull requests القائمة قبل البدء في عمل مكرر.
3. فضّل طلبات الدمج الصغيرة والمركّزة على التغييرات الكبيرة المختلطة.

</div>

1. Read the [README.md](README.md) for project context and build instructions.
2. Search existing issues and pull requests before starting duplicate work.
3. Prefer small, focused pull requests over large mixed changes.

## الإعداد المحلي · Local setup

1. Clone the repository.
2. Configure your Android SDK in `local.properties`.
3. Use JDK 17.
4. Build with `./gradlew assembleRelease` or `.\gradlew.bat assembleRelease` on Windows.

If your contribution depends on Firebase or Sketchub integrations, configure the optional environment variables described in [README.md](README.md).

## التحقق قبل الإرسال · Verify before you push

<div dir="rtl">

هذه هي الأوامر نفسها التي تشغّلها الفحوصات على GitHub. شغّلها محلياً قبل فتح طلب الدمج لتوفير دورة كاملة:

</div>

These are the exact commands the GitHub checks run. Run them locally before opening a pull request:

```bash
./scripts/run_gradle.sh testDebugUnitTest   # JVM unit tests
./scripts/run_gradle.sh lintDebug           # Android Lint (0 errors required)
./scripts/run_gradle.sh assembleDebug       # the APK must build
python3 scripts/repo_quality.py             # README links, workflow YAML, package paths
```

`run_gradle.sh` retries transient Maven Central failures, so a network hiccup is not reported as a code failure.

| Check on GitHub | What it verifies | Report |
| --- | --- | --- |
| **Project structure** | Gradle wrapper, module layout, package name `pro.sketchware` matches the source tree | job summary |
| **JVM unit tests** | `testDebugUnitTest` | `app/build/test-results/testDebugUnitTest` |
| **Android Lint** | `lintDebug` — errors fail the build, warnings are summarised by category | `app/build/reports/lint-results-debug.html` |
| **Code Quality** | README links resolve, workflows parse, every Java/Kotlin file sits in its declared package | `quality-report.txt` |
| **Build** | `assembleDebug` and the APK artifact | `app/build/outputs/apk/debug/` |

<div dir="rtl">

تحذيرات Lint في الشيفرة القديمة الموروثة من Sketchware Pro لا تُفشل البناء، لكن **الأخطاء تُفشله**. لا تُخفِ تحذيراً ولا تُعطّل فحصاً؛ أصلح السبب أو اشرحه في وصف طلب الدمج.

</div>

Lint warnings in the code inherited from Sketchware Pro do not fail the build, but **errors do**. Never silence a check to make it pass — fix the cause or explain it in the pull request.

## إرشادات الكود · Code guidelines

- Keep the existing package structure intact.
- If your feature does not require touching legacy packages outside `pro.sketchware`, prefer implementing it there.
- Prefer Java for new code unless Kotlin is clearly the better fit for the change.
- Avoid unrelated refactors in the same pull request.
- Add comments only when they help explain non-obvious logic.

<div dir="rtl">

- لا تحذف موارد (drawables أو layouts أو strings) بحجة أنها «غير مستخدمة»: Sketchware يصل إليها بالاسم وقت التشغيل، وحذفها يكسر التطبيق.
- أي تغيير في `app/build.gradle` أو `gradle.properties` يجب أن يمرّ ببناء ناجح كامل.

</div>

- Do not delete resources (drawables, layouts, strings) on the grounds that they look unused: Sketchware resolves them by name at runtime, and removing them breaks the app.
- Any change to `app/build.gradle` or `gradle.properties` must come with a full green build.

## توقعات الاختبار · Testing expectations

- Test the changed flow locally whenever possible.
- Include reproduction steps for bug fixes.
- Mention any areas you could not test.
- If you change build logic, note the exact command you ran.

<div dir="rtl">

- للسلوك غير المتزامن: لا تؤكد النتيجة فوراً، انتظر وصول الأحداث (انظر مساعد `await(...)` في اختبارات المحادثة).
- أضف اختباراً يعيد إنتاج الخطأ قبل إصلاحه متى أمكن.

</div>

- For asynchronous behaviour, do not assert immediately — wait for the event to arrive (see the `await(...)` helper in the chat tests).
- Add a test that reproduces the bug before fixing it where possible.

## رسائل الحفظ · Commit messages

Use clear commit messages with a conventional prefix:

- `feat:` for new functionality
- `fix:` for bug fixes
- `docs:` for documentation changes
- `refactor:` for internal cleanup without behavior changes
- `test:` for test-related updates
- `chore:` for maintenance tasks

Examples:

- `feat: add preview support for custom components`
- `fix: prevent crash when importing malformed project files`
- `docs: clarify local build requirements`

## قائمة التحقق قبل طلب الدمج · Pull request checklist

Before opening a pull request, make sure you:

1. Kept the scope focused.
2. Explained what changed and why.
3. Linked any relevant issue.
4. Added screenshots when the UI changed.
5. Confirmed the affected flow works locally.
6. Ran the commands under [Verify before you push](#التحقق-قبل-الإرسال--verify-before-you-push) and pasted the result.

## البلاغات والطلبات · Reporting bugs and requesting features

<div dir="rtl">

استخدم نماذج البلاغات العربية من صفحة **[Issues ← New issue](https://github.com/write2mustaf-cpu/Sketchware-IA/issues/new/choose)**:

</div>

Use the Arabic issue forms from the **[Issues ← New issue](https://github.com/write2mustaf-cpu/Sketchware-IA/issues/new/choose)** page:

| النموذج · Form | الاستخدام · When to use |
| --- | --- |
| `bug_report` | مشكلة قابلة لإعادة الإنتاج · A reproducible problem |
| `crash_report` | انهيار التطبيق مع السجل · The app crashed, with a log |
| `feature_request` | ميزة جديدة · New functionality |
| `design_suggestion` | تحسين واجهة أو تجربة · UI/UX improvement |
| `compatibility_issue` | جهاز أو إصدار أندرويد معيّن · A specific device or Android version |
| `support_request` | سؤال أو مساعدة في الاستخدام · Usage help |

- Use Discord or Telegram for general discussion and quick questions.
- Use [SECURITY.md](SECURITY.md) for private vulnerability reports — never a public issue.

## المفاتيح والتوقيع · Signing keys and secrets

Do not commit personal signing keys, tokens, or private credentials. If you need to test local signing, use your own local-only files and keep them out of version control.

<div dir="rtl">

لا ترفع keystore شخصياً أو توكنات أو أي بيانات اعتماد. للاختبار المحلي استخدم ملفاتك الخاصة خارج نطاق Git.

</div>

شكراً لمساعدتك في تحسين Sketchware IA. · Thank you for helping improve Sketchware IA.
