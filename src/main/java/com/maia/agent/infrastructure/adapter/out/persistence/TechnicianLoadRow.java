package com.maia.agent.infrastructure.adapter.out.persistence;

/** Tecnico elegible con su carga vigente. */
record TechnicianLoadRow(Long technicianId, Short supportLevel, Short skillLevel, Long currentLoad,
                         Short maxCapacity) {
}
