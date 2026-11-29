package com.thekkekkara.insiders.identity;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import com.thekkekkara.insiders.identity.bootstrap.InitialPlatformAdminBootstrap;

import jakarta.annotation.PostConstruct;

@SpringBootApplication
public class IdentityServiceApplication {

	public static void main(String[] args) {
		if (java.util.Arrays.asList(args).contains("--bootstrap-admin")) {
			if (args.length != 1) {
				System.err.println("Bootstrap accepts only --bootstrap-admin; configure the database in the environment.");
				System.exit(1);
				return;
			}
			System.exit(InitialPlatformAdminBootstrap.run());
			return;
		}
		SpringApplication.run(IdentityServiceApplication.class, args);
	}

	@PostConstruct
	public void init() {
		// Standardize timezone to match PostgreSQL's IANA database
		TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"));
	}
}
