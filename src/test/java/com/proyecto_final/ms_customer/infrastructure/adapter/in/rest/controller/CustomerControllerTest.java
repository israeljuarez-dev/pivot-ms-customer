package com.proyecto_final.ms_customer.infrastructure.adapter.in.rest.controller;

import com.proyecto_final.ms_customer.application.port.in.use_cases.*;
import com.proyecto_final.ms_customer.domain.exception.CustomerNotFoundException;
import com.proyecto_final.ms_customer.domain.exception.DuplicateCustomerException;
import com.proyecto_final.ms_customer.domain.exception.InvalidDocumentTypeException;
import com.proyecto_final.ms_customer.domain.model.Customer;
import com.proyecto_final.ms_customer.domain.model.CustomerTypeEnum;
import com.proyecto_final.ms_customer.domain.model.DocumentTypeEnum;
import com.proyecto_final.ms_customer.infrastructure.adapter.in.rest.dto.request.CreateCustomerRequestDto;
import com.proyecto_final.ms_customer.infrastructure.adapter.in.rest.dto.request.UpdateCustomerRequestDto;
import com.proyecto_final.ms_customer.infrastructure.adapter.in.rest.dto.response.CustomerResponseDto;
import com.proyecto_final.ms_customer.infrastructure.adapter.in.rest.dto.response.ErrorResponseDto;
import com.proyecto_final.ms_customer.infrastructure.adapter.in.rest.exception.GlobalExceptionHandler;
import com.proyecto_final.ms_customer.infrastructure.adapter.in.rest.mapper.CustomerRestMapper;
import com.proyecto_final.ms_customer.support.CustomerMother;
import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.core.Single;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.EntityExchangeResult;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias reactivas del controller con WebTestClient.bindToController,
 * tal como se indica en la guia de pruebas unitarias reactivas (sin levantar servidor).
 * Se incluye el GlobalExceptionHandler real (es parte del contrato HTTP del controller)
 * para verificar el codigo de estado exacto que recibe el cliente.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("CustomerController")
class CustomerControllerTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2026-01-10T10:00:00Z");

    @Mock
    private CreateCustomerUseCase createCustomerUseCase;

    @Mock
    private FindAllCustomersUseCase findAllCustomersUseCase;

    @Mock
    private FindCustomerByIdUseCase findCustomerByIdUseCase;

    @Mock
    private UpdateCustomerUseCase updateCustomerUseCase;

    @Mock
    private DeleteCustomerUseCase deleteCustomerUseCase;

    private WebTestClient webTestClient;

    @BeforeEach
    void setUp() {
        CustomerRestMapper customerRestMapper = new CustomerRestMapper();
        CustomerController customerController = new CustomerController(
                createCustomerUseCase,
                findAllCustomersUseCase,
                findCustomerByIdUseCase,
                updateCustomerUseCase,
                deleteCustomerUseCase,
                customerRestMapper);
        Clock fixedClock = Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC);

        webTestClient = WebTestClient.bindToController(customerController)
                .controllerAdvice(new GlobalExceptionHandler(fixedClock))
                .build();
    }

    @Nested
    @DisplayName("POST /customers")
    class Create {

        @Nested
        @Tag("success-case")
        @DisplayName("Casos de exito")
        class SuccessCases {

            @Test
            @DisplayName("create - solicitud valida - retorna 201 con el cliente creado")
            void create_validRequest_returns201WithCreatedCustomer() {
                // Arrange
                CreateCustomerRequestDto request = CreateCustomerRequestDto.builder()
                        .type(CustomerTypeEnum.PERSONAL)
                        .documentType(DocumentTypeEnum.DNI)
                        .documentNumber("12345678")
                        .legalName("John Doe")
                        .email("john.doe@mail.com")
                        .phoneNumber("987654321")
                        .build();
                Customer created = CustomerMother.activePersonalCustomer();
                when(createCustomerUseCase.create(any())).thenReturn(Single.just(created));

                // Act + Assert
                webTestClient.post().uri("/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue(request)
                        .exchange()
                        .expectStatus().isCreated()
                        .expectBody(CustomerResponseDto.class)
                        .value(response -> assertAll(
                                () -> {
                                    assert response != null;
                                    assertEquals(created.getId(), response.id());
                                },
                                () -> {
                                    assert response != null;
                                    assertEquals(created.getDocumentNumber(), response.documentNumber());
                                },
                                () -> {
                                    assert response != null;
                                    assertEquals(created.getLegalName(), response.legalName());
                                }
                        ));
            }
        }

        @Nested
        @Tag("error-case")
        @DisplayName("Casos de error")
        class ErrorCases {

            @Test
            @DisplayName("create - tipo de documento no admitido - retorna 422")
            void create_documentTypeNotAllowed_returns422() {

                // Arrange
                CreateCustomerRequestDto request = CreateCustomerRequestDto.builder()
                        .type(CustomerTypeEnum.BUSINESS)
                        .documentType(DocumentTypeEnum.DNI)
                        .documentNumber("12345678")
                        .legalName("Acme Corp")
                        .email("contact@acme.com")
                        .phoneNumber("987000111")
                        .build();

                when(createCustomerUseCase.create(any())).thenReturn(Single.error(
                        new InvalidDocumentTypeException(CustomerTypeEnum.BUSINESS, DocumentTypeEnum.DNI)
                ));

                // Act
                EntityExchangeResult<ErrorResponseDto> result = webTestClient.post()
                        .uri("/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue(request)
                        .exchange()
                        .expectBody(ErrorResponseDto.class)
                        .returnResult();

                // Assert
                assertEquals(422, result.getStatus().value());

                ErrorResponseDto error = result.getResponseBody();

                assertNotNull(error);
                assertEquals(422, error.status());
            }

            @Test
            @DisplayName("create - cliente duplicado - retorna 409")
            void create_duplicateCustomer_returns409() {
                // Arrange
                CreateCustomerRequestDto request = CreateCustomerRequestDto.builder()
                        .type(CustomerTypeEnum.PERSONAL)
                        .documentType(DocumentTypeEnum.DNI)
                        .documentNumber("12345678")
                        .legalName("John Doe")
                        .email("john.doe@mail.com")
                        .phoneNumber("987654321")
                        .build();
                when(createCustomerUseCase.create(any())).thenReturn(Single.error(
                        new DuplicateCustomerException(DocumentTypeEnum.DNI, "12345678")));

                // Act + Assert
                webTestClient.post().uri("/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue(request)
                        .exchange()
                        .expectStatus().isEqualTo(409);
            }
        }
    }

    @Nested
    @DisplayName("GET /customers")
    class FindAll {

        @Nested
        @Tag("success-case")
        @DisplayName("Casos de exito")
        class SuccessCases {

            @Test
            @DisplayName("findAll - existen clientes - retorna 200 con la lista")
            void findAll_customersExist_returns200WithList() {
                // Arrange
                when(findAllCustomersUseCase.findAll()).thenReturn(Flowable.just(
                        CustomerMother.activePersonalCustomer(), CustomerMother.activeBusinessCustomer()));

                // Act + Assert
                webTestClient.get().uri("/customers")
                        .exchange()
                        .expectStatus().isOk()
                        .expectBodyList(CustomerResponseDto.class)
                        .hasSize(2);
            }
        }

        @Nested
        @Tag("rare-case")
        @DisplayName("Casos poco frecuentes")
        class RareCases {

            @Test
            @DisplayName("findAll - no existen clientes - retorna 200 con lista vacia")
            void findAll_noCustomers_returns200WithEmptyList() {
                // Arrange
                when(findAllCustomersUseCase.findAll()).thenReturn(Flowable.empty());

                // Act + Assert
                webTestClient.get().uri("/customers")
                        .exchange()
                        .expectStatus().isOk()
                        .expectBodyList(CustomerResponseDto.class)
                        .hasSize(0);
            }
        }
    }

    @Nested
    @DisplayName("GET /customers/{customerId}")
    class FindById {

        @Nested
        @Tag("success-case")
        @DisplayName("Casos de exito")
        class SuccessCases {

            @Test
            @DisplayName("findById - cliente existente - retorna 200 con el cliente")
            void findById_existingCustomer_returns200WithCustomer() {
                // Arrange
                Customer customer = CustomerMother.activePersonalCustomer();
                when(findCustomerByIdUseCase.findById(customer.getId())).thenReturn(Single.just(customer));

                // Act + Assert
                webTestClient.get().uri("/customers/{customerId}", customer.getId())
                        .exchange()
                        .expectStatus().isOk()
                        .expectBody(CustomerResponseDto.class)
                        .value(response -> assertEquals(customer.getId(), response.id()));
            }
        }

        @Nested
        @Tag("error-case")
        @DisplayName("Casos de error")
        class ErrorCases {

            @Test
            @DisplayName("findById - cliente inexistente - retorna 404")
            void findById_missingCustomer_returns404() {
                // Arrange
                when(findCustomerByIdUseCase.findById("missing-id"))
                        .thenReturn(Single.error(new CustomerNotFoundException("missing-id")));

                // Act + Assert
                webTestClient.get().uri("/customers/{customerId}", "missing-id")
                        .exchange()
                        .expectStatus().isNotFound()
                        .expectBody(ErrorResponseDto.class)
                        .value(error -> {
                            assert error != null;
                            assertFalse(error.message().isBlank());
                        });
            }
        }
    }

    @Nested
    @DisplayName("PUT /customers/{customerId}")
    class Update {

        @Nested
        @Tag("success-case")
        @DisplayName("Casos de exito")
        class SuccessCases {

            @Test
            @DisplayName("update - solicitud valida - retorna 200 con el cliente actualizado")
            void update_validRequest_returns200WithUpdatedCustomer() {
                // Arrange
                Customer updated = CustomerMother.activePersonalCustomer().toBuilder()
                        .legalName("John Doe Updated")
                        .build();
                UpdateCustomerRequestDto request = UpdateCustomerRequestDto.builder()
                        .legalName("John Doe Updated")
                        .email("john.doe@mail.com")
                        .phoneNumber("987654321")
                        .build();
                when(updateCustomerUseCase.update(any())).thenReturn(Single.just(updated));

                // Act + Assert
                webTestClient.put().uri("/customers/{customerId}", updated.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue(request)
                        .exchange()
                        .expectStatus().isOk()
                        .expectBody(CustomerResponseDto.class)
                        .value(response -> assertEquals("John Doe Updated", response.legalName()));
            }
        }

        @Nested
        @Tag("error-case")
        @DisplayName("Casos de error")
        class ErrorCases {

            @Test
            @DisplayName("update - cliente inexistente - retorna 404")
            void update_missingCustomer_returns404() {
                // Arrange
                UpdateCustomerRequestDto request = UpdateCustomerRequestDto.builder()
                        .legalName("John Doe Updated")
                        .email("john.doe@mail.com")
                        .phoneNumber("987654321")
                        .build();
                when(updateCustomerUseCase.update(any()))
                        .thenReturn(Single.error(new CustomerNotFoundException("missing-id")));

                // Act + Assert
                webTestClient.put().uri("/customers/{customerId}", "missing-id")
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue(request)
                        .exchange()
                        .expectStatus().isNotFound();
            }
        }
    }

    @Nested
    @DisplayName("DELETE /customers/{customerId}")
    class Delete {

        @Nested
        @Tag("success-case")
        @DisplayName("Casos de exito")
        class SuccessCases {

            @Test
            @DisplayName("delete - cliente existente - retorna 204 sin contenido")
            void delete_existingCustomer_returns204NoContent() {
                // Arrange
                when(deleteCustomerUseCase.delete(CustomerMother.VALID_CUSTOMER_ID))
                        .thenReturn(Completable.complete());

                // Act + Assert
                webTestClient.delete().uri("/customers/{customerId}", CustomerMother.VALID_CUSTOMER_ID)
                        .exchange()
                        .expectStatus().isNoContent()
                        .expectBody().isEmpty();
            }
        }

        @Nested
        @Tag("error-case")
        @DisplayName("Casos de error")
        class ErrorCases {

            @Test
            @DisplayName("delete - cliente inexistente - retorna 404")
            void delete_missingCustomer_returns404() {
                // Arrange
                when(deleteCustomerUseCase.delete("missing-id"))
                        .thenReturn(Completable.error(new CustomerNotFoundException("missing-id")));

                // Act + Assert
                webTestClient.delete().uri("/customers/{customerId}", "missing-id")
                        .exchange()
                        .expectStatus().isNotFound();
            }
        }
    }
}
