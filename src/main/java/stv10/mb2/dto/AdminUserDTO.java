package stv10.mb2.dto;

import stv10.mb2.model.Role;

import java.time.LocalDateTime;
import java.util.UUID;

public record AdminUserDTO(UUID id, String username, String email, Role role, boolean enabled, LocalDateTime createdAt) {}
