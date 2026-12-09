package fr.epita.gitpushforce.itadaki;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class ItadakiApplication {

    public static void main(String[] args) {
        SpringApplication.run(ItadakiApplication.class, args);
    }

}
