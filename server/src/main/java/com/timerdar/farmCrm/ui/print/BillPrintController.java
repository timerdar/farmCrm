package com.timerdar.farmCrm.ui.print;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

@Controller
public class BillPrintController {

	private static final Pattern TOKEN = Pattern.compile(
			"[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

	private final BillPrintStore store;

	public BillPrintController(BillPrintStore store) {
		this.store = store;
	}

	@GetMapping(value = "/bills/print/{token}", produces = "text/html;charset=UTF-8")
	public ResponseEntity<String> print(@PathVariable String token) {
		String text = tokenOk(token) ? store.get(token) : null;
		if (text == null) {
			return ResponseEntity.notFound().build();
		}
		return ResponseEntity.ok()
				.contentType(new MediaType("text", "html", StandardCharsets.UTF_8))
				.cacheControl(CacheControl.noStore())
				.body(BillPrintPage.html(text));
	}

	private static boolean tokenOk(String token) {
		return token != null && TOKEN.matcher(token).matches();
	}
}
