package stv10.mb2.service;

import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import stv10.mb2.model.User;
import stv10.mb2.repository.UserRepository;

import java.util.UUID;

/**
 * Resolves the authenticated user for the current request. Every user-owned
 * query in the services must be scoped with the id returned here.
 */
@Service
@RequiredArgsConstructor
public class CurrentUserService {

  private final UserRepository userRepository;

  public User getCurrentUser() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null || !authentication.isAuthenticated() || authentication.getName() == null) {
      throw new AuthenticationCredentialsNotFoundException("No hay un usuario autenticado");
    }
    return userRepository.findByUsername(authentication.getName())
      .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("Usuario no encontrado"));
  }

  public UUID getCurrentUserId() {
    return getCurrentUser().getId();
  }
}
