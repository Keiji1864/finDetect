package com.ghostteam.findetect;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@org.springframework.scheduling.annotation.EnableScheduling
@SpringBootApplication
public class FindetectBackendApplication {

	public static void main(String[] args) {
		SpringApplication.run(FindetectBackendApplication.class, args);
	}

}
