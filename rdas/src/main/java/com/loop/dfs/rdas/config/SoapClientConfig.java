package com.loop.dfs.rdas.config;

import com.loop.dfs.rdas.soap.dto.FullCountryInfoAllCountries;
import com.loop.dfs.rdas.soap.dto.FullCountryInfoAllCountriesResponse;
import com.loop.dfs.rdas.soap.dto.ListOfContinentsByName;
import com.loop.dfs.rdas.soap.dto.ListOfContinentsByNameResponse;
import com.loop.dfs.rdas.soap.dto.ListOfCurrenciesByName;
import com.loop.dfs.rdas.soap.dto.ListOfCurrenciesByNameResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.oxm.jaxb.Jaxb2Marshaller;
import org.springframework.ws.client.core.WebServiceTemplate;
import org.springframework.ws.soap.saaj.SaajSoapMessageFactory;
import org.springframework.ws.transport.http.ClientHttpRequestMessageSender;

import java.time.Duration;

/**
 * Wires the Spring-WS {@link WebServiceTemplate} used to talk to the CountryInfo
 * SOAP service: JAXB (un)marshalling over the hand-written DTOs, a SOAP 1.1
 * message factory, and an HTTP sender with explicit connect/read timeouts so a
 * slow upstream cannot pin threads indefinitely (it fails fast into the circuit breaker).
 */
@Configuration
public class SoapClientConfig {

    @Bean
    public Jaxb2Marshaller countryInfoMarshaller() {
        Jaxb2Marshaller marshaller = new Jaxb2Marshaller();
        marshaller.setClassesToBeBound(
                FullCountryInfoAllCountries.class,
                FullCountryInfoAllCountriesResponse.class,
                ListOfContinentsByName.class,
                ListOfContinentsByNameResponse.class,
                ListOfCurrenciesByName.class,
                ListOfCurrenciesByNameResponse.class);
        return marshaller;
    }

    @Bean
    public SaajSoapMessageFactory soapMessageFactory() {
        // CountryInfo service speaks SOAP 1.1.
        return new SaajSoapMessageFactory();
    }

    @Bean
    public ClientHttpRequestMessageSender soapMessageSender(
            @Value("${rdas.soap.connect-timeout:PT5S}") Duration connectTimeout,
            @Value("${rdas.soap.read-timeout:PT15S}") Duration readTimeout) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) connectTimeout.toMillis());
        factory.setReadTimeout((int) readTimeout.toMillis());
        return new ClientHttpRequestMessageSender(factory);
    }

    @Bean
    public WebServiceTemplate countryInfoWebServiceTemplate(Jaxb2Marshaller countryInfoMarshaller,
                                                            SaajSoapMessageFactory soapMessageFactory,
                                                            ClientHttpRequestMessageSender soapMessageSender) {
        WebServiceTemplate template = new WebServiceTemplate(soapMessageFactory);
        template.setMarshaller(countryInfoMarshaller);
        template.setUnmarshaller(countryInfoMarshaller);
        template.setMessageSender(soapMessageSender);
        return template;
    }
}
