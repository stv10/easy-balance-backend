package stv10.mb2.dto;

import stv10.mb2.model.Role;

public record LoginResponse(String token, String username, Role role) {}
