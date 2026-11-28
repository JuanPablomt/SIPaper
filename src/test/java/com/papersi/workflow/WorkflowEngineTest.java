package com.papersi.workflow;

import com.papersi.person.JobApplicationForm;
import com.papersi.person.PersonForm;
import com.papersi.workflow.model.WorkflowDefinition;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class WorkflowEngineTest {

	@Autowired
	private WorkflowLoader workflowLoader;

	@Autowired
	private WorkflowEngine workflowEngine;

	@Test
	void resolvesACleanMatchAndFillsTheForm() {
		WorkflowDefinition workflow = workflowLoader.load("curp-lookup-demo");

		Map<String, Object> input = new HashMap<>();
		input.put("fullName", "Juan Pablo Martinez Torres");
		input.put("address", "Calle Falsa 123");
		input.put("extractedDocuments", Map.of(
				"id-card", Map.of("idNumber", "ABCD123456", "expiryDate", "2030-01-01")));

		PersonForm form = (PersonForm) workflowEngine.run(workflow, input);

		assertThat(form.getCurpLookupStatus()).isEqualTo("found");
		assertThat(form.getCurp()).isEqualTo("MATJ900101HDFRRN05");
		assertThat(form.getStateOfBirth()).isEqualTo("Ciudad de Mexico");
		assertThat(form.getIdNumber()).isEqualTo("ABCD123456");
		assertThat(form.getAddress()).isEqualTo("Calle Falsa 123");
	}

	@Test
	void fillsAJobApplicationFormFromTheSameIdentityLookup() {
		WorkflowDefinition workflow = workflowLoader.load("job-application-demo");

		Map<String, Object> input = new HashMap<>();
		input.put("fullName", "Maria Fernanda Lopez Hernandez");
		input.put("desiredPosition", "Office Assistant");
		input.put("employerName", "Acme Logistics");
		input.put("address", "Av. Reforma 100, CDMX");
		input.put("extractedDocuments", Map.of(
				"id-card", Map.of("idNumber", "IDMX0001122334", "expiryDate", "2029-06-01")));

		JobApplicationForm form = (JobApplicationForm) workflowEngine.run(workflow, input);

		assertThat(form.getCurpLookupStatus()).isEqualTo("found");
		assertThat(form.getCurp()).isEqualTo("LOHM850315MDFPRR02");
		assertThat(form.getDesiredPosition()).isEqualTo("Office Assistant");
		assertThat(form.getEmployerName()).isEqualTo("Acme Logistics");
		assertThat(form.getIdNumber()).isEqualTo("IDMX0001122334");
	}

	@Test
	void reportsAnAmbiguousMatchWithoutFailingTheRun() {
		WorkflowDefinition workflow = workflowLoader.load("curp-lookup-demo");

		Map<String, Object> input = new HashMap<>();
		input.put("fullName", "Jose Luis Ramirez Gomez");

		PersonForm form = (PersonForm) workflowEngine.run(workflow, input);

		assertThat(form.getCurpLookupStatus()).isEqualTo("ambiguous");
		assertThat(form.getCurp()).isNull();
	}

	@Test
	void disambiguatesWithBirthDate() {
		WorkflowDefinition workflow = workflowLoader.load("curp-lookup-demo");

		Map<String, Object> input = new HashMap<>();
		input.put("fullName", "Jose Luis Ramirez Gomez");
		input.put("birthDate", "1995-09-20");

		PersonForm form = (PersonForm) workflowEngine.run(workflow, input);

		assertThat(form.getCurpLookupStatus()).isEqualTo("found");
		assertThat(form.getCurp()).isEqualTo("RAGJ950920HVZMML01");
	}

	@Test
	void reportsNotFound() {
		WorkflowDefinition workflow = workflowLoader.load("curp-lookup-demo");

		Map<String, Object> input = new HashMap<>();
		input.put("fullName", "Nobody Registered Here");

		PersonForm form = (PersonForm) workflowEngine.run(workflow, input);

		assertThat(form.getCurpLookupStatus()).isEqualTo("not_found");
		assertThat(form.getCurp()).isNull();
	}
}
