package com.busnexus;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class BusnexusBackendApplication {

	public static void main(String[] args) {
		SpringApplication.run(BusnexusBackendApplication.class, args);
	}

}
