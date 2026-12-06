package com.timerdar.farmCrm.ui.print;

import java.util.Locale;

public final class StickerPrintPage {

	private StickerPrintPage() {
	}

	public static String html(String contextPath, String token, int copies) {
		int count = Math.max(1, Math.min(StickerFormat.MAX_COPIES, copies));
		String src = contextPath + "/labels/image/" + token;
		String width = mm(StickerFormat.WIDTH_MM);
		String height = mm(StickerFormat.HEIGHT_MM);

		StringBuilder images = new StringBuilder(count * 96);
		for (int i = 0; i < count; i++) {
			images.append("<div class=\"label\"><img alt=\"\" src=\"").append(src).append("\"></div>\n");
		}

		return """
				<!DOCTYPE html>
				<html lang="ru">
				<head>
				<meta charset="utf-8">
				<title>Наклейки</title>
				<style>
				  @page { size: %s %s; margin: 0; }
				  html, body { margin: 0; padding: 0; }
				  .label {
				    width: %s;
				    height: %s;
				    overflow: hidden;
				    break-after: page;
				    page-break-after: always;
				  }
				  .label:last-child { break-after: auto; page-break-after: auto; }
				  img { width: %s; height: %s; display: block; }
				  .hint {
				    font: 14px/1.4 sans-serif;
				    color: #444;
				    margin: 16px;
				  }
				  @media screen {
				    body { background: #e6e6e6; }
				    .label {
				      margin: 12px auto;
				      box-shadow: 0 1px 4px rgba(0,0,0,.25);
				      background: white;
				    }
				  }
				  @media print { .hint { display: none; } }
				</style>
				</head>
				<body>
				<p class="hint">Наклеек: %d. Формат %s × %s. В диалоге печати выберите этот размер бумаги и масштаб 100%%.</p>
				%s
				<script>window.addEventListener('load', function () { window.print(); });</script>
				</body>
				</html>
				""".formatted(width, height, width, height, width, height, count, width, height, images);
	}

	private static String mm(double value) {
		return String.format(Locale.US, "%.0fmm", value);
	}
}
