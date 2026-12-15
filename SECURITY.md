# سياسة الأمان · Security Policy

## الإبلاغ عن ثغرة · Reporting a vulnerability

<div dir="rtl">

لا تفتح بلاغاً عاماً (Issue) لأي ثغرة أمنية. أرسل التفاصيل إلى:

**البريد:** [sketchwarepromod@gmail.com](mailto:sketchwarepromod@gmail.com)

يتضمّن البلاغ الجيد:

- وصف الثغرة والأثر المحتمل.
- خطوات إعادة الإنتاج أو دليل إثبات (PoC).
- إصدار التطبيق ورقم البناء.
- إصدار أندرويد والجهاز.

سنؤكد استلام البلاغ، ونعمل على التحقق والإصلاح، وسنذكر مساهمتك في الإصلاح إن رغبت.

</div>

Do **not** open a public issue for a security problem. Email
[sketchwarepromod@gmail.com](mailto:sketchwarepromod@gmail.com) with the impact,
reproduction steps or a proof of concept, the app version and build, and your
Android version and device. We will confirm receipt, verify the report and ship a
fix; credit is offered on request.

## النطاق · Scope

| داخل النطاق · In scope | خارج النطاق · Out of scope |
| --- | --- |
| كود التطبيق في هذا المستودع · Application code in this repository | أجهزة أو خدمات خارجية · Third-party devices or services |
| سير عمل GitHub Actions · Workflows in `.github/` | مشكلات إعداد الجهاز المحلي · Local environment misconfiguration |
| التعامل مع مفاتيح الـ API وتخزينها · API key handling and storage | ميزات تعتمد على مزوّد خارجي وتعمل كما صُمّمت · By-design third-party behaviour |

## ممارسات المستخدمين · User practices

<div dir="rtl">

- لا تشارك مفتاح API الخاص بك في بلاغ أو لقطة شاشة.
- نزّل الملفات من صفحة الإصدارات الرسمية فقط، وتحقق من بصمة SHA-256.
- لا تثبّت نسخاً معدّلة من مصادر غير موثوقة.

</div>

- Never paste an API key into an issue, screenshot or log.
- Download builds only from the official releases page and verify the SHA-256 digest.
- Do not install modified builds from untrusted sources.

---

<p align="right"><a href="README.md">← العودة إلى الصفحة الرئيسية · Back to README</a></p>
