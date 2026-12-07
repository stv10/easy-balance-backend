package stv10.mb2.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import stv10.mb2.config.JwtTokenProvider;
import stv10.mb2.dto.LoginRequest;
import stv10.mb2.dto.LoginResponse;
import stv10.mb2.exception.AccountDisabledException;
import stv10.mb2.model.Role;
import stv10.mb2.model.User;
import stv10.mb2.repository.UserRepository;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

  @Mock
  private AuthenticationManager authenticationManager;

  @Mock
  private JwtTokenProvider tokenProvider;

  @Mock
  private UserRepository userRepository;

  @Mock
  private PasswordEncoder passwordEncoder;

  @InjectMocks
  private AuthService service;

  private User user;

  @BeforeEach
  void setUp() {
    user = new User();
    user.setUsername("maria");
    user.setPassword("hash");
    user.setEnabled(false);
  }

  @Test
  void login_ValidCredentialsReturnsTokenAndRole() {
    when(authenticationManager.authenticate(any())).thenReturn(
      UsernamePasswordAuthenticationToken.authenticated("maria", null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
    when(tokenProvider.generateToken("maria")).thenReturn("jwt");

    LoginResponse result = service.login(new LoginRequest("maria", "pw"));

    assertEquals("jwt", result.token());
    assertEquals(Role.ADMIN, result.role());
  }

  @Test
  void login_DisabledUserWithCorrectPasswordThrowsAccountDisabled() {
    when(authenticationManager.authenticate(any())).thenThrow(new DisabledException("disabled"));
    when(userRepository.findByUsername("maria")).thenReturn(Optional.of(user));
    when(passwordEncoder.matches("pw", "hash")).thenReturn(true);

    AccountDisabledException ex = assertThrows(AccountDisabledException.class,
      () -> service.login(new LoginRequest("maria", "pw")));

    assertEquals("Tu cuenta está desactivada. Contacta al administrador.", ex.getMessage());
  }

  @Test
  void login_DisabledUserWithWrongPasswordThrowsBadCredentials() {
    when(authenticationManager.authenticate(any())).thenThrow(new DisabledException("disabled"));
    when(userRepository.findByUsername("maria")).thenReturn(Optional.of(user));
    when(passwordEncoder.matches("bad", "hash")).thenReturn(false);

    assertThrows(BadCredentialsException.class, () -> service.login(new LoginRequest("maria", "bad")));
  }
}
