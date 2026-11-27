package com.proyecto_final.ms_customer.application.service;

import com.proyecto_final.ms_customer.application.port.out.CustomerRepositoryPort;
import com.proyecto_final.ms_customer.domain.model.Customer;
import com.proyecto_final.ms_customer.support.CustomerMother;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.subscribers.TestSubscriber;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("FindAllCustomersService")
class FindAllCustomersServiceTest {

    @Mock
    private CustomerRepositoryPort customerRepositoryPort;

    private FindAllCustomersService findAllCustomersService;

    @BeforeEach
    void setUp() {
        findAllCustomersService = new FindAllCustomersService(customerRepositoryPort);
    }

    @Nested
    @DisplayName("findAll")
    class FindAll {

        @Nested
        @Tag("success-case")
        @DisplayName("Casos de exito")
        class SuccessCases {

            @Test
            @DisplayName("findAll - existen clientes activos - retorna todos los clientes")
            void findAll_activeCustomersExist_returnsAllCustomers() {
                // Arrange
                Customer first = CustomerMother.activePersonalCustomer();
                Customer second = CustomerMother.activeBusinessCustomer();
                when(customerRepositoryPort.findAllActive()).thenReturn(Flowable.just(first, second));

                // Act
                TestSubscriber<Customer> testSubscriber = findAllCustomersService.findAll().test();

                // Assert
                testSubscriber.assertComplete();
                testSubscriber.assertValues(first, second);
            }
        }

        @Nested
        @Tag("rare-case")
        @DisplayName("Casos poco frecuentes")
        class RareCases {

            @Test
            @DisplayName("findAll - no existen clientes activos - retorna un flujo vacio")
            void findAll_noActiveCustomers_returnsEmptyFlow() {
                // Arrange
                when(customerRepositoryPort.findAllActive()).thenReturn(Flowable.empty());

                // Act
                TestSubscriber<Customer> testSubscriber = findAllCustomersService.findAll().test();

                // Assert
                testSubscriber.assertComplete();
                testSubscriber.assertNoValues();
            }
        }

        @Nested
        @Tag("unexpected-case")
        @DisplayName("Casos inesperados")
        class UnexpectedCases {

            @Test
            @DisplayName("findAll - el repositorio falla con error no declarado - propaga el error")
            void findAll_repositoryFailsWithUnexpectedError_propagatesError() {
                // Arrange
                RuntimeException databaseError = new RuntimeException("Mongo connection lost");
                when(customerRepositoryPort.findAllActive()).thenReturn(Flowable.error(databaseError));

                // Act
                TestSubscriber<Customer> testSubscriber = findAllCustomersService.findAll().test();

                // Assert
                testSubscriber.assertError(databaseError);
            }
        }
    }
}
