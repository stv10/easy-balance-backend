package stv10.mb2.dto;

import java.time.LocalDateTime;

public record InvitationValidationDTO(String email, LocalDateTime expiresAt) {}
