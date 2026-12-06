package com.timerdar.farmCrm.ui.print;

import com.timerdar.farmCrm.model.Product;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.server.VaadinServletRequest;
import com.vaadin.flow.server.streams.DownloadHandler;
import com.vaadin.flow.server.streams.DownloadResponse;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.util.Locale;

@Component
public class StickerPrintDialog {

	private final StickerRenderer renderer;
	private final StickerPrintStore store;

	public StickerPrintDialog(StickerRenderer renderer, StickerPrintStore store) {
		this.renderer = renderer;
		this.store = store;
	}

	public void open(Product product, int suggestedCopies) {
		Dialog dialog = new Dialog();
		dialog.setHeaderTitle("Печать наклейки");
		dialog.setWidth("460px");
		dialog.setMaxHeight("92vh");

		Checkbox withPrice = new Checkbox("Стоимость", true);
		Checkbox withWeight = new Checkbox("Поле для веса", false);
		Checkbox withDate = new Checkbox("Дата", false);

		withWeight.setVisible(product.isWeighed());
		withWeight.setValue(product.isWeighed());

		DatePicker date = new DatePicker("Дата");
		date.setLocale(Locale.forLanguageTag("ru-RU"));
		date.setValue(LocalDate.now());
		date.setVisible(withDate.getValue());
		date.setWidthFull();

		IntegerField copies = new IntegerField("Количество");
		copies.setMin(1);
		copies.setMax(StickerFormat.MAX_COPIES);
		copies.setStepButtonsVisible(true);
		copies.setWidthFull();
		int initial = suggestedCopies < 1 ? 1 : Math.min(StickerFormat.MAX_COPIES, suggestedCopies);
		copies.setValue(initial);
		copies.setHelperText("По умолчанию — сколько изготовлено");

		Span format = new Span("Формат " + (int) StickerFormat.WIDTH_MM + "×" + (int) StickerFormat.HEIGHT_MM + " мм");
		format.getStyle()
				.set("color", "var(--lumo-secondary-text-color)")
				.set("font-size", "var(--lumo-font-size-s)");

		Image preview = new Image();
		preview.setWidth("100%");
		preview.setAlt("Предпросмотр наклейки");
		Div frame = new Div(preview);
		frame.getStyle()
				.set("background", "var(--lumo-contrast-10pct)")
				.set("padding", "12px")
				.set("border-radius", "8px");

		Anchor print = new Anchor();
		print.setTarget("_blank");
		print.setText("Печать");
		print.getElement().setAttribute("router-ignore", true);
		print.getElement().setAttribute("rel", "noopener");
		stylePrintLink(print);

		String[] token = new String[1];

		Runnable refreshPreview = () -> {
			try {
				byte[] png = renderer.render(product, options(withPrice, withWeight, withDate, date));
				preview.setSrc(DownloadHandler.fromInputStream(event ->
						new DownloadResponse(new ByteArrayInputStream(png), "sticker.png", "image/png", png.length)));
				token[0] = store.put(png);
				updatePrintLink(print, copies, token[0]);
			} catch (RuntimeException ex) {
				Notification.show("Не удалось собрать наклейку");
			}
		};

		withPrice.addValueChangeListener(e -> refreshPreview.run());
		withWeight.addValueChangeListener(e -> refreshPreview.run());
		withDate.addValueChangeListener(e -> {
			date.setVisible(e.getValue());
			refreshPreview.run();
		});
		date.addValueChangeListener(e -> {
			if (e.getValue() == null) {
				date.setValue(LocalDate.now());
				return;
			}
			refreshPreview.run();
		});
		copies.addValueChangeListener(e -> updatePrintLink(print, copies, token[0]));

		VerticalLayout layout = new VerticalLayout(withPrice, withWeight, withDate, date, copies, format, frame);
		layout.setPadding(false);
		layout.setSpacing(true);
		dialog.add(layout);

		Button close = new Button("Закрыть", e -> dialog.close());
		dialog.getFooter().add(close, print);

		refreshPreview.run();
		dialog.open();
	}

	private static StickerOptions options(Checkbox withPrice, Checkbox withWeight, Checkbox withDate, DatePicker date) {
		LocalDate chosen = date.getValue() == null ? LocalDate.now() : date.getValue();
		return new StickerOptions(
				Boolean.TRUE.equals(withPrice.getValue()),
				Boolean.TRUE.equals(withWeight.getValue()),
				Boolean.TRUE.equals(withDate.getValue()),
				chosen);
	}

	private static void updatePrintLink(Anchor print, IntegerField copies, String token) {
		Integer count = copies.getValue();
		if (token == null || count == null || count < 1) {
			print.setHref("");
			print.getStyle().set("pointer-events", "none").set("opacity", "0.5");
			return;
		}
		int safe = Math.min(StickerFormat.MAX_COPIES, count);
		String context = VaadinServletRequest.getCurrent().getContextPath();
		print.setHref(context + "/labels/print/" + token + "?copies=" + safe);
		print.getStyle().set("pointer-events", "auto").set("opacity", "1");
	}

	private static void stylePrintLink(Anchor print) {
		print.getStyle()
				.set("display", "inline-flex")
				.set("align-items", "center")
				.set("justify-content", "center")
				.set("background", "var(--lumo-primary-color)")
				.set("color", "var(--lumo-primary-contrast-color)")
				.set("padding", "0 18px")
				.set("height", "var(--lumo-button-size)")
				.set("border-radius", "var(--lumo-border-radius-m)")
				.set("text-decoration", "none")
				.set("font-weight", "500")
				.set("font-size", "var(--lumo-font-size-m)");
	}
}
