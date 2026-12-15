package com.inspien.eai.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** ftp.* from config.properties. */
@Getter
@Setter
@ConfigurationProperties("ftp")
public class FtpProperties {

    private String host;
    private int port = 21;
    private String user;
    private String password;
    private String dir;
}
