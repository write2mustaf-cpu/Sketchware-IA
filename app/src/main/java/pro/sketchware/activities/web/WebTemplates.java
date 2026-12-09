package pro.sketchware.activities.web;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import pro.sketchware.utility.FileUtil;

/** Ready-made starter projects offered when a web code app is created. */
public final class WebTemplates {

    public static final class Template {
        public final String id;
        public final String nameEn;
        public final String nameAr;
        public final String descriptionEn;
        public final String descriptionAr;
        public final String accent;
        public final Map<String, String> files = new LinkedHashMap<>();

        Template(String id, String nameEn, String nameAr, String descriptionEn, String descriptionAr,
                 String accent) {
            this.id = id;
            this.nameEn = nameEn;
            this.nameAr = nameAr;
            this.descriptionEn = descriptionEn;
            this.descriptionAr = descriptionAr;
            this.accent = accent;
        }

        Template file(String path, String content) {
            files.put(path, content);
            return this;
        }
    }

    private WebTemplates() {
    }

    public static List<Template> all() {
        List<Template> templates = new ArrayList<>();
        templates.add(blank());
        templates.add(landing());
        templates.add(store());
        templates.add(blog());
        templates.add(portfolio());
        templates.add(quiz());
        templates.add(game());
        templates.add(dashboard());
        templates.add(docs());
        templates.add(chat());
        return templates;
    }

    public static Template byId(String id) {
        for (Template template : all()) {
            if (template.id.equals(id)) {
                return template;
            }
        }
        return blank();
    }

    public static void writeTo(String scId, Template template) {
        File root = new File(WebProjectConfig.wwwDir(scId));
        FileUtil.makeDir(root.getAbsolutePath());
        for (Map.Entry<String, String> entry : template.files.entrySet()) {
            File target = new File(root, entry.getKey());
            File parent = target.getParentFile();
            if (parent != null) {
                FileUtil.makeDir(parent.getAbsolutePath());
            }
            FileUtil.writeFile(target.getAbsolutePath(), entry.getValue());
        }
    }

    private static final String BASE_CSS = """
            :root {
              --primary: #1F6FEB;
              --primary-dark: #0B4FBF;
              --bg: #F8FAFC;
              --surface: #FFFFFF;
              --text: #0F172A;
              --muted: #64748B;
              --border: #E2E8F0;
              --radius: 16px;
            }
            * { box-sizing: border-box; -webkit-tap-highlight-color: transparent; }
            html, body { margin: 0; padding: 0; }
            body {
              font-family: system-ui, -apple-system, "Segoe UI", Roboto, sans-serif;
              background: var(--bg);
              color: var(--text);
              line-height: 1.6;
              padding-bottom: env(safe-area-inset-bottom);
            }
            a { color: var(--primary); text-decoration: none; }
            .wrap { max-width: 960px; margin: 0 auto; padding: 16px; }
            .card {
              background: var(--surface);
              border: 1px solid var(--border);
              border-radius: var(--radius);
              padding: 16px;
            }
            .btn {
              display: inline-flex; align-items: center; justify-content: center;
              gap: 8px; padding: 12px 18px; border-radius: 12px; border: 0;
              background: var(--primary); color: #fff; font-size: 15px; font-weight: 600;
              cursor: pointer;
            }
            .btn:active { transform: scale(0.98); }
            .btn.ghost { background: transparent; color: var(--primary); border: 1px solid var(--border); }
            .row { display: flex; gap: 12px; align-items: center; }
            .grid { display: grid; gap: 12px; grid-template-columns: repeat(auto-fill, minmax(160px, 1fr)); }
            .muted { color: var(--muted); font-size: 14px; }
            h1 { font-size: 26px; margin: 8px 0 4px; letter-spacing: -0.02em; }
            h2 { font-size: 19px; margin: 20px 0 8px; }
            img { max-width: 100%; display: block; }
            """;

    private static Template blank() {
        return new Template("blank", "Blank app", "تطبيق فارغ",
                "Empty HTML, CSS and JavaScript files", "ملفات HTML وCSS وJavaScript فارغة", "#1F6FEB")
                .file("index.html", """
                        <!DOCTYPE html>
                        <html lang="ar" dir="rtl">
                        <head>
                          <meta charset="utf-8">
                          <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
                          <title>تطبيقي</title>
                          <link rel="stylesheet" href="style.css">
                        </head>
                        <body>
                          <div class="wrap">
                            <h1>مرحباً 👋</h1>
                            <p class="muted">ابدأ بتحرير index.html لبناء تطبيقك.</p>
                          </div>
                          <script src="app.js"></script>
                        </body>
                        </html>
                        """)
                .file("style.css", BASE_CSS)
                .file("app.js", "console.log('app ready');\n");
    }

    private static Template landing() {
        return new Template("landing", "Landing page", "صفحة هبوط",
                "Hero, features, pricing and contact sections", "واجهة تعريفية ومزايا وأسعار وتواصل",
                "#0EA5E9")
                .file("index.html", """
                        <!DOCTYPE html>
                        <html lang="ar" dir="rtl">
                        <head>
                          <meta charset="utf-8">
                          <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
                          <title>منتجي — حلول رقمية</title>
                          <link rel="stylesheet" href="style.css">
                        </head>
                        <body>
                          <header class="hero">
                            <div class="wrap">
                              <span class="pill">جديد · إصدار 2.0</span>
                              <h1>أنجز عملك أسرع مع منتجي</h1>
                              <p class="muted">منصة متكاملة لإدارة المشاريع والفريق من هاتفك.</p>
                              <div class="row">
                                <button class="btn" data-scroll="#pricing">ابدأ الآن</button>
                                <a class="btn ghost" href="#features">تعرف أكثر</a>
                              </div>
                              <div class="stats">
                                <div><strong>+12K</strong><span class="muted">مستخدم</span></div>
                                <div><strong>4.9</strong><span class="muted">تقييم</span></div>
                                <div><strong>24/7</strong><span class="muted">دعم</span></div>
                              </div>
                            </div>
                          </header>

                          <main class="wrap">
                            <h2 id="features">المزايا</h2>
                            <div class="grid">
                              <div class="card feature"><span>⚡</span><h3>سريع</h3><p class="muted">واجهة خفيفة تعمل دون انتظار.</p></div>
                              <div class="card feature"><span>🔒</span><h3>آمن</h3><p class="muted">تشفير كامل لبياناتك.</p></div>
                              <div class="card feature"><span>📱</span><h3>يعمل دون اتصال</h3><p class="muted">بياناتك متاحة دائماً.</p></div>
                            </div>

                            <h2 id="pricing">الأسعار</h2>
                            <div class="grid">
                              <div class="card plan"><h3>مجاني</h3><div class="price">0<span>ر.س</span></div><p class="muted">3 مشاريع</p><button class="btn ghost">اختر</button></div>
                              <div class="card plan best"><h3>احترافي</h3><div class="price">49<span>ر.س</span></div><p class="muted">مشاريع غير محدودة</p><button class="btn">اختر</button></div>
                            </div>

                            <h2>تواصل معنا</h2>
                            <form class="card" id="contact">
                              <input type="text" name="name" placeholder="الاسم" required>
                              <input type="email" name="email" placeholder="البريد الإلكتروني" required>
                              <textarea name="message" rows="4" placeholder="رسالتك"></textarea>
                              <button class="btn" type="submit">إرسال</button>
                            </form>
                          </main>

                          <footer class="wrap muted">© 2026 منتجي — جميع الحقوق محفوظة</footer>
                          <script src="app.js"></script>
                        </body>
                        </html>
                        """)
                .file("style.css", BASE_CSS + """
                        .hero { background: linear-gradient(160deg, #0EA5E9 0%, #1F6FEB 60%, #0B4FBF 100%); color: #fff; padding: 48px 0 32px; }
                        .hero .muted { color: #DBEAFE; }
                        .pill { display: inline-block; padding: 4px 10px; border-radius: 999px; background: rgba(255,255,255,.18); font-size: 12px; }
                        .hero h1 { font-size: 30px; line-height: 1.25; }
                        .hero .btn { background: #fff; color: #0B4FBF; }
                        .hero .btn.ghost { background: rgba(255,255,255,.12); color: #fff; border-color: rgba(255,255,255,.35); }
                        .stats { display: flex; gap: 24px; margin-top: 24px; }
                        .stats div { display: flex; flex-direction: column; }
                        .stats strong { font-size: 20px; }
                        .feature span { font-size: 22px; }
                        .feature h3 { margin: 8px 0 2px; font-size: 16px; }
                        .plan { display: flex; flex-direction: column; gap: 6px; }
                        .plan.best { border: 2px solid var(--primary); }
                        .price { font-size: 30px; font-weight: 700; }
                        .price span { font-size: 13px; color: var(--muted); margin-inline-start: 4px; }
                        form.card { display: grid; gap: 10px; }
                        input, textarea { width: 100%; padding: 12px; border-radius: 12px; border: 1px solid var(--border); font: inherit; background: #fff; }
                        """)
                .file("app.js", """
                        document.querySelectorAll('[data-scroll]').forEach(el => {
                          el.addEventListener('click', () => {
                            document.querySelector(el.dataset.scroll)?.scrollIntoView({ behavior: 'smooth' });
                          });
                        });
                        document.getElementById('contact')?.addEventListener('submit', e => {
                          e.preventDefault();
                          alert('تم إرسال رسالتك، شكراً لك!');
                          e.target.reset();
                        });
                        """);
    }

    private static Template store() {
        return new Template("store", "Online store", "متجر إلكتروني",
                "Products, cart and local checkout", "منتجات وسلة شراء وإتمام محلي", "#16A34A")
                .file("index.html", """
                        <!DOCTYPE html>
                        <html lang="ar" dir="rtl">
                        <head>
                          <meta charset="utf-8">
                          <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
                          <title>متجري</title>
                          <link rel="stylesheet" href="style.css">
                        </head>
                        <body>
                          <header class="bar">
                            <div class="wrap row">
                              <strong>متجري</strong>
                              <span style="flex:1"></span>
                              <button class="btn" id="cart-btn">السلة (<span id="cart-count">0</span>)</button>
                            </div>
                          </header>
                          <main class="wrap">
                            <h1>المنتجات</h1>
                            <div class="grid" id="products"></div>
                          </main>
                          <div class="sheet" id="cart-sheet" hidden>
                            <div class="sheet-body card">
                              <div class="row"><h2 style="flex:1">سلة الشراء</h2><button class="btn ghost" id="close-cart">إغلاق</button></div>
                              <div id="cart-items"></div>
                              <div class="row total"><span>الإجمالي</span><strong id="cart-total">0 ر.س</strong></div>
                              <button class="btn" id="checkout">إتمام الطلب</button>
                            </div>
                          </div>
                          <script src="app.js"></script>
                        </body>
                        </html>
                        """)
                .file("style.css", BASE_CSS + """
                        .bar { position: sticky; top: 0; z-index: 5; background: var(--surface); border-bottom: 1px solid var(--border); }
                        .bar .wrap { padding-block: 10px; }
                        .product { display: flex; flex-direction: column; gap: 6px; }
                        .product .thumb { height: 96px; border-radius: 12px; display: grid; place-items: center; font-size: 34px; background: #F1F5F9; }
                        .product button { width: 100%; }
                        .sheet { position: fixed; inset: 0; background: rgba(15,23,42,.45); display: grid; align-items: end; z-index: 20; }
                        .sheet-body { border-radius: 20px 20px 0 0; max-height: 80vh; overflow: auto; }
                        .cart-line { display: flex; gap: 8px; align-items: center; padding: 8px 0; border-bottom: 1px dashed var(--border); }
                        .cart-line span { flex: 1; }
                        .total { justify-content: space-between; padding: 12px 0; font-size: 16px; }
                        """)
                .file("app.js", """
                        const PRODUCTS = [
                          { id: 1, name: 'سماعات لاسلكية', price: 199, emoji: '🎧' },
                          { id: 2, name: 'ساعة ذكية', price: 349, emoji: '⌚' },
                          { id: 3, name: 'حقيبة ظهر', price: 129, emoji: '🎒' },
                          { id: 4, name: 'مكبر صوت', price: 249, emoji: '🔊' },
                          { id: 5, name: 'شاحن سريع', price: 79, emoji: '🔌' },
                          { id: 6, name: 'لوحة مفاتيح', price: 159, emoji: '⌨️' },
                        ];
                        const state = { cart: JSON.parse(localStorage.getItem('cart') || '{}') };

                        function renderProducts() {
                          document.getElementById('products').innerHTML = PRODUCTS.map(p => `
                            <div class="card product">
                              <div class="thumb">${p.emoji}</div>
                              <strong>${p.name}</strong>
                              <span class="muted">${p.price} ر.س</span>
                              <button class="btn" data-add="${p.id}">أضف للسلة</button>
                            </div>`).join('');
                        }

                        function renderCart() {
                          const items = Object.entries(state.cart);
                          const total = items.reduce((sum, [id, qty]) => {
                            const p = PRODUCTS.find(x => x.id === Number(id));
                            return sum + (p ? p.price * qty : 0);
                          }, 0);
                          document.getElementById('cart-count').textContent = items.reduce((s, [, q]) => s + q, 0);
                          document.getElementById('cart-total').textContent = total + ' ر.س';
                          document.getElementById('cart-items').innerHTML = items.length ? items.map(([id, qty]) => {
                            const p = PRODUCTS.find(x => x.id === Number(id));
                            return `<div class="cart-line"><span>${p.name} × ${qty}</span>
                              <button class="btn ghost" data-dec="${id}">−</button>
                              <button class="btn ghost" data-inc="${id}">+</button></div>`;
                          }).join('') : '<p class="muted">السلة فارغة</p>';
                          localStorage.setItem('cart', JSON.stringify(state.cart));
                        }

                        document.addEventListener('click', e => {
                          const add = e.target.closest('[data-add]');
                          const inc = e.target.closest('[data-inc]');
                          const dec = e.target.closest('[data-dec]');
                          if (add) { const id = add.dataset.add; state.cart[id] = (state.cart[id] || 0) + 1; renderCart(); }
                          if (inc) { const id = inc.dataset.inc; state.cart[id]++; renderCart(); }
                          if (dec) { const id = dec.dataset.dec; state.cart[id]--; if (state.cart[id] <= 0) delete state.cart[id]; renderCart(); }
                        });

                        document.getElementById('cart-btn').onclick = () => document.getElementById('cart-sheet').hidden = false;
                        document.getElementById('close-cart').onclick = () => document.getElementById('cart-sheet').hidden = true;
                        document.getElementById('checkout').onclick = () => {
                          alert('تم استلام طلبك! سنتواصل معك للتأكيد.');
                          state.cart = {}; renderCart(); document.getElementById('cart-sheet').hidden = true;
                        };

                        renderProducts(); renderCart();
                        """);
    }

    private static Template blog() {
        return new Template("blog", "Blog", "مدونة",
                "Article list with in-app reader", "قائمة مقالات مع قارئ داخلي", "#7C3AED")
                .file("index.html", """
                        <!DOCTYPE html>
                        <html lang="ar" dir="rtl">
                        <head>
                          <meta charset="utf-8">
                          <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
                          <title>مدونتي</title>
                          <link rel="stylesheet" href="style.css">
                        </head>
                        <body>
                          <header class="wrap"><h1>مدونتي</h1><p class="muted">أفكار قصيرة عن التقنية والتصميم.</p></header>
                          <main class="wrap" id="list"></main>
                          <article class="wrap" id="reader" hidden></article>
                          <script src="app.js"></script>
                        </body>
                        </html>
                        """)
                .file("style.css", BASE_CSS + """
                        .post { display: grid; gap: 4px; margin-bottom: 10px; cursor: pointer; }
                        .post h2 { margin: 0; font-size: 17px; }
                        .tag { font-size: 11px; color: var(--primary); background: #EFF6FF; padding: 2px 8px; border-radius: 999px; align-self: start; }
                        #reader { padding-bottom: 40px; }
                        #reader h1 { margin-bottom: 4px; }
                        #reader p { color: #334155; }
                        """)
                .file("app.js", """
                        const POSTS = [
                          { id: 1, tag: 'تصميم', title: 'كيف تبني واجهة يستخدمها الناس بسهولة', body: 'ابدأ بمشكلة حقيقية، ثم قلّل عدد الخطوات حتى الإنجاز. الوضوح أهم من الزخرفة.' },
                          { id: 2, tag: 'أداء', title: 'خمس طرق لتسريع تطبيقك', body: 'قلّل الصور، استخدم التخزين المؤقت، وأجّل تحميل السكربتات غير الضرورية.' },
                          { id: 3, tag: 'منتج', title: 'من فكرة إلى إصدار في أسبوع', body: 'حدّد أصغر نسخة قابلة للاستخدام، أطلقها، ثم طوّر بناءً على ملاحظات المستخدمين.' },
                        ];
                        const list = document.getElementById('list');
                        const reader = document.getElementById('reader');

                        function renderList() {
                          list.innerHTML = POSTS.map(p => `
                            <div class="card post" data-open="${p.id}">
                              <span class="tag">${p.tag}</span>
                              <h2>${p.title}</h2>
                              <span class="muted">اقرأ المقال →</span>
                            </div>`).join('');
                          list.hidden = false; reader.hidden = true;
                        }

                        list.addEventListener('click', e => {
                          const card = e.target.closest('[data-open]');
                          if (!card) return;
                          const post = POSTS.find(p => p.id === Number(card.dataset.open));
                          reader.innerHTML = `<button class="btn ghost" id="back">→ رجوع</button>
                            <span class="tag">${post.tag}</span><h1>${post.title}</h1><p>${post.body}</p>`;
                          list.hidden = true; reader.hidden = false;
                          document.getElementById('back').onclick = renderList;
                        });

                        renderList();
                        """);
    }

    private static Template portfolio() {
        return new Template("portfolio", "Portfolio", "معرض أعمال",
                "Profile, skills and project gallery", "نبذة ومهارات ومعرض مشاريع", "#DB2777")
                .file("index.html", """
                        <!DOCTYPE html>
                        <html lang="ar" dir="rtl">
                        <head>
                          <meta charset="utf-8">
                          <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
                          <title>معرض أعمالي</title>
                          <link rel="stylesheet" href="style.css">
                        </head>
                        <body>
                          <header class="wrap profile">
                            <div class="avatar">م</div>
                            <div><h1>محمد العلي</h1><p class="muted">مصمم واجهات ومطور تطبيقات</p></div>
                          </header>
                          <main class="wrap">
                            <h2>المهارات</h2>
                            <div class="row" style="flex-wrap: wrap">
                              <span class="chip">HTML</span><span class="chip">CSS</span><span class="chip">JavaScript</span>
                              <span class="chip">UI/UX</span><span class="chip">Android</span>
                            </div>
                            <h2>المشاريع</h2>
                            <div class="grid" id="gallery"></div>
                          </main>
                          <script src="app.js"></script>
                        </body>
                        </html>
                        """)
                .file("style.css", BASE_CSS + """
                        .profile { display: flex; gap: 14px; align-items: center; padding-top: 28px; }
                        .avatar { width: 64px; height: 64px; border-radius: 50%; background: linear-gradient(135deg,#DB2777,#7C3AED); color:#fff; display:grid; place-items:center; font-size:24px; font-weight:700; }
                        .chip { padding: 6px 12px; border-radius: 999px; background: #FCE7F3; color: #9D174D; font-size: 13px; }
                        .work { height: 120px; border-radius: 14px; display:grid; place-items:center; font-size: 34px; background: #FDF2F8; }
                        """)
                .file("app.js", """
                        const WORKS = [
                          { title: 'تطبيق توصيل', emoji: '🚕' },
                          { title: 'متجر أزياء', emoji: '🛍️' },
                          { title: 'لوحة تحكم', emoji: '📊' },
                          { title: 'تطبيق لياقة', emoji: '🏋️' },
                        ];
                        document.getElementById('gallery').innerHTML = WORKS.map(w => `
                          <div class="card">
                            <div class="work">${w.emoji}</div>
                            <strong>${w.title}</strong>
                          </div>`).join('');
                        """);
    }

    private static Template quiz() {
        return new Template("quiz", "Quiz app", "تطبيق اختبار",
                "Scored multiple-choice quiz", "اختبار متعدد الخيارات مع نتيجة", "#EA580C")
                .file("index.html", """
                        <!DOCTYPE html>
                        <html lang="ar" dir="rtl">
                        <head>
                          <meta charset="utf-8">
                          <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
                          <title>اختبار سريع</title>
                          <link rel="stylesheet" href="style.css">
                        </head>
                        <body>
                          <main class="wrap">
                            <div class="card" id="quiz"></div>
                          </main>
                          <script src="app.js"></script>
                        </body>
                        </html>
                        """)
                .file("style.css", BASE_CSS + """
                        .option { display: block; width: 100%; text-align: start; padding: 14px; margin-top: 10px; border-radius: 12px; border: 1px solid var(--border); background: #fff; font: inherit; }
                        .option.correct { border-color: #16A34A; background: #F0FDF4; }
                        .option.wrong { border-color: #DC2626; background: #FEF2F2; }
                        .progress { height: 6px; background: #E2E8F0; border-radius: 999px; overflow: hidden; margin-bottom: 14px; }
                        .progress > div { height: 100%; background: var(--primary); transition: width .25s; }
                        """)
                .file("app.js", """
                        const QUESTIONS = [
                          { q: 'ما هو العنصر المسؤول عن الروابط في HTML؟', a: ['<a>', '<p>', '<div>'], correct: 0 },
                          { q: 'أي خاصية CSS تغيّر لون النص؟', a: ['background', 'color', 'border'], correct: 1 },
                          { q: 'ما ناتج 2 + "2" في JavaScript؟', a: ['4', '"22"', 'NaN'], correct: 1 },
                          { q: 'أي دالة تحفظ البيانات في المتصفح؟', a: ['localStorage.setItem', 'document.write', 'alert'], correct: 0 },
                        ];
                        let index = 0, score = 0;

                        function render() {
                          const box = document.getElementById('quiz');
                          if (index >= QUESTIONS.length) {
                            box.innerHTML = `<h1>نتيجتك: ${score} / ${QUESTIONS.length}</h1>
                              <p class="muted">${score === QUESTIONS.length ? 'ممتاز! 🎉' : 'استمر في التعلم 💪'}</p>
                              <button class="btn" id="again">إعادة المحاولة</button>`;
                            document.getElementById('again').onclick = () => { index = 0; score = 0; render(); };
                            return;
                          }
                          const q = QUESTIONS[index];
                          box.innerHTML = `
                            <div class="progress"><div style="width:${(index / QUESTIONS.length) * 100}%"></div></div>
                            <p class="muted">سؤال ${index + 1} من ${QUESTIONS.length}</p>
                            <h2>${q.q}</h2>
                            ${q.a.map((opt, i) => `<button class="option" data-i="${i}">${opt}</button>`).join('')}`;
                          box.querySelectorAll('.option').forEach(btn => {
                            btn.onclick = () => {
                              const i = Number(btn.dataset.i);
                              const correct = i === q.correct;
                              btn.classList.add(correct ? 'correct' : 'wrong');
                              if (correct) score++;
                              setTimeout(() => { index++; render(); }, 600);
                            };
                          });
                        }
                        render();
                        """);
    }

    private static Template game() {
        return new Template("game", "Canvas game", "لعبة كانفس",
                "Touch controlled arcade game", "لعبة أركيد باللمس", "#0891B2")
                .file("index.html", """
                        <!DOCTYPE html>
                        <html lang="ar" dir="rtl">
                        <head>
                          <meta charset="utf-8">
                          <meta name="viewport" content="width=device-width, initial-scale=1, user-scalable=no">
                          <title>جامع النجوم</title>
                          <link rel="stylesheet" href="style.css">
                        </head>
                        <body>
                          <div class="hud"><span>النقاط: <b id="score">0</b></span><span>الأفضل: <b id="best">0</b></span></div>
                          <canvas id="game"></canvas>
                          <p class="hint">حرّك إصبعك لجمع النجوم وتجنّب المربعات الحمراء</p>
                          <script src="app.js"></script>
                        </body>
                        </html>
                        """)
                .file("style.css", BASE_CSS + """
                        body { margin: 0; background: #0F172A; color: #E2E8F0; overflow: hidden; }
                        .hud { display: flex; justify-content: space-between; padding: 12px 16px; font-size: 14px; }
                        canvas { display: block; width: 100vw; height: calc(100vh - 110px); touch-action: none; }
                        .hint { text-align: center; font-size: 12px; color: #94A3B8; margin: 8px 16px; }
                        """)
                .file("app.js", """
                        const canvas = document.getElementById('game');
                        const ctx = canvas.getContext('2d');
                        let W = 0, H = 0, dpr = window.devicePixelRatio || 1;

                        function resize() {
                          W = canvas.clientWidth; H = canvas.clientHeight;
                          canvas.width = W * dpr; canvas.height = H * dpr;
                          ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
                        }
                        window.addEventListener('resize', resize);

                        const player = { x: 0, y: 0, r: 16 };
                        let stars = [], enemies = [], score = 0, best = Number(localStorage.getItem('best') || 0);
                        let last = 0, spawnTimer = 0;

                        function reset() {
                          resize();
                          player.x = W / 2; player.y = H / 2;
                          stars = []; enemies = []; score = 0;
                          document.getElementById('best').textContent = best;
                        }

                        canvas.addEventListener('pointermove', e => {
                          const rect = canvas.getBoundingClientRect();
                          player.x = e.clientX - rect.left;
                          player.y = e.clientY - rect.top;
                        });

                        function spawn() {
                          const x = Math.random() * (W - 40) + 20;
                          if (Math.random() < 0.75) stars.push({ x, y: -20, r: 9, vy: 1.6 + Math.random() * 1.2 });
                          else enemies.push({ x, y: -20, s: 22, vy: 2.2 + Math.random() * 1.4 });
                        }

                        function update(dt) {
                          spawnTimer += dt;
                          if (spawnTimer > 620) { spawn(); spawnTimer = 0; }
                          stars.forEach(s => s.y += s.vy);
                          enemies.forEach(e => e.y += e.vy);
                          stars = stars.filter(s => {
                            if (Math.hypot(s.x - player.x, s.y - player.y) < player.r + s.r) {
                              score += 10; document.getElementById('score').textContent = score; return false;
                            }
                            return s.y < H + 30;
                          });
                          enemies = enemies.filter(e => {
                            if (Math.abs(e.x - player.x) < player.r + e.s / 2 && Math.abs(e.y - player.y) < player.r + e.s / 2) {
                              if (score > best) { best = score; localStorage.setItem('best', best); }
                              reset(); return false;
                            }
                            return e.y < H + 30;
                          });
                        }

                        function draw() {
                          ctx.clearRect(0, 0, W, H);
                          ctx.fillStyle = '#FBBF24';
                          stars.forEach(s => { ctx.beginPath(); ctx.arc(s.x, s.y, s.r, 0, Math.PI * 2); ctx.fill(); });
                          ctx.fillStyle = '#EF4444';
                          enemies.forEach(e => ctx.fillRect(e.x - e.s / 2, e.y - e.s / 2, e.s, e.s));
                          ctx.fillStyle = '#38BDF8';
                          ctx.beginPath(); ctx.arc(player.x, player.y, player.r, 0, Math.PI * 2); ctx.fill();
                        }

                        function loop(t) {
                          const dt = Math.min(32, t - last || 16); last = t;
                          update(dt); draw();
                          requestAnimationFrame(loop);
                        }

                        reset();
                        requestAnimationFrame(loop);
                        """);
    }

    private static Template dashboard() {
        return new Template("dashboard", "Dashboard", "لوحة تحكم",
                "Metrics, chart and task list", "مؤشرات ورسم بياني وقائمة مهام", "#4F46E5")
                .file("index.html", """
                        <!DOCTYPE html>
                        <html lang="ar" dir="rtl">
                        <head>
                          <meta charset="utf-8">
                          <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
                          <title>لوحة التحكم</title>
                          <link rel="stylesheet" href="style.css">
                        </head>
                        <body>
                          <main class="wrap">
                            <h1>لوحة التحكم</h1>
                            <div class="grid">
                              <div class="card metric"><span class="muted">الزوار</span><strong>8,420</strong><small class="up">+12%</small></div>
                              <div class="card metric"><span class="muted">الطلبات</span><strong>316</strong><small class="up">+4%</small></div>
                              <div class="card metric"><span class="muted">الإيراد</span><strong>24.8K</strong><small class="down">-2%</small></div>
                            </div>
                            <h2>المبيعات</h2>
                            <div class="card chart" id="chart"></div>
                            <h2>المهام</h2>
                            <div class="card" id="tasks"></div>
                          </main>
                          <script src="app.js"></script>
                        </body>
                        </html>
                        """)
                .file("style.css", BASE_CSS + """
                        .metric { display: flex; flex-direction: column; gap: 2px; }
                        .metric strong { font-size: 22px; }
                        .up { color: #16A34A; } .down { color: #DC2626; }
                        .chart { display: flex; align-items: flex-end; gap: 8px; height: 150px; }
                        .bar { flex: 1; background: linear-gradient(180deg,#6366F1,#4F46E5); border-radius: 8px 8px 4px 4px; position: relative; }
                        .bar span { position: absolute; bottom: -20px; left: 0; right: 0; text-align: center; font-size: 10px; color: var(--muted); }
                        .task { display: flex; gap: 10px; align-items: center; padding: 10px 0; border-bottom: 1px solid var(--border); }
                        .task input { width: 18px; height: 18px; }
                        .task.done label { text-decoration: line-through; color: var(--muted); }
                        """)
                .file("app.js", """
                        const DATA = [
                          { day: 'س', value: 40 }, { day: 'ح', value: 62 }, { day: 'ن', value: 55 },
                          { day: 'ث', value: 80 }, { day: 'ر', value: 70 }, { day: 'خ', value: 95 }, { day: 'ج', value: 88 },
                        ];
                        const max = Math.max(...DATA.map(d => d.value));
                        document.getElementById('chart').innerHTML = DATA.map(d => `
                          <div class="bar" style="height:${(d.value / max) * 100}%"><span>${d.day}</span></div>`).join('');

                        const TASKS = ['مراجعة الطلبات', 'تحديث المخزون', 'الرد على العملاء', 'تقرير الأسبوع'];
                        const tasks = document.getElementById('tasks');
                        tasks.innerHTML = TASKS.map((t, i) => `
                          <div class="task"><input type="checkbox" id="t${i}"><label for="t${i}">${t}</label></div>`).join('');
                        tasks.addEventListener('change', e => {
                          if (e.target.type === 'checkbox') e.target.closest('.task').classList.toggle('done', e.target.checked);
                        });
                        """);
    }

    private static Template docs() {
        return new Template("docs", "Documentation", "دليل استخدام",
                "Sidebar navigation with search", "قائمة جانبية مع بحث", "#0D9488")
                .file("index.html", """
                        <!DOCTYPE html>
                        <html lang="ar" dir="rtl">
                        <head>
                          <meta charset="utf-8">
                          <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
                          <title>الدليل</title>
                          <link rel="stylesheet" href="style.css">
                        </head>
                        <body>
                          <div class="layout">
                            <nav id="nav"></nav>
                            <main class="wrap" id="content"></main>
                          </div>
                          <script src="app.js"></script>
                        </body>
                        </html>
                        """)
                .file("style.css", BASE_CSS + """
                        .layout { display: grid; grid-template-columns: 132px 1fr; min-height: 100vh; }
                        nav { border-inline-end: 1px solid var(--border); background: var(--surface); padding: 12px 8px; position: sticky; top: 0; height: 100vh; overflow: auto; }
                        nav a { display: block; padding: 9px 10px; border-radius: 10px; font-size: 13px; color: var(--text); }
                        nav a.active { background: #EFF6FF; color: var(--primary); font-weight: 600; }
                        .wrap { padding: 16px; }
                        code { background: #F1F5F9; padding: 2px 6px; border-radius: 6px; font-size: 13px; }
                        pre { background: #0F172A; color: #E2E8F0; padding: 12px; border-radius: 12px; overflow: auto; }
                        """)
                .file("app.js", """
                        const SECTIONS = [
                          { id: 'intro', title: 'المقدمة', body: 'هذا دليل مختصر لاستخدام التطبيق خطوة بخطوة.' },
                          { id: 'setup', title: 'الإعداد', body: 'افتح الإعدادات ثم اختر الحساب واللغة المناسبة.' },
                          { id: 'usage', title: 'الاستخدام', body: 'أضف أول عنصر من زر <code>+</code> ثم ابدأ العمل.' },
                          { id: 'faq', title: 'الأسئلة الشائعة', body: 'هل بياناتي محفوظة؟ نعم، تُحفظ محلياً على جهازك.' },
                        ];
                        const nav = document.getElementById('nav');
                        const content = document.getElementById('content');

                        function show(id) {
                          const s = SECTIONS.find(x => x.id === id) || SECTIONS[0];
                          content.innerHTML = `<h1>${s.title}</h1><p>${s.body}</p>
                            <pre><code>// مثال
                        console.log('${s.id}');</code></pre>`;
                          nav.querySelectorAll('a').forEach(a => a.classList.toggle('active', a.dataset.id === s.id));
                        }

                        nav.innerHTML = SECTIONS.map(s => `<a href="#" data-id="${s.id}">${s.title}</a>`).join('');
                        nav.addEventListener('click', e => { e.preventDefault(); const a = e.target.closest('a'); if (a) show(a.dataset.id); });
                        show('intro');
                        """);
    }

    private static Template chat() {
        return new Template("chat", "Chat UI", "واجهة محادثة",
                "Message bubbles with local replies", "فقاعات رسائل مع ردود محلية", "#0284C7")
                .file("index.html", """
                        <!DOCTYPE html>
                        <html lang="ar" dir="rtl">
                        <head>
                          <meta charset="utf-8">
                          <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
                          <title>المحادثة</title>
                          <link rel="stylesheet" href="style.css">
                        </head>
                        <body>
                          <header class="chat-header"><strong>المساعد</strong><span class="muted">متصل الآن</span></header>
                          <main id="messages"></main>
                          <form id="composer">
                            <input id="input" placeholder="اكتب رسالة..." autocomplete="off">
                            <button class="btn" type="submit">إرسال</button>
                          </form>
                          <script src="app.js"></script>
                        </body>
                        </html>
                        """)
                .file("style.css", BASE_CSS + """
                        body { display: flex; flex-direction: column; height: 100vh; }
                        .chat-header { display: flex; flex-direction: column; padding: 12px 16px; background: var(--surface); border-bottom: 1px solid var(--border); }
                        #messages { flex: 1; overflow-y: auto; padding: 16px; display: flex; flex-direction: column; gap: 8px; }
                        .bubble { max-width: 78%; padding: 10px 14px; border-radius: 16px; font-size: 14.5px; background: var(--surface); border: 1px solid var(--border); align-self: flex-start; }
                        .bubble.me { background: var(--primary); color: #fff; border-color: transparent; align-self: flex-end; }
                        #composer { display: flex; gap: 8px; padding: 10px; background: var(--surface); border-top: 1px solid var(--border); }
                        #input { flex: 1; padding: 12px; border-radius: 12px; border: 1px solid var(--border); font: inherit; }
                        """)
                .file("app.js", """
                        const messages = document.getElementById('messages');
                        const input = document.getElementById('input');

                        function add(text, me) {
                          const div = document.createElement('div');
                          div.className = 'bubble' + (me ? ' me' : '');
                          div.textContent = text;
                          messages.appendChild(div);
                          messages.scrollTop = messages.scrollHeight;
                        }

                        const REPLIES = ['تمام، ساعدني أكثر', 'يمكنك تعديل هذا النص من app.js', 'جرّب كتابة سؤال آخر', 'هذه واجهة تجريبية تعمل دون إنترنت'];

                        document.getElementById('composer').addEventListener('submit', e => {
                          e.preventDefault();
                          const text = input.value.trim();
                          if (!text) return;
                          add(text, true);
                          input.value = '';
                          setTimeout(() => add(REPLIES[Math.floor(Math.random() * REPLIES.length)], false), 550);
                        });

                        add('مرحباً! كيف أستطيع مساعدتك اليوم؟', false);
                        """);
    }
}
