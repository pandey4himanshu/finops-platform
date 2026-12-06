package com.finops.invoice_service;

import org.springframework.boot.SpringApplication;

public class TestInvoiceServiceApplication {

	public static void main(String[] args) {
		SpringApplication.from(InvoiceServiceApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
