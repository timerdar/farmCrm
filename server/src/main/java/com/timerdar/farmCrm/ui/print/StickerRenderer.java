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
	private static final Color HEADER_INK = new Color(120, 104, 96);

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
		int marginX = Math.round(110 * unit);
		int contentW = w - marginX * 2;

		int headerBottom = drawHeader(g, Math.round(56 * unit), w, unit);

		List<QrSlot> qrs = qrSlots();
		boolean phone = !contacts.phone().isBlank();
		int qr = qrPixelSize(unit, contentW, qrs.size());
		int footerH = footerHeight(g, unit, qr, !qrs.isEmpty(), phone);
		int footerTop = h - Math.round(48 * unit) - footerH;

		int middleTop = headerBottom + Math.round(6 * unit);
		int middleBottom = footerTop - Math.round(10 * unit);
		int middleH = Math.max(0, middleBottom - middleTop);

		float priceSize = 150f * unit;
		float fieldSize = 98f * unit;
		boolean handwrittenPrice = product.isWeighed();
		for (int i = 0; i < 14 && fieldSize > 52f * unit; i++) {
			int meta = metaHeight(g, unit, priceSize, fieldSize, options.withPrice(), handwrittenPrice, options.withWeight());
			if (middleH - meta >= Math.round(200 * unit)) {
				break;
			}
			priceSize *= 0.92f;
			fieldSize *= 0.92f;
		}

		int nameToMeta = Math.round(22 * unit);
		int meta = metaHeight(g, unit, priceSize, fieldSize, options.withPrice(), handwrittenPrice, options.withWeight());
		int nameBudget = Math.max(0, middleH - meta - nameToMeta);

		float nameSize = fitNameSize(g, product.getName(), contentW, nameBudget, unit);
		if (options.withPrice() && !handwrittenPrice && nameSize + 6f < priceSize) {
			priceSize = Math.max(70f * unit, nameSize * 0.88f);
			fieldSize = Math.min(fieldSize, priceSize * 0.72f);
			meta = metaHeight(g, unit, priceSize, fieldSize, options.withPrice(), false, options.withWeight());
			nameBudget = Math.max(0, middleH - meta - nameToMeta);
			nameSize = fitNameSize(g, product.getName(), contentW, nameBudget, unit);
		}

		Font nameFont = bold.deriveFont(nameSize);
		List<String> nameLines = wrap(g, product.getName(), nameFont, contentW);
		int nameBlockH = Math.max(1, nameLines.size()) * g.getFontMetrics(nameFont).getHeight();
		int stackH = nameBlockH + nameToMeta + meta;
		int stackTop = middleTop + Math.max(0, (middleH - stackH) / 2);
		drawCenteredLines(g, nameLines, nameFont, marginX, contentW, stackTop);
		drawMeta(g, stackTop + nameBlockH + nameToMeta, w, unit, product, options, priceSize, fieldSize);
		drawFooter(g, footerTop, w, contentW, unit, qr, qrs, phone);
	}

	private int drawHeader(Graphics2D g, int y, int width, float unit) {
		float size = 46f * unit;
		Font font = regular.deriveFont(size);
		int maxW = (int) (width * 0.9);
		FontMetrics fm = g.getFontMetrics(font);
		while (fm.stringWidth(HEADER) > maxW && size > 28f * unit) {
			size -= 1f;
			font = regular.deriveFont(size);
			fm = g.getFontMetrics(font);
		}
		g.setFont(font);
		g.setColor(HEADER_INK);
		int x = (width - fm.stringWidth(HEADER)) / 2;
		g.drawString(HEADER, x, y + fm.getAscent());
		return y + fm.getHeight();
	}

	private void drawMeta(Graphics2D g, int y, int width, float unit, Product product, StickerOptions options,
						  float priceSize, float fieldSize) {
		boolean handwrittenPrice = product.isWeighed();
		Font fieldFont = bold.deriveFont(fieldSize);
		BlankRow row = blankRow(g, fieldFont, width, unit, options.withPrice() && handwrittenPrice, options.withWeight());
		if (options.withPrice()) {
			if (handwrittenPrice) {
				y = drawBlankField(g, fieldFont, y, unit, "Сумма", "руб", row);
			} else {
				Font font = bold.deriveFont(priceSize);
				y = drawCenteredLines(g, List.of(priceText(product)), font, 0, width, y);
			}
			y += Math.round(16 * unit);
		}
		if (options.withWeight()) {
			y = drawBlankField(g, fieldFont, y, unit, "Вес", "кг", row);
			y += Math.round(14 * unit);
		}
		if (options.withDate()) {
			Font dateFont = bold.deriveFont(fieldSize * 0.92f);
			drawCenteredLines(g, List.of(dateText(options.date())), dateFont, 0, width, y);
		}
	}

	private int metaHeight(Graphics2D g, float unit, float priceSize, float fieldSize,
						   boolean price, boolean handwrittenPrice, boolean weight) {
		int height = 0;
		if (price) {
			float size = handwrittenPrice ? fieldSize : priceSize;
			height += g.getFontMetrics(bold.deriveFont(size)).getHeight();
			height += Math.round(16 * unit);
		}
		if (weight) {
			height += g.getFontMetrics(bold.deriveFont(fieldSize)).getHeight();
			height += Math.round(14 * unit);
		}
		height += g.getFontMetrics(bold.deriveFont(fieldSize * 0.92f)).getHeight();
		return height;
	}

	private BlankRow blankRow(Graphics2D g, Font font, int canvasW, float unit, boolean price, boolean weight) {
		g.setFont(font);
		FontMetrics fm = g.getFontMetrics();
		int labelW = 0;
		int unitW = 0;
		if (price) {
			labelW = Math.max(labelW, fm.stringWidth("Цена"));
			unitW = Math.max(unitW, fm.stringWidth("руб"));
		}
		if (weight) {
			labelW = Math.max(labelW, fm.stringWidth("Вес"));
			unitW = Math.max(unitW, fm.stringWidth("кг"));
		}
		int gap = Math.round(18 * unit);
		int lineW = Math.round(canvasW * 0.38f);
		int total = labelW + gap + lineW + gap + unitW;
		return new BlankRow((canvasW - total) / 2, labelW, gap, lineW);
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
							List<QrSlot> qrs, boolean phone) {
		int y = top;
		if (!qrs.isEmpty()) {
			int gap = Math.round(qrs.size() == 1 ? 0 : 80 * unit);
			int rowW = qrSize * qrs.size() + gap * (qrs.size() - 1);
			int x = (canvasW - rowW) / 2;
			Font captionFont = regular.deriveFont(34f * unit);
			FontMetrics captionFm = g.getFontMetrics(captionFont);
			for (QrSlot slot : qrs) {
				drawQr(g, slot.link(), x, y, qrSize);
				g.setFont(captionFont);
				g.setColor(INK);
				int captionX = x + (qrSize - captionFm.stringWidth(slot.caption())) / 2;
				g.drawString(slot.caption(), captionX, y + qrSize + Math.round(6 * unit) + captionFm.getAscent());
				x += qrSize + gap;
			}
			y += qrSize + Math.round(6 * unit) + captionFm.getHeight();
			y += Math.round(12 * unit);
		}
		if (phone) {
			Font phoneFont = bold.deriveFont(54f * unit);
			int maxW = (int) (contentW * 0.92);
			FontMetrics fm = g.getFontMetrics(phoneFont);
			float size = 54f * unit;
			while (fm.stringWidth(contacts.phone()) > maxW && size > 28f * unit) {
				size -= 1f;
				phoneFont = bold.deriveFont(size);
				fm = g.getFontMetrics(phoneFont);
			}
			drawCenteredLines(g, List.of(contacts.phone()), phoneFont, 0, canvasW, y);
		}
	}

	private int footerHeight(Graphics2D g, float unit, int qrSize, boolean qr, boolean phone) {
		int height = 0;
		if (qr) {
			FontMetrics captionFm = g.getFontMetrics(regular.deriveFont(34f * unit));
			height += qrSize + Math.round(6 * unit) + captionFm.getHeight();
		}
		if (phone) {
			if (qr) {
				height += Math.round(12 * unit);
			}
			height += g.getFontMetrics(bold.deriveFont(54f * unit)).getHeight();
		}
		return height;
	}

	private int qrPixelSize(float unit, int contentW, int count) {
		if (count <= 0) {
			return 0;
		}
		int byHeight = Math.round(400 * unit);
		int gap = count == 1 ? 0 : Math.round(80 * unit);
		int byWidth = (contentW - gap * (count - 1)) / count;
		return Math.max(Math.round(120 * unit), Math.min(byHeight, byWidth));
	}

	private List<QrSlot> qrSlots() {
		List<QrSlot> slots = new ArrayList<>(2);
		if (!contacts.vkUrl().isBlank()) {
			slots.add(new QrSlot("ВК", contacts.vkUrl()));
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

	private float fitNameSize(Graphics2D g, String name, int maxWidth, int maxHeight, float unit) {
		float min = 42f * unit;
		if (maxHeight <= 0) {
			return min;
		}
		float size = Math.min(460f * unit, Math.max(min, maxHeight * 0.78f));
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

	private record BlankRow(int x, int labelW, int gap, int lineW) {
	}
}
