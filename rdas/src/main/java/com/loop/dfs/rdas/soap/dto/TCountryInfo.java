package com.loop.dfs.rdas.soap.dto;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlElementWrapper;
import jakarta.xml.bind.annotation.XmlType;

import java.util.ArrayList;
import java.util.List;

@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "tCountryInfo")
public class TCountryInfo {
    @XmlElement(name = "sISOCode")
    private String isoCode;
    @XmlElement(name = "sName")
    private String name;
    @XmlElement(name = "sCapitalCity")
    private String capitalCity;
    @XmlElement(name = "sPhoneCode")
    private String phoneCode;
    @XmlElement(name = "sContinentCode")
    private String continentCode;
    @XmlElement(name = "sCurrencyISOCode")
    private String currencyIsoCode;
    @XmlElement(name = "sCountryFlag")
    private String countryFlag;
    // Real WSDL: <Languages><tLanguage>...</tLanguage></Languages>
    @XmlElementWrapper(name = "Languages")
    @XmlElement(name = "tLanguage")
    private List<TLanguage> languages = new ArrayList<>();

    public String getIsoCode() { return isoCode; }
    public void setIsoCode(String isoCode) { this.isoCode = isoCode; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCapitalCity() { return capitalCity; }
    public void setCapitalCity(String capitalCity) { this.capitalCity = capitalCity; }
    public String getPhoneCode() { return phoneCode; }
    public void setPhoneCode(String phoneCode) { this.phoneCode = phoneCode; }
    public String getContinentCode() { return continentCode; }
    public void setContinentCode(String continentCode) { this.continentCode = continentCode; }
    public String getCurrencyIsoCode() { return currencyIsoCode; }
    public void setCurrencyIsoCode(String currencyIsoCode) { this.currencyIsoCode = currencyIsoCode; }
    public String getCountryFlag() { return countryFlag; }
    public void setCountryFlag(String countryFlag) { this.countryFlag = countryFlag; }
    public List<TLanguage> getLanguages() { return languages; }
    public void setLanguages(List<TLanguage> languages) { this.languages = languages; }
}
