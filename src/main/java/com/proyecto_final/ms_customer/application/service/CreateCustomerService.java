package com.proyecto_final.ms_customer.application.service;

import com.proyecto_final.ms_customer.application.port.in.dto.CreateCustomerDto;
import com.proyecto_final.ms_customer.application.port.in.use_cases.CreateCustomerUseCase;
import com.proyecto_final.ms_customer.application.port.out.CustomerRepositoryPort;
import com.proyecto_final.ms_customer.domain.exception.DuplicateCustomerException;
import com.proyecto_final.ms_customer.domain.exception.InvalidDocumentTypeException;
import com.proyecto_final.ms_customer.domain.model.Customer;
import com.proyecto_final.ms_customer.domain.model.ProfileCodeEnum;
import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Single;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;

/**
 * Implementa el caso de uso CreateCustomerUseCase del cliente: orquesta las reglas del negocio.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class CreateCustomerService implements CreateCustomerUseCase {

    private final CustomerRepositoryPort customerRepositoryPort;

    private final Clock clock;

    /**
     * {@inheritDoc}
     */
    @Override
    public Single<Customer> create(CreateCustomerDto createCustomerDto) {
        // MODIFICADO: se extrajeron los lambdas multilinea a metodos privados.
        // Elimina el conflicto de indentacion con Checkstyle y aplana la cadena reactiva.
        return Single.defer(() -> existsActiveCustomer(createCustomerDto))
                .flatMap(isDuplicated -> saveIfNotDuplicated(createCustomerDto, isDuplicated));
    }

    /**
     * Valida el tipo de documento y consulta si ya existe un cliente activo con ese documento.
     */
    private Single<Boolean> existsActiveCustomer(CreateCustomerDto createCustomerDto) {
        validateDocumentType(createCustomerDto);

        return customerRepositoryPort.existsActiveByDocument(
                createCustomerDto.documentType(),
                createCustomerDto.documentNumber()
        );
    }

    /**
     * Persiste el cliente solo si no existe un duplicado activo con el mismo documento.
     */
    private Single<Customer> saveIfNotDuplicated(CreateCustomerDto createCustomerDto, boolean isDuplicated) {
        return validateNotDuplicated(createCustomerDto, isDuplicated)
                .andThen(Single.defer(() -> customerRepositoryPort.save(buildCustomer(createCustomerDto))));
    }

    /**
     * Construye el cliente a persistir, marcando las fechas de creacion y actualizacion.
     */
    private Customer buildCustomer(CreateCustomerDto createCustomerDto) {
        Instant now = clock.instant();

        return Customer.builder()
                .type(createCustomerDto.type())
                .documentType(createCustomerDto.documentType())
                .documentNumber(createCustomerDto.documentNumber())
                .legalName(createCustomerDto.legalName())
                .email(createCustomerDto.email())
                .phoneNumber(createCustomerDto.phoneNumber())
                .profileCode(createCustomerDto.profileCode() != null
                        ? createCustomerDto.profileCode()
                        : ProfileCodeEnum.STANDARD)
                .isActive(true)
                .createdAt(now)
                .updatedAt(now)
                .build();
    }

    /**
     * Verifica que el tipo de documento sea admitido por el tipo de cliente.
     */
    private void validateDocumentType(CreateCustomerDto createCustomerDto) {
        if (!createCustomerDto.type().allows(createCustomerDto.documentType())) {
            log.warn("Customer creation rejected, document type {} not allowed for customer type {}",
                    createCustomerDto.documentType(), createCustomerDto.type());
            throw new InvalidDocumentTypeException(createCustomerDto.type(), createCustomerDto.documentType());
        }
    }

    /**
     * Valida si el cliente ya existe mediante su tipo y numero de documento.
     * Emite un error si encuentra un cliente activo duplicado; de lo contrario, completa correctamente.
     */
    // MODIFICADO: renombrado de isDuplicated a validateNotDuplicated.
    // El prefijo "is" anunciaba un predicado booleano, pero el metodo valida y devuelve Completable.
    private Completable validateNotDuplicated(CreateCustomerDto createCustomerDto, boolean isDuplicated) {
        if (isDuplicated) {
            log.warn("Customer creation rejected, duplicated document of type {}", createCustomerDto.documentType());
            return Completable.error(
                    new DuplicateCustomerException(
                            createCustomerDto.documentType(),
                            createCustomerDto.documentNumber()
                    )
            );
        }

        return Completable.complete();
    }
}