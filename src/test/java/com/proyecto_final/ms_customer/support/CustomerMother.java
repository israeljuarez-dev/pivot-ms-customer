package com.proyecto_final.ms_customer.support;

import com.proyecto_final.ms_customer.application.port.in.dto.CreateCustomerDto;
import com.proyecto_final.ms_customer.application.port.in.dto.UpdateCustomerDto;
import com.proyecto_final.ms_customer.domain.model.Customer;
import com.proyecto_final.ms_customer.domain.model.CustomerTypeEnum;
import com.proyecto_final.ms_customer.domain.model.DocumentTypeEnum;

import java.time.Instant;

/**
 * Object Mother: crea instancias validas y nuevas de Customer y sus DTOs para los tests.
 * Cada metodo devuelve una instancia nueva; nunca se comparte una misma referencia entre tests.
 */
public final class CustomerMother {

    public static final String VALID_CUSTOMER_ID = "cust-001";
    public static final Instant FIXED_INSTANT = Instant.parse("2026-01-10T10:00:00Z");

    private CustomerMother() {
    }

    public static Customer activePersonalCustomer() {
        return Customer.builder()
                .id(VALID_CUSTOMER_ID)
                .type(CustomerTypeEnum.PERSONAL)
                .documentType(DocumentTypeEnum.DNI)
                .documentNumber("12345678")
                .legalName("John Doe")
                .email("john.doe@mail.com")
                .phoneNumber("987654321")
                .isActive(true)
                .createdAt(FIXED_INSTANT)
                .updatedAt(FIXED_INSTANT)
                .build();
    }

    public static Customer activeBusinessCustomer() {
        return Customer.builder()
                .id("cust-002")
                .type(CustomerTypeEnum.BUSINESS)
                .documentType(DocumentTypeEnum.RUC)
                .documentNumber("20123456789")
                .legalName("Acme Corp")
                .email("contact@acme.com")
                .phoneNumber("987000111")
                .isActive(true)
                .createdAt(FIXED_INSTANT)
                .updatedAt(FIXED_INSTANT)
                .build();
    }

    public static CreateCustomerDto createPersonalCustomerDto() {
        return CreateCustomerDto.builder()
                .type(CustomerTypeEnum.PERSONAL)
                .documentType(DocumentTypeEnum.DNI)
                .documentNumber("12345678")
                .legalName("John Doe")
                .email("john.doe@mail.com")
                .phoneNumber("987654321")
                .build();
    }

    public static UpdateCustomerDto updateCustomerDto(String customerId) {
        return UpdateCustomerDto.builder()
                .customerId(customerId)
                .legalName("John Doe Updated")
                .email("john.updated@mail.com")
                .phoneNumber("987654322")
                .build();
    }
}
