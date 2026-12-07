package stv10.mb2.exception;

/** Thrown when an invitation exists but can no longer be used (already used or expired). */
public class InvitationGoneException extends RuntimeException {

  public InvitationGoneException(String message) {
    super(message);
  }
}
