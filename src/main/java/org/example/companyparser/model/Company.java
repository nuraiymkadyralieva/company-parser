package org.example.companyparser.model;

/**
 * Модель компании из входного Excel.
 */
public class Company {

    private String name;
    private String registrationNumber;

    public Company() {
    }

    public Company(String name) {
        this.name = name;
    }

    public Company(String name, String registrationNumber) {
        this.name = name;
        this.registrationNumber = registrationNumber;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getRegistrationNumber() {
        return registrationNumber;
    }

    public void setRegistrationNumber(String registrationNumber) {
        this.registrationNumber = registrationNumber;
    }
}
