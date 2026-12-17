// ==========================================
// TEMA & TEMPLATE BERSAMA SEMUA EBOOK
// Ubah di sini kalau ingin gaya baru untuk semua ebook.
// ==========================================

export const CSS = `
:root {
    --paper: #faf6ee;
    --paper-deep: #f1e8d8;
    --ink: #1d1c22;
    --ink-soft: #3c3942;
    --muted: #6f675e;
    --line: #e2d7c4;
    --accent: #b3541e;
    --accent-soft: #f3dfc9;
    --teal: #14595f;
    --night: #101a24;
    --night-2: #1a2836;
    --code-bg: #131922;
    --code-fg: #ece6d8;
    --serif: "Iowan Old Style", "Palatino Linotype", "Book Antiqua", Palatino, Georgia, "Times New Roman", serif;
    --sans: system-ui, -apple-system, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif;
    --mono: ui-monospace, "SFMono-Regular", "JetBrains Mono", "Cascadia Code", Consolas, "Liberation Mono", monospace;
}

* { box-sizing: border-box; }

html { scroll-behavior: smooth; }

body {
    margin: 0;
    background: var(--paper);
    color: var(--ink);
    font-family: var(--serif);
    font-size: 18px;
    line-height: 1.75;
    -webkit-font-smoothing: antialiased;
    text-rendering: optimizeLegibility;
}

a { color: var(--accent); text-decoration-thickness: 1px; text-underline-offset: 2px; }
a:hover { color: var(--teal); }

/* ---------- progress + topbar ---------- */
.progress {
    position: fixed;
    inset: 0 0 auto 0;
    height: 3px;
    background: transparent;
    z-index: 60;
}
.progress span {
    display: block;
    height: 100%;
    width: 0;
    background: linear-gradient(90deg, var(--accent), #e09a4a);
}

.topbar {
    position: sticky;
    top: 0;
    z-index: 50;
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 16px;
    padding: 12px clamp(18px, 4vw, 40px);
    background: rgba(250, 246, 238, 0.9);
    border-bottom: 1px solid var(--line);
    backdrop-filter: blur(10px);
    font-family: var(--sans);
    font-size: 12.5px;
    letter-spacing: 0.02em;
}
.topbar-title {
    color: var(--ink);
    text-decoration: none;
    font-weight: 600;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
}
.topbar-toc {
    flex: none;
    padding: 7px 13px;
    border: 1px solid var(--line);
    border-radius: 999px;
    color: var(--ink-soft);
    text-decoration: none;
    background: rgba(255, 255, 255, 0.5);
}
.topbar-toc:hover { border-color: var(--accent); color: var(--accent); }

/* ---------- cover ---------- */
.cover {
    position: relative;
    min-height: 100vh;
    min-height: 100svh;
    display: flex;
    flex-direction: column;
    justify-content: space-between;
    gap: 48px;
    padding: clamp(36px, 8vh, 84px) clamp(24px, 7vw, 92px);
    background:
        radial-gradient(120% 80% at 85% 12%, rgba(224, 154, 74, 0.22), transparent 55%),
        radial-gradient(90% 70% at 8% 92%, rgba(30, 120, 130, 0.28), transparent 60%),
        linear-gradient(160deg, #0c141d 0%, #132131 52%, #0b1118 100%);
    color: #f7f0e2;
    overflow: hidden;
}
.cover::after {
    content: "";
    position: absolute;
    inset: 0;
    background-image:
        linear-gradient(rgba(255, 255, 255, 0.035) 1px, transparent 1px),
        linear-gradient(90deg, rgba(255, 255, 255, 0.035) 1px, transparent 1px);
    background-size: 64px 64px;
    mask-image: radial-gradient(80% 70% at 50% 40%, #000 20%, transparent 78%);
    pointer-events: none;
}
.cover > * { position: relative; z-index: 1; }
.cover-kicker {
    margin: 0;
    font-family: var(--sans);
    font-size: 11.5px;
    letter-spacing: 0.24em;
    text-transform: uppercase;
    color: #e7b274;
}
.cover-main { max-width: 900px; }
.cover h1 {
    margin: 20px 0 0;
    font-family: var(--serif);
    font-weight: 600;
    font-size: clamp(2.3rem, 7.2vw, 5rem);
    line-height: 1.04;
    letter-spacing: -0.02em;
    color: #fbf5e9;
    text-wrap: balance;
}
.cover-rule {
    width: 76px;
    height: 4px;
    margin: 30px 0 22px;
    background: var(--accent);
    border-radius: 2px;
}
.cover-sub {
    margin: 0;
    max-width: 640px;
    font-family: var(--sans);
    font-size: clamp(1rem, 2.2vw, 1.28rem);
    line-height: 1.55;
    color: #cfd8e0;
}
.cover-foot {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 10px 22px;
    padding-top: 22px;
    border-top: 1px solid rgba(255, 255, 255, 0.14);
    font-family: var(--sans);
    font-size: 12px;
    letter-spacing: 0.06em;
    text-transform: uppercase;
    color: #93a3b1;
}
.cover-foot span:first-child { color: #e7b274; }

/* ---------- book layout ---------- */
.book {
    width: min(100%, 820px);
    margin: 0 auto;
    padding: 0 clamp(18px, 5vw, 34px);
}
.chapter {
    padding: clamp(46px, 8vh, 86px) 0 12px;
}
.chapter + .chapter {
    margin-top: 28px;
    border-top: 1px solid var(--line);
}
.chapter--front { padding-top: clamp(34px, 6vh, 60px); }

.chapter-head { margin-bottom: 34px; }
.eyebrow {
    margin: 0 0 10px;
    font-family: var(--sans);
    font-size: 11.5px;
    font-weight: 700;
    letter-spacing: 0.22em;
    text-transform: uppercase;
    color: var(--accent);
}
.chapter-head h1 {
    margin: 0;
    font-size: clamp(1.95rem, 5.2vw, 2.85rem);
    line-height: 1.12;
    letter-spacing: -0.015em;
    color: var(--ink);
    text-wrap: balance;
}

h2 {
    margin: 2.7em 0 0.7em;
    font-family: var(--sans);
    font-size: clamp(1.25rem, 2.6vw, 1.5rem);
    line-height: 1.25;
    letter-spacing: -0.01em;
    color: var(--ink);
    scroll-margin-top: 76px;
}
h3 {
    margin: 2em 0 0.5em;
    font-family: var(--sans);
    font-size: 1.08rem;
    line-height: 1.35;
    color: var(--ink-soft);
    scroll-margin-top: 76px;
}
h4 {
    margin: 1.6em 0 0.4em;
    font-family: var(--sans);
    font-size: 1rem;
    color: var(--ink-soft);
    scroll-margin-top: 76px;
}
h2 + p, h3 + p, h4 + p { margin-top: 0; }

p { margin: 0.85em 0; color: var(--ink-soft); }
strong { color: var(--ink); font-weight: 700; }
.chapter-body > p:first-of-type { font-size: 1.06em; }

ul, ol { margin: 0.8em 0 1.1em; padding-left: 1.45em; color: var(--ink-soft); }
li { margin: 0.42em 0; padding-left: 0.2em; }
li::marker { color: var(--accent); }
li.task { list-style: none; display: flex; gap: 10px; align-items: flex-start; margin-left: -1.45em; }
li.task input { margin-top: 0.45em; accent-color: var(--accent); width: 15px; height: 15px; flex: none; }

hr { margin: 2.2em 0; border: 0; height: 1px; background: var(--line); }

code {
    font-family: var(--mono);
    font-size: 0.84em;
    background: var(--paper-deep);
    color: #7a3a14;
    padding: 0.12em 0.36em;
    border-radius: 4px;
    word-break: break-word;
}
pre {
    margin: 1.2em 0;
    padding: 18px 20px;
    background: var(--code-bg);
    color: var(--code-fg);
    border-radius: 12px;
    overflow-x: auto;
    font-size: 0.8rem;
    line-height: 1.65;
    box-shadow: inset 0 0 0 1px rgba(255, 255, 255, 0.06);
    -webkit-overflow-scrolling: touch;
}
pre code {
    background: none;
    color: inherit;
    padding: 0;
    font-size: 1em;
    white-space: pre;
    word-break: normal;
}
pre.prompt code {
    white-space: pre-wrap;
    overflow-wrap: break-word;
    word-break: normal;
}
pre.diagram { background: #182330; }

blockquote {
    margin: 1.3em 0;
    padding: 14px 20px;
    background: var(--accent-soft);
    border-left: 4px solid var(--accent);
    border-radius: 0 10px 10px 0;
    color: #3a2f26;
    font-style: italic;
}
blockquote p { margin: 0; color: inherit; }
blockquote p + p { margin-top: 0.7em; }
blockquote code { background: rgba(255, 255, 255, 0.5); color: #7a3a14; font-style: normal; }

.table-wrap {
    margin: 1.3em 0;
    overflow-x: auto;
    border: 1px solid var(--line);
    border-radius: 12px;
    background: #fffdf8;
    -webkit-overflow-scrolling: touch;
}
table {
    width: 100%;
    border-collapse: collapse;
    font-family: var(--sans);
    font-size: 0.86rem;
    line-height: 1.5;
}
th {
    padding: 11px 14px;
    background: #1b2836;
    color: #f5efe2;
    font-weight: 600;
    text-align: left;
    white-space: nowrap;
}
td {
    padding: 10px 14px;
    border-top: 1px solid var(--line);
    color: var(--ink-soft);
    vertical-align: top;
}
tbody tr:nth-child(even) td { background: #faf4e9; }
td code, th code { font-size: 0.86em; white-space: nowrap; word-break: normal; }
th code { background: rgba(255, 255, 255, 0.14); color: #f5efe2; }

ol.toc-list {
    list-style: none;
    counter-reset: toc;
    padding: 0;
    margin: 1.3em 0 0;
    display: grid;
    gap: 10px;
}
ol.toc-list li {
    counter-increment: toc;
    margin: 0;
    padding: 0;
    background: #fffdf8;
    border: 1px solid var(--line);
    border-radius: 12px;
    transition: border-color 160ms ease, transform 160ms ease;
}
ol.toc-list li:hover { border-color: var(--accent); transform: translateX(3px); }
ol.toc-list li a {
    display: flex;
    gap: 14px;
    align-items: baseline;
    padding: 13px 16px;
    color: var(--ink);
    text-decoration: none;
    font-family: var(--sans);
    font-size: 0.92rem;
    line-height: 1.45;
}
ol.toc-list li a::before {
    content: counter(toc, decimal-leading-zero);
    flex: none;
    font-family: var(--mono);
    font-size: 0.76rem;
    color: var(--accent);
    letter-spacing: 0.04em;
}

/* ---------- footer ---------- */
.colophon {
    margin-top: 70px;
    padding: 34px 0 60px;
    border-top: 1px solid var(--line);
    font-family: var(--sans);
    font-size: 12.5px;
    line-height: 1.6;
    color: var(--muted);
    text-align: center;
}
.colophon strong { color: var(--ink-soft); }

@media (max-width: 560px) {
    body { font-size: 17px; }
    .cover { padding-top: 48px; }
    .chapter { padding-top: 40px; }
    pre { padding: 14px 15px; font-size: 0.74rem; border-radius: 10px; }
    table { font-size: 0.8rem; }
    th, td { padding: 9px 11px; }
    .topbar { font-size: 11.5px; }
}

@media (prefers-reduced-motion: reduce) {
    html { scroll-behavior: auto; }
    *, *::before, *::after { transition-duration: 1ms !important; animation-duration: 1ms !important; }
}

@media print {
    @page { size: A4; margin: 19mm 17mm 20mm; }
    @page :first { margin: 0; }
    body { background: #fff; color: #111; font-size: 10.5pt; line-height: 1.6; }
    .progress, .topbar { display: none !important; }
    .cover {
        min-height: 0;
        height: 297mm;
        padding: 26mm 20mm;
        page-break-after: always;
        break-after: page;
        -webkit-print-color-adjust: exact;
        print-color-adjust: exact;
    }
    .cover::after { display: none; }
    .book { width: 100%; padding: 0; }
    .chapter {
        padding: 0;
        margin: 0 !important;
        border: 0 !important;
        page-break-before: always;
        break-before: page;
    }
    .chapter--front { page-break-before: auto; break-before: auto; }
    .chapter-head { margin-bottom: 18px; }
    #daftar-isi { page-break-before: always; break-before: page; }
    ol.toc-list { page-break-inside: avoid; break-inside: avoid; }
    h2, h3, h4 { page-break-after: avoid; break-after: avoid; }
    p, li { orphans: 3; widows: 3; }
    pre {
        padding: 14px 16px;
        white-space: pre-wrap;
        word-break: break-word;
        font-size: 8pt;
        box-shadow: none;
        -webkit-print-color-adjust: exact;
        print-color-adjust: exact;
        page-break-inside: avoid;
        break-inside: avoid;
    }
    pre.prompt { page-break-inside: auto; break-inside: auto; }
    pre code { white-space: pre-wrap; }
    blockquote, table, .table-wrap { page-break-inside: avoid; break-inside: avoid; }
    p:has(+ blockquote) { page-break-after: avoid; break-after: avoid; }
    .table-wrap { overflow: visible; }
    th { -webkit-print-color-adjust: exact; print-color-adjust: exact; }
    a { color: inherit; text-decoration: none; }
    .colophon { page-break-inside: avoid; break-inside: avoid; }
}
`;

// placeholders: {{title}}, {{subtitle}}, {{content}}, {{description}}, {{kicker}}
export function renderPage({ title, subtitle, content, description, kicker }) {
    const esc = (t) => String(t).replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;");
    let out = HTML;
    out = out.replaceAll("{{title}}", esc(title));
    out = out.replaceAll("{{subtitle}}", esc(subtitle || ""));
    out = out.replaceAll("{{content}}", content);
    out = out.replaceAll("{{description}}", esc(description || ""));
    out = out.replaceAll("{{kicker}}", esc(kicker || "Ebook Praktis"));
    return out;
}

const HTML = `<!doctype html>
<html lang="id">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
<meta name="color-scheme" content="light">
<meta name="description" content="{{description}}">
<title>{{title}}</title>
<style>${CSS}</style>
</head>
<body>
<div class="progress" aria-hidden="true"><span id="progressBar"></span></div>
<header class="topbar">
    <a class="topbar-title" href="#cover">{{title}}</a>
    <a class="topbar-toc" href="#daftar-isi">Daftar isi</a>
</header>

<section class="cover" id="cover" aria-label="Sampul">
    <p class="cover-kicker">{{kicker}}</p>
    <div class="cover-main">
        <h1>{{title}}</h1>
        <div class="cover-rule" aria-hidden="true"></div>
        <p class="cover-sub">{{subtitle}}</p>
    </div>
    <div class="cover-foot">
        <span>HP Only</span>
        <span>Tanpa laptop</span>
        <span>Tanpa backend</span>
        <span>Bahasa Indonesia</span>
    </div>
</section>

<main class="book">
{{content}}
<footer class="colophon">
    <p><strong>{{title}}</strong><br>
    {{subtitle}}</p>
    <p>Disusun untuk streamer dan pembuat konten yang ingin bereksperimen dengan event TikTok Live di HP yang sama.</p>
</footer>
</main>

<script>
(function () {
    var bar = document.getElementById("progressBar");
    if (!bar) return;
    function update() {
        var root = document.documentElement;
        var max = root.scrollHeight - root.clientHeight;
        var ratio = max > 0 ? root.scrollTop / max : 0;
        bar.style.width = (Math.max(0, Math.min(1, ratio)) * 100).toFixed(1) + "%";
    }
    window.addEventListener("scroll", update, { passive: true });
    window.addEventListener("resize", update);
    update();
})();
</script>
</body>
</html>
`;
