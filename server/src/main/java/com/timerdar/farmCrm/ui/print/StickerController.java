package com.timerdar.farmCrm.ui.print;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

@Controller
public class StickerController {

	private static final Pattern TOKEN = Pattern.compile(
			"[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

	private final StickerPrintStore store;

	public StickerController(StickerPrintStore store) {
		this.store = store;
	}

	@GetMapping(value = "/labels/image/{token}", produces = MediaType.IMAGE_PNG_VALUE)
	public ResponseEntity<byte[]> image(@PathVariable String token) {
		byte[] png = tokenOk(token) ? store.get(token) : null;
		if (png == null) {
			return ResponseEntity.notFound().build();
		}
		return ResponseEntity.ok()
				.cacheControl(CacheControl.noStore())
				.header(HttpHeaders.CONTENT_TYPE, MediaType.IMAGE_PNG_VALUE)
				.body(png);
	}

	@GetMapping(value = "/labels/print/{token}", produces = "text/html;charset=UTF-8")
	public ResponseEntity<String> print(@PathVariable String token,
										@RequestParam(defaultValue = "1") int copies,
										HttpServletRequest request) {
		if (!tokenOk(token) || store.get(token) == null) {
			return ResponseEntity.notFound().build();
		}
		int count = Math.max(1, Math.min(StickerFormat.MAX_COPIES, copies));
		String html = StickerPrintPage.html(request.getContextPath(), token, count);
		return ResponseEntity.ok()
				.contentType(new MediaType("text", "html", StandardCharsets.UTF_8))
				.cacheControl(CacheControl.noStore())
				.body(html);
	}

	private static boolean tokenOk(String token) {
		return token != null && TOKEN.matcher(token).matches();
	}
}
