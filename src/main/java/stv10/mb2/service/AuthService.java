package stv10.mb2.service;

import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import stv10.mb2.config.JwtTokenProvider;
import stv10.mb2.dto.LoginRequest;
import stv10.mb2.dto.LoginResponse;
import stv10.mb2.exception.AccountDisabledException;
import stv10.mb2.model.Role;
import stv10.mb2.repository.UserRepository;

@Service
@RequiredArgsConstructor
public class AuthService {

  private final AuthenticationManager authenticationManager;
  private final JwtTokenProvider tokenProvider;
  private final UserRepository userRepository;
  private final PasswordEncoder passwordEncoder;

  public LoginResponse login(LoginRequest request) {
    Authentication authentication;
    try {
      authentication = authenticationManager.authenticate(
        new UsernamePasswordAuthenticationToken(request.username(), request.password()));
    } catch (DisabledException e) {
      // Reveal the disabled state only when the password is right, to avoid user enumeration.
      boolean passwordMatches = request.username() != null && request.password() != null
        && userRepository.findByUsername(request.username())
          .filter(u -> passwordEncoder.matches(request.password(), u.getPassword()))
          .isPresent();
      if (passwordMatches) {
        throw new AccountDisabledException("Tu cuenta está desactivada. Contactá al administrador.");
      }
      throw new BadCredentialsException("Usuario o contraseña incorrectos");
    }

    String jwt = tokenProvider.generateToken(authentication.getName());
    Role role = authentication.getAuthorities().stream()
      .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN")) ? Role.ADMIN : Role.USER;
    return new LoginResponse(jwt, authentication.getName(), role);
  }
}
