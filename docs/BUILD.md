# دليل البناء من المصدر · Build Guide

> هذا الدليل موجّه لمن يريد بناء Sketchware IA بنفسه. لا تحتاجه إذا كنت تستخدم ملف APK جاهزاً.
> This guide is for building Sketchware IA yourself; you do not need it to install a released APK.

---

## 1 · المتطلبات · Prerequisites

| الأداة · Tool | الإصدار المطلوب · Required |
| --- | --- |
| JDK | 17 (Temurin, OpenJDK) |
| Android SDK | Platform 37, Build-Tools 37.x |
| Gradle | 9.8 — يوفّره الـ wrapper · supplied by the wrapper |
| النظام · OS | Linux, macOS or Windows |
| الذاكرة · RAM | 8 GB أو أكثر · 8 GB or more |

<div dir="rtl">

اضبط مسار الـ SDK إمّا بمتغيّر البيئة <code>ANDROID_HOME</code> أو بملف <code>local.properties</code>:

</div>

```properties
# local.properties  (not committed)
sdk.dir=/path/to/Android/Sdk
```

---

## 2 · خطوات البناء · Build steps

```bash
git clone https://github.com/write2mustaf-cpu/Sketchware-IA.git
cd Sketchware-IA

./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease      # release build, signed with the configured keystore
./gradlew testDebugUnitTest    # 500+ JVM unit tests
./gradlew lintDebug            # Android Lint report
```

<div dir="rtl">

على ويندوز استخدم <code>gradlew.bat</code> بدل <code>./gradlew</code>.

</div>

### نسخة أصغر لكل معمارية · Per-ABI builds

```bash
./gradlew assembleRelease -PabiFilter=arm64-v8a
./gradlew assembleRelease -PabiFilter=arm64-v8a,armeabi-v7a
```

بدون <code>abiFilter</code> تُضمَّن كل المعماريات الموجودة في <code>jniLibs</code>، فيكون الملف أكبر لكنه يعمل على كل الأجهزة.

---

## 3 · متغيّرات البيئة · Environment variables

كلها اختيارية. بدونها يُبنى التطبيق بمفاتيح تطوير وخدمات Firebase وهمية.

| المتغيّر · Variable | الغرض · Purpose |
| --- | --- |
| `KEYSTORE_BASE64` | مفتاح التوقيع للإصدار، مُرمَّز بـ base64 · base64-encoded release keystore |
| `STORE_PASSWORD` | كلمة مرور مخزن المفاتيح · keystore store password |
| `KEY_ALIAS` | اسم المفتاح داخل المخزن · key alias |
| `KEY_PASSWORD` | كلمة مرور المفتاح · key password |
| `GOOGLE_SERVICES_JSON` | محتوى `google-services.json` الحقيقي · real Firebase config |
| `SKETCHUB_API_KEY` | مفتاح خدمة Sketchub عند الحاجة · Sketchub service key |

```bash
export KEYSTORE_BASE64="$(base64 -w0 sketchware-ia.keystore)"
export STORE_PASSWORD="…" KEY_ALIAS="sketchware-ia" KEY_PASSWORD="…"
./gradlew assembleRelease
```

> **لا تُرفع** أي مفتاح أو كلمة مرور إلى المستودع. · Never commit keys or passwords.

---

## 4 · التحقق التلقائي · Automated checks

| سير العمل · Workflow | ما يفعله · What it does |
| --- | --- |
| `build.yml` | يفحص بنية المشروع ثم يبني `assembleDebug` ويرفع APK كـ artifact |
| `tests.yml` | يشغّل اختبارات JVM ويرفع تقارير JUnit مع ملخّص في صفحة التشغيل |
| `android-lint.yml` | يشغّل `lintDebug` ويرفع التقرير ويفشل عند وجود أخطاء |
| `code-quality.yml` | بوابة جودة: صلاحية ملفات YAML، تطابق الحزم مع المسارات، سلامة روابط README |
| `downloads.yml` | يعيد توليد `docs/DOWNLOADS.md` وكتلة التنزيل في README من بيانات الإصدارات |
| `android.yml` | خط إصدار على `main`: يبني APK موقّعاً، ينشره، ويحدّث بيانات «حول التطبيق» |

<div dir="rtl">

جميع السير تعمل تلقائياً على كل دفعة إلى <code>main</code> وعلى كل Pull Request، ويمكن تشغيلها يدوياً من تبويب Actions.

</div>

---

## 5 · حل المشكلات · Troubleshooting

<details>
<summary><b>Could not resolve … status code 429</b></summary>
<br>
Maven Central يحدّ الطلبات على عناوين IP المشتركة في خدمات CI. أعد المحاولة بعد دقيقة، أو استخدم <code>scripts/run_gradle.sh</code> الذي يعيد المحاولة تلقائياً.
</details>

<details>
<summary><b>SDK location not found</b></summary>
<br>
اضبط <code>ANDROID_HOME</code> أو أنشئ <code>local.properties</code> يحتوي <code>sdk.dir</code>.
</details>

<details>
<summary><b>Out of memory during R8 / release build</b></summary>
<br>
ارفع ذاكرة Gradle: <code>GRADLE_OPTS="-Dorg.gradle.jvmargs=-Xmx5g"</code> ثم أعد البناء.
</details>

<details>
<summary><b>Google Services / Firebase errors</b></summary>
<br>
التطبيق يولّد ملف Firebase وهمياً عند غياب الإعداد الحقيقي. إن أردت خدمات Firebase فعلية، اضبط <code>GOOGLE_SERVICES_JSON</code>.
</details>

---

<p align="right"><a href="../README.md">← العودة إلى الصفحة الرئيسية · Back to README</a></p>
