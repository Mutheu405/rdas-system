package com.loop.dfs.rdas.soap.client;

import com.loop.dfs.rdas.api.error.SoapServiceUnavailableException;
import com.loop.dfs.rdas.soap.dto.FullCountryInfoAllCountries;
import com.loop.dfs.rdas.soap.dto.FullCountryInfoAllCountriesResponse;
import com.loop.dfs.rdas.soap.dto.ListOfContinentsByName;
import com.loop.dfs.rdas.soap.dto.ListOfContinentsByNameResponse;
import com.loop.dfs.rdas.soap.dto.ListOfCurrenciesByName;
import com.loop.dfs.rdas.soap.dto.ListOfCurrenciesByNameResponse;
import com.loop.dfs.rdas.soap.dto.TContinent;
import com.loop.dfs.rdas.soap.dto.TCountryInfo;
import com.loop.dfs.rdas.soap.dto.TCurrency;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.ws.client.core.WebServiceTemplate;
import org.springframework.ws.soap.client.core.SoapActionCallback;

import java.util.List;

/**
 * Spring-WS backed implementation of {@link CountryInfoSoapClient}.
 *
 * <p>Each call is wrapped by a Resilience4j circuit breaker and retry policy
 * (configured under {@code resilience4j.*} in application.yml). When the breaker
 * is open or retries are exhausted, the fallback converts the failure into a
 * {@link SoapServiceUnavailableException}, which the refresh layer treats as a
 * non-fatal "keep serving the existing snapshot" signal.
 */
@Slf4j
@Component
public class SoapCountryInfoClient implements CountryInfoSoapClient {

    // WSDL declares soapAction="" for all operations (document/literal style)
    private static final String SOAP_ACTION = "";
    private static final String CB = "countryInfoSoap";

    private final WebServiceTemplate webServiceTemplate;
    private final String baseUrl;

    public SoapCountryInfoClient(WebServiceTemplate webServiceTemplate,
                                 @Value("${rdas.soap.base-url}") String baseUrl) {
        this.webServiceTemplate = webServiceTemplate;
        this.baseUrl = baseUrl;
    }

    @Override
    @Retry(name = CB)
    @CircuitBreaker(name = CB, fallbackMethod = "fetchAllCountriesFallback")
    public List<TCountryInfo> fetchAllCountries() {
        log.debug("Calling upstream FullCountryInfoAllCountries at {}", baseUrl);
        var response = (FullCountryInfoAllCountriesResponse) webServiceTemplate.marshalSendAndReceive(
                baseUrl, new FullCountryInfoAllCountries(),
                new SoapActionCallback(SOAP_ACTION));
        return response.getResult();
    }

    @Override
    @Retry(name = CB)
    @CircuitBreaker(name = CB, fallbackMethod = "fetchContinentsFallback")
    public List<TContinent> fetchContinents() {
        var response = (ListOfContinentsByNameResponse) webServiceTemplate.marshalSendAndReceive(
                baseUrl, new ListOfContinentsByName(),
                new SoapActionCallback(SOAP_ACTION));
        return response.getResult();
    }

    @Override
    @Retry(name = CB)
    @CircuitBreaker(name = CB, fallbackMethod = "fetchCurrenciesFallback")
    public List<TCurrency> fetchCurrencies() {
        var response = (ListOfCurrenciesByNameResponse) webServiceTemplate.marshalSendAndReceive(
                baseUrl, new ListOfCurrenciesByName(),
                new SoapActionCallback(SOAP_ACTION));
        return response.getResult();
    }

    // --- Resilience4j fallbacks (invoked when the breaker is open or retries are exhausted) ---

    @SuppressWarnings("unused")
    private List<TCountryInfo> fetchAllCountriesFallback(Throwable t) {
        throw new SoapServiceUnavailableException("FullCountryInfoAllCountries", t);
    }

    @SuppressWarnings("unused")
    private List<TContinent> fetchContinentsFallback(Throwable t) {
        throw new SoapServiceUnavailableException("ListOfContinentsByName", t);
    }

    @SuppressWarnings("unused")
    private List<TCurrency> fetchCurrenciesFallback(Throwable t) {
        throw new SoapServiceUnavailableException("ListOfCurrenciesByName", t);
    }
}
