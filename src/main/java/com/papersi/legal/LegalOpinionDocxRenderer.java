package com.papersi.legal;

import com.papersi.workflow.model.Alert;
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Renders a {@link LegalOpinionForm} as an editable .docx, following the
 * section order of Equity Link's "Dictamen Legal Persona Moral" institutional
 * format (see {@code ~/Downloads/Equity Link - Formato Dictamen Legal
 * 2026.pdf}). This is the "Dictamen automatizado" deliverable the Legal 360
 * brief asks for: a Word draft the legal team edits, corrects, and signs —
 * this renderer never decides a status or signs anything itself.
 *
 * <p>Every section also carries its {@code sources}/{@code alerts} so the
 * reviewer can see, per field, where a value came from and what the run
 * flagged — the "registro de fuente... y evidencia de cada dato" requirement
 * from the brief, without needing to open a separate screen.
 */
@Component
public class LegalOpinionDocxRenderer {

	public byte[] render(LegalOpinionForm form) {
		try (XWPFDocument doc = new XWPFDocument()) {
			title(doc, "DICTAMEN LEGAL PERSONA MORAL");
			subtitle(doc, "Borrador generado automáticamente — pendiente de revisión y firma por el equipo legal");

			heading(doc, "IDENTIFICACIÓN");
			keyValueTable(doc, form.getSources(), new LinkedHashMap<>() {{
				put("Denominación o Razón Social", form.getRazonSocial());
				put("Producto solicitado", form.getProductoSolicitado());
				put("Carácter", form.getCaracter());
				put("Dictámenes relacionados", form.getDictamenesRelacionados());
				put("Domicilio operativo", form.getDomicilioOperativo());
				put("Domicilio fiscal", form.getDomicilioFiscal());
				put("RFC", form.getRfc());
				put("FIEL", form.getFielPersonaMoral());
				put("Representante legal", form.getRepresentanteLegal());
			}}, Map.of("razonSocial", "Denominación o Razón Social", "productoSolicitado", "Producto solicitado",
					"caracter", "Carácter", "dictamenesRelacionados", "Dictámenes relacionados",
					"domicilioOperativo", "Domicilio operativo", "domicilioFiscal", "Domicilio fiscal",
					"rfc", "RFC", "fielPersonaMoral", "FIEL", "representanteLegal", "Representante legal"));

			heading(doc, "INFORMACIÓN VIGENTE");
			keyValueTable(doc, form.getSources(), new LinkedHashMap<>() {{
				put("Duración", form.getDuracion());
				put("Domicilio social", form.getDomicilioSocial());
				put("Objeto social principal", form.getObjetoSocialPrincipal());
				put("Objeto social relevante", form.getObjetoSocialRelevante());
				put("¿Otorgar toda clase de garantías?", joinRespuesta(form.getOtorgarGarantiasRespuesta(), form.getOtorgarGarantiasEspecificaciones()));
				put("¿Obligarse solidariamente?", joinRespuesta(form.getObligarseSolidariamenteRespuesta(), form.getObligarseSolidariamenteEspecificaciones()));
				put("¿Avalar?", joinRespuesta(form.getAvalarRespuesta(), form.getAvalarEspecificaciones()));
			}}, Map.of());

			heading(doc, "CONSTITUCIÓN DE LA SOCIEDAD");
			keyValueTable(doc, form.getSources(), new LinkedHashMap<>() {{
				put("Denominación", form.getConstitucionDenominacion());
				put("No. de escritura/póliza", form.getConstitucionNumeroInstrumento());
				put("Fecha del instrumento", form.getConstitucionFechaInstrumento());
				put("Notario/Corredor Público", form.getConstitucionNotario());
				put("Notaría/Correduría Pública", form.getConstitucionNotaria());
				put("Datos de inscripción al Registro Público", form.getConstitucionRegistroPublico());
			}}, Map.of("constitucionDenominacion", "Denominación", "constitucionNumeroInstrumento", "No. de escritura/póliza",
					"constitucionFechaInstrumento", "Fecha del instrumento", "constitucionNotario", "Notario/Corredor Público",
					"constitucionNotaria", "Notaría/Correduría Pública", "constitucionRegistroPublico", "Datos de inscripción al Registro Público"));

			heading(doc, "ADMINISTRACIÓN");
			rowsTable(doc, form.getAdministracion(),
					List.of("nombre", "cargo", "facultades", "limitaciones", "instrumento"),
					List.of("Nombre", "Cargo", "Facultades", "Limitaciones", "Instrumento"));

			heading(doc, "APODERADOS");
			rowsTable(doc, form.getApoderados(),
					List.of("nombre", "facultades", "limitaciones", "instrumento"),
					List.of("Nombre", "Facultades", "Limitaciones", "Instrumento"));

			heading(doc, "CAPITAL SOCIAL");
			rowsTable(doc, form.getAccionistas(),
					List.of("accionista", "accionesCapitalFijo", "valorCapitalFijo", "accionesCapitalVariable",
							"valorCapitalVariable", "valorPorAccionista", "porcentaje"),
					List.of("Accionista", "Acciones Cap. Fijo", "Valor Cap. Fijo", "Acciones Cap. Variable",
							"Valor Cap. Variable", "Valor por Accionista", "%"));

			heading(doc, "REFORMAS");
			rowsTable(doc, form.getReformas(),
					List.of("denominacion", "numeroInstrumento", "fechaInstrumento", "notario", "notaria",
							"registroPublico", "actoQueConsta"),
					List.of("Denominación", "No. Instrumento", "Fecha", "Notario", "Notaría", "Registro Público", "Acto que Consta"));

			heading(doc, "PROPIETARIO REAL");
			keyValueTable(doc, form.getSources(), new LinkedHashMap<>() {{
				put("Fecha de nacimiento/constitución", form.getPropietarioRealFechaNacimiento());
				put("RFC", form.getPropietarioRealRfc());
				put("CURP", form.getCurp());
				put("Entidad federativa", form.getPropietarioRealEntidadFederativa());
				put("País", form.getPropietarioRealPais());
				put("Nacionalidad", form.getPropietarioRealNacionalidad());
				put("FIEL", form.getPropietarioRealFiel());
				put("Ocupación y/o actividad", form.getPropietarioRealOcupacion());
				put("Teléfono", form.getPropietarioRealTelefono());
				put("Correo electrónico", form.getPropietarioRealCorreo());
				put("Domicilio", joinDomicilio(form));
			}}, Map.of("propietarioRealFechaNacimiento", "Fecha de nacimiento/constitución",
					"propietarioRealRfc", "RFC", "curp", "CURP",
					"propietarioRealEntidadFederativa", "Entidad federativa", "propietarioRealPais", "País",
					"propietarioRealNacionalidad", "Nacionalidad", "propietarioRealFiel", "FIEL",
					"propietarioRealOcupacion", "Ocupación y/o actividad", "propietarioRealTelefono", "Teléfono",
					"propietarioRealCorreo", "Correo electrónico"));
			if (form.getCurpLookupStatus() != null) {
				paragraph(doc, "Verificación CURP: " + form.getCurpLookupStatus()
						+ (form.getCurpLookupMessage() != null ? " — " + form.getCurpLookupMessage() : ""));
			}

			heading(doc, "ESTATUS");
			paragraph(doc, "[ APROBADO / INCOMPLETO / RECHAZADO ] — a determinar por el equipo legal.");
			keyValueTable(doc, form.getSources(), new LinkedHashMap<>() {{
				put("Elaboró", form.getElaboroNombre());
			}}, Map.of());

			heading(doc, "ALERTAS");
			alertsTable(doc, form.getAlerts());

			ByteArrayOutputStream out = new ByteArrayOutputStream();
			doc.write(out);
			return out.toByteArray();
		} catch (IOException e) {
			throw new UncheckedIOException("Failed to render dictamen .docx", e);
		}
	}

	private static String joinRespuesta(String respuesta, String especificaciones) {
		if (respuesta == null && especificaciones == null) {
			return null;
		}
		String base = respuesta == null ? "" : respuesta;
		return especificaciones == null || especificaciones.isBlank() ? base : base + " — " + especificaciones;
	}

	private static String joinDomicilio(LegalOpinionForm form) {
		StringBuilder sb = new StringBuilder();
		appendIfPresent(sb, form.getPropietarioRealDomicilioCalle());
		appendIfPresent(sb, form.getPropietarioRealDomicilioNumExt() == null ? null : "No. Ext. " + form.getPropietarioRealDomicilioNumExt());
		appendIfPresent(sb, form.getPropietarioRealDomicilioNumInt() == null ? null : "No. Int. " + form.getPropietarioRealDomicilioNumInt());
		appendIfPresent(sb, form.getPropietarioRealDomicilioColonia());
		appendIfPresent(sb, form.getPropietarioRealDomicilioCp() == null ? null : "C.P. " + form.getPropietarioRealDomicilioCp());
		appendIfPresent(sb, form.getPropietarioRealDomicilioCiudad());
		appendIfPresent(sb, form.getPropietarioRealDomicilioEntidad());
		return sb.isEmpty() ? null : sb.toString();
	}

	private static void appendIfPresent(StringBuilder sb, String value) {
		if (value != null && !value.isBlank()) {
			if (!sb.isEmpty()) {
				sb.append(", ");
			}
			sb.append(value);
		}
	}

	private static void title(XWPFDocument doc, String text) {
		XWPFParagraph p = doc.createParagraph();
		p.setAlignment(ParagraphAlignment.CENTER);
		XWPFRun run = p.createRun();
		run.setBold(true);
		run.setFontSize(18);
		run.setText(text);
	}

	private static void subtitle(XWPFDocument doc, String text) {
		XWPFParagraph p = doc.createParagraph();
		p.setAlignment(ParagraphAlignment.CENTER);
		XWPFRun run = p.createRun();
		run.setItalic(true);
		run.setFontSize(10);
		run.setText(text);
	}

	private static void heading(XWPFDocument doc, String text) {
		XWPFParagraph p = doc.createParagraph();
		p.setSpacingBefore(240);
		XWPFRun run = p.createRun();
		run.setBold(true);
		run.setFontSize(13);
		run.setText(text);
	}

	private static void paragraph(XWPFDocument doc, String text) {
		XWPFParagraph p = doc.createParagraph();
		p.createRun().setText(text);
	}

	/** One label/value row per entry, plus a 3rd column naming the field's source (manual input, a document, a source lookup). */
	private static void keyValueTable(XWPFDocument doc, Map<String, String> sources,
			Map<String, String> labelToValue, Map<String, String> labelToFieldName) {
		XWPFTable table = doc.createTable();
		XWPFTableRow header = table.getRow(0);
		header.getCell(0).setText("Campo");
		header.addNewTableCell().setText("Valor");
		header.addNewTableCell().setText("Fuente");
		for (var entry : labelToValue.entrySet()) {
			String fieldName = labelToFieldName.get(entry.getKey());
			String source = fieldName != null && sources != null ? sources.get(fieldName) : null;
			XWPFTableRow row = table.createRow();
			row.getCell(0).setText(entry.getKey());
			row.getCell(1).setText(blankIfNull(entry.getValue()));
			row.getCell(2).setText(blankIfNull(source));
		}
	}

	/** A table for a repeating section (one row per list item); shown as "— sin datos —" when the section wasn't read. */
	private static void rowsTable(XWPFDocument doc, List<Map<String, Object>> rows,
			List<String> fieldNames, List<String> columnLabels) {
		if (rows == null || rows.isEmpty()) {
			paragraph(doc, "— sin datos —");
			return;
		}
		XWPFTable table = doc.createTable();
		XWPFTableRow header = table.getRow(0);
		header.getCell(0).setText(columnLabels.get(0));
		for (int i = 1; i < columnLabels.size(); i++) {
			header.addNewTableCell().setText(columnLabels.get(i));
		}
		for (Map<String, Object> row : rows) {
			XWPFTableRow tableRow = table.createRow();
			for (int i = 0; i < fieldNames.size(); i++) {
				XWPFTableCell cell = tableRow.getCell(i) != null ? tableRow.getCell(i) : tableRow.addNewTableCell();
				Object value = row.get(fieldNames.get(i));
				cell.setText(value == null ? "" : String.valueOf(value));
			}
		}
	}

	private static void alertsTable(XWPFDocument doc, List<Alert> alerts) {
		if (alerts == null || alerts.isEmpty()) {
			paragraph(doc, "Sin alertas.");
			return;
		}
		XWPFTable table = doc.createTable();
		XWPFTableRow header = table.getRow(0);
		header.getCell(0).setText("Severidad");
		header.addNewTableCell().setText("Campo");
		header.addNewTableCell().setText("Mensaje");
		for (Alert alert : alerts) {
			XWPFTableRow row = table.createRow();
			row.getCell(0).setText(blankIfNull(alert.getSeverity()));
			row.getCell(1).setText(blankIfNull(alert.getField()));
			row.getCell(2).setText(blankIfNull(alert.getMessage()));
		}
	}

	private static String blankIfNull(String value) {
		return value == null ? "" : value;
	}
}
