package com.loop.dfs.rdas.soap.dto;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlElementWrapper;
import jakarta.xml.bind.annotation.XmlRootElement;

import java.util.ArrayList;
import java.util.List;

@XmlRootElement(name = "ListOfCurrenciesByNameResponse")
@XmlAccessorType(XmlAccessType.FIELD)
public class ListOfCurrenciesByNameResponse {

    @XmlElementWrapper(name = "ListOfCurrenciesByNameResult")
    @XmlElement(name = "tCurrency")
    private List<TCurrency> result = new ArrayList<>();

    public List<TCurrency> getResult() { return result; }
    public void setResult(List<TCurrency> result) { this.result = result; }
}
