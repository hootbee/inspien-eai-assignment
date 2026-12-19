package com.inspien.eai.config;

import lombok.Getter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@ConfigurationProperties("applicant")
public class ApplicantProperties {

    private final String name;
    private final String key;

    public ApplicantProperties(String name, String key) {
        if (name == null || name.isBlank() || key == null || key.isBlank()) {
            throw new IllegalStateException("applicant.name and applicant.key must be set in config.properties");
        }
        this.name = name.trim();
        this.key = key.trim();
    }
}
