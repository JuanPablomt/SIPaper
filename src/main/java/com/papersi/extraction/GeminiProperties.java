package com.papersi.extraction;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Gemini API config. Per si-expediente-poc-spec.md section 2.10, the
 * credential is never written into workflow/source config — only referenced
 * by env var (GEMINI_API_KEY).
 */
@Component
@ConfigurationProperties(prefix = "gemini")
public class GeminiProperties {

	private String apiKey = "";
	private String model = "gemini-flash-lite-latest";
	private String baseUrl = "https://generativelanguage.googleapis.com/v1beta";

	public String getApiKey() {
		return apiKey;
	}

	public void setApiKey(String apiKey) {
		this.apiKey = apiKey;
	}

	public String getModel() {
		return model;
	}

	public void setModel(String model) {
		this.model = model;
	}

	public String getBaseUrl() {
		return baseUrl;
	}

	public void setBaseUrl(String baseUrl) {
		this.baseUrl = baseUrl;
	}

	public boolean isConfigured() {
		return apiKey != null && !apiKey.isBlank();
	}
}
