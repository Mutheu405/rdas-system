package com.loop.dfs.rdas.soap.dto;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlElementWrapper;
import jakarta.xml.bind.annotation.XmlRootElement;

import java.util.ArrayList;
import java.util.List;

@XmlRootElement(name = "FullCountryInfoAllCountriesResponse")
@XmlAccessorType(XmlAccessType.FIELD)
public class FullCountryInfoAllCountriesResponse {

    @XmlElementWrapper(name = "FullCountryInfoAllCountriesResult")
    @XmlElement(name = "tCountryInfo")
    private List<TCountryInfo> result = new ArrayList<>();

    public List<TCountryInfo> getResult() { return result; }
    public void setResult(List<TCountryInfo> result) { this.result = result; }
}
