package com.proyecto_final.ms_customer.application.service;

import com.proyecto_final.ms_customer.application.port.in.use_cases.FindCustomerByIdUseCase;
import com.proyecto_final.ms_customer.application.port.out.CustomerRepositoryPort;
import com.proyecto_final.ms_customer.domain.exception.CustomerNotFoundException;
import com.proyecto_final.ms_customer.domain.model.Customer;
import com.proyecto_final.ms_customer.support.CustomerMother;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * DeleteCustomerService depende de FindCustomerByIdUseCase como colaborador (frontera de
 * aplicacion) y se simula; la logica propia de busqueda ya se prueba en FindByIdCustomerServiceTest.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("DeleteCustomerService")
class DeleteCustomerServiceTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2026-01-10T10:00:00Z");

    @Mock
    private FindCustomerByIdUseCase findCustomerByIdUseCase;

    @Mock
    private CustomerRepositoryPort customerRepositoryPort;

    @Captor
    private ArgumentCaptor<Customer> customerCaptor;

    private DeleteCustomerService deleteCustomerService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC);
        deleteCustomerService = new DeleteCustomerService(findCustomerByIdUseCase, customerRepositoryPort, clock);
    }

    @Nested
    @DisplayName("delete")
    class Delete {

        @Nested
        @Tag("success-case")
        @DisplayName("Casos de exito")
        class SuccessCases {

            @Test
            @DisplayName("delete - cliente activo existente - lo guarda inactivo y completa")
            void delete_existingActiveCustomer_savesItInactiveAndCompletes() {
                // Arrange
                Customer existing = CustomerMother.activePersonalCustomer();
                when(findCustomerByIdUseCase.findById(existing.getId())).thenReturn(Single.just(existing));
                when(customerRepositoryPort.save(any(Customer.class)))
                        .thenAnswer(invocation -> Single.just(invocation.getArgument(0)));

                // Act
                TestObserver<Void> testObserver = deleteCustomerService.delete(existing.getId()).test();

                // Assert
                testObserver.assertComplete();
                testObserver.assertNoErrors();
                verify(customerRepositoryPort).save(customerCaptor.capture());
                Customer saved = customerCaptor.getValue();
                assertAll(
                        () -> assertEquals(existing.getId(), saved.getId()),
                        () -> assertFalse(saved.isActive()),
                        () -> assertEquals(FIXED_INSTANT, saved.getUpdatedAt())
                );
            }
        }

        @Nested
        @Tag("error-case")
        @DisplayName("Casos de error")
        class ErrorCases {

            @Test
            @DisplayName("delete - cliente inexistente o inactivo - propaga CustomerNotFoundException sin guardar")
            void delete_customerNotFoundOrInactive_propagatesCustomerNotFoundExceptionWithoutSaving() {
                // Arrange
                CustomerNotFoundException notFound = new CustomerNotFoundException("missing-id");
                when(findCustomerByIdUseCase.findById("missing-id")).thenReturn(Single.error(notFound));

                // Act
                TestObserver<Void> testObserver = deleteCustomerService.delete("missing-id").test();

                // Assert
                testObserver.assertError(CustomerNotFoundException.class);
                verify(customerRepositoryPort, never()).save(any());
            }
        }

        @Nested
        @Tag("unexpected-case")
        @DisplayName("Casos inesperados")
        class UnexpectedCases {

            @Test
            @DisplayName("delete - el guardado falla con error no declarado - propaga el error")
            void delete_saveFailsWithUnexpectedError_propagatesError() {
                // Arrange
                Customer existing = CustomerMother.activePersonalCustomer();
                RuntimeException databaseError = new RuntimeException("Mongo write timeout");
                when(findCustomerByIdUseCase.findById(existing.getId())).thenReturn(Single.just(existing));
                when(customerRepositoryPort.save(any(Customer.class))).thenReturn(Single.error(databaseError));

                // Act
                TestObserver<Void> testObserver = deleteCustomerService.delete(existing.getId()).test();

                // Assert
                testObserver.assertError(databaseError);
            }
        }
    }
}
