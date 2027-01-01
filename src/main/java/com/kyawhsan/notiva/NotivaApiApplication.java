package com.kyawhsan.notiva;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@EnableAsync
@SpringBootApplication
public class NotivaApiApplication {

	public static void main(String[] args) {
		SpringApplication.run(NotivaApiApplication.class, args);
	}

}
