package com.papersi.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/**
 * Emails a reviewer when a run finishes, fails, pauses for approval, or —
 * via a workflow's own {@code email} step — at any point mid-run, with
 * whatever document a preceding {@code render} step produced attached.
 * Sent through Resend's REST API (https://resend.com) — a single POST with
 * an API key, no SMTP server or app-password setup. Never lets a send
 * failure break the run it's reporting on — every call is best-effort and
 * logged, not rethrown.
 *
 * <p>The recipient is resolved per call: an explicit recipient (a
 * workflow's {@code notifyEmail}, or an {@code email} step's own {@code to})
 * wins if present, otherwise the global {@code NOTIFY_TO} env var is the
 * fallback. A no-op (logs and returns) until {@code RESEND_API_KEY} and
 * {@code NOTIFY_FROM} are set and some recipient resolves; see
 * {@link NotificationProperties}. Set {@code NOTIFY_ENABLED=false} to mute
 * sending globally without touching those other values.
 */
@Component
public class NotificationService {

	private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

	private final NotificationProperties properties;
	private final RestClient restClient;

	public NotificationService(NotificationProperties properties) {
		this.properties = properties;
		this.restClient = RestClient.builder().baseUrl(properties.getBaseUrl()).build();
	}

	public void notifyRunCompleted(RunRecord record, String recipientOverride) {
		String to = resolveRecipient(recipientOverride);
		if (!properties.isConfigured() || to == null) {
			log.debug("Notifications disabled, not configured, or no recipient; skipping run-completed email for {}",
					record.getId());
			return;
		}
		String link = properties.getAppBaseUrl() + "/runs/" + record.getId();
		send(to, "PaperSI: '" + record.getWorkflowId() + "' run finished",
				"Workflow '" + record.getWorkflowId() + "' finished running.<br>"
						+ countAlerts(record.getResult()) + "<br><br>"
						+ "Review and approve it here: <a href=\"" + link + "\">" + link + "</a>",
				null);
	}

	public void notifyRunFailed(String workflowId, String runId, String errorMessage, String recipientOverride) {
		String to = resolveRecipient(recipientOverride);
		if (!properties.isConfigured() || to == null) {
			log.debug("Notifications disabled, not configured, or no recipient; skipping run-failed email for {}",
					workflowId);
			return;
		}
		String link = properties.getAppBaseUrl() + "/runs/" + runId;
		send(to, "PaperSI: '" + workflowId + "' run FAILED",
				"Workflow '" + workflowId + "' failed to complete.<br><br>"
						+ "Error: " + errorMessage + "<br><br>"
						+ "Details: <a href=\"" + link + "\">" + link + "</a>",
				null);
	}

	public void notifyAwaitingApproval(RunRecord record, String approvalStepId, String recipientOverride) {
		String to = resolveRecipient(recipientOverride);
		if (!properties.isConfigured() || to == null) {
			log.debug("Notifications disabled, not configured, or no recipient; skipping approval email for {}",
					record.getId());
			return;
		}
		String link = properties.getAppBaseUrl() + "/runs/" + record.getId();
		send(to, "PaperSI: '" + record.getWorkflowId() + "' needs your approval",
				"Workflow '" + record.getWorkflowId() + "' is paused at approval step '" + approvalStepId
						+ "' and needs a reviewer.<br><br>"
						+ "Approve it here: <a href=\"" + link + "\">" + link + "</a>",
				null);
	}

	/**
	 * Sends a workflow's own {@code email} step — arbitrary recipient/subject
	 * set on that step, with the document a preceding {@code render} step
	 * produced (if any) attached. Distinct from the run-lifecycle methods
	 * above, which are PaperSI's own "a run just happened" notifications.
	 */
	public void sendStepEmail(String to, String subject, String htmlBody, String attachmentFilename,
			byte[] attachmentBytes) {
		if (!properties.isConfigured() || to == null || to.isBlank()) {
			log.debug("Notifications disabled, not configured, or no recipient; skipping email step send");
			return;
		}
		send(to, subject, htmlBody, attachmentBytes == null ? null
				: new Attachment(attachmentFilename, attachmentBytes));
	}

	private String resolveRecipient(String recipientOverride) {
		if (recipientOverride != null && !recipientOverride.isBlank()) {
			return recipientOverride.trim();
		}
		String fallback = properties.getTo();
		return fallback == null || fallback.isBlank() ? null : fallback;
	}

	@SuppressWarnings("unchecked")
	private static String countAlerts(Map<String, Object> result) {
		if (result == null || !(result.get("alerts") instanceof List<?> alerts)) {
			return "No alerts.";
		}
		return alerts.isEmpty() ? "No alerts." : alerts.size() + " alert(s) — review before approving.";
	}

	private record Attachment(String filename, byte[] bytes) {
	}

	private void send(String to, String subject, String htmlBody, Attachment attachment) {
		Map<String, Object> requestBody = new java.util.LinkedHashMap<>();
		requestBody.put("from", properties.getFrom());
		requestBody.put("to", List.of(to));
		requestBody.put("subject", subject);
		requestBody.put("html", htmlBody);
		if (attachment != null) {
			List<Map<String, String>> attachments = new ArrayList<>();
			attachments.add(Map.of(
					"filename", attachment.filename() == null ? "document.docx" : attachment.filename(),
					"content", Base64.getEncoder().encodeToString(attachment.bytes())));
			requestBody.put("attachments", attachments);
		}
		try {
			restClient.post()
					.uri("/emails")
					.header("Authorization", "Bearer " + properties.getApiKey())
					.contentType(MediaType.APPLICATION_JSON)
					.body(requestBody)
					.retrieve()
					.toBodilessEntity();
		} catch (Exception e) {
			log.warn("Failed to send notification email ({}): {}", subject, e.getMessage());
		}
	}
}
