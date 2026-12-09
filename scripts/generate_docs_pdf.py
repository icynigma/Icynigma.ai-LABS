#!/usr/bin/env python3
"""
Pure-Python PDF 1.4 generator for Icynigma.ai Manus Web App Master Guide.
Converts docs/MANUS_WEB_APP_MASTER_GUIDE.md into a styled, multi-page PDF
with cover header, accent headings, wrapped code blocks, formatted tables,
and running headers/footers. Zero external Python packages required.
"""

from __future__ import annotations

import os
import re
import shutil
import sys
import zlib
from dataclasses import dataclass
from typing import List, Sequence, Tuple

PAGE_W = 612.0
PAGE_H = 792.0
MARGIN_L = 46.0
MARGIN_R = 46.0
MARGIN_T = 56.0
MARGIN_B = 52.0
CONTENT_W = PAGE_W - MARGIN_L - MARGIN_R  # 520 pt


def sanitize_pdf_text(text: str) -> str:
    """Replace Unicode symbols outside Latin-1/WinAnsi with clean equivalents."""
    replacements = {
        "\u2014": "--",   # em dash
        "\u2013": "-",    # en dash
        "\u2192": "->",   # right arrow
        "\u2190": "<-",   # left arrow
        "\u2194": "<->",  # left-right arrow
        "\u2022": "*",    # bullet
        "\u2018": "'",
        "\u2019": "'",
        "\u201c": '"',
        "\u201d": '"',
        "\u2265": ">=",
        "\u2264": "<=",
        "\u25b2": "^",
        "\u00a0": " ",
    }
    for k, v in replacements.items():
        text = text.replace(k, v)
    return text.encode("latin-1", "replace").decode("latin-1")


def pdf_escape(text: str) -> str:
    text = sanitize_pdf_text(text)
    return text.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")


def approx_char_width(ch: str, font: str, size: float) -> float:
    if font in ("F3", "F4"):  # Courier monospace
        return 0.60 * size
    scale = 1.05 if font == "F2" else 1.0
    if ch in "ilI.,;:'|`!":
        return 0.28 * size * scale
    if ch in "fjrt()[]{}-/\\ ":
        return 0.34 * size * scale
    if ch in "mwMW@%#&":
        return 0.80 * size * scale
    if ch.isupper() or ch.isdigit():
        return 0.62 * size * scale
    return 0.50 * size * scale


def measure_text(text: str, font: str, size: float) -> float:
    text = sanitize_pdf_text(text)
    return sum(approx_char_width(c, font, size) for c in text)


def wrap_line(text: str, max_width: float, font: str, size: float) -> List[str]:
    text = sanitize_pdf_text(text)
    if not text:
        return [""]
    if font in ("F3", "F4"):
        max_chars = max(16, int(max_width / (0.60 * size)))
        out: List[str] = []
        for raw_seg in text.split("\n"):
            seg = raw_seg
            if not seg:
                out.append("")
                continue
            while len(seg) > max_chars:
                cut = seg.rfind(" ", 0, max_chars + 1)
                if cut <= max_chars // 3:
                    cut = max_chars
                out.append(seg[:cut].rstrip())
                seg = seg[cut:].lstrip()
            if seg or not out:
                out.append(seg)
        return out

    words = text.split(" ")
    lines: List[str] = []
    cur = ""
    for w in words:
        candidate = w if not cur else f"{cur} {w}"
        if measure_text(candidate, font, size) <= max_width:
            cur = candidate
        else:
            if cur:
                lines.append(cur)
                cur = w
            else:
                # Very long single token (e.g., path or URL)
                chunk = ""
                for ch in w:
                    if measure_text(chunk + ch, font, size) > max_width and chunk:
                        lines.append(chunk)
                        chunk = ch
                    else:
                        chunk += ch
                cur = chunk
    if cur or not lines:
        lines.append(cur)
    return lines


def strip_md_inline(text: str) -> str:
    text = re.sub(r"\[([^\]]+)\]\([^)]+\)", r"\1", text)
    text = re.sub(r"\*\*([^*]+)\*\*", r"\1", text)
    text = text.replace("`", "")
    return text.strip()


def rgb(hex_color: str) -> Tuple[float, float, float]:
    h = hex_color.lstrip("#")
    return (int(h[0:2], 16) / 255.0, int(h[2:4], 16) / 255.0, int(h[4:6], 16) / 255.0)


@dataclass
class DrawPage:
    cmds: List[str]


class PdfCanvasBuilder:
    def __init__(self) -> None:
        self.pages: List[DrawPage] = []
        self.y = PAGE_H - MARGIN_T
        self._new_page()

    def _new_page(self) -> None:
        self.pages.append(DrawPage(cmds=[]))
        self.y = PAGE_H - MARGIN_T

    @property
    def cur(self) -> DrawPage:
        return self.pages[-1]

    def ensure_space(self, needed_h: float) -> None:
        if self.y - needed_h < MARGIN_B:
            self._new_page()

    def fill_rect(self, x: float, y_bottom: float, w: float, h: float, color_hex: str) -> None:
        r, g, b = rgb(color_hex)
        self.cur.cmds.append(f"{r:.3f} {g:.3f} {b:.3f} rg {x:.2f} {y_bottom:.2f} {w:.2f} {h:.2f} re f")

    def stroke_rect(self, x: float, y_bottom: float, w: float, h: float, color_hex: str, lw: float = 0.6) -> None:
        r, g, b = rgb(color_hex)
        self.cur.cmds.append(f"{lw:.2f} w {r:.3f} {g:.3f} {b:.3f} RG {x:.2f} {y_bottom:.2f} {w:.2f} {h:.2f} re S")

    def line(self, x1: float, y1: float, x2: float, y2: float, color_hex: str, lw: float = 0.6) -> None:
        r, g, b = rgb(color_hex)
        self.cur.cmds.append(f"{lw:.2f} w {r:.3f} {g:.3f} {b:.3f} RG {x1:.2f} {y1:.2f} m {x2:.2f} {y2:.2f} l S")

    def text(self, x: float, y_base: float, txt: str, font: str = "F1", size: float = 9.5, color_hex: str = "#0F172A") -> None:
        r, g, b = rgb(color_hex)
        esc = pdf_escape(txt)
        self.cur.cmds.append(f"BT /{font} {size:.2f} Tf {r:.3f} {g:.3f} {b:.3f} rg 1 0 0 1 {x:.2f} {y_base:.2f} Tm ({esc}) Tj ET")

    def draw_cover_banner(self, title: str, meta_lines: List[str]) -> None:
        wrapped_title = wrap_line(title, CONTENT_W - 32.0, "F2", 14.5)
        wrapped_meta: List[str] = []
        for ml in meta_lines:
            wrapped_meta.extend(wrap_line(strip_md_inline(ml), CONTENT_W - 32.0, "F1", 8.6))
        banner_h = 54.0 + len(wrapped_title[:2]) * 18.0 + len(wrapped_meta) * 12.5 + 12.0
        self.ensure_space(banner_h + 12.0)
        y_top = PAGE_H - 36.0
        y_bot = y_top - banner_h
        self.fill_rect(MARGIN_L, y_bot, CONTENT_W, banner_h, "#0B1220")
        self.fill_rect(MARGIN_L, y_bot, 4.0, banner_h, "#00D4E6")
        self.fill_rect(MARGIN_L, y_bot, CONTENT_W, 2.0, "#00D4E6")

        self.text(MARGIN_L + 16.0, y_top - 24.0, "ICYNIGMA.AI [R.I] SYSTEMS v2.1 FROSTBITE", font="F2", size=9.0, color_hex="#38BDF8")
        ty = y_top - 43.0
        for line in wrapped_title[:2]:
            self.text(MARGIN_L + 16.0, ty, line, font="F2", size=14.5, color_hex="#F8FAFC")
            ty -= 18.0
        my = ty - 4.0
        for ml in wrapped_meta:
            self.text(MARGIN_L + 16.0, my, ml, font="F1", size=8.6, color_hex="#CBD5E1")
            my -= 12.5
        self.y = y_bot - 14.0

    def draw_h2(self, heading: str) -> None:
        self.ensure_space(34.0)
        self.y -= 6.0
        self.fill_rect(MARGIN_L, self.y - 13.0, 3.5, 16.0, "#0284C7")
        self.text(MARGIN_L + 10.0, self.y - 10.0, strip_md_inline(heading), font="F2", size=12.0, color_hex="#0F172A")
        self.line(MARGIN_L, self.y - 18.0, MARGIN_L + CONTENT_W, self.y - 18.0, "#CBD5E1", 0.7)
        self.y -= 28.0

    def draw_h3(self, heading: str) -> None:
        self.ensure_space(22.0)
        self.y -= 3.0
        self.text(MARGIN_L, self.y - 9.0, strip_md_inline(heading), font="F2", size=10.3, color_hex="#0369A1")
        self.y -= 18.0

    def draw_paragraph(self, text: str, indent: float = 0.0, bullet: str = "") -> None:
        clean = strip_md_inline(text)
        if not clean:
            return
        max_w = CONTENT_W - indent - (12.0 if bullet else 0.0)
        lines = wrap_line(clean, max_w, "F1", 9.3)
        line_h = 13.0
        for idx, line in enumerate(lines):
            self.ensure_space(line_h + 2.0)
            if idx == 0 and bullet:
                self.text(MARGIN_L + indent, self.y - 9.0, bullet, font="F2", size=9.3, color_hex="#0284C7")
            tx = MARGIN_L + indent + (12.0 if bullet else 0.0)
            self.text(tx, self.y - 9.0, line, font="F1", size=9.3, color_hex="#1E293B")
            self.y -= line_h
        self.y -= 3.0

    def draw_code_block(self, code_lines: Sequence[str], lang: str = "") -> None:
        font = "F3"
        size = 7.7
        line_h = 10.4
        pad_x = 10.0
        pad_y = 8.0
        inner_w = CONTENT_W - pad_x * 2
        wrapped: List[str] = []
        for raw in code_lines:
            wrapped.extend(wrap_line(raw.rstrip("\n"), inner_w, font, size))
        if not wrapped:
            return

        idx = 0
        is_first_chunk = True
        while idx < len(wrapped):
            avail = self.y - MARGIN_B - 6.0
            header_h = 14.0 if (is_first_chunk and lang) else 0.0
            max_lines = int((avail - pad_y * 2 - header_h) / line_h)
            if max_lines < 3:
                self._new_page()
                avail = self.y - MARGIN_B - 6.0
                max_lines = int((avail - pad_y * 2 - header_h) / line_h)
            chunk = wrapped[idx : idx + max_lines]
            box_h = len(chunk) * line_h + pad_y * 2 + header_h
            y_bot = self.y - box_h
            self.fill_rect(MARGIN_L, y_bot, CONTENT_W, box_h, "#F1F5F9")
            self.stroke_rect(MARGIN_L, y_bot, CONTENT_W, box_h, "#CBD5E1", 0.6)
            self.fill_rect(MARGIN_L, y_bot, 3.0, box_h, "#0284C7")

            cy = self.y - pad_y - 7.0
            if is_first_chunk and lang:
                label = f"MANUS PROMPT / {lang.upper()}" if len(code_lines) > 15 else lang.upper()
                self.text(MARGIN_L + pad_x, cy, label, font="F2", size=7.5, color_hex="#0369A1")
                cy -= header_h
            for line in chunk:
                self.text(MARGIN_L + pad_x, cy, line, font=font, size=size, color_hex="#0F172A")
                cy -= line_h
            self.y = y_bot - 8.0
            idx += len(chunk)
            is_first_chunk = False

    def draw_table(self, rows: List[List[str]]) -> None:
        if len(rows) < 2:
            return
        headers = [strip_md_inline(c) for c in rows[0]]
        data_rows = [[strip_md_inline(c) for c in r] for r in rows[1:]]
        ncols = len(headers)
        if ncols == 0:
            return

        # Compute balanced column widths: reserve minimum width for longest single token in each column
        pad_x = 6.0
        font_size = 7.9
        weights = [max(len(headers[c]), 10) for c in range(ncols)]
        min_widths = [measure_text(headers[c], "F2", font_size) + pad_x * 2 + 4.0 for c in range(ncols)]
        for r in data_rows:
            for c in range(min(ncols, len(r))):
                weights[c] = max(weights[c], min(len(r[c]), 44))
                longest_tok = max((tok for tok in r[c].split(" ") if tok), key=len, default="")
                tok_w = min(measure_text(longest_tok, "F1", font_size) + pad_x * 2 + 4.0, CONTENT_W * 0.45)
                min_widths[c] = max(min_widths[c], tok_w)
        if sum(min_widths) <= CONTENT_W:
            rem = CONTENT_W - sum(min_widths)
            total_w = float(sum(weights))
            col_widths = [min_widths[c] + rem * (weights[c] / total_w) for c in range(ncols)]
        else:
            total_w = float(sum(weights))
            col_widths = [CONTENT_W * (w / total_w) for w in weights]

        line_h = 10.6
        pad_y = 5.0

        def measure_row(cells: List[str], font: str) -> Tuple[List[List[str]], float]:
            wrapped_cols: List[List[str]] = []
            max_lines = 1
            for c in range(ncols):
                txt = cells[c] if c < len(cells) else ""
                wlines = wrap_line(txt, max(24.0, col_widths[c] - pad_x * 2), font, font_size)
                wrapped_cols.append(wlines)
                max_lines = max(max_lines, len(wlines))
            return wrapped_cols, max_lines * line_h + pad_y * 2

        def render_row(wrapped_cols: List[List[str]], row_h: float, bg_hex: str, fg_hex: str, font: str) -> None:
            y_bot = self.y - row_h
            self.fill_rect(MARGIN_L, y_bot, CONTENT_W, row_h, bg_hex)
            self.stroke_rect(MARGIN_L, y_bot, CONTENT_W, row_h, "#CBD5E1", 0.5)
            cx = MARGIN_L
            for c in range(ncols):
                if c > 0:
                    self.line(cx, y_bot, cx, self.y, "#CBD5E1", 0.5)
                ty = self.y - pad_y - 7.5
                for line in wrapped_cols[c]:
                    self.text(cx + pad_x, ty, line, font=font, size=font_size, color_hex=fg_hex)
                    ty -= line_h
                cx += col_widths[c]
            self.y = y_bot

        hdr_wrapped, hdr_h = measure_row(headers, "F2")
        self.ensure_space(hdr_h + 26.0)
        render_row(hdr_wrapped, hdr_h, "#0F172A", "#F8FAFC", "F2")

        for r_idx, r in enumerate(data_rows):
            r_wrapped, r_h = measure_row(r, "F1")
            if self.y - r_h < MARGIN_B:
                self._new_page()
                render_row(hdr_wrapped, hdr_h, "#0F172A", "#F8FAFC", "F2")
            bg = "#FFFFFF" if r_idx % 2 == 0 else "#F8FAFC"
            render_row(r_wrapped, r_h, bg, "#1E293B", "F1")
        self.y -= 8.0

    def finalize_headers_footers(self) -> None:
        total = len(self.pages)
        for idx, page in enumerate(self.pages, start=1):
            extra_cmds: List[str] = []
            if idx > 1:
                r, g, b = rgb("#64748B")
                extra_cmds.append(
                    f"BT /F1 7.80 Tf {r:.3f} {g:.3f} {b:.3f} rg 1 0 0 1 {MARGIN_L:.2f} {PAGE_H - 32.0:.2f} Tm "
                    f"({pdf_escape('Icynigma.ai [R.I] v2.1 FROSTBITE -- Manus Web App Master Guide')}) Tj ET"
                )
                lr, lg, lb = rgb("#CBD5E1")
                extra_cmds.append(
                    f"0.50 w {lr:.3f} {lg:.3f} {lb:.3f} RG {MARGIN_L:.2f} {PAGE_H - 38.0:.2f} m {MARGIN_L + CONTENT_W:.2f} {PAGE_H - 38.0:.2f} l S"
                )
            fr, fg, fb = rgb("#CBD5E1")
            extra_cmds.append(f"0.50 w {fr:.3f} {fg:.3f} {fb:.3f} RG {MARGIN_L:.2f} 38.00 m {MARGIN_L + CONTENT_W:.2f} 38.00 l S")
            tr, tg, tb = rgb("#64748B")
            extra_cmds.append(
                f"BT /F1 8.00 Tf {tr:.3f} {tg:.3f} {tb:.3f} rg 1 0 0 1 {MARGIN_L:.2f} 25.00 Tm "
                f"({pdf_escape('Repository: Icynigma.ai-LABS | Web Edition (web-app/) & Android Companion (app/)')}) Tj ET"
            )
            page_lbl = f"Page {idx} of {total}"
            px = MARGIN_L + CONTENT_W - measure_text(page_lbl, "F2", 8.0)
            extra_cmds.append(
                f"BT /F2 8.00 Tf {tr:.3f} {tg:.3f} {tb:.3f} rg 1 0 0 1 {px:.2f} 25.00 Tm ({pdf_escape(page_lbl)}) Tj ET"
            )
            page.cmds = extra_cmds + page.cmds

    def build_pdf_bytes(self) -> bytes:
        self.finalize_headers_footers()
        objects: List[bytes] = []

        def add_obj(body: bytes) -> int:
            objects.append(body)
            return len(objects)

        # Reserve IDs: 1 Catalog, 2 Pages, 3..6 Fonts
        objects = [b"", b"", b"", b"", b"", b""]
        f1 = 3
        f2 = 4
        f3 = 5
        f4 = 6
        objects[f1 - 1] = b"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>"
        objects[f2 - 1] = b"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>"
        objects[f3 - 1] = b"<< /Type /Font /Subtype /Type1 /BaseFont /Courier /Encoding /WinAnsiEncoding >>"
        objects[f4 - 1] = b"<< /Type /Font /Subtype /Type1 /BaseFont /Courier-Bold /Encoding /WinAnsiEncoding >>"

        page_ids: List[int] = []
        font_res = f"<< /F1 {f1} 0 R /F2 {f2} 0 R /F3 {f3} 0 R /F4 {f4} 0 R >>"
        for page in self.pages:
            stream_raw = ("\n".join(page.cmds) + "\n").encode("latin-1")
            compressed = zlib.compress(stream_raw, level=9)
            content_obj = (
                f"<< /Length {len(compressed)} /Filter /FlateDecode >>\nstream\n".encode("ascii")
                + compressed
                + b"\nendstream"
            )
            content_id = add_obj(content_obj)
            page_obj = (
                f"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 {int(PAGE_W)} {int(PAGE_H)}] "
                f"/Resources << /Font {font_res} >> /Contents {content_id} 0 R >>"
            ).encode("ascii")
            page_ids.append(add_obj(page_obj))

        kids_ref = " ".join(f"{pid} 0 R" for pid in page_ids)
        objects[1] = f"<< /Type /Pages /Kids [ {kids_ref} ] /Count {len(page_ids)} >>".encode("ascii")
        objects[0] = b"<< /Type /Catalog /Pages 2 0 R >>"

        out = bytearray(b"%PDF-1.4\n%\xe2\xe3\xcf\xd3\n")
        offsets: List[int] = [0]
        for idx, obj in enumerate(objects, start=1):
            offsets.append(len(out))
            out.extend(f"{idx} 0 obj\n".encode("ascii"))
            out.extend(obj)
            out.extend(b"\nendobj\n")

        xref_pos = len(out)
        out.extend(f"xref\n0 {len(objects) + 1}\n".encode("ascii"))
        out.extend(b"0000000000 65535 f \n")
        for off in offsets[1:]:
            out.extend(f"{off:010d} 00000 n \n".encode("ascii"))
        out.extend(
            f"trailer\n<< /Size {len(objects) + 1} /Root 1 0 R >>\nstartxref\n{xref_pos}\n%%EOF\n".encode("ascii")
        )
        return bytes(out)


def render_markdown_to_pdf(md_text: str, out_paths: Sequence[str]) -> int:
    lines = md_text.splitlines()
    canvas = PdfCanvasBuilder()
    i = 0
    cover_done = False

    while i < len(lines):
        raw = lines[i]
        stripped = raw.strip()

        if not stripped or stripped == "---":
            i += 1
            continue

        # Cover title + metadata lines (allow leading blank lines before metadata block)
        if stripped.startswith("# ") and not cover_done:
            title = stripped[2:].strip()
            i += 1
            while i < len(lines) and not lines[i].strip():
                i += 1
            meta: List[str] = []
            while i < len(lines) and lines[i].strip() and lines[i].strip() != "---" and not lines[i].strip().startswith("#"):
                meta.append(lines[i].strip())
                i += 1
            canvas.draw_cover_banner(title, meta)
            cover_done = True
            continue

        # Fenced code block
        if stripped.startswith("```"):
            lang = stripped[3:].strip()
            i += 1
            code_lines: List[str] = []
            while i < len(lines) and not lines[i].strip().startswith("```"):
                code_lines.append(lines[i])
                i += 1
            i += 1  # skip closing ```
            canvas.draw_code_block(code_lines, lang)
            continue

        # Table
        if stripped.startswith("|") and i + 1 < len(lines) and lines[i + 1].strip().startswith("|"):
            tbl_lines: List[str] = []
            while i < len(lines) and lines[i].strip().startswith("|"):
                tbl_lines.append(lines[i].strip())
                i += 1
            parsed_rows: List[List[str]] = []
            for idx_r, row_str in enumerate(tbl_lines):
                if idx_r == 1 and re.match(r"^\|[\s:\-|]+\|$", row_str):
                    continue
                cells = [c.strip() for c in row_str.strip("|").split("|")]
                parsed_rows.append(cells)
            canvas.draw_table(parsed_rows)
            continue

        if stripped.startswith("## "):
            canvas.draw_h2(stripped[3:].strip())
            i += 1
            continue

        if stripped.startswith("### "):
            canvas.draw_h3(stripped[4:].strip())
            i += 1
            continue

        # Bullet / numbered lists
        m_num = re.match(r"^(\d+\.)\s+(.*)$", stripped)
        if m_num:
            canvas.draw_paragraph(m_num.group(2), indent=6.0, bullet=m_num.group(1))
            i += 1
            continue

        m_bul = re.match(r"^[-*]\s+(.*)$", stripped)
        if m_bul:
            indent = 16.0 if raw.startswith("  ") else 6.0
            canvas.draw_paragraph(m_bul.group(1), indent=indent, bullet="*")
            i += 1
            continue

        # Normal paragraph
        para_parts = [stripped]
        i += 1
        while i < len(lines):
            nxt = lines[i].strip()
            if (
                not nxt
                or nxt == "---"
                or nxt.startswith("#")
                or nxt.startswith("```")
                or nxt.startswith("|")
                or re.match(r"^(\d+\.|[-*])\s+", nxt)
            ):
                break
            para_parts.append(nxt)
            i += 1
        canvas.draw_paragraph(" ".join(para_parts))

    pdf_bytes = canvas.build_pdf_bytes()
    for p in out_paths:
        os.makedirs(os.path.dirname(os.path.abspath(p)), exist_ok=True)
        with open(p, "wb") as f:
            f.write(pdf_bytes)
    return len(canvas.pages)


def main() -> int:
    src_md = "docs/MANUS_WEB_APP_MASTER_GUIDE.md"
    out_repo_pdf = "docs/ICYNIGMA_MANUS_WEB_APP_MASTER_GUIDE.pdf"
    out_artifact_pdf = ".aistudio/artifacts/brain/47c3a996-3a7d-46ca-911d-9d22809dd7b1/ICYNIGMA_MANUS_WEB_APP_MASTER_GUIDE.pdf"
    if not os.path.exists(src_md):
        print(f"Missing {src_md}", file=sys.stderr)
        return 1
    with open(src_md, "r", encoding="utf-8") as f:
        md_text = f.read()
    pages = render_markdown_to_pdf(md_text, [out_repo_pdf, out_artifact_pdf])
    print(f"Generated {out_repo_pdf} and {out_artifact_pdf} ({pages} pages, {os.path.getsize(out_repo_pdf)} bytes)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
