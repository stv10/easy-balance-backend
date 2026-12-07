package stv10.mb2.dto;

import java.time.LocalDateTime;
import java.util.UUID;

/** emailSent is derived from emailSentAt, the timestamp of the last successful send. */
public record InvitationDTO(
  UUID id,
  String email,
  String inviteUrl,
  LocalDateTime expiresAt,
  boolean expired,
  LocalDateTime createdAt,
  boolean emailSent,
  LocalDateTime emailSentAt
) {}
