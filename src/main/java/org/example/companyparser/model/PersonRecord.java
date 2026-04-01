package org.example.companyparser.model;

import java.util.Objects;

/**
 * Строка итогового Excel.
 */
public class PersonRecord {

    private String company;
    private String registrationNumber;
    private String role;
    private String fullName;
    private String birthDate;
    private String inn;

    public PersonRecord() {
    }

    public PersonRecord(String company, String role, String fullName, String birthDate, String inn) {
        this.company = company;
        this.role = role;
        this.fullName = fullName;
        this.birthDate = birthDate;
        this.inn = inn;
    }

    public String getCompany() {
        return company;
    }

    public void setCompany(String company) {
        this.company = company;
    }

    public String getRegistrationNumber() {
        return registrationNumber;
    }

    public void setRegistrationNumber(String registrationNumber) {
        this.registrationNumber = registrationNumber;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getBirthDate() {
        return birthDate;
    }

    public void setBirthDate(String birthDate) {
        this.birthDate = birthDate;
    }

    public String getInn() {
        return inn;
    }

    public void setInn(String inn) {
        this.inn = inn;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof PersonRecord that)) {
            return false;
        }
        return Objects.equals(company, that.company)
                && Objects.equals(registrationNumber, that.registrationNumber)
                && Objects.equals(role, that.role)
                && Objects.equals(fullName, that.fullName)
                && Objects.equals(birthDate, that.birthDate)
                && Objects.equals(inn, that.inn);
    }

    @Override
    public int hashCode() {
        return Objects.hash(company, registrationNumber, role, fullName, birthDate, inn);
    }
}
