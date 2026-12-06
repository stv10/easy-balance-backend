package stv10.mb2.service;

import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import stv10.mb2.dto.UserProfileDTO;
import stv10.mb2.model.User;
import stv10.mb2.repository.UserRepository;

@Service
@RequiredArgsConstructor
public class ProfileService {

  private final CurrentUserService currentUserService;
  private final UserRepository userRepository;
  private final PasswordEncoder passwordEncoder;

  @Transactional(readOnly = true)
  public UserProfileDTO getProfile() {
    return toDto(currentUserService.getCurrentUser());
  }

  @Transactional
  public UserProfileDTO updatePreferences(boolean emailAlertsEnabled) {
    User user = currentUserService.getCurrentUser();
    user.setEmailAlertsEnabled(emailAlertsEnabled);
    return toDto(userRepository.save(user));
  }

  @Transactional
  public void changePassword(String currentPassword, String newPassword) {
    User user = currentUserService.getCurrentUser();
    if (currentPassword == null || !passwordEncoder.matches(currentPassword, user.getPassword())) {
      throw new IllegalArgumentException("La contraseña actual es incorrecta");
    }
    if (newPassword == null || newPassword.length() < PasswordPolicy.MIN_LENGTH) {
      throw new IllegalArgumentException(
        "La nueva contraseña debe tener al menos " + PasswordPolicy.MIN_LENGTH + " caracteres");
    }
    user.setPassword(passwordEncoder.encode(newPassword));
    userRepository.save(user);
  }

  private UserProfileDTO toDto(User user) {
    return new UserProfileDTO(user.getUsername(), user.getEmail(), user.getRole(), user.isEmailAlertsEnabled());
  }
}
