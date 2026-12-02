package com.proyecto_final.ms_customer.domain.model;

/**
 * Perfil comercial del cliente. Por defecto todo cliente nace STANDARD;
 * VIP y PYME habilitan condiciones especiales en ms-account.
 */
public enum ProfileCodeEnum {
    STANDARD,
    VIP,
    PYME
}
