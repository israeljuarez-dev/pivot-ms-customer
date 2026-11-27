package com.proyecto_final.ms_customer.application.service;

import com.proyecto_final.ms_customer.application.port.in.dto.CreateCustomerDto;
import com.proyecto_final.ms_customer.application.port.out.CustomerRepositoryPort;
import com.proyecto_final.ms_customer.domain.exception.DuplicateCustomerException;
import com.proyecto_final.ms_customer.domain.exception.InvalidDocumentTypeException;
import com.proyecto_final.ms_customer.domain.model.Customer;
import com.proyecto_final.ms_customer.domain.model.CustomerTypeEnum;
import com.proyecto_final.ms_customer.domain.model.DocumentTypeEnum;
import com.proyecto_final.ms_customer.support.CustomerMother;
import io.reactivex.rxjava3.core.Single;
import io.reactivex.rxjava3.observers.TestObserver;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias reactivas de CreateCustomerService.
 * Se usa TestObserver (equivalente de StepVerifier para RxJava3) porque el caso de uso
 * trabaja con Single/Completable de RxJava, no con Mono/Flux de Reactor.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("CreateCustomerService")
class CreateCustomerServiceTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2026-01-10T10:00:00Z");

    @Mock
    private CustomerRepositoryPort customerRepositoryPort;

    private CreateCustomerService createCustomerService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC);
        createCustomerService = new CreateCustomerService(customerRepositoryPort, clock);
    }

    @Nested
    @DisplayName("create")
    class Create {

        @Nested
        @Tag("success-case")
        @DisplayName("Casos de exito")
        class SuccessCases {

            @Test
            @DisplayName("create - cliente personal no duplicado - retorna el cliente activo guardado")
            void create_newPersonalCustomer_returnsSavedActiveCustomer() {
                // Arrange
                CreateCustomerDto dto = CustomerMother.createPersonalCustomerDto();
                when(customerRepositoryPort.existsActiveByDocument(dto.documentType(), dto.documentNumber()))
                        .thenReturn(Single.just(false));
                when(customerRepositoryPort.save(any(Customer.class)))
                        .thenAnswer(invocation -> Single.just(invocation.getArgument(0)));

                // Act
                TestObserver<Customer> testObserver = createCustomerService.create(dto).test();

                // Assert
                testObserver.assertComplete();
                testObserver.assertNoErrors();
                Customer saved = testObserver.values().get(0);
                assertNotNull(saved);
                assertAll(
                        () -> assertEquals(dto.type(), saved.getType()),
                        () -> assertEquals(dto.documentType(), saved.getDocumentType()),
                        () -> assertEquals(dto.documentNumber(), saved.getDocumentNumber()),
                        () -> assertTrue(saved.isActive()),
                        () -> assertEquals(FIXED_INSTANT, saved.getCreatedAt()),
                        () -> assertEquals(FIXED_INSTANT, saved.getUpdatedAt())
                );
            }
        }

        @Nested
        @Tag("rare-case")
        @DisplayName("Casos poco frecuentes")
        class RareCases {

            @ParameterizedTest(name = "[{index}] type={0} documentType={1}")
            @DisplayName("create - combinacion de tipo y documento admitida - guarda el cliente")
            @CsvSource({
                    "PERSONAL, DNI",
                    "PERSONAL, CEX",
                    "PERSONAL, PASSPORT",
                    "BUSINESS, RUC"
            })
            void create_everyAllowedTypeAndDocumentCombination_savesCustomer(
                    CustomerTypeEnum type, DocumentTypeEnum documentType) {
                // Arrange
                CreateCustomerDto dto = CreateCustomerDto.builder()
                        .type(type)
                        .documentType(documentType)
                        .documentNumber("12345678")
                        .legalName("John Doe")
                        .email("john.doe@mail.com")
                        .phoneNumber("987654321")
                        .build();
                when(customerRepositoryPort.existsActiveByDocument(documentType, "12345678"))
                        .thenReturn(Single.just(false));
                when(customerRepositoryPort.save(any(Customer.class)))
                        .thenAnswer(invocation -> Single.just(invocation.getArgument(0)));

                // Act
                TestObserver<Customer> testObserver = createCustomerService.create(dto).test();

                // Assert
                testObserver.assertComplete();
                testObserver.assertValueCount(1);
            }
        }

        @Nested
        @Tag("error-case")
        @DisplayName("Casos de error")
        class ErrorCases {

            @Test
            @DisplayName("create - tipo de documento no permitido para el tipo de cliente "
                    + "- lanza InvalidDocumentTypeException sin consultar el repositorio")
            void create_documentTypeNotAllowedForCustomerType_throwsInvalidDocumentTypeException() {
                // Arrange
                CreateCustomerDto dto = CreateCustomerDto.builder()
                        .type(CustomerTypeEnum.BUSINESS)
                        .documentType(DocumentTypeEnum.DNI)
                        .documentNumber("12345678")
                        .legalName("Acme Corp")
                        .email("contact@acme.com")
                        .phoneNumber("987000111")
                        .build();

                // Act
                TestObserver<Customer> testObserver = createCustomerService.create(dto).test();

                // Assert
                testObserver.assertError(error ->
                        error instanceof InvalidDocumentTypeException
                                && ((InvalidDocumentTypeException) error).getCustomerType() == CustomerTypeEnum.BUSINESS
                                && ((InvalidDocumentTypeException) error).getDocumentType() == DocumentTypeEnum.DNI
                );
                verify(customerRepositoryPort, never()).existsActiveByDocument(any(), any());
                verify(customerRepositoryPort, never()).save(any());
            }

            @Test
            @DisplayName("create - ya existe un cliente activo con el mismo documento "
                    + "- lanza DuplicateCustomerException sin guardar")
            void create_duplicateActiveCustomer_throwsDuplicateCustomerExceptionWithoutSaving() {
                // Arrange
                CreateCustomerDto dto = CustomerMother.createPersonalCustomerDto();
                when(customerRepositoryPort.existsActiveByDocument(dto.documentType(), dto.documentNumber()))
                        .thenReturn(Single.just(true));

                // Act
                TestObserver<Customer> testObserver = createCustomerService.create(dto).test();

                // Assert
                testObserver.assertError(error ->
                        error instanceof DuplicateCustomerException
                                && ((DuplicateCustomerException) error).getDocumentType() == dto.documentType()
                                && ((DuplicateCustomerException) error).getDocumentNumber().equals(dto.documentNumber())
                );
                verify(customerRepositoryPort, never()).save(any());
            }
        }

        @Nested
        @Tag("unexpected-case")
        @DisplayName("Casos inesperados")
        class UnexpectedCases {

            @Test
            @DisplayName("create - la verificacion de duplicados falla con error no declarado "
                    + "- propaga el error sin guardar")
            void create_existsCheckFailsWithUnexpectedError_propagatesErrorWithoutSaving() {
                // Arrange
                CreateCustomerDto dto = CustomerMother.createPersonalCustomerDto();
                RuntimeException databaseError = new RuntimeException("Mongo connection lost");
                when(customerRepositoryPort.existsActiveByDocument(dto.documentType(), dto.documentNumber()))
                        .thenReturn(Single.error(databaseError));

                // Act
                TestObserver<Customer> testObserver = createCustomerService.create(dto).test();

                // Assert
                testObserver.assertError(databaseError);
                verify(customerRepositoryPort, never()).save(any());
            }

            @Test
            @DisplayName("create - el guardado falla con error no declarado - propaga el error")
            void create_saveFailsWithUnexpectedError_propagatesError() {
                // Arrange
                CreateCustomerDto dto = CustomerMother.createPersonalCustomerDto();
                RuntimeException databaseError = new RuntimeException("Mongo write timeout");
                when(customerRepositoryPort.existsActiveByDocument(dto.documentType(), dto.documentNumber()))
                        .thenReturn(Single.just(false));
                when(customerRepositoryPort.save(any(Customer.class)))
                        .thenReturn(Single.error(databaseError));

                // Act
                TestObserver<Customer> testObserver = createCustomerService.create(dto).test();

                // Assert
                testObserver.assertError(databaseError);
            }
        }
    }
}
