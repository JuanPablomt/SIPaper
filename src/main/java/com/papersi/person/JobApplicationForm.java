package com.papersi.person;

/**
 * Filled job-application form (fill step output). Same shape of problem as
 * {@link PersonForm} — identity fields pulled from a source/extract step —
 * plus the fields specific to a job application.
 */
public class JobApplicationForm {

	private String fullName;
	private String curp;
	private String birthDate;
	private String address;
	private String idNumber;
	private String idExpiryDate;
	private String desiredPosition;
	private String employerName;
	private String curpLookupStatus;
	private String curpLookupMessage;

	public String getFullName() {
		return fullName;
	}

	public void setFullName(String fullName) {
		this.fullName = fullName;
	}

	public String getCurp() {
		return curp;
	}

	public void setCurp(String curp) {
		this.curp = curp;
	}

	public String getBirthDate() {
		return birthDate;
	}

	public void setBirthDate(String birthDate) {
		this.birthDate = birthDate;
	}

	public String getAddress() {
		return address;
	}

	public void setAddress(String address) {
		this.address = address;
	}

	public String getIdNumber() {
		return idNumber;
	}

	public void setIdNumber(String idNumber) {
		this.idNumber = idNumber;
	}

	public String getIdExpiryDate() {
		return idExpiryDate;
	}

	public void setIdExpiryDate(String idExpiryDate) {
		this.idExpiryDate = idExpiryDate;
	}

	public String getDesiredPosition() {
		return desiredPosition;
	}

	public void setDesiredPosition(String desiredPosition) {
		this.desiredPosition = desiredPosition;
	}

	public String getEmployerName() {
		return employerName;
	}

	public void setEmployerName(String employerName) {
		this.employerName = employerName;
	}

	public String getCurpLookupStatus() {
		return curpLookupStatus;
	}

	public void setCurpLookupStatus(String curpLookupStatus) {
		this.curpLookupStatus = curpLookupStatus;
	}

	public String getCurpLookupMessage() {
		return curpLookupMessage;
	}

	public void setCurpLookupMessage(String curpLookupMessage) {
		this.curpLookupMessage = curpLookupMessage;
	}
}
