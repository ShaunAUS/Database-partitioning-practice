package com.study.partition;

import org.springframework.boot.SpringApplication;

public class TestPartitionStudyApplication {

	public static void main(String[] args) {
		SpringApplication.from(PartitionStudyApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
