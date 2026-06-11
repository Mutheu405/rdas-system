package com.loop.dfs.rdas.soap.dto;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlElementWrapper;
import jakarta.xml.bind.annotation.XmlRootElement;

import java.util.ArrayList;
import java.util.List;

@XmlRootElement(name = "ListOfContinentsByNameResponse")
@XmlAccessorType(XmlAccessType.FIELD)
public class ListOfContinentsByNameResponse {

    @XmlElementWrapper(name = "ListOfContinentsByNameResult")
    @XmlElement(name = "tContinent")
    private List<TContinent> result = new ArrayList<>();

    public List<TContinent> getResult() { return result; }
    public void setResult(List<TContinent> result) { this.result = result; }
}
