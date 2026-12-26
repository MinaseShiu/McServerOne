#!/usr/bin/env python3
"""Builds the user manual: manual/*.md -> docs/*.html (static site for GitHub Pages).

Run `python3 manual/build.py` after editing a page and commit the generated docs/ folder.
Needs only the `markdown` package.
"""
import html, json, re, shutil
from pathlib import Path
import markdown
from markdown.extensions.toc import slugify_unicode

ROOT = Path(__file__).resolve().parent
OUT = ROOT.parent / "docs"
SITE = "MC Server One"
REPO = "https://github.com/MinaseShiu/McServerOne"

def parse(path):
    text = path.read_text(encoding="utf-8")
    meta = {}
    m = re.match(r"---\n(.*?)\n---\n", text, re.S)
    if m:
        for line in m.group(1).splitlines():
            k, _, v = line.partition(":")
            meta[k.strip()] = v.strip()
        text = text[m.end():]
    # kramdown callouts ("{: .note }" + paragraph) -> python-markdown admonitions
    titles = {"note": "提示", "tip": "技巧", "warning": "注意"}
    def callout(mm):
        kind = mm.group(1)
        body = mm.group(2).strip().replace("\n", "\n    ")
        return f'!!! {kind} "{titles.get(kind, kind)}"\n    {body}\n'
    text = re.sub(r"\{: \.(note|tip|warning) \}\n(.+?)(?:\n\n|\Z)", lambda mm: callout(mm) + "\n", text, flags=re.S)
    return meta, text

def fix_links(body):
    def repl(m):
        href = m.group(1)
        if re.match(r"^(https?:|mailto:|#|/)", href) or re.search(r"\.\w+($|#)", href.split("#")[0]):
            return m.group(0)
        page, _, frag = href.partition("#")
        return f'href="{page}.html' + (f"#{frag}" if frag else "") + '"'
    return re.sub(r'href="([^"]+)"', repl, body)

def build():
    pages = []
    for f in sorted(ROOT.glob("*.md")):
        meta, text = parse(f)
        md = markdown.Markdown(extensions=["tables", "toc", "admonition", "def_list", "fenced_code", "attr_list"],
                               extension_configs={"toc": {"slugify": slugify_unicode, "toc_depth": "2-3"}})
        body = fix_links(md.convert(text))
        slug = "index" if f.stem == "index" else f.stem
        pages.append({"slug": slug, "title": meta.get("title", f.stem), "order": int(meta.get("nav_order", 99)),
                      "body": body, "toc": md.toc_tokens, "text": re.sub(r"\s+", " ", re.sub(r"<[^>]+>", " ", body))})
    pages.sort(key=lambda p: p["order"])
    if OUT.exists():
        for old in OUT.glob("*.html"): old.unlink()
    (OUT / "assets").mkdir(parents=True, exist_ok=True)
    for name in ("style.css", "app.js", "logo.svg"):
        shutil.copy(ROOT / "assets" / name, OUT / "assets" / name)
    (OUT / ".nojekyll").write_text("")
    index = [{"t": p["title"], "u": f'{p["slug"]}.html', "x": p["text"][:6000]} for p in pages]
    (OUT / "assets" / "search.json").write_text(json.dumps(index, ensure_ascii=False), encoding="utf-8")
    template = (ROOT / "assets" / "page.html").read_text(encoding="utf-8")
    for i, p in enumerate(pages):
        side = "".join(
            f'<a class="side-link{" active" if q is p else ""}" href="{q["slug"]}.html">{html.escape(q["title"])}</a>' for q in pages)
        outline = ""
        for t in p["toc"]:
            for h in ([t] if t["level"] >= 2 else t["children"]):
                outline += f'<a href="#{h["id"]}" class="o2">{html.escape(h["name"])}</a>'
                for c in h["children"]:
                    outline += f'<a href="#{c["id"]}" class="o3">{html.escape(c["name"])}</a>'
        prev = pages[i - 1] if i > 0 else None
        nxt = pages[i + 1] if i + 1 < len(pages) else None
        pn = ""
        if prev: pn += f'<a class="pn prev" href="{prev["slug"]}.html"><span>上一页</span>{html.escape(prev["title"])}</a>'
        else: pn += "<span></span>"
        if nxt: pn += f'<a class="pn next" href="{nxt["slug"]}.html"><span>下一页</span>{html.escape(nxt["title"])}</a>'
        title = SITE + " 使用手册" if p["slug"] == "index" else f'{p["title"]} | {SITE} 使用手册'
        page = (template.replace("{{title}}", html.escape(title)).replace("{{side}}", side).replace("{{outline}}", outline)
                .replace("{{body}}", p["body"]).replace("{{pn}}", pn).replace("{{repo}}", REPO)
                .replace("{{edit}}", f'{REPO}/edit/main/manual/{"index" if p["slug"]=="index" else p["slug"]}.md'))
        (OUT / f'{p["slug"]}.html').write_text(page, encoding="utf-8")
    print("built", len(pages), "pages")

if __name__ == "__main__":
    build()
