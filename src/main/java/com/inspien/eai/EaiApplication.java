package com.inspien.eai;

import com.inspien.eai.setup.Setup;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class EaiApplication {

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("setup")) {
            Setup.main(args);
            return;
        }
        SpringApplication.run(EaiApplication.class, args);
    }
}
