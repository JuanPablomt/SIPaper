package com.papersi.extraction;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.papersi.workflow.model.WorkflowStep;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Calls the Gemini API to extract named fields from a document image,
 * per si-expediente-poc-spec.md section 2.10: multimodal input, structured
 * JSON output matching the requested field definitions, cached by document
 * hash and schema (field list) version.
 *
 * <p>Never invoked for the SAT/RENAPO CURP lookup — that is a web form
 * behind reCAPTCHA (see README), not a document to extract from. This client
 * is for the id-card / license images the office uploads.
 */
@Component
public class GeminiExtractionClient {

	/**
	 * Reserved field name added to every extraction schema so the SI model
	 * flags whether the uploaded image actually looks like the expected
	 * docType, instead of silently guessing values from the wrong document.
	 * {@link com.papersi.workflow.WorkflowEngine} turns a {@code false} here
	 * into an alert.
	 */
	private static final String DOCUMENT_MATCH_FIELD = "_looksLikeExpectedDocument";

	private final GeminiProperties properties;
	private final RestClient restClient;
	private final ObjectMapper objectMapper;
	private final Map<String, Map<String, Object>> cache = new ConcurrentHashMap<>();

	public GeminiExtractionClient(GeminiProperties properties, ObjectMapper objectMapper) {
		this.properties = properties;
		this.objectMapper = objectMapper;
		this.restClient = RestClient.builder().baseUrl(properties.getBaseUrl()).build();
	}

	public Map<String, Object> extract(byte[] imageBytes, String mimeType, String docLabel,
			List<WorkflowStep.ExtractField> fields) throws ExtractionException {

		if (!properties.isConfigured()) {
			throw new ExtractionException("GEMINI_NOT_CONFIGURED",
					"GEMINI_API_KEY is not set; cannot run document extraction");
		}
		if (fields == null || fields.isEmpty()) {
			return Map.of();
		}

		String cacheKey = sha256(imageBytes) + ":" + schemaVersion(fields);
		Map<String, Object> cached = cache.get(cacheKey);
		if (cached != null) {
			return cached;
		}

		Map<String, Object> result = callGemini(imageBytes, mimeType, docLabel, fields);
		cache.put(cacheKey, result);
		return result;
	}

	private Map<String, Object> callGemini(byte[] imageBytes, String mimeType, String docLabel,
			List<WorkflowStep.ExtractField> fields) throws ExtractionException {

		// docLabel describes what the document should contain (e.g. "government-issued ID
		// of the beneficial owner"), which may not be the literal name/title printed on the
		// document itself — so the match check below asks whether the image is a legible ID
		// document consistent with that description, not whether it is literally labeled
		// with that phrase. Requiring a literal label match previously rejected perfectly
		// readable documents (e.g. a generic ID card used to satisfy a "beneficial owner ID"
		// requirement) as "not the expected document".
		String prompt = "Extract the following fields from this image, which should be a "
				+ docLabel + " document. Return only values you can actually read; omit a field "
				+ "entirely rather than guessing. Fields: " + describeFields(fields)
				+ " Any field of type 'date' must be normalized to ISO 8601 (YYYY-MM-DD), regardless of "
				+ "what format the document itself uses. "
				+ "Also set '" + DOCUMENT_MATCH_FIELD + "' to true if the image is a legible document whose "
				+ "content is consistent with being a " + docLabel + " — it does not need to be literally "
				+ "titled or labeled that way, only to contain matching information (e.g. any valid "
				+ "government-issued ID can satisfy an identity document requirement). Set it to false only "
				+ "if the image is blank, unreadable, cropped beyond use, or is clearly an unrelated kind of "
				+ "document (e.g. a receipt when an ID was requested).";

		Map<String, Object> part1 = Map.of("text", prompt);
		Map<String, Object> inlineData = Map.of(
				"mimeType", mimeType,
				"data", Base64.getEncoder().encodeToString(imageBytes));
		Map<String, Object> part2 = Map.of("inlineData", inlineData);

		Map<String, Object> content = Map.of("parts", List.of(part1, part2));
		Map<String, Object> generationConfig = Map.of(
				"responseMimeType", "application/json",
				"responseSchema", buildSchema(fields));

		Map<String, Object> requestBody = Map.of(
				"contents", List.of(content),
				"generationConfig", generationConfig);

		String path = "/models/" + properties.getModel() + ":generateContent?key=" + properties.getApiKey();

		String responseJson;
		try {
			responseJson = restClient.post()
					.uri(path)
					.contentType(org.springframework.http.MediaType.APPLICATION_JSON)
					.body(requestBody)
					.retrieve()
					.body(String.class);
		} catch (HttpClientErrorException.TooManyRequests e) {
			throw new ExtractionException("GEMINI_RATE_LIMIT", "Gemini rate limit hit", e);
		} catch (HttpClientErrorException.Unauthorized | HttpClientErrorException.Forbidden e) {
			throw new ExtractionException("GEMINI_INVALID_KEY", "Gemini rejected the configured API key", e);
		} catch (HttpClientErrorException.BadRequest e) {
			String body = e.getResponseBodyAsString();
			if (body != null && (body.contains("API_KEY_INVALID") || body.contains("API key not valid"))) {
				throw new ExtractionException("GEMINI_INVALID_KEY", "Gemini rejected the configured API key", e);
			}
			throw new ExtractionException("GEMINI_EXTRACTION_FAILED", "Gemini call failed: " + e.getMessage(), e);
		} catch (org.springframework.web.client.ResourceAccessException e) {
			throw new ExtractionException("GEMINI_TIMEOUT", "Gemini call timed out or network failed", e);
		} catch (Exception e) {
			throw new ExtractionException("GEMINI_EXTRACTION_FAILED", "Gemini call failed: " + e.getMessage(), e);
		}

		return parseExtractedFields(responseJson);
	}

	private Map<String, Object> parseExtractedFields(String responseJson) throws ExtractionException {
		try {
			JsonNode root = objectMapper.readTree(responseJson);
			String text = root.path("candidates").path(0).path("content")
					.path("parts").path(0).path("text").asText();
			JsonNode extracted = objectMapper.readTree(text);
			return objectMapper.convertValue(extracted, Map.class);
		} catch (Exception e) {
			throw new ExtractionException("GEMINI_EXTRACTION_FAILED",
					"Could not parse Gemini response as structured JSON: " + e.getMessage(), e);
		}
	}

	private static String describeFields(List<WorkflowStep.ExtractField> fields) {
		StringBuilder sb = new StringBuilder();
		for (WorkflowStep.ExtractField f : fields) {
			if ("list".equals(f.getType())) {
				sb.append(f.getName()).append(" (a list of rows, each with ")
						.append(describeFields(f.getItemFields() == null ? List.of() : f.getItemFields()))
						.append(f.isRequired() ? ", at least one row required" : ", optional").append("); ");
			} else {
				sb.append(f.getName()).append(" (").append(f.getType())
						.append(f.isRequired() ? ", required" : ", optional").append("); ");
			}
		}
		return sb.toString();
	}

	private static Map<String, Object> buildSchema(List<WorkflowStep.ExtractField> fields) {
		Map<String, Object> schema = new HashMap<>(buildObjectSchema(fields));
		@SuppressWarnings("unchecked")
		Map<String, Object> properties = new HashMap<>((Map<String, Object>) schema.get("properties"));
		@SuppressWarnings("unchecked")
		List<String> required = new java.util.ArrayList<>((List<String>) schema.get("required"));
		properties.put(DOCUMENT_MATCH_FIELD, Map.of("type", "BOOLEAN"));
		required.add(DOCUMENT_MATCH_FIELD);
		schema.put("properties", properties);
		schema.put("required", required);
		return schema;
	}

	/** Builds a plain {@code {type: OBJECT, properties, required}} schema for one field list — no document-match flag, so it can nest inside a "list" field's "items". */
	private static Map<String, Object> buildObjectSchema(List<WorkflowStep.ExtractField> fields) {
		Map<String, Object> properties = new HashMap<>();
		List<String> required = new java.util.ArrayList<>();
		for (WorkflowStep.ExtractField f : fields) {
			properties.put(f.getName(), buildPropertySchema(f));
			if (f.isRequired()) {
				required.add(f.getName());
			}
		}
		Map<String, Object> schema = new HashMap<>();
		schema.put("type", "OBJECT");
		schema.put("properties", properties);
		schema.put("required", required);
		return schema;
	}

	private static Map<String, Object> buildPropertySchema(WorkflowStep.ExtractField f) {
		if ("list".equals(f.getType())) {
			List<WorkflowStep.ExtractField> itemFields = f.getItemFields() == null ? List.of() : f.getItemFields();
			return Map.of("type", "ARRAY", "items", buildObjectSchema(itemFields));
		}
		return Map.of("type", geminiType(f.getType()));
	}

	private static String geminiType(String fieldType) {
		return switch (fieldType == null ? "string" : fieldType) {
			case "number" -> "NUMBER";
			case "integer" -> "INTEGER";
			case "boolean" -> "BOOLEAN";
			// Gemini's structured-output schema has no DATE type; dates come back
			// as STRING and the "date" field type is validated downstream instead.
			default -> "STRING";
		};
	}

	private static String schemaVersion(List<WorkflowStep.ExtractField> fields) {
		StringBuilder sb = new StringBuilder();
		for (WorkflowStep.ExtractField f : fields) {
			sb.append(f.getName()).append(':').append(f.getType()).append(':').append(f.isRequired());
			if (f.getItemFields() != null) {
				sb.append('[').append(schemaVersion(f.getItemFields())).append(']');
			}
			sb.append(',');
		}
		return sha256(sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
	}

	private static String sha256(byte[] bytes) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			return HexFormat.of().formatHex(digest.digest(bytes));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}
}
