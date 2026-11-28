package com.papersi.source;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.text.Normalizer;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Mock stand-in for a CURP registry lookup source.
 *
 * <p>The real RENAPO CURP lookup (gob.mx/curp) is protected by reCAPTCHA, so
 * this POC never scrapes it; per the source access ladder (spec section
 * 2.6), a mock connector backed by recorded/fixture data is the correct
 * fallback until a proper API or document-upload path is in place. This
 * connector implements the same {@link SourceConnector} contract a real one
 * would, so swapping it out later is a configuration change, not a code
 * change.
 */
@Component
public class MockCurpSourceConnector implements SourceConnector {

	private static final Pattern DIACRITICS = Pattern.compile("\\p{M}");

	private final List<Map<String, Object>> records;

	public MockCurpSourceConnector(ObjectMapper objectMapper) {
		try {
			var resource = new ClassPathResource("fixtures/curp-mock.json");
			this.records = objectMapper.readValue(resource.getInputStream(), List.class);
		} catch (IOException e) {
			throw new IllegalStateException("Failed to load curp-mock.json fixture", e);
		}
	}

	@Override
	public String sourceId() {
		return "curp-mock";
	}

	@Override
	public Map<String, Object> query(Map<String, Object> query) throws SourceDataException {
		String curp = (String) query.get("curp");
		if (curp != null && !curp.isBlank()) {
			return queryByCurp(curp);
		}

		String fullName = (String) query.get("fullName");
		if (fullName == null || fullName.isBlank()) {
			throw new SourceDataException("FIELD_NOT_FOUND", "No fullName or curp supplied to curp-mock lookup");
		}
		String birthDate = (String) query.get("birthDate");
		if (birthDate != null && birthDate.isBlank()) {
			birthDate = null;
		}

		String normalizedName = normalize(fullName);
		List<Map<String, Object>> matches = records.stream()
				.filter(r -> normalize(String.valueOf(r.get("fullName"))).equals(normalizedName))
				.collect(Collectors.toList());

		if (matches.isEmpty()) {
			throw new SourceDataException("FIELD_NOT_FOUND",
					"No CURP record found for '" + fullName + "'");
		}

		if (matches.size() > 1 && birthDate != null) {
			String requiredBirthDate = birthDate;
			matches = matches.stream()
					.filter(r -> requiredBirthDate.equals(r.get("birthDate")))
					.collect(Collectors.toList());
		}

		if (matches.isEmpty()) {
			throw new SourceDataException("FIELD_NOT_FOUND",
					"No CURP record found for '" + fullName + "' born " + birthDate);
		}
		if (matches.size() > 1) {
			throw new SourceDataException("MATCH_AMBIGUOUS",
					"Several CURP records match '" + fullName + "'; birthDate is needed to disambiguate");
		}

		return matches.get(0);
	}

	private Map<String, Object> queryByCurp(String curp) throws SourceDataException {
		String normalizedCurp = curp.trim().toUpperCase();
		return records.stream()
				.filter(r -> normalizedCurp.equals(String.valueOf(r.get("curp")).toUpperCase()))
				.findFirst()
				.orElseThrow(() -> new SourceDataException("FIELD_NOT_FOUND",
						"No CURP record found for '" + curp + "'"));
	}

	private static String normalize(String s) {
		String decomposed = Normalizer.normalize(s, Normalizer.Form.NFD);
		String stripped = DIACRITICS.matcher(decomposed).replaceAll("");
		return stripped.toLowerCase().trim().replaceAll("\\s+", " ");
	}
}
