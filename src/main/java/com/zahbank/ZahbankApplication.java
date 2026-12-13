
package com.zahbank;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class ZahbankApplication {

	public static void main(String[] args) {
		SpringApplication.run(
				ZahbankApplication.class,
				args
		);
	}
}
