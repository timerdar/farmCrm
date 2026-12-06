package com.timerdar.farmCrm.ui.print;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class StickerContacts {

	private final String vkUrl;
	private final String telegramUrl;
	private final String phone;

	public StickerContacts(
			@Value("${label.vk-url}") String vkUrl,
			@Value("${label.telegram-url}") String telegramUrl,
			@Value("${label.phone}") String phone) {
		this.vkUrl = vkUrl == null ? "" : vkUrl.trim();
		this.telegramUrl = telegramUrl == null ? "" : telegramUrl.trim();
		this.phone = phone == null ? "" : phone.trim();
	}

	public String vkUrl() {
		return vkUrl;
	}

	public String telegramUrl() {
		return telegramUrl;
	}

	public String phone() {
		return phone;
	}
}
