package stv10.mb2.service;

import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import stv10.mb2.config.AppProperties;
import stv10.mb2.config.JwtTokenProvider;
import stv10.mb2.dto.AcceptInvitationRequest;
import stv10.mb2.dto.InvitationValidationDTO;
import stv10.mb2.dto.LoginResponse;
import stv10.mb2.exception.ConflictException;
import stv10.mb2.exception.InvitationGoneException;
import stv10.mb2.exception.ResourceNotFoundException;
import stv10.mb2.model.Role;
import stv10.mb2.model.User;
import stv10.mb2.model.UserInvitation;
import stv10.mb2.repository.UserInvitationRepository;
import stv10.mb2.repository.UserRepository;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;

@Service
@RequiredArgsConstructor
public class InvitationService {

  public static final Duration INVITATION_VALIDITY = Duration.ofDays(7);
  static final int MIN_PASSWORD_LENGTH = 4;

  private static final SecureRandom RANDOM = new SecureRandom();

  private final UserInvitationRepository invitationRepository;
  private final UserRepository userRepository;
  private final PasswordEncoder passwordEncoder;
  private final JwtTokenProvider tokenProvider;
  private final AppProperties appProperties;

  @Transactional(readOnly = true)
  public InvitationValidationDTO validate(String token) {
    UserInvitation invitation = loadUsable(token);
    return new InvitationValidationDTO(invitation.getEmail(), invitation.getExpiresAt());
  }

  @Transactional
  public LoginResponse accept(AcceptInvitationRequest request) {
    UserInvitation invitation = loadUsable(request.token());

    String username = request.username() == null ? "" : request.username().trim();
    if (username.isEmpty()) {
      throw new IllegalArgumentException("El nombre de usuario es obligatorio");
    }
    String password = request.password();
    if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
      throw new IllegalArgumentException("La contraseña debe tener al menos " + MIN_PASSWORD_LENGTH + " caracteres");
    }
    if (userRepository.existsByUsernameIgnoreCase(username)) {
      throw new ConflictException("El nombre de usuario ya está en uso");
    }
    if (userRepository.existsByEmailIgnoreCase(invitation.getEmail())) {
      throw new ConflictException("El email ya está registrado");
    }

    if (invitationRepository.markUsedIfUsable(invitation.getId(), LocalDateTime.now()) == 0) {
      throw new InvitationGoneException("La invitación ya fue usada");
    }

    User user = new User();
    user.setUsername(username);
    user.setPassword(passwordEncoder.encode(password));
    user.setEmail(invitation.getEmail());
    user.setRole(Role.USER);
    user.setEnabled(true);
    user.setEmailAlertsEnabled(true);
    user.setCreatedAt(LocalDateTime.now());
    userRepository.save(user);

    return new LoginResponse(tokenProvider.generateToken(username), username, Role.USER);
  }

  /** Generates a URL-safe random token (32 bytes, base64 without padding). */
  public String createToken() {
    byte[] bytes = new byte[32];
    RANDOM.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  public String buildInviteUrl(String token) {
    String base = appProperties.getFrontendUrl();
    if (base.endsWith("/")) {
      base = base.substring(0, base.length() - 1);
    }
    return base + "/invite?token=" + token;
  }

  private UserInvitation loadUsable(String token) {
    UserInvitation invitation = invitationRepository.findByToken(token)
      .orElseThrow(() -> new ResourceNotFoundException("Invitación inválida"));
    if (invitation.getUsedAt() != null) {
      throw new InvitationGoneException("La invitación ya fue usada");
    }
    if (invitation.getExpiresAt().isBefore(LocalDateTime.now())) {
      throw new InvitationGoneException("La invitación expiró");
    }
    return invitation;
  }
}
