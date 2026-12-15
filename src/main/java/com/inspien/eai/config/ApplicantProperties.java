package com.inspien.eai.config;

import lombok.Getter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * applicant.* from config.properties. Bound through the constructor and checked at startup:
 * a missing name would put wrong file names on FTP, where files can never be deleted.
 */
@Getter
@ConfigurationProperties("applicant")
public class ApplicantProperties {

    /** Korean name, part of every receipt file name. */
    private final String name;
    /** APPLICANT_KEY, part of the composite PK of both tables. */
    private final String key;

    public ApplicantProperties(String name, String key) {
        if (name == null || name.isBlank() || key == null || key.isBlank()) {
            throw new IllegalStateException("applicant.name and applicant.key must be set in config.properties");
        }
        this.name = name.trim();
        this.key = key.trim();
    }
}
