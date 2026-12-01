package com.maia.administration.domain.model;

import com.maia.shared.security.Role;
import java.time.Instant;

public record UserSummary(long id, String fullName, String email, Role role, boolean active, Long customerId,
                          String customerName, Instant createdAt) {
}
