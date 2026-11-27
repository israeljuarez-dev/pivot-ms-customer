package com.proyecto_final.ms_customer.application.service;

import com.proyecto_final.ms_customer.application.port.in.dto.UpdateCustomerDto;
import com.proyecto_final.ms_customer.application.port.out.CustomerRepositoryPort;
import com.proyecto_final.ms_customer.domain.exception.CustomerNotFoundException;
import com.proyecto_final.ms_customer.domain.model.Customer;
import com.proyecto_final.ms_customer.support.CustomerMother;
import io.reactivex.rxjava3.core.Maybe;
import io.reactivex.rxjava3.core.Single;
import io.reactivex.rxjava3.observers.TestObserver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("UpdateCustomerService")
class UpdateCustomerServiceTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2026-01-10T10:00:00Z");

    @Mock
    private CustomerRepositoryPort customerRepositoryPort;

    @Captor
    private ArgumentCaptor<Customer> customerCaptor;

    private UpdateCustomerService updateCustomerService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC);
        updateCustomerService = new UpdateCustomerService(customerRepositoryPort, clock);
    }

    @Nested
    @DisplayName("update")
    class Update {

        @Nested
        @Tag("success-case")
        @DisplayName("Casos de exito")
        class SuccessCases {

            @Test
            @DisplayName("update - cliente activo existente - actualiza datos de contacto y conserva la identidad")
            void update_existingActiveCustomer_updatesContactDataAndKeepsIdentity() {
                // Arrange
                Customer existing = CustomerMother.activePersonalCustomer();
                UpdateCustomerDto dto = CustomerMother.updateCustomerDto(existing.getId());
                when(customerRepositoryPort.findActiveById(existing.getId())).thenReturn(Maybe.just(existing));
                when(customerRepositoryPort.save(any(Customer.class)))
                        .thenAnswer(invocation -> Single.just(invocation.getArgument(0)));

                // Act
                TestObserver<Customer> testObserver = updateCustomerService.update(dto).test();

                // Assert
                testObserver.assertComplete();
                verify(customerRepositoryPort).save(customerCaptor.capture());
                Customer saved = customerCaptor.getValue();
                assertAll(
                        () -> assertEquals(existing.getId(), saved.getId()),
                        () -> assertEquals(existing.getDocumentType(), saved.getDocumentType()),
                        () -> assertEquals(existing.getDocumentNumber(), saved.getDocumentNumber()),
                        () -> assertEquals(dto.legalName(), saved.getLegalName()),
                        () -> assertEquals(dto.email(), saved.getEmail()),
                        () -> assertEquals(dto.phoneNumber(), saved.getPhoneNumber()),
                        () -> assertEquals(FIXED_INSTANT, saved.getUpdatedAt())
                );
            }
        }

        @Nested
        @Tag("error-case")
        @DisplayName("Casos de error")
        class ErrorCases {

            @Test
            @DisplayName("update - cliente inexistente o inactivo - lanza CustomerNotFoundException sin guardar")
            void update_customerNotFoundOrInactive_throwsCustomerNotFoundExceptionWithoutSaving() {
                // Arrange
                UpdateCustomerDto dto = CustomerMother.updateCustomerDto("missing-id");
                when(customerRepositoryPort.findActiveById("missing-id")).thenReturn(Maybe.empty());

                // Act
                TestObserver<Customer> testObserver = updateCustomerService.update(dto).test();

                // Assert
                testObserver.assertError(error ->
                        error instanceof CustomerNotFoundException
                                && ((CustomerNotFoundException) error).getCustomerId().equals("missing-id")
                );

                verify(customerRepositoryPort, never()).save(any());
            }
        }

        @Nested
        @Tag("unexpected-case")
        @DisplayName("Casos inesperados")
        class UnexpectedCases {

            @Test
            @DisplayName("update - el guardado falla con error no declarado - propaga el error")
            void update_saveFailsWithUnexpectedError_propagatesError() {
                // Arrange
                Customer existing = CustomerMother.activePersonalCustomer();
                UpdateCustomerDto dto = CustomerMother.updateCustomerDto(existing.getId());
                RuntimeException databaseError = new RuntimeException("Mongo write timeout");
                when(customerRepositoryPort.findActiveById(existing.getId())).thenReturn(Maybe.just(existing));
                when(customerRepositoryPort.save(any(Customer.class))).thenReturn(Single.error(databaseError));

                // Act
                TestObserver<Customer> testObserver = updateCustomerService.update(dto).test();

                // Assert
                testObserver.assertError(databaseError);
            }
        }
    }
}
