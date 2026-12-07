package stv10.mb2.exception;

/**
 * Thrown when a resource does not exist or is not owned by the current user.
 * Both cases are deliberately indistinguishable to avoid leaking other users' data.
 */
public class ResourceNotFoundException extends RuntimeException {

  public ResourceNotFoundException(String message) {
    super(message);
  }
}
