package com.papersi.person;

/**
 * Basic filled person form (fill step output). A simplified stand-in for the
 * "form-R1" template referenced in the spec, holding only the fields this
 * POC workflow collects.
 */
public class PersonForm {

	private String fullName;
	private String curp;
	private String birthDate;
	private String gender;
	private String stateOfBirth;
	private String idNumber;
	private String idExpiryDate;
	private String address;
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

	public String getGender() {
		return gender;
	}

	public void setGender(String gender) {
		this.gender = gender;
	}

	public String getStateOfBirth() {
		return stateOfBirth;
	}

	public void setStateOfBirth(String stateOfBirth) {
		this.stateOfBirth = stateOfBirth;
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

	public String getAddress() {
		return address;
	}

	public void setAddress(String address) {
		this.address = address;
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
