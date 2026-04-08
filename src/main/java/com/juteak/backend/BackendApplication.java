package com.juteak.backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point for the Spring Boot backend.
 * Running this class boots the Spring container and starts the web server.
 */
@SpringBootApplication
public class BackendApplication {

	public static void main(String[] args) {
		// Create the Spring application context and launch the backend server.
		SpringApplication.run(BackendApplication.class, args);
	}

}
