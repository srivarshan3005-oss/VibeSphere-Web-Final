package com.vibesphere.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication
// The Life, Humanity Mind and Mission Earth modules declare their Spring Data repositories as
// nested interfaces (e.g. MeRepositories.Members). Spring Data skips nested interfaces unless this flag is set.
@EnableJpaRepositories(basePackages = "com.vibesphere.api", considerNestedRepositories = true)
public class VibeSphereApplication {
    public static void main(String[] args) {
        SpringApplication.run(VibeSphereApplication.class, args);
    }
}
