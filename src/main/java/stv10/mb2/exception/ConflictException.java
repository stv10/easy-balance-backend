package stv10.mb2.exception;

/** Thrown when a request conflicts with existing state (for example a duplicated username). */
public class ConflictException extends RuntimeException {

  public ConflictException(String message) {
    super(message);
  }
}
