"""Genera Memoria_PitchVision.pdf desde memoria.md (python -m markdown + wkhtmltopdf)."""
import pathlib
import subprocess

import markdown

here = pathlib.Path(__file__).parent
body = markdown.markdown((here / "memoria.md").read_text(encoding="utf-8"),
                         extensions=["tables", "fenced_code", "attr_list", "md_in_html", "sane_lists"])
css = """
body{font-family:'DejaVu Sans',Arial,sans-serif;font-size:10.5pt;line-height:1.45;color:#16211b}
h1{font-size:30pt;margin:80px 0 6px;color:#00694a} h2{font-size:15pt;color:#00694a;border-bottom:2px solid #8cf8c6;padding-bottom:3px;margin-top:26px;page-break-after:avoid}
h3{font-size:12pt;color:#2c4437;page-break-after:avoid}
table{border-collapse:collapse;width:100%;margin:8px 0;font-size:9pt;page-break-inside:auto} tr{page-break-inside:avoid}
th{background:#e3ece5;text-align:left} td,th{border:1px solid #b8ccbf;padding:4px 6px;vertical-align:top}
code{background:#eef3ef;padding:0 3px;font-size:9pt} pre{background:#eef3ef;padding:8px;font-size:8.2pt;line-height:1.25;white-space:pre-wrap;page-break-inside:avoid}
pre code{background:none;padding:0} img{max-width:100%;display:block;margin:8px auto} em{color:#506158}
.portada{text-align:center;margin-top:60px} .portada p{font-size:12pt}
.aviso{border:1px solid #ffc46b;background:#fff7e6;padding:6px 12px;font-size:9.5pt;margin-top:40px}
.pb{page-break-after:always} .cap{text-align:center;font-size:8.5pt;color:#506158;margin-top:0}
"""
html = f"<html><head><meta charset='utf-8'><style>{css}</style></head><body>{body}</body></html>"
(here / "memoria.html").write_text(html, encoding="utf-8")
subprocess.run(["wkhtmltopdf", "--quiet", "--enable-local-file-access", "-s", "A4",
                "-T", "18mm", "-B", "18mm", "-L", "16mm", "-R", "16mm",
                "--footer-center", "Pitch Vision · [page]/[topage]", "--footer-font-size", "8",
                str(here / "memoria.html"), str(here / "Memoria_PitchVision.pdf")], check=True)
(here / "memoria.html").unlink()
