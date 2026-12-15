<!--
شكراً لمساهمتك · Thanks for contributing.
املأ الأقسام التالية باختصار. · Fill in the sections below, briefly.
-->

## ماذا تغيّر · What changed

<!-- وصف موجز للتغيير ولماذا. · A short description of the change and why. -->

## نوع التغيير · Type of change

- [ ] إصلاح خطأ · Bug fix
- [ ] ميزة جديدة · New feature
- [ ] تحسين واجهة أو تجربة · UI/UX improvement
- [ ] توثيق · Documentation
- [ ] إعادة هيكلة أو صيانة · Refactor or maintenance
- [ ] تغيير في البناء أو الفحوصات · Build or CI change

## التحقق · Verification

<div dir="rtl">

شغّل الأوامر التالية محلياً وألصق النتيجة (انظر [دليل المساهمة](../CONTRIBUTING.md)):

</div>

Run these locally and paste the result (see [CONTRIBUTING.md](../CONTRIBUTING.md)):

```bash
./scripts/run_gradle.sh testDebugUnitTest
./scripts/run_gradle.sh lintDebug
./scripts/run_gradle.sh assembleDebug
python3 scripts/repo_quality.py
```

- [ ] JVM unit tests pass
- [ ] `lintDebug` has **0 errors**
- [ ] `assembleDebug` produces an APK
- [ ] `repo_quality.py` reports 0 problems
- [ ] The APK still reports `pro.sketchware` as its package (`scripts/verify_apk.py`)

## المراجعة · Review checklist

- [ ] النطاق مركّز ولا يحتوي تغييرات غير مرتبطة · Scope is focused, no unrelated changes
- [ ] لا موارد محذوفة بحجة أنها غير مستخدمة · No resources deleted as "unused"
- [ ] لا فحص مُعطّل أو تحذير مُخفى · No check disabled or warning silenced
- [ ] لقطات شاشة للتغييرات البصرية · Screenshots for visual changes
- [ ] رقم البلاغ المرتبط · Linked issue number (if any)

## ملاحظات للمراجع · Notes for the reviewer

<!-- ما لم تستطع اختباره، أو نقاط تحتاج انتباهاً خاصاً. · Anything you could not test, or needs attention. -->
