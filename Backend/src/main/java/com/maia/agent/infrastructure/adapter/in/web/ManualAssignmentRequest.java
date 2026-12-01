package com.maia.agent.infrastructure.adapter.in.web;

import jakarta.validation.constraints.NotNull;

record ManualAssignmentRequest(@NotNull Long technicianId) {
}
