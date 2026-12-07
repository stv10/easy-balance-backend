package stv10.mb2.config;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GlobalExceptionHandlerTest {

  private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

  @Test
  void handleDisabled_ReturnsSameBodyAsBadCredentials() {
    ResponseEntity<Map<String, String>> disabled = handler.handleDisabled(new DisabledException("off"));
    ResponseEntity<Map<String, String>> bad = handler.handleBadCredentials(new BadCredentialsException("bad"));

    assertEquals(HttpStatus.UNAUTHORIZED, disabled.getStatusCode());
    assertEquals(bad.getBody(), disabled.getBody());
    assertEquals("Usuario o contraseña incorrectos", disabled.getBody().get("error"));
  }

  @Test
  void handleDataIntegrity_ReturnsConflict() {
    ResponseEntity<Map<String, String>> response =
      handler.handleDataIntegrity(new DataIntegrityViolationException("dup"));

    assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
    assertEquals("Conflicto: el recurso ya existe", response.getBody().get("error"));
  }
}
