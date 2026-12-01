package com.maia.ticket.domain.model;

/**
 * Filtros de la lista; los nulos no filtran. technicianScope limita la lista a lo que ese tecnico atiende o resolvio.
 */
public record TicketFilter(String status, String priority, Long categoryId, Long technicianId, Boolean unassigned,
                           Boolean requiresReview, Boolean atRisk, Boolean breached, String text,
                           Long technicianScope, Sort sort) {

    public enum Sort {
        /** Mas recientes primero. */
        RECENT,
        /** Mayor prioridad y luego vencimiento mas cercano (HU-08). */
        PRIORITY,
        /** Vencimiento de resolucion mas cercano primero. */
        DUE
    }
}
