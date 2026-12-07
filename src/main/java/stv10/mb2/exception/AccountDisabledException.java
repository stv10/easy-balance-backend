package stv10.mb2.exception;

/** Thrown when a disabled user logs in with the correct password. Maps to HTTP 403. */
public class AccountDisabledException extends RuntimeException {
  public AccountDisabledException(String message) {
    super(message);
  }
}
