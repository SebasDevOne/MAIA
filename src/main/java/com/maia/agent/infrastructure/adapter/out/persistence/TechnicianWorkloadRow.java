package com.maia.agent.infrastructure.adapter.out.persistence;

/** Estado y carga vigente de un tecnico. */
record TechnicianWorkloadRow(Boolean active, Boolean available, Long currentLoad, Short maxCapacity) {
}
