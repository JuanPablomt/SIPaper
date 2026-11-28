package com.papersi.notification;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Config for run-finished / run-failed email notifications, sent through
 * Resend's REST API (https://resend.com) rather than SMTP — one API key,
 * no mail-server setup. Per the same secret-handling rule as
 * {@code GEMINI_API_KEY}/{@code ADMIN_PASSWORD}: {@code RESEND_API_KEY} is
 * env-var only, never a literal here.
 */
@Component
@ConfigurationProperties(prefix = "resend")
public class NotificationProperties {

	private boolean enabled = true;
	private String apiKey = "";
	private String baseUrl = "https://api.resend.com";
	private String from = "";
	private String to = "";
	private String appBaseUrl = "http://localhost:8080";

	public boolean isEnabled() {
		return enabled;
	}

	public void setEnabled(boolean enabled) {
		this.enabled = enabled;
	}

	public String getApiKey() {
		return apiKey;
	}

	public void setApiKey(String apiKey) {
		this.apiKey = apiKey;
	}

	public String getBaseUrl() {
		return baseUrl;
	}

	public void setBaseUrl(String baseUrl) {
		this.baseUrl = baseUrl;
	}

	public String getFrom() {
		return from;
	}

	public void setFrom(String from) {
		this.from = from;
	}

	public String getTo() {
		return to;
	}

	public void setTo(String to) {
		this.to = to;
	}

	public String getAppBaseUrl() {
		return appBaseUrl;
	}

	public void setAppBaseUrl(String appBaseUrl) {
		this.appBaseUrl = appBaseUrl;
	}

	/**
	 * True once enabled and the sending side (API key + from) is set.
	 * {@code to} is deliberately not required here — it's just the fallback
	 * recipient when a workflow doesn't set its own {@code notifyEmail}; see
	 * {@link NotificationService#resolveRecipient}.
	 */
	public boolean isConfigured() {
		return enabled
				&& apiKey != null && !apiKey.isBlank()
				&& from != null && !from.isBlank();
	}
}
