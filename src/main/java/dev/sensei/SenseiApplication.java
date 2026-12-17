package dev.sensei;

import dev.sensei.config.DataDirectory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Entry point. The data directory is prepared (and checked) before Spring starts,
 * because the default SQLite database and the optional local config file live there.
 *
 * @author ricardogtx
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class SenseiApplication {

    public static void main(String[] args) {
        DataDirectory.prepare(DataDirectory.resolve(System.getenv()));
        SpringApplication.run(SenseiApplication.class, args);
    }
}
