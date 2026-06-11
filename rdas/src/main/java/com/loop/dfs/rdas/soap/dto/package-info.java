/**
 * JAXB bindings for the upstream CountryInfo SOAP service.
 *
 * <p>The CountryInfo service publishes all elements under a single XML
 * namespace. Declaring it once here (with qualified element form) keeps every
 * DTO in this package free of repetitive namespace declarations.
 *
 * <p>These bindings are hand-written rather than generated from the live WSDL
 * on purpose: it keeps the build hermetic (no network call to the provider at
 * build time) and makes the SOAP contract explicit and reviewable in source.
 */
@jakarta.xml.bind.annotation.XmlSchema(
        namespace = "http://www.oorsprong.org/websamples.countryinfo",
        elementFormDefault = jakarta.xml.bind.annotation.XmlNsForm.QUALIFIED)
package com.loop.dfs.rdas.soap.dto;
