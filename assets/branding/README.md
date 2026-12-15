# أصول الهوية البصرية · Branding assets

كل الملفات هنا تُستخدم فعلياً في واجهة المستودع. لا تُحذف ولا تُنقل دون تحديث الروابط في `README.md`.

| الملف · File | الاستخدام · Used for | المقاس · Size |
| --- | --- | --- |
| `banner.svg` / `banner.png` | أعلى صفحة README | 1280×420 |
| `logo.svg` / `logo.png` | الشعار (أيقونة المشروع) | 512×512 |
| `social-preview.svg` / `social-preview.png` | معاينة المشاركة على الشبكات | 1280×640 |

## الألوان · Palette

| اللون | Hex | الاستخدام |
| --- | --- | --- |
| بنفسجي · Violet | `#7C4DFF` | العنصر الأساسي في الشعار والبانر |
| أزرق سماوي · Cyan | `#22D3EE` | التدرّج والتفاصيل الثانوية |
| أزرق عميق · Indigo | `#1E1B4B` | خلفية البانر |
| وردي · Rose | `#E11D48` | التنبيهات (أزرار البلاغات) |

## صورة Social Preview — خطوة يدوية واحدة

GitHub لا يوفّر أي API لرفع صورة المعاينة. الرفع يدوي:

1. افتح `Settings` في المستودع.
2. قسم `Social preview` → `Edit`.
3. ارفع `assets/branding/social-preview.png` (1280×640، أقل من 1 MiB).

بدون هذه الخطوة تظهر صورة المالك الافتراضية عند مشاركة رابط المستودع على تيليجرام أو تويتر أو واتساب.

## إعادة توليد الصور النقطية · Regenerating the PNGs

ملفات PNG مشتقة من SVG. بعد تعديل أي SVG أعد التصدير بنفس الأبعاد:

```bash
chromium --headless --screenshot=banner.png --window-size=1280,420 --hide-scrollbars banner.svg
```
