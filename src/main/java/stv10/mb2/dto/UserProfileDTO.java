package stv10.mb2.dto;

import stv10.mb2.model.Role;

public record UserProfileDTO(String username, String email, Role role, boolean emailAlertsEnabled) {}
