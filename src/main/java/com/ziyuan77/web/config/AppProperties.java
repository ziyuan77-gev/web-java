package com.ziyuan77.web.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Strongly typed view over the {@code app.*} section of application.yml.
 */
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private String secretKey = "1a2b3c4d5e6f7g8h9i0j1k2l3m4n5o6p";
    private String adminPassword = "admin123";
    private String cleanPassword = "Passw0rdQq20120301xhdndmm";
    private String banPassword = "admin123456789";
    private String logDirectory = "logs";
    private boolean geoLookupEnabled = true;
    private int networkTestLimit = 20;
    private int goAiLevel = 10;

    public String getSecretKey() {
        return secretKey;
    }

    public void setSecretKey(String secretKey) {
        this.secretKey = secretKey;
    }

    public String getAdminPassword() {
        return adminPassword;
    }

    public void setAdminPassword(String adminPassword) {
        this.adminPassword = adminPassword;
    }

    public String getCleanPassword() {
        return cleanPassword;
    }

    public void setCleanPassword(String cleanPassword) {
        this.cleanPassword = cleanPassword;
    }

    public String getBanPassword() {
        return banPassword;
    }

    public void setBanPassword(String banPassword) {
        this.banPassword = banPassword;
    }

    public String getLogDirectory() {
        return logDirectory;
    }

    public void setLogDirectory(String logDirectory) {
        this.logDirectory = logDirectory;
    }

    public boolean isGeoLookupEnabled() {
        return geoLookupEnabled;
    }

    public void setGeoLookupEnabled(boolean geoLookupEnabled) {
        this.geoLookupEnabled = geoLookupEnabled;
    }

    public int getNetworkTestLimit() {
        return networkTestLimit;
    }

    public void setNetworkTestLimit(int networkTestLimit) {
        this.networkTestLimit = networkTestLimit;
    }

    public int getGoAiLevel() {
        return goAiLevel;
    }

    public void setGoAiLevel(int goAiLevel) {
        this.goAiLevel = goAiLevel;
    }
}
