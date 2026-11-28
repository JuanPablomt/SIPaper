package com.papersi.workflow;

import com.papersi.workflow.model.Alert;
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;

/**
 * Renders whatever a run has resolved so far — any workflow's fields,
 * regardless of its {@code fill} form shape — as a plain .docx: one
 * field/value/source table plus an alerts table. Backs the {@code render}
 * workflow step, so an {@code email} step later in the same workflow has a
 * file to attach. Unlike {@link com.papersi.legal.LegalOpinionDocxRenderer}
 * (which knows the specific "Dictamen Legal" section layout), this is
 * generic on purpose — it works for a workflow nobody has written a
 * dedicated renderer for.
 */
@Component
public class GenericDocxRenderer {

	public byte[] render(String workflowId, Map<String, Object> fields, Map<String, String> sources,
			List<Alert> alerts) {
		try (XWPFDocument doc = new XWPFDocument()) {
			title(doc, workflowId);
			subtitle(doc, "Generated automatically — pending human review");

			heading(doc, "FIELDS");
			fieldsTable(doc, fields, sources);

			heading(doc, "ALERTS");
			alertsTable(doc, alerts);

			ByteArrayOutputStream out = new ByteArrayOutputStream();
			doc.write(out);
			return out.toByteArray();
		} catch (IOException e) {
			throw new UncheckedIOException("Failed to render document for '" + workflowId + "'", e);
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

	private static void fieldsTable(XWPFDocument doc, Map<String, Object> fields, Map<String, String> sources) {
		if (fields == null || fields.isEmpty()) {
			paragraph(doc, "No fields resolved.");
			return;
		}
		XWPFTable table = doc.createTable();
		XWPFTableRow header = table.getRow(0);
		header.getCell(0).setText("Field");
		header.addNewTableCell().setText("Value");
		header.addNewTableCell().setText("Source");
		for (var entry : fields.entrySet()) {
			XWPFTableRow row = table.createRow();
			row.getCell(0).setText(entry.getKey());
			row.getCell(1).setText(entry.getValue() == null ? "" : String.valueOf(entry.getValue()));
			row.getCell(2).setText(sources != null && sources.get(entry.getKey()) != null ? sources.get(entry.getKey()) : "");
		}
	}

	private static void alertsTable(XWPFDocument doc, List<Alert> alerts) {
		if (alerts == null || alerts.isEmpty()) {
			paragraph(doc, "No alerts.");
			return;
		}
		XWPFTable table = doc.createTable();
		XWPFTableRow header = table.getRow(0);
		header.getCell(0).setText("Severity");
		header.addNewTableCell().setText("Field");
		header.addNewTableCell().setText("Message");
		for (Alert alert : alerts) {
			XWPFTableRow row = table.createRow();
			row.getCell(0).setText(alert.getSeverity() == null ? "" : alert.getSeverity());
			row.getCell(1).setText(alert.getField() == null ? "" : alert.getField());
			row.getCell(2).setText(alert.getMessage() == null ? "" : alert.getMessage());
		}
	}
}
