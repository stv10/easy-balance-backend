package stv10.mb2.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import stv10.mb2.dto.UserProfileDTO;
import stv10.mb2.model.Role;
import stv10.mb2.model.User;
import stv10.mb2.repository.UserRepository;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProfileServiceTest {

  @Mock
  private CurrentUserService currentUserService;

  @Mock
  private UserRepository userRepository;

  @Mock
  private PasswordEncoder passwordEncoder;

  @InjectMocks
  private ProfileService service;

  private User user;

  @BeforeEach
  void setUp() {
    user = new User();
    user.setId(UUID.randomUUID());
    user.setUsername("maria");
    user.setEmail("maria@x.com");
    user.setRole(Role.USER);
    user.setPassword("hash");
    user.setEmailAlertsEnabled(true);
    when(currentUserService.getCurrentUser()).thenReturn(user);
  }

  @Test
  void getProfile_ReturnsCurrentUserData() {
    UserProfileDTO result = service.getProfile();

    assertEquals("maria", result.username());
    assertEquals("maria@x.com", result.email());
    assertEquals(Role.USER, result.role());
    assertTrue(result.emailAlertsEnabled());
  }

  @Test
  void updatePreferences_PersistsEmailAlertsFlag() {
    when(userRepository.save(user)).thenReturn(user);

    UserProfileDTO result = service.updatePreferences(false);

    assertFalse(user.isEmailAlertsEnabled());
    assertFalse(result.emailAlertsEnabled());
    verify(userRepository).save(user);
  }

  @Test
  void changePassword_EncodesAndSavesNewPassword() {
    when(passwordEncoder.matches("old", "hash")).thenReturn(true);
    when(passwordEncoder.encode("newpass")).thenReturn("newhash");

    service.changePassword("old", "newpass");

    assertEquals("newhash", user.getPassword());
    verify(userRepository).save(user);
  }

  @Test
  void changePassword_WrongCurrentThrowsIllegalArgument() {
    when(passwordEncoder.matches("bad", "hash")).thenReturn(false);

    IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
      () -> service.changePassword("bad", "newpass"));

    assertEquals("La contraseña actual es incorrecta", ex.getMessage());
    verify(userRepository, never()).save(any());
  }

  @Test
  void changePassword_ShortNewPasswordThrowsIllegalArgument() {
    when(passwordEncoder.matches("old", "hash")).thenReturn(true);

    IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
      () -> service.changePassword("old", "abc"));

    assertEquals("La nueva contraseña debe tener al menos 4 caracteres", ex.getMessage());
    verify(userRepository, never()).save(any());
  }
}
