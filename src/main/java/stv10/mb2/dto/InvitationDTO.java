package stv10.mb2.dto;

import java.time.LocalDateTime;
import java.util.UUID;

/** emailSent is null when listing; true/false after create or resend. */
public record InvitationDTO(
  UUID id,
  String email,
  String inviteUrl,
  LocalDateTime expiresAt,
  boolean expired,
  LocalDateTime createdAt,
  Boolean emailSent
) {}
