package com.loop.dfs.rdas.soap;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.loop.dfs.rdas.soap.client.SoapCountryInfoClient;
import com.loop.dfs.rdas.soap.dto.FullCountryInfoAllCountries;
import com.loop.dfs.rdas.soap.dto.FullCountryInfoAllCountriesResponse;
import com.loop.dfs.rdas.soap.dto.ListOfContinentsByName;
import com.loop.dfs.rdas.soap.dto.ListOfContinentsByNameResponse;
import com.loop.dfs.rdas.soap.dto.ListOfCurrenciesByName;
import com.loop.dfs.rdas.soap.dto.ListOfCurrenciesByNameResponse;
import com.loop.dfs.rdas.soap.dto.TCountryInfo;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.oxm.jaxb.Jaxb2Marshaller;
import org.springframework.ws.client.core.WebServiceTemplate;
import org.springframework.ws.soap.saaj.SaajSoapMessageFactory;

import java.util.List;

import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Validates that the hand-written JAXB bindings correctly (un)marshal the SOAP
 * contract, exercised against the same WireMock fixtures used by docker-compose.
 * This is the guard that keeps the DTOs and the upstream schema in agreement.
 */
class SoapCountryInfoClientContractTest {

    private static WireMockServer wireMock;
    private static SoapCountryInfoClient client;

    @BeforeAll
    static void startStub() throws Exception {
        wireMock = new WireMockServer(options()
                .dynamicPort()
                .usingFilesUnderDirectory("mock/wiremock"));
        wireMock.start();

        Jaxb2Marshaller marshaller = new Jaxb2Marshaller();
        marshaller.setClassesToBeBound(
                FullCountryInfoAllCountries.class, FullCountryInfoAllCountriesResponse.class,
                ListOfContinentsByName.class, ListOfContinentsByNameResponse.class,
                ListOfCurrenciesByName.class, ListOfCurrenciesByNameResponse.class);
        marshaller.afterPropertiesSet();

        SaajSoapMessageFactory messageFactory = new SaajSoapMessageFactory();
        messageFactory.afterPropertiesSet();

        WebServiceTemplate template = new WebServiceTemplate(messageFactory);
        template.setMarshaller(marshaller);
        template.setUnmarshaller(marshaller);

        String baseUrl = "http://localhost:" + wireMock.port() + "/ws/CountryInfoService.wso";
        client = new SoapCountryInfoClient(template, baseUrl);
    }

    @AfterAll
    static void stopStub() {
        if (wireMock != null) {
            wireMock.stop();
        }
    }

    @Test
    void fetchAllCountries_parsesEveryCountryAndNestedLanguages() {
        List<TCountryInfo> countries = client.fetchAllCountries();
        assertThat(countries).hasSize(7);

        TCountryInfo kenya = countries.stream()
                .filter(c -> "KE".equals(c.getIsoCode())).findFirst().orElseThrow();
        assertThat(kenya.getName()).isEqualTo("Kenya");
        assertThat(kenya.getCapitalCity()).isEqualTo("Nairobi");
        assertThat(kenya.getCurrencyIsoCode()).isEqualTo("KES");
        assertThat(kenya.getLanguages()).extracting("name").contains("Swahili", "English");
    }

    @Test
    void fetchContinents_parsesList() {
        assertThat(client.fetchContinents()).extracting("name")
                .contains("Africa", "Europe", "North America");
    }

    @Test
    void fetchCurrencies_parsesList() {
        assertThat(client.fetchCurrencies()).extracting("isoCode")
                .contains("KES", "EUR", "USD");
    }
}
