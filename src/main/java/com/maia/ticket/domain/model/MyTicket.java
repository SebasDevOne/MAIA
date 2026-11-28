package com.maia.ticket.domain.model;

import java.time.Instant;

/** Resumen de un ticket para el solicitante que lo creo (HU-05). priority es nulo hasta que el agente lo clasifica. */
public record MyTicket(Long id, String code, String title, String status, String priority,
                       Instant createdAt, Instant updatedAt) {
}
