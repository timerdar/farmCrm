package com.timerdar.farmCrm.ui.print;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.timerdar.farmCrm.model.Product;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Component
public class StickerRenderer {

	static final int CANVAS_W = 2560;
	static final int CANVAS_H = 1706;

	private static final String HEADER = "Вкусно все! Из деревни с любовью!";
	private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

	private static final Color INK = new Color(28, 24, 22);
	private static final Color HEADER_INK = new Color(62, 48, 42);

	private final StickerContacts contacts;
	private final Font regular;
	private final Font bold;

	public StickerRenderer(StickerContacts contacts) {
		this.contacts = contacts;
		try {
			this.regular = loadFont("/fonts/DejaVuSans.ttf");
			this.bold = loadFont("/fonts/DejaVuSans-Bold.ttf");
		} catch (IOException | FontFormatException e) {
			throw new IllegalStateException("Не удалось загрузить шрифт наклейки", e);
		}
	}

	public byte[] render(Product product, StickerOptions options) {
		BufferedImage canvas = new BufferedImage(CANVAS_W, CANVAS_H, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = canvas.createGraphics();
		try {
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
			g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
			g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
			g.setColor(Color.WHITE);
			g.fillRect(0, 0, CANVAS_W, CANVAS_H);
			drawContent(g, CANVAS_W, CANVAS_H, product, options);
		} finally {
			g.dispose();
		}
		try {
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			ImageIO.write(canvas, "png", out);
			return out.toByteArray();
		} catch (IOException e) {
			throw new IllegalStateException("Не удалось собрать изображение наклейки", e);
		}
	}

	private void drawContent(Graphics2D g, int w, int h, Product product, StickerOptions options) {
		float unit = w / 2560f;
		int marginX = Math.round(96 * unit);
		int contentW = w - marginX * 2;
		int topPad = Math.round(36 * unit);
		int bottomPad = Math.round(32 * unit);
		int minGap = Math.round(18 * unit);

		List<QrSlot> qrs = qrSlots();
		boolean phone = !contacts.phone().isBlank();
		int qr = qrPixelSize(unit, contentW, qrs.size());
		float phoneSize = 88f * unit;
		float headerSize = fitHeaderSize(g, w, unit);
		int headerH = g.getFontMetrics(bold.deriveFont(headerSize)).getHeight();
		int footerH = footerHeight(g, unit, qr, !qrs.isEmpty(), phone, phoneSize, options, product.isWeighed());

		float fieldSize = 84f * unit;
		int nameToMeta = Math.round(18 * unit);
		float nameCap = 230f * unit;

		for (int i = 0; i < 12; i++) {
			int meta = metaHeight(g, unit, fieldSize, options);
			int reserved = topPad + headerH + minGap + nameToMeta + meta + minGap + footerH + bottomPad;
			int nameRoom = h - reserved;
			if (nameRoom >= Math.round(150 * unit) || fieldSize <= 56f * unit) {
				break;
			}
			fieldSize *= 0.92f;
			nameCap *= 0.94f;
		}

		int meta = metaHeight(g, unit, fieldSize, options);
		int reserved = topPad + headerH + minGap + nameToMeta + meta + minGap + footerH + bottomPad;
		int nameRoom = Math.max(Math.round(80 * unit), h - reserved);
		float nameSize = fitNameSize(g, product.getName(), contentW, nameRoom, unit, nameCap);

		Font nameFont = bold.deriveFont(nameSize);
		List<String> nameLines = wrap(g, product.getName(), nameFont, contentW);
		int nameH = Math.max(1, nameLines.size()) * g.getFontMetrics(nameFont).getHeight();

		int footerTop = h - bottomPad - footerH;
		int regionTop = topPad + headerH + minGap;
		int regionBottom = footerTop - minGap;
		int infoH = nameH + (meta > 0 ? nameToMeta + meta : 0);
		int slack = Math.max(0, regionBottom - regionTop - infoH);
		int infoTop = regionTop + slack / 3;

		drawHeader(g, topPad, w, headerSize);
		drawCenteredLines(g, nameLines, nameFont, marginX, contentW, infoTop);
		if (meta > 0) {
			drawMeta(g, infoTop + nameH + nameToMeta, w, unit, options, fieldSize);
		}
		drawFooter(g, footerTop, w, contentW, unit, qr, qrs, phone, phoneSize, product, options);
	}

	private float fitHeaderSize(Graphics2D g, int width, float unit) {
		float size = 86f * unit;
		int maxW = (int) (width * 0.92);
		Font font = bold.deriveFont(size);
		FontMetrics fm = g.getFontMetrics(font);
		while (fm.stringWidth(HEADER) > maxW && size > 52f * unit) {
			size -= 1f;
			font = bold.deriveFont(size);
			fm = g.getFontMetrics(font);
		}
		return size;
	}

	private int drawHeader(Graphics2D g, int y, int width, float size) {
		Font font = bold.deriveFont(size);
		g.setFont(font);
		g.setColor(HEADER_INK);
		FontMetrics fm = g.getFontMetrics();
		int x = (width - fm.stringWidth(HEADER)) / 2;
		g.drawString(HEADER, x, y + fm.getAscent());
		return y + fm.getHeight();
	}

	private void drawMeta(Graphics2D g, int y, int width, float unit, StickerOptions options, float fieldSize) {
		if (options.withDate()) {
			Font dateFont = bold.deriveFont(fieldSize * 0.92f);
			drawCenteredLines(g, List.of(dateText(options.date())), dateFont, 0, width, y);
		}
	}

	private int metaHeight(Graphics2D g, float unit, float fieldSize, StickerOptions options) {
		if (!options.withDate()) {
			return 0;
		}
		return g.getFontMetrics(bold.deriveFont(fieldSize * 0.92f)).getHeight();
	}

	private boolean hasBlankFields(StickerOptions options) {
		return options.withPrice() || options.withWeight();
	}

	private float blankFieldSize(Graphics2D g, float unit, int columnH, StickerOptions options, boolean handwrittenPrice) {
		if (!hasBlankFields(options) || columnH <= 0) {
			return 0f;
		}
		float size = 136f * unit;
		while (size > 78f * unit && blankFieldsHeight(g, unit, size, options, handwrittenPrice) > columnH) {
			size *= 0.94f;
		}
		return size;
	}

	private int blankFieldsHeight(Graphics2D g, float unit, float size, StickerOptions options, boolean handwrittenPrice) {
		int rows = 0;
		if (options.withPrice()) {
			rows++;
		}
		if (options.withWeight()) {
			rows++;
		}
		if (rows == 0) {
			return 0;
		}
		int rowH = g.getFontMetrics(bold.deriveFont(size)).getHeight();
		int gap = Math.round(18 * unit);
		return rows * rowH + (rows - 1) * gap;
	}

	private BlankRow blankRow(Graphics2D g, Font font, int columnX, int columnW, float unit, boolean price, boolean weight) {
		g.setFont(font);
		FontMetrics fm = g.getFontMetrics();
		int labelW = 0;
		int unitW = 0;
		if (price) {
			labelW = Math.max(labelW, fm.stringWidth("Сумма"));
			unitW = Math.max(unitW, fm.stringWidth("руб"));
		}
		if (weight) {
			labelW = Math.max(labelW, fm.stringWidth("Вес"));
			unitW = Math.max(unitW, fm.stringWidth("кг"));
		}
		int gap = Math.round(14 * unit);
		int lineW = Math.round(340 * unit);
		int total = labelW + gap + lineW + gap + unitW;
		int minLine = Math.round(120 * unit);
		while (total > columnW && lineW > minLine) {
			lineW -= Math.round(8 * unit);
			total = labelW + gap + lineW + gap + unitW;
		}
		int x = columnX + Math.max(0, (columnW - total) / 2);
		return new BlankRow(x, labelW, gap, lineW);
	}

	private int drawBlankField(Graphics2D g, Font font, int y, float unit, String label, String unitText, BlankRow row) {
		g.setFont(font);
		g.setColor(INK);
		FontMetrics fm = g.getFontMetrics();
		int baseline = y + fm.getAscent();
		g.drawString(label, row.x() + row.labelW() - fm.stringWidth(label), baseline);
		int lineLeft = row.x() + row.labelW() + row.gap();
		int lineY = baseline + Math.round(5 * unit);
		g.setStroke(new BasicStroke(Math.max(2.5f, 3.4f * unit), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		g.drawLine(lineLeft, lineY, lineLeft + row.lineW(), lineY);
		g.drawString(unitText, lineLeft + row.lineW() + row.gap(), baseline);
		return y + fm.getHeight();
	}

	private String dateText(LocalDate date) {
		if (date == null) {
			return "Дата:";
		}
		return "Дата: " + DATE_FORMAT.format(date);
	}

	private void drawFooter(Graphics2D g, int top, int canvasW, int contentW, float unit, int qrSize,
							List<QrSlot> qrs, boolean phone, float phoneSize, Product product, StickerOptions options) {
		int side = Math.round(44 * unit);
		int captionGap = Math.round(6 * unit);
		boolean handwrittenPrice = product.isWeighed();
		float blankSize = blankFieldSize(g, unit, qrSize, options, handwrittenPrice);
		Font captionFont = bold.deriveFont(68f * unit);
		FontMetrics captionFm = g.getFontMetrics(captionFont);
		PhoneLine phoneLine = phoneLine(g, canvasW, contentW, unit, qrSize, side, qrs.size(), phone, phoneSize);

		int textTop = qrs.isEmpty() ? top : top + qrSize + captionGap;
		int baseline = textTop + Math.max(captionFm.getAscent(), phoneLine == null ? 0 : phoneLine.metrics().getAscent());

		if (qrs.size() >= 2) {
			int[] xs = {side, canvasW - side - qrSize};
			for (int i = 0; i < 2; i++) {
				drawQr(g, qrs.get(i).link(), xs[i], top, qrSize);
				drawCaption(g, captionFont, captionFm, qrs.get(i).caption(), xs[i], qrSize, baseline, canvasW, unit);
			}
			drawBlankFields(g, top, xs[0] + qrSize, xs[1] - (xs[0] + qrSize), qrSize, unit, blankSize, product, options, handwrittenPrice);
		} else if (qrs.size() == 1) {
			int x = (canvasW - qrSize) / 2;
			drawQr(g, qrs.get(0).link(), x, top, qrSize);
			drawCaption(g, captionFont, captionFm, qrs.get(0).caption(), x, qrSize, baseline, canvasW, unit);
			drawBlankFields(g, top, marginOf(canvasW), canvasW - marginOf(canvasW) * 2, qrSize, unit, blankSize, product, options, handwrittenPrice);
		} else {
			drawBlankFields(g, top, marginOf(canvasW), canvasW - marginOf(canvasW) * 2, qrSize, unit, blankSize, product, options, handwrittenPrice);
		}

		if (phoneLine != null) {
			g.setFont(phoneLine.font());
			g.setColor(INK);
			String text = phoneText();
			int x = (canvasW - phoneLine.metrics().stringWidth(text)) / 2;
			g.drawString(text, x, baseline);
		}
	}

	private int marginOf(int canvasW) {
		return Math.round(canvasW * 0.08f);
	}

	private void drawBlankFields(Graphics2D g, int top, int columnX, int columnW, int columnH, float unit,
								 float blankSize, Product product, StickerOptions options, boolean handwrittenPrice) {
		if (blankSize <= 0f || columnW <= 0 || !hasBlankFields(options)) {
			return;
		}
		Font font = bold.deriveFont(blankSize);
		int rowH = g.getFontMetrics(font).getHeight();
		int gap = Math.round(18 * unit);
		int sumY = top + Math.max(0, (columnH - (rowH * 2 + gap)) / 2);
		int weightY = sumY + rowH + gap;
		boolean sum = options.withPrice() && handwrittenPrice;
		boolean printed = options.withPrice() && !handwrittenPrice;
		boolean weight = options.withWeight();
		if (sum) {
			BlankRow row = blankRow(g, font, columnX, columnW, unit, true, weight);
			drawBlankField(g, font, sumY, unit, "Сумма", "руб", row);
		} else if (printed) {
			drawCenteredLines(g, List.of(priceText(product)), font, columnX, columnW, sumY);
		}
		if (weight) {
			BlankRow row = blankRow(g, font, columnX, columnW, unit, sum, true);
			drawBlankField(g, font, weightY, unit, "Вес", "кг", row);
		}
	}

	private void drawCaption(Graphics2D g, Font font, FontMetrics fm, String caption, int qrX, int qrSize,
							 int baseline, int canvasW, float unit) {
		g.setFont(font);
		g.setColor(INK);
		int width = fm.stringWidth(caption);
		int x = qrX + (qrSize - width) / 2;
		int pad = Math.round(8 * unit);
		x = Math.max(pad, Math.min(x, canvasW - width - pad));
		g.drawString(caption, x, baseline);
	}

	private PhoneLine phoneLine(Graphics2D g, int canvasW, int contentW, float unit, int qrSize, int side,
								int qrCount, boolean phone, float phoneSize) {
		if (!phone) {
			return null;
		}
		float size = phoneSize;
		Font font = bold.deriveFont(size);
		int maxW = qrCount >= 2
				? canvasW - 2 * (side + qrSize + Math.round(28 * unit))
				: (int) (contentW * 0.92);
		FontMetrics fm = g.getFontMetrics(font);
		String text = phoneText();
		while (fm.stringWidth(text) > maxW && size > 36f * unit) {
			size -= 1f;
			font = bold.deriveFont(size);
			fm = g.getFontMetrics(font);
		}
		return new PhoneLine(font, fm);
	}

	private String phoneText() {
		return "WhatsApp: " + contacts.phone();
	}

	private int footerHeight(Graphics2D g, float unit, int qrSize, boolean qr, boolean phone, float phoneSize,
							 StickerOptions options, boolean handwrittenPrice) {
		FontMetrics captionFm = g.getFontMetrics(bold.deriveFont(68f * unit));
		FontMetrics phoneFm = g.getFontMetrics(bold.deriveFont(phoneSize));
		int captionGap = Math.round(6 * unit);
		int fieldsH = blankFieldsHeight(g, unit, blankFieldSize(g, unit, qrSize, options, handwrittenPrice), options, handwrittenPrice);
		int column = Math.max(qr ? qrSize : 0, fieldsH);
		int textH = 0;
		if (qr || phone) {
			textH = captionGap + Math.max(qr ? captionFm.getHeight() : 0, phone ? phoneFm.getHeight() : 0);
		}
		return column + textH;
	}

	private int qrPixelSize(float unit, int contentW, int count) {
		if (count <= 0) {
			return 0;
		}
		int byHeight = Math.round(490 * unit);
		int gap = count == 1 ? 0 : Math.round(72 * unit);
		int byWidth = (contentW - gap * (count - 1)) / count;
		return Math.max(Math.round(140 * unit), Math.min(byHeight, byWidth));
	}

	private List<QrSlot> qrSlots() {
		List<QrSlot> slots = new ArrayList<>(2);
		if (!contacts.vkUrl().isBlank()) {
			slots.add(new QrSlot("VK", contacts.vkUrl()));
		}
		if (!contacts.telegramUrl().isBlank()) {
			slots.add(new QrSlot("Telegram", contacts.telegramUrl()));
		}
		return slots;
	}

	private void drawQr(Graphics2D g, String content, int x, int y, int size) {
		Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
		hints.put(EncodeHintType.MARGIN, 1);
		hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
		hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
		BitMatrix matrix;
		try {
			matrix = new QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 0, 0, hints);
		} catch (WriterException e) {
			throw new IllegalStateException("Не удалось собрать QR-код", e);
		}
		int modules = matrix.getWidth();
		BufferedImage qr = new BufferedImage(modules, modules, BufferedImage.TYPE_INT_RGB);
		for (int my = 0; my < modules; my++) {
			for (int mx = 0; mx < modules; mx++) {
				qr.setRGB(mx, my, matrix.get(mx, my) ? 0xFF1C1816 : 0xFFFFFFFF);
			}
		}
		Object previous = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
		g.drawImage(qr, x, y, size, size, null);
		if (previous != null) {
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, previous);
		}
	}

	private float fitNameSize(Graphics2D g, String name, int maxWidth, int maxHeight, float unit, float cap) {
		float min = 48f * unit;
		if (maxHeight <= 0) {
			return min;
		}
		float size = Math.min(cap, Math.max(min, maxHeight * 0.72f));
		while (size > min) {
			Font font = bold.deriveFont(size);
			List<String> lines = wrap(g, name, font, maxWidth);
			FontMetrics fm = g.getFontMetrics(font);
			boolean widthOk = lines.stream().allMatch(line -> fm.stringWidth(line) <= maxWidth);
			int height = lines.size() * fm.getHeight();
			if (widthOk && height <= maxHeight && lines.size() <= 4) {
				return size;
			}
			size -= 2f;
		}
		return min;
	}

	private int drawCenteredLines(Graphics2D g, List<String> lines, Font font, int boxX, int boxW, int y) {
		g.setFont(font);
		g.setColor(INK);
		FontMetrics fm = g.getFontMetrics();
		int baseline = y + fm.getAscent();
		for (String line : lines) {
			int x = boxX + (boxW - fm.stringWidth(line)) / 2;
			g.drawString(line, x, baseline);
			baseline += fm.getHeight();
		}
		return y + fm.getHeight() * lines.size();
	}

	private String priceText(Product product) {
		return group(product.getCost()) + " руб";
	}

	private static String group(int value) {
		String digits = Integer.toString(Math.abs(value));
		StringBuilder grouped = new StringBuilder();
		for (int i = 0; i < digits.length(); i++) {
			if (i > 0 && (digits.length() - i) % 3 == 0) {
				grouped.append('\u202f');
			}
			grouped.append(digits.charAt(i));
		}
		return value < 0 ? "-" + grouped : grouped.toString();
	}

	private List<String> wrap(Graphics2D g, String text, Font font, int maxWidth) {
		String source = text == null ? "" : text.trim();
		if (source.isEmpty()) {
			return List.of("");
		}
		g.setFont(font);
		FontMetrics fm = g.getFontMetrics();
		List<String> lines = new ArrayList<>();
		StringBuilder line = new StringBuilder();
		for (String word : source.split("\\s+")) {
			if (fm.stringWidth(word) > maxWidth) {
				if (!line.isEmpty()) {
					lines.add(line.toString());
					line.setLength(0);
				}
				lines.addAll(breakWord(word, fm, maxWidth));
				continue;
			}
			String candidate = line.isEmpty() ? word : line + " " + word;
			if (fm.stringWidth(candidate) <= maxWidth) {
				line.setLength(0);
				line.append(candidate);
			} else {
				lines.add(line.toString());
				line.setLength(0);
				line.append(word);
			}
		}
		if (!line.isEmpty()) {
			lines.add(line.toString());
		}
		return lines;
	}

	private List<String> breakWord(String word, FontMetrics fm, int maxWidth) {
		List<String> parts = new ArrayList<>();
		StringBuilder current = new StringBuilder();
		for (int i = 0; i < word.length(); i++) {
			current.append(word.charAt(i));
			if (fm.stringWidth(current.toString()) > maxWidth) {
				current.setLength(current.length() - 1);
				if (!current.isEmpty()) {
					parts.add(current.toString());
				}
				current.setLength(0);
				current.append(word.charAt(i));
			}
		}
		if (!current.isEmpty()) {
			parts.add(current.toString());
		}
		return parts;
	}

	private static Font loadFont(String path) throws IOException, FontFormatException {
		try (InputStream in = StickerRenderer.class.getResourceAsStream(path)) {
			if (in == null) {
				throw new IOException(path + " не найден");
			}
			return Font.createFont(Font.TRUETYPE_FONT, in);
		}
	}

	private record QrSlot(String caption, String link) {
	}

	private record PhoneLine(Font font, FontMetrics metrics) {
	}

	private record BlankRow(int x, int labelW, int gap, int lineW) {
	}
}
