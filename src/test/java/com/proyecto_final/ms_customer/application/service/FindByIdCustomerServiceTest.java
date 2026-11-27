package com.proyecto_final.ms_customer.application.service;

import com.proyecto_final.ms_customer.application.port.out.CustomerRepositoryPort;
import com.proyecto_final.ms_customer.domain.exception.CustomerNotFoundException;
import com.proyecto_final.ms_customer.domain.model.Customer;
import com.proyecto_final.ms_customer.support.CustomerMother;
import io.reactivex.rxjava3.core.Maybe;
import io.reactivex.rxjava3.observers.TestObserver;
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
@DisplayName("FindByIdCustomerService")
class FindByIdCustomerServiceTest {

    @Mock
    private CustomerRepositoryPort customerRepositoryPort;

    private FindByIdCustomerService findByIdCustomerService;

    @BeforeEach
    void setUp() {
        findByIdCustomerService = new FindByIdCustomerService(customerRepositoryPort);
    }

    @Nested
    @DisplayName("findById")
    class FindById {

        @Nested
        @Tag("success-case")
        @DisplayName("Casos de exito")
        class SuccessCases {

            @Test
            @DisplayName("findById - cliente activo existente - retorna el cliente")
            void findById_existingActiveCustomer_returnsCustomer() {
                // Arrange
                Customer customer = CustomerMother.activePersonalCustomer();
                when(customerRepositoryPort.findActiveById(CustomerMother.VALID_CUSTOMER_ID))
                        .thenReturn(Maybe.just(customer));

                // Act
                TestObserver<Customer> testObserver =
                        findByIdCustomerService.findById(CustomerMother.VALID_CUSTOMER_ID).test();

                // Assert
                testObserver.assertComplete();
                testObserver.assertValue(customer);
            }
        }

        @Nested
        @Tag("error-case")
        @DisplayName("Casos de error")
        class ErrorCases {

            @Test
            @DisplayName("findById - cliente inexistente o inactivo - lanza CustomerNotFoundException")
            void findById_customerNotFoundOrInactive_throwsCustomerNotFoundException() {
                // Arrange
                when(customerRepositoryPort.findActiveById("missing-id")).thenReturn(Maybe.empty());

                // Act
                TestObserver<Customer> testObserver = findByIdCustomerService.findById("missing-id").test();

                // Assert
                testObserver.assertError(error ->
                        error instanceof CustomerNotFoundException
                                && ((CustomerNotFoundException) error).getCustomerId().equals("missing-id")
                );
            }
        }

        @Nested
        @Tag("unexpected-case")
        @DisplayName("Casos inesperados")
        class UnexpectedCases {

            @Test
            @DisplayName("findById - el repositorio falla con error no declarado - propaga el error")
            void findById_repositoryFailsWithUnexpectedError_propagatesError() {
                // Arrange
                RuntimeException databaseError = new RuntimeException("Mongo connection lost");
                when(customerRepositoryPort.findActiveById(CustomerMother.VALID_CUSTOMER_ID))
                        .thenReturn(Maybe.error(databaseError));

                // Act
                TestObserver<Customer> testObserver =
                        findByIdCustomerService.findById(CustomerMother.VALID_CUSTOMER_ID).test();

                // Assert
                testObserver.assertError(databaseError);
            }
        }
    }
}
