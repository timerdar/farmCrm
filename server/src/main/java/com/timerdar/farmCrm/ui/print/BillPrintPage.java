package com.timerdar.farmCrm.ui.print;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public final class BillPrintPage {

	/** Пустое поле сверху листа, чтобы после разделения скрепить стопку. */
	static final double STAPLE_MM = 14;

	private static final double SIDE_MM = 3;
	private static final int FONT_PT = 22;
	private static final double LINE_MM = 6.6;
	private static final int CHARS_PER_LINE = 26;

	/** Две пустые строки подряд. Одна пустая строка остаётся отступом внутри чека. */
	private static final Pattern PAGE_BREAK = Pattern.compile("(?:\\n[ \\t]*){2,}\\n");

	private BillPrintPage() {
	}

	public static List<String> splitCustomers(String text) {
		if (text == null || text.isBlank()) {
			return List.of();
		}
		String normalized = text.replace("\r\n", "\n").replace('\r', '\n').strip();
		List<String> pages = new ArrayList<>();
		for (String part : PAGE_BREAK.split(normalized)) {
			String block = part.strip();
			if (!block.isEmpty()) {
				pages.add(block);
			}
		}
		return pages;
	}

	public static String html(String text) {
		List<String> pages = splitCustomers(text);
		if (pages.isEmpty()) {
			pages = List.of("");
		}
		String width = mm(StickerFormat.WIDTH_MM);
		String height = mm(pageHeight(pages));
		String staple = mm(STAPLE_MM);
		String side = mm(SIDE_MM);

		StringBuilder body = new StringBuilder(pages.size() * 128);
		for (String page : pages) {
			body.append("<div class=\"bill\">").append(escape(page)).append("</div>\n");
		}

		return """
				<!DOCTYPE html>
				<html lang="ru">
				<head>
				<meta charset="utf-8">
				<title>Чеки доставки</title>
				<style>
				  @page { size: %s %s; margin: 0; }
				  html, body { margin: 0; padding: 0; }
				  .bill {
				    box-sizing: border-box;
				    width: %s;
				    height: %s;
				    padding: %s %s 3mm;
				    overflow: hidden;
				    white-space: pre-wrap;
				    overflow-wrap: anywhere;
				    word-break: break-word;
				    font: %dpt/1.25 Arial, "DejaVu Sans", sans-serif;
				    color: #111;
				    border-bottom: 0.6mm solid #000;
				    break-after: page;
				    page-break-after: always;
				  }
				  .bill:last-child { break-after: auto; page-break-after: auto; }
				  .hint {
				    font: 14px/1.4 sans-serif;
				    color: #444;
				    margin: 16px;
				  }
				  @media screen {
				    body { background: #e6e6e6; }
				    .bill {
				      margin: 12px auto;
				      box-shadow: 0 1px 4px rgba(0,0,0,.25);
				      background: white;
				    }
				  }
				  @media print { .hint { display: none; } }
				</style>
				</head>
				<body>
				<p class="hint">Листов: %d. Ширина %s, как у наклеек. В диалоге печати выберите этот размер бумаги и масштаб 100%%. Сверху каждого листа оставлено пустое поле для скрепки.</p>
				%s
				<script>window.addEventListener('load', function () { window.print(); });</script>
				</body>
				</html>
				""".formatted(width, height, width, height, staple, side, FONT_PT, pages.size(), width, body);
	}

	static double pageHeight(List<String> pages) {
		int maxLines = 1;
		for (String page : pages) {
			maxLines = Math.max(maxLines, visualLines(page));
		}
		double height = STAPLE_MM + 4 + maxLines * LINE_MM;
		return Math.max(StickerFormat.HEIGHT_MM, Math.ceil(height));
	}

	private static int visualLines(String block) {
		int lines = 0;
		for (String line : block.split("\n", -1)) {
			int length = Math.max(1, line.length());
			lines += (length + CHARS_PER_LINE - 1) / CHARS_PER_LINE;
		}
		return Math.max(1, lines);
	}

	private static String escape(String text) {
		return text.replace("&", "&amp;")
				.replace("<", "&lt;")
				.replace(">", "&gt;");
	}

	private static String mm(double value) {
		return String.format(Locale.US, "%.0fmm", value);
	}
}
