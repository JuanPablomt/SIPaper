package com.papersi.source;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Real third-party source: Mexican postal-code (CP) lookup against the
 * public Zippopotam.us API (https://api.zippopotam.us/mx/{cp}) — no API key,
 * no reCAPTCHA. Unlike {@link MockCurpSourceConnector}'s fixture data, this
 * connector makes an actual outbound HTTP call to an external site, so a
 * workflow step can set {@code "source": "mx-postal-code"} and get live
 * data back.
 */
@Component
public class PostalCodeSourceConnector implements SourceConnector {

	private static final String BASE_URL = "https://api.zippopotam.us/mx/";

	private final HttpClient httpClient = HttpClient.newBuilder()
			.connectTimeout(Duration.ofSeconds(5))
			.build();
	private final ObjectMapper objectMapper;

	public PostalCodeSourceConnector(ObjectMapper objectMapper) {
		this.objectMapper = objectMapper;
	}

	@Override
	public String sourceId() {
		return "mx-postal-code";
	}

	@Override
	public Map<String, Object> query(Map<String, Object> query) throws SourceDataException {
		Object rawPostalCode = query.get("postalCode");
		if (rawPostalCode == null || String.valueOf(rawPostalCode).isBlank()) {
			throw new SourceDataException("FIELD_NOT_FOUND", "No postalCode supplied to mx-postal-code lookup");
		}
		String postalCode = String.valueOf(rawPostalCode).trim();

		HttpRequest request = HttpRequest.newBuilder()
				.uri(URI.create(BASE_URL + postalCode))
				.timeout(Duration.ofSeconds(5))
				.GET()
				.build();

		JsonNode root;
		try {
			HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
			if (response.statusCode() == 404) {
				throw new SourceDataException("FIELD_NOT_FOUND",
						"No postal code record found for '" + postalCode + "'");
			}
			if (response.statusCode() != 200) {
				throw new SourceDataException("SERVICE_ERROR",
						"mx-postal-code lookup returned HTTP " + response.statusCode());
			}
			root = objectMapper.readTree(response.body());
		} catch (SourceDataException e) {
			throw e;
		} catch (Exception e) {
			throw new SourceDataException("SERVICE_ERROR", "mx-postal-code lookup failed: " + e.getMessage());
		}

		JsonNode places = root.path("places");
		if (!places.isArray() || places.isEmpty()) {
			throw new SourceDataException("FIELD_NOT_FOUND",
					"No postal code record found for '" + postalCode + "'");
		}
		JsonNode firstPlace = places.get(0);

		Map<String, Object> result = new LinkedHashMap<>();
		result.put("postalCode", postalCode);
		result.put("country", root.path("country").asText(null));
		result.put("state", firstPlace.path("state").asText(null));
		result.put("colonia", firstPlace.path("place name").asText(null));
		return result;
	}
}
