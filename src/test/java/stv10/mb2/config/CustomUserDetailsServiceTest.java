package stv10.mb2.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import stv10.mb2.model.Role;
import stv10.mb2.model.User;
import stv10.mb2.repository.UserRepository;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomUserDetailsServiceTest {

  @Mock
  private UserRepository userRepository;

  @InjectMocks
  private CustomUserDetailsService service;

  private User user(Role role, boolean enabled) {
    User u = new User();
    u.setUsername("alice");
    u.setPassword("hash");
    u.setRole(role);
    u.setEnabled(enabled);
    return u;
  }

  @Test
  void loadUserByUsername_Admin_HasRoleAdminAndIsEnabled() {
    when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user(Role.ADMIN, true)));

    UserDetails details = service.loadUserByUsername("alice");

    assertTrue(details.isEnabled());
    assertTrue(details.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN")));
  }

  @Test
  void loadUserByUsername_DisabledUser_IsNotEnabled() {
    when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user(Role.USER, false)));

    UserDetails details = service.loadUserByUsername("alice");

    assertFalse(details.isEnabled());
    assertTrue(details.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_USER")));
  }

  @Test
  void loadUserByUsername_Unknown_Throws() {
    when(userRepository.findByUsername("x")).thenReturn(Optional.empty());

    assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername("x"));
  }
}
