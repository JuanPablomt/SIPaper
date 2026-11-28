package com.papersi.legal;

import com.papersi.workflow.model.Alert;

import java.util.List;
import java.util.Map;

/**
 * Filled "Dictamen Legal Persona Moral" form (fill step output) — the scalar
 * subset of Equity Link's institutional format (see
 * {@code docs/dictamen-legal-persona-moral.md} for the full field inventory
 * and what is and isn't covered yet).
 *
 * <p>Covers: identificación, información vigente (minus the actividad
 * económica/CIF breakdown), constitución de la sociedad, and propietario
 * real. Repeating sections of the real format (administración y
 * apoderados, capital social/accionistas, reformas, listas y juicios,
 * documentos examinados) are out of scope for this engine today — see the
 * design note for what they'd need.
 *
 * <p>Same provenance/alerts shape as {@link com.papersi.person.PersonForm}:
 * {@code sources} records where each field came from, {@code alerts} carries
 * whatever the run flagged for human review, without aborting the run.
 */
public class LegalOpinionForm {

	// Identificación
	private String razonSocial;
	private String productoSolicitado;
	private String caracter;
	private String dictamenesRelacionados;
	private String domicilioOperativo;
	private String domicilioFiscal;
	private String rfc;
	private String fielPersonaMoral;
	private String representanteLegal;

	// Información vigente
	private String duracion;
	private String domicilioSocial;
	private String objetoSocialPrincipal;
	private String objetoSocialRelevante;
	private String otorgarGarantiasRespuesta;
	private String otorgarGarantiasEspecificaciones;
	private String obligarseSolidariamenteRespuesta;
	private String obligarseSolidariamenteEspecificaciones;
	private String avalarRespuesta;
	private String avalarEspecificaciones;

	// Constitución de la sociedad
	private String constitucionDenominacion;
	private String constitucionNumeroInstrumento;
	private String constitucionFechaInstrumento;
	private String constitucionNotario;
	private String constitucionNotaria;
	private String constitucionRegistroPublico;

	// Administración, apoderados, capital social, reformas — repeating
	// sections of the document; each row is whatever the extract step read
	// (see the "list" extract-field type), kept generic rather than typed.
	private List<Map<String, Object>> administracion;
	private List<Map<String, Object>> apoderados;
	private List<Map<String, Object>> accionistas;
	private List<Map<String, Object>> reformas;

	// Propietario real
	private String propietarioRealFechaNacimiento;
	private String propietarioRealRfc;
	private String curp;
	private String propietarioRealEntidadFederativa;
	private String propietarioRealPais;
	private String propietarioRealNacionalidad;
	private String propietarioRealFiel;
	private String propietarioRealOcupacion;
	private String propietarioRealTelefono;
	private String propietarioRealCorreo;
	private String propietarioRealDomicilioCalle;
	private String propietarioRealDomicilioNumExt;
	private String propietarioRealDomicilioNumInt;
	private String propietarioRealDomicilioColonia;
	private String propietarioRealDomicilioCp;
	private String propietarioRealDomicilioCiudad;
	private String propietarioRealDomicilioEntidad;
	private String curpLookupStatus;
	private String curpLookupMessage;

	// Cierre del dictamen — decided by the legal team after review, not by the run
	private String estatus;
	private String elaboroNombre;

	private Map<String, String> sources;
	private List<Alert> alerts;

	public String getRazonSocial() {
		return razonSocial;
	}

	public void setRazonSocial(String razonSocial) {
		this.razonSocial = razonSocial;
	}

	public String getProductoSolicitado() {
		return productoSolicitado;
	}

	public void setProductoSolicitado(String productoSolicitado) {
		this.productoSolicitado = productoSolicitado;
	}

	public String getCaracter() {
		return caracter;
	}

	public void setCaracter(String caracter) {
		this.caracter = caracter;
	}

	public String getDictamenesRelacionados() {
		return dictamenesRelacionados;
	}

	public void setDictamenesRelacionados(String dictamenesRelacionados) {
		this.dictamenesRelacionados = dictamenesRelacionados;
	}

	public String getDomicilioOperativo() {
		return domicilioOperativo;
	}

	public void setDomicilioOperativo(String domicilioOperativo) {
		this.domicilioOperativo = domicilioOperativo;
	}

	public String getDomicilioFiscal() {
		return domicilioFiscal;
	}

	public void setDomicilioFiscal(String domicilioFiscal) {
		this.domicilioFiscal = domicilioFiscal;
	}

	public String getRfc() {
		return rfc;
	}

	public void setRfc(String rfc) {
		this.rfc = rfc;
	}

	public String getFielPersonaMoral() {
		return fielPersonaMoral;
	}

	public void setFielPersonaMoral(String fielPersonaMoral) {
		this.fielPersonaMoral = fielPersonaMoral;
	}

	public String getRepresentanteLegal() {
		return representanteLegal;
	}

	public void setRepresentanteLegal(String representanteLegal) {
		this.representanteLegal = representanteLegal;
	}

	public String getDuracion() {
		return duracion;
	}

	public void setDuracion(String duracion) {
		this.duracion = duracion;
	}

	public String getDomicilioSocial() {
		return domicilioSocial;
	}

	public void setDomicilioSocial(String domicilioSocial) {
		this.domicilioSocial = domicilioSocial;
	}

	public String getObjetoSocialPrincipal() {
		return objetoSocialPrincipal;
	}

	public void setObjetoSocialPrincipal(String objetoSocialPrincipal) {
		this.objetoSocialPrincipal = objetoSocialPrincipal;
	}

	public String getObjetoSocialRelevante() {
		return objetoSocialRelevante;
	}

	public void setObjetoSocialRelevante(String objetoSocialRelevante) {
		this.objetoSocialRelevante = objetoSocialRelevante;
	}

	public String getOtorgarGarantiasRespuesta() {
		return otorgarGarantiasRespuesta;
	}

	public void setOtorgarGarantiasRespuesta(String otorgarGarantiasRespuesta) {
		this.otorgarGarantiasRespuesta = otorgarGarantiasRespuesta;
	}

	public String getOtorgarGarantiasEspecificaciones() {
		return otorgarGarantiasEspecificaciones;
	}

	public void setOtorgarGarantiasEspecificaciones(String otorgarGarantiasEspecificaciones) {
		this.otorgarGarantiasEspecificaciones = otorgarGarantiasEspecificaciones;
	}

	public String getObligarseSolidariamenteRespuesta() {
		return obligarseSolidariamenteRespuesta;
	}

	public void setObligarseSolidariamenteRespuesta(String obligarseSolidariamenteRespuesta) {
		this.obligarseSolidariamenteRespuesta = obligarseSolidariamenteRespuesta;
	}

	public String getObligarseSolidariamenteEspecificaciones() {
		return obligarseSolidariamenteEspecificaciones;
	}

	public void setObligarseSolidariamenteEspecificaciones(String obligarseSolidariamenteEspecificaciones) {
		this.obligarseSolidariamenteEspecificaciones = obligarseSolidariamenteEspecificaciones;
	}

	public String getAvalarRespuesta() {
		return avalarRespuesta;
	}

	public void setAvalarRespuesta(String avalarRespuesta) {
		this.avalarRespuesta = avalarRespuesta;
	}

	public String getAvalarEspecificaciones() {
		return avalarEspecificaciones;
	}

	public void setAvalarEspecificaciones(String avalarEspecificaciones) {
		this.avalarEspecificaciones = avalarEspecificaciones;
	}

	public String getConstitucionDenominacion() {
		return constitucionDenominacion;
	}

	public void setConstitucionDenominacion(String constitucionDenominacion) {
		this.constitucionDenominacion = constitucionDenominacion;
	}

	public String getConstitucionNumeroInstrumento() {
		return constitucionNumeroInstrumento;
	}

	public void setConstitucionNumeroInstrumento(String constitucionNumeroInstrumento) {
		this.constitucionNumeroInstrumento = constitucionNumeroInstrumento;
	}

	public String getConstitucionFechaInstrumento() {
		return constitucionFechaInstrumento;
	}

	public void setConstitucionFechaInstrumento(String constitucionFechaInstrumento) {
		this.constitucionFechaInstrumento = constitucionFechaInstrumento;
	}

	public String getConstitucionNotario() {
		return constitucionNotario;
	}

	public void setConstitucionNotario(String constitucionNotario) {
		this.constitucionNotario = constitucionNotario;
	}

	public String getConstitucionNotaria() {
		return constitucionNotaria;
	}

	public void setConstitucionNotaria(String constitucionNotaria) {
		this.constitucionNotaria = constitucionNotaria;
	}

	public String getConstitucionRegistroPublico() {
		return constitucionRegistroPublico;
	}

	public void setConstitucionRegistroPublico(String constitucionRegistroPublico) {
		this.constitucionRegistroPublico = constitucionRegistroPublico;
	}

	public List<Map<String, Object>> getAdministracion() {
		return administracion;
	}

	public void setAdministracion(List<Map<String, Object>> administracion) {
		this.administracion = administracion;
	}

	public List<Map<String, Object>> getApoderados() {
		return apoderados;
	}

	public void setApoderados(List<Map<String, Object>> apoderados) {
		this.apoderados = apoderados;
	}

	public List<Map<String, Object>> getAccionistas() {
		return accionistas;
	}

	public void setAccionistas(List<Map<String, Object>> accionistas) {
		this.accionistas = accionistas;
	}

	public List<Map<String, Object>> getReformas() {
		return reformas;
	}

	public void setReformas(List<Map<String, Object>> reformas) {
		this.reformas = reformas;
	}

	public String getPropietarioRealFechaNacimiento() {
		return propietarioRealFechaNacimiento;
	}

	public void setPropietarioRealFechaNacimiento(String propietarioRealFechaNacimiento) {
		this.propietarioRealFechaNacimiento = propietarioRealFechaNacimiento;
	}

	public String getPropietarioRealRfc() {
		return propietarioRealRfc;
	}

	public void setPropietarioRealRfc(String propietarioRealRfc) {
		this.propietarioRealRfc = propietarioRealRfc;
	}

	public String getCurp() {
		return curp;
	}

	public void setCurp(String curp) {
		this.curp = curp;
	}

	public String getPropietarioRealEntidadFederativa() {
		return propietarioRealEntidadFederativa;
	}

	public void setPropietarioRealEntidadFederativa(String propietarioRealEntidadFederativa) {
		this.propietarioRealEntidadFederativa = propietarioRealEntidadFederativa;
	}

	public String getPropietarioRealPais() {
		return propietarioRealPais;
	}

	public void setPropietarioRealPais(String propietarioRealPais) {
		this.propietarioRealPais = propietarioRealPais;
	}

	public String getPropietarioRealNacionalidad() {
		return propietarioRealNacionalidad;
	}

	public void setPropietarioRealNacionalidad(String propietarioRealNacionalidad) {
		this.propietarioRealNacionalidad = propietarioRealNacionalidad;
	}

	public String getPropietarioRealFiel() {
		return propietarioRealFiel;
	}

	public void setPropietarioRealFiel(String propietarioRealFiel) {
		this.propietarioRealFiel = propietarioRealFiel;
	}

	public String getPropietarioRealOcupacion() {
		return propietarioRealOcupacion;
	}

	public void setPropietarioRealOcupacion(String propietarioRealOcupacion) {
		this.propietarioRealOcupacion = propietarioRealOcupacion;
	}

	public String getPropietarioRealTelefono() {
		return propietarioRealTelefono;
	}

	public void setPropietarioRealTelefono(String propietarioRealTelefono) {
		this.propietarioRealTelefono = propietarioRealTelefono;
	}

	public String getPropietarioRealCorreo() {
		return propietarioRealCorreo;
	}

	public void setPropietarioRealCorreo(String propietarioRealCorreo) {
		this.propietarioRealCorreo = propietarioRealCorreo;
	}

	public String getPropietarioRealDomicilioCalle() {
		return propietarioRealDomicilioCalle;
	}

	public void setPropietarioRealDomicilioCalle(String propietarioRealDomicilioCalle) {
		this.propietarioRealDomicilioCalle = propietarioRealDomicilioCalle;
	}

	public String getPropietarioRealDomicilioNumExt() {
		return propietarioRealDomicilioNumExt;
	}

	public void setPropietarioRealDomicilioNumExt(String propietarioRealDomicilioNumExt) {
		this.propietarioRealDomicilioNumExt = propietarioRealDomicilioNumExt;
	}

	public String getPropietarioRealDomicilioNumInt() {
		return propietarioRealDomicilioNumInt;
	}

	public void setPropietarioRealDomicilioNumInt(String propietarioRealDomicilioNumInt) {
		this.propietarioRealDomicilioNumInt = propietarioRealDomicilioNumInt;
	}

	public String getPropietarioRealDomicilioColonia() {
		return propietarioRealDomicilioColonia;
	}

	public void setPropietarioRealDomicilioColonia(String propietarioRealDomicilioColonia) {
		this.propietarioRealDomicilioColonia = propietarioRealDomicilioColonia;
	}

	public String getPropietarioRealDomicilioCp() {
		return propietarioRealDomicilioCp;
	}

	public void setPropietarioRealDomicilioCp(String propietarioRealDomicilioCp) {
		this.propietarioRealDomicilioCp = propietarioRealDomicilioCp;
	}

	public String getPropietarioRealDomicilioCiudad() {
		return propietarioRealDomicilioCiudad;
	}

	public void setPropietarioRealDomicilioCiudad(String propietarioRealDomicilioCiudad) {
		this.propietarioRealDomicilioCiudad = propietarioRealDomicilioCiudad;
	}

	public String getPropietarioRealDomicilioEntidad() {
		return propietarioRealDomicilioEntidad;
	}

	public void setPropietarioRealDomicilioEntidad(String propietarioRealDomicilioEntidad) {
		this.propietarioRealDomicilioEntidad = propietarioRealDomicilioEntidad;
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

	public String getEstatus() {
		return estatus;
	}

	public void setEstatus(String estatus) {
		this.estatus = estatus;
	}

	public String getElaboroNombre() {
		return elaboroNombre;
	}

	public void setElaboroNombre(String elaboroNombre) {
		this.elaboroNombre = elaboroNombre;
	}

	public Map<String, String> getSources() {
		return sources;
	}

	public void setSources(Map<String, String> sources) {
		this.sources = sources;
	}

	public List<Alert> getAlerts() {
		return alerts;
	}

	public void setAlerts(List<Alert> alerts) {
		this.alerts = alerts;
	}
}
