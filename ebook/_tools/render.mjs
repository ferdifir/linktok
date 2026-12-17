import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { CSS, renderPage } from "./theme.mjs";

// ==========================================
// RENDERER EBOOK (generik untuk semua ebook)
// Pakai:  node _tools/render.mjs <slug>
// Membaca ebook/<slug>/src/NN-*.md  -> menulis ebook/<slug>/ebook.html
// ==========================================

const toolsDir = path.dirname(fileURLToPath(import.meta.url));
const ebooksDir = path.resolve(toolsDir, "..");

function usage() {
    const dirs = fs.readdirSync(ebooksDir, { withFileTypes: true })
        .filter((d) => d.isDirectory() && !d.name.startsWith("_"))
        .map((d) => d.name);
    console.error(`Pakai: node _tools/render.mjs <slug>\nSlug tersedia: ${dirs.join(", ") || "(belum ada)"}`);
    process.exit(1);
}

const slug = process.argv[2] || usage();
const dir = path.join(ebooksDir, slug);
const srcDir = path.join(dir, "src");

if (!fs.existsSync(srcDir)) {
    console.error(`Folder naskah tidak ditemukan: ${srcDir}`);
    usage();
}

// Urutkan naskah NN-*.md, lalu tentukan id/label dari heading pertamanya.
const files = fs.readdirSync(srcDir).filter((f) => /\.md$/.test(f)).sort();

const CHAPTERS = files.map((file, index) => {
    const first = fs.readFileSync(path.join(srcDir, file), "utf8").split(/\r?\n/, 1)[0] || "";
    const heading = first.replace(/^#\s+/, "").trim();
    if (index === 0) return { file, id: "pembuka", front: true };
    const bab = heading.match(/^Bab\s+(\d+)\s*[—-]/);
    if (bab) return { file, id: `bab-${bab[1]}`, label: `Bab ${bab[1]}` };
    if (/^Lampiran/.test(heading)) return { file, id: "lampiran", label: "Lampiran" };
    return { file, id: `bagian-${index}`, label: "" };
});

const LINK_MAP = {};
for (const spec of CHAPTERS) LINK_MAP[spec.file] = `#${spec.id}`;

function escapeHtml(text) {
    return text
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;");
}

function escapeAttr(text) {
    return escapeHtml(text).replace(/"/g, "&quot;");
}

function slugify(text) {
    return text
        .toLowerCase()
        .replace(/&/g, " dan ")
        .replace(/[^a-z0-9]+/g, "-")
        .replace(/^-+|-+$/g, "");
}

function inline(text) {
    const tokens = [];
    let out = escapeHtml(text);
    out = out.replace(/`([^`]+)`/g, (_, code) => {
        tokens.push(`<code>${code}</code>`);
        return `\u0000${tokens.length - 1}\u0000`;
    });
    out = out.replace(/\[([^\]]+)\]\(([^)]+)\)/g, (_, label, href) => {
        let target = LINK_MAP[href] || href;
        if (!target.startsWith("#") && !/^https?:\/\//.test(target)) target = `#${target}`;
        return `<a href="${escapeAttr(target)}">${label}</a>`;
    });
    out = out.replace(/\*\*([^*]+)\*\*/g, "<strong>$1</strong>");
    out = out.replace(/\*([^*\n]+)\*/g, "<em>$1</em>");
    out = out.replace(/\u0000(\d+)\u0000/g, (_, i) => tokens[Number(i)]);
    return out;
}

function isTableSep(line) {
    return /^\s*\|?\s*:?-{3,}:?\s*(\|\s*:?-{3,}:?\s*)*\|?\s*$/.test(line);
}

function isTableStart(lines, i) {
    return lines[i].includes("|") && i + 1 < lines.length && isTableSep(lines[i + 1]);
}

function splitRow(line) {
    let row = line.trim();
    if (row.startsWith("|")) row = row.slice(1);
    if (row.endsWith("|")) row = row.slice(0, -1);
    return row.split("|").map((cell) => cell.trim());
}

function isBlockStart(lines, i) {
    const line = lines[i];
    if (!line.trim()) return true;
    if (/^```/.test(line)) return true;
    if (/^#{1,6}\s+/.test(line)) return true;
    if (/^---+$/.test(line.trim())) return true;
    if (/^>\s?/.test(line)) return true;
    if (/^\s*[-*]\s+/.test(line)) return true;
    if (/^\s*\d+\.\s+/.test(line)) return true;
    if (/^ {4}\S/.test(line)) return true;
    if (isTableStart(lines, i)) return true;
    return false;
}

function renderBlocks(lines, ctx) {
    const out = [];
    let i = 0;
    let lastHeadingText = "";

    while (i < lines.length) {
        const line = lines[i];

        if (!line.trim()) {
            i++;
            continue;
        }

        if (/^```/.test(line)) {
            const lang = line.replace(/^```/, "").trim();
            i++;
            const code = [];
            while (i < lines.length && !/^```/.test(lines[i])) {
                code.push(lines[i]);
                i++;
            }
            if (i < lines.length) i++;
            const cls = lang ? ` class="language-${escapeAttr(lang)}"` : "";
            const preCls = lang === "text" ? ' class="prompt"' : "";
            out.push(`<pre${preCls}><code${cls}>${escapeHtml(code.join("\n"))}</code></pre>`);
            continue;
        }

        if (/^ {4}\S/.test(line)) {
            const code = [];
            while (i < lines.length && (/^ {4}/.test(lines[i]) || !lines[i].trim())) {
                if (!lines[i].trim() && (i + 1 >= lines.length || !/^ {4}/.test(lines[i + 1]))) break;
                code.push(lines[i].replace(/^ {4}/, ""));
                i++;
            }
            out.push(`<pre class="diagram"><code>${escapeHtml(code.join("\n"))}</code></pre>`);
            continue;
        }

        const heading = line.match(/^(#{1,6})\s+(.*)$/);
        if (heading) {
            const level = Math.min(heading[1].length, 4);
            const text = heading[2].trim();
            let id = slugify(text);
            if (id === "daftar-isi") id = "daftar-isi";
            else id = `${ctx.chapterId}-${id}`;
            const unique = ctx.ids.has(id) ? `${id}-${ctx.ids.size}` : id;
            ctx.ids.add(unique);
            lastHeadingText = text;
            out.push(`<h${level} id="${escapeAttr(unique)}">${inline(text)}</h${level}>`);
            i++;
            continue;
        }

        if (/^---+$/.test(line.trim())) {
            out.push("<hr>");
            i++;
            continue;
        }

        if (/^>\s?/.test(line)) {
            const quote = [];
            while (i < lines.length && /^>\s?/.test(lines[i])) {
                quote.push(lines[i].replace(/^>\s?/, ""));
                i++;
            }
            out.push(`<blockquote>${renderBlocks(quote, ctx)}</blockquote>`);
            continue;
        }

        if (isTableStart(lines, i)) {
            const headers = splitRow(lines[i]);
            const aligns = splitRow(lines[i + 1]).map((cell) => {
                if (/^:.*:$/.test(cell)) return "center";
                if (/:$/.test(cell)) return "right";
                return "left";
            });
            i += 2;
            const rows = [];
            while (i < lines.length && lines[i].trim() && lines[i].includes("|")) {
                rows.push(splitRow(lines[i]));
                i++;
            }
            const head = headers
                .map((cell, idx) => `<th style="text-align:${aligns[idx] || "left"}">${inline(cell)}</th>`)
                .join("");
            const body = rows
                .map((row) => {
                    const cells = headers
                        .map((_, idx) => `<td style="text-align:${aligns[idx] || "left"}">${inline(row[idx] || "")}</td>`)
                        .join("");
                    return `<tr>${cells}</tr>`;
                })
                .join("");
            out.push(`<div class="table-wrap"><table><thead><tr>${head}</tr></thead><tbody>${body}</tbody></table></div>`);
            continue;
        }

        const ul = line.match(/^\s*[-*]\s+/);
        const ol = line.match(/^\s*\d+\.\s+/);
        if (ul || ol) {
            const ordered = Boolean(ol);
            const items = [];
            while (i < lines.length) {
                const match = ordered ? lines[i].match(/^\s*\d+\.\s+/) : lines[i].match(/^\s*[-*]\s+/);
                if (!match) break;
                let text = lines[i].slice(match[0].length).trim();
                i++;
                while (i < lines.length && lines[i].trim() && !isBlockStart(lines, i)) {
                    text += " " + lines[i].trim();
                    i++;
                }
                items.push(text);
            }
            const tocClass = slugify(lastHeadingText) === "daftar-isi" ? ' class="toc-list"' : "";
            const lis = items
                .map((item) => {
                    const task = item.match(/^\[( |x|X)\]\s+(.*)$/);
                    if (task) {
                        const checked = task[1].toLowerCase() === "x" ? " checked" : "";
                        return `<li class="task"><input type="checkbox" disabled${checked}><span>${inline(task[2])}</span></li>`;
                    }
                    return `<li>${inline(item)}</li>`;
                })
                .join("");
            out.push(ordered ? `<ol${tocClass}>${lis}</ol>` : `<ul${tocClass}>${lis}</ul>`);
            continue;
        }

        const paragraph = [];
        while (i < lines.length && lines[i].trim() && !isBlockStart(lines, i)) {
            paragraph.push(lines[i].trim());
            i++;
        }
        if (paragraph.length) out.push(`<p>${inline(paragraph.join(" "))}</p>`);
    }

    return out.join("\n");
}

function renderChapter(spec) {
    const source = fs.readFileSync(path.join(srcDir, spec.file), "utf8").replace(/\r\n/g, "\n");
    const lines = source.split("\n");
    const ctx = { chapterId: spec.id, ids: new Set() };

    if (spec.front) {
        const title = lines[0].replace(/^#\s+/, "").trim();
        const subtitle = lines[2].replace(/^##\s+/, "").trim();
        const body = renderBlocks(lines.slice(4), ctx);
        return {
            title,
            subtitle,
            html: `<section class="chapter chapter--front" id="${spec.id}">\n<div class="chapter-body">\n${body}\n</div>\n</section>`,
        };
    }

    const rawTitle = lines[0].replace(/^#\s+/, "").trim();
    let eyebrow = spec.label;
    let title = rawTitle;
    const bab = rawTitle.match(/^Bab\s+(\d+)\s*[—-]\s*(.*)$/);
    if (bab) {
        eyebrow = `Bab ${bab[1]}`;
        title = bab[2].trim();
    } else {
        const lampiran = rawTitle.match(/^Lampiran\s*[—-]\s*(.*)$/);
        if (lampiran) {
            eyebrow = "Lampiran";
            title = lampiran[1].trim();
        }
    }

    const body = renderBlocks(lines.slice(1), ctx);
    return {
        html: `<section class="chapter" id="${spec.id}">
<header class="chapter-head">
<p class="eyebrow">${escapeHtml(eyebrow)}</p>
<h1>${inline(title)}</h1>
</header>
<div class="chapter-body">
${body}
</div>
</section>`,
    };
}

const rendered = CHAPTERS.map(renderChapter);
const coverTitle = rendered[0].title;
const coverSubtitle = rendered[0].subtitle;
const content = rendered.map((chapter) => chapter.html).join("\n");

const description = `Ebook: ${coverTitle} — ${coverSubtitle}`;

const HTML = renderPage({
    title: coverTitle,
    subtitle: coverSubtitle,
    content,
    description,
    kicker: "Ebook Praktis · Edisi 1",
});

const outFile = path.join(dir, "ebook.html");
fs.writeFileSync(outFile, HTML, "utf8");
console.log(`Rendered ${outFile} (${(HTML.length / 1024).toFixed(1)} KB)`);
