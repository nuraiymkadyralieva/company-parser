package org.example.companyparser.model;

/**
 * Данные компании, извлеченные из Rusprofile.
 */
public class RusprofileCompanyInfo {

    private String companyName;
    private String ceoFullName;
    private String ceoRoleTitle;
    private String ceoInn;
    private String officialWebsite;

    public RusprofileCompanyInfo() {
    }

    public RusprofileCompanyInfo(String companyName, String ceoFullName, String ceoRoleTitle, String ceoInn, String officialWebsite) {
        this.companyName = companyName;
        this.ceoFullName = ceoFullName;
        this.ceoRoleTitle = ceoRoleTitle;
        this.ceoInn = ceoInn;
        this.officialWebsite = officialWebsite;
    }

    public String getCompanyName() {
        return companyName;
    }

    public void setCompanyName(String companyName) {
        this.companyName = companyName;
    }

    public String getCeoFullName() {
        return ceoFullName;
    }

    public void setCeoFullName(String ceoFullName) {
        this.ceoFullName = ceoFullName;
    }

    public String getCeoRoleTitle() {
        return ceoRoleTitle;
    }

    public void setCeoRoleTitle(String ceoRoleTitle) {
        this.ceoRoleTitle = ceoRoleTitle;
    }

    public String getCeoInn() {
        return ceoInn;
    }

    public void setCeoInn(String ceoInn) {
        this.ceoInn = ceoInn;
    }

    public String getOfficialWebsite() {
        return officialWebsite;
    }

    public void setOfficialWebsite(String officialWebsite) {
        this.officialWebsite = officialWebsite;
    }

    @Override
    public String toString() {
        return "RusprofileCompanyInfo{"
                + "companyName='" + companyName + '\''
                + ", ceoFullName='" + ceoFullName + '\''
                + ", ceoRoleTitle='" + ceoRoleTitle + '\''
                + ", ceoInn='" + ceoInn + '\''
                + ", officialWebsite='" + officialWebsite + '\''
                + '}';
    }
}
