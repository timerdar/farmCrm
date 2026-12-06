package com.timerdar.farmCrm.ui.print;

import com.timerdar.farmCrm.model.Product;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StickerRendererTest {

	private static final LocalDate DATE = LocalDate.of(2026, 12, 6);

	@Test
	void rendersBlankLabelVariants() throws Exception {
		StickerRenderer renderer = new StickerRenderer(new StickerContacts(
				"https://vk.com/-",
				"https://t.me/-",
				"+7 999 999-99-99"));
		Path dir = Path.of("target", "sticker-samples");
		Files.createDirectories(dir);

		write(dir, "name-date.png", renderer, new Product(1, "Сыр", 500, false, 3),
				new StickerOptions(false, false, true, DATE));
		write(dir, "price.png", renderer, new Product(2, "Мёд цветочный", 700, false, 8),
				new StickerOptions(true, false, true, DATE));
		write(dir, "weight.png", renderer, new Product(3, "Творог домашний", 350, true, 12),
				new StickerOptions(true, true, true, DATE));
		write(dir, "long.png", renderer, new Product(5, "Домашний творог из цельного молока деревенский", 1250, true, 4),
				new StickerOptions(true, true, true, DATE));
		write(dir, "no-date.png", renderer, new Product(4, "Сметана", 280, true, 6),
				new StickerOptions(true, true, false, null));

		String page = StickerPrintPage.html("", "11111111-1111-1111-1111-111111111111", 3);
		assertTrue(page.contains("@page { size: 90mm 60mm; margin: 0; }"));
		assertEquals(3, page.split("<img ", -1).length - 1);
	}

	private static void write(Path dir, String name, StickerRenderer renderer, Product product, StickerOptions options) throws Exception {
		byte[] png = renderer.render(product, options);
		assertEquals((byte) 0x89, png[0]);
		BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
		assertEquals(StickerRenderer.CANVAS_W, image.getWidth());
		assertEquals(StickerRenderer.CANVAS_H, image.getHeight());
		int white = image.getRGB(8, 8);
		assertEquals(0xFFFFFFFF, white);
		Files.write(dir.resolve(name), png);
	}
}
