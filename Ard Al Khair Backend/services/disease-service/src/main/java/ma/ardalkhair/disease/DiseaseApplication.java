package ma.ardalkhair.disease;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class DiseaseApplication { public static void main(String[] args) { SpringApplication.run(DiseaseApplication.class, args); } }
