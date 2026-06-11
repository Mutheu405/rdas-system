package com.loop.dfs.rdas;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

/**
 * Reference Data Aggregation Service (RDAS).
 *
 * <p>A read-optimised aggregation layer that turns a chatty third-party CountryInfo
 * SOAP service into a single, fast, filterable REST/JSON source of truth, by
 * materialising the (slow-changing) dataset into cache and serving all reads from it.
 */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class RdasApplication {
    public static void main(String[] args) {
        SpringApplication.run(RdasApplication.class, args);
    }
}
