package com.timerdar.farmCrm.ui.print;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BillPrintPageTest {

	@Test
	void keepsSpacingInsideACustomerAndStartsANewSheetAfterTwoBlankLines() {
		String text = """
				Иван

				+7 900
				ул. Ленина

				Молоко 2 шт 100 руб

				Сумма заказа: 100 руб.


				Петр

				+7 901
				ул. Мира

				Хлеб 1 шт 50 руб

				Сумма заказа: 50 руб.


				Аналитика по доставке:
				Молоко | 2.0 шт | 100.0 руб | 67%

				Общая сумма доставки: 150 руб. Молодцы! Хорошая работа!
				""";

		List<String> pages = BillPrintPage.splitCustomers(text);

		assertEquals(3, pages.size());
		assertTrue(pages.get(0).startsWith("Иван\n\n+7 900"));
		assertTrue(pages.get(0).contains("ул. Ленина\n\nМолоко 2 шт 100 руб"));
		assertTrue(pages.get(0).contains("Молоко 2 шт 100 руб\n\nСумма заказа: 100 руб."));
		assertTrue(pages.get(1).startsWith("Петр"));
		assertTrue(pages.get(2).startsWith("Аналитика"));
		assertTrue(pages.get(2).contains("Общая сумма"));
	}

	@Test
	void printPageUsesStickerWidthAndOneSheetPerCustomer() {
		String html = BillPrintPage.html("Анна\nХлеб 1 шт 40 руб\n\n\nБорис\nСыр 1 шт 80 руб");

		assertTrue(html.contains("@page sheet0 { size: 90mm"));
		assertTrue(html.contains("@page sheet1 { size: 90mm"));
		assertTrue(html.contains("width: 90mm"));
		assertTrue(html.contains("padding: " + (int) BillPrintPage.STAPLE_MM + "mm"));
		assertTrue(html.contains("white-space: pre-wrap"));
		assertTrue(html.contains("border-top: 0.6mm solid #000"));
		assertTrue(html.contains("window.print()"));
		assertEquals(2, html.split("class=\"bill ", -1).length - 1);
		assertTrue(html.contains("Анна"));
		assertTrue(html.contains("Борис"));
		assertFalse(html.contains("<script>Анна"));
	}

	@Test
	void longBillGrowsBeyondTheMinimumSheet() {
		StringBuilder text = new StringBuilder("Короткий\nХлеб 1 шт 40 руб\n\n\nДлинный\n");
		for (int i = 0; i < 15; i++) {
			text.append("Домашний творог из цельного молока ").append(i).append(" 0.5 кг 2 шт 350 руб\n");
		}

		String html = BillPrintPage.html(text.toString());

		assertTrue(html.contains("@page sheet0 { size: 90mm " + (int) StickerFormat.HEIGHT_MM + "mm;"));
		assertFalse(html.contains("@page sheet1 { size: 90mm " + (int) StickerFormat.HEIGHT_MM + "mm;"));
	}

	@Test
	void escapesMarkupFromTheTextArea() {
		String html = BillPrintPage.html("Имя <script>alert(1)</script> & Ко");

		assertTrue(html.contains("Имя &lt;script&gt;alert(1)&lt;/script&gt; &amp; Ко"));
		assertFalse(html.contains("<script>alert"));
	}
}
