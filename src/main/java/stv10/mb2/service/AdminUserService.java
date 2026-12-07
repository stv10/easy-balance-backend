package stv10.mb2.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.util.HtmlUtils;
import stv10.mb2.dto.AdminUserDTO;
import stv10.mb2.dto.CreateInvitationRequest;
import stv10.mb2.dto.InvitationDTO;
import stv10.mb2.exception.ConflictException;
import stv10.mb2.exception.InvitationGoneException;
import stv10.mb2.exception.ResourceNotFoundException;
import stv10.mb2.model.Role;
import stv10.mb2.model.User;
import stv10.mb2.model.UserInvitation;
import stv10.mb2.repository.UserInvitationRepository;
import stv10.mb2.repository.UserRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Admin-only operations. Intentionally cross-user, but limited to users and
 * invitations: it never touches financial data.
 */
@Service
@RequiredArgsConstructor
public class AdminUserService {

  private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

  private final UserRepository userRepository;
  private final UserInvitationRepository invitationRepository;
  private final CurrentUserService currentUserService;
  private final InvitationService invitationService;
  private final EmailService emailService;
  private final TransactionTemplate transactionTemplate;

  private record SavedInvitation(UserInvitation invitation, User inviter) {}

  @Transactional(readOnly = true)
  public List<AdminUserDTO> listUsers() {
    return userRepository.findAllByOrderByCreatedAtAsc().stream().map(this::toDto).toList();
  }

  @Transactional
  public AdminUserDTO updateUserStatus(UUID id, boolean enabled) {
    User user = findUser(id);
    if (user.getId().equals(currentUserService.getCurrentUserId())) {
      throw new IllegalArgumentException("No puedes desactivar tu propio usuario");
    }
    rejectAdminTarget(user);
    user.setEnabled(enabled);
    return toDto(userRepository.save(user));
  }

  @Transactional
  public void deleteUser(UUID id) {
    User user = findUser(id);
    if (user.getId().equals(currentUserService.getCurrentUserId())) {
      throw new IllegalArgumentException("No puedes eliminar tu propio usuario");
    }
    rejectAdminTarget(user);
    userRepository.delete(user);
  }

  @Transactional(readOnly = true)
  public List<InvitationDTO> listPendingInvitations() {
    return invitationRepository.findAllByUsedAtIsNullOrderByCreatedAtDesc().stream()
      .map(this::toDto)
      .toList();
  }

  // Not @Transactional: persistence runs in a short transaction and the email
  // is sent after commit, without holding a DB connection during the HTTP call.
  public InvitationDTO createInvitation(CreateInvitationRequest request) {
    String email = request.email() == null ? "" : request.email().trim().toLowerCase();
    if (!EMAIL_PATTERN.matcher(email).matches()) {
      throw new IllegalArgumentException("El email no es válido");
    }

    SavedInvitation result = transactionTemplate.execute(status -> {
      if (userRepository.existsByEmailIgnoreCase(email)) {
        throw new ConflictException("Ya existe un usuario con ese email");
      }

      List<UserInvitation> pending = invitationRepository.findAllByEmailIgnoreCaseAndUsedAtIsNull(email);
      if (!pending.isEmpty()) {
        invitationRepository.deleteAll(pending);
      }

      User admin = currentUserService.getCurrentUser();
      UserInvitation invitation = new UserInvitation();
      invitation.setEmail(email);
      invitation.setToken(invitationService.createToken());
      invitation.setExpiresAt(LocalDateTime.now().plus(InvitationService.INVITATION_VALIDITY));
      invitation.setCreatedAt(LocalDateTime.now());
      invitation.setInvitedBy(admin);
      return new SavedInvitation(invitationRepository.save(invitation), admin);
    });

    return toDto(sendAndRecord(result.invitation(), result.inviter()));
  }

  // Not @Transactional, same reasoning as createInvitation.
  public InvitationDTO resendInvitation(UUID id) {
    SavedInvitation result = transactionTemplate.execute(status -> {
      UserInvitation invitation = findPending(id);
      invitation.setExpiresAt(LocalDateTime.now().plus(InvitationService.INVITATION_VALIDITY));
      return new SavedInvitation(invitationRepository.save(invitation), currentUserService.getCurrentUser());
    });

    return toDto(sendAndRecord(result.invitation(), result.inviter()));
  }

  @Transactional
  public void deleteInvitation(UUID id) {
    invitationRepository.delete(findPending(id));
  }

  private User findUser(UUID id) {
    return userRepository.findById(id)
      .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
  }

  private void rejectAdminTarget(User user) {
    if (user.getRole() == Role.ADMIN) {
      throw new IllegalArgumentException("No se puede modificar a un administrador");
    }
  }

  private UserInvitation findPending(UUID id) {
    UserInvitation invitation = invitationRepository.findById(id)
      .orElseThrow(() -> new ResourceNotFoundException("Invitación no encontrada"));
    if (invitation.getUsedAt() != null) {
      throw new InvitationGoneException("La invitación ya fue usada");
    }
    return invitation;
  }

  // emailSentAt reflects the LAST send attempt: the send time on success, null on failure.
  // Persisted with a targeted UPDATE (never save() the detached entity after the send), so a
  // concurrently cancelled or used invitation is not resurrected or overwritten.
  private UserInvitation sendAndRecord(UserInvitation invitation, User inviter) {
    boolean sent = sendInvitationEmail(invitation, inviter);
    LocalDateTime sentAt = sent ? LocalDateTime.now() : null;
    transactionTemplate.execute(status ->
      invitationRepository.updateEmailSentAt(invitation.getId(), sentAt));
    invitation.setEmailSentAt(sentAt);
    return invitation;
  }

  private boolean sendInvitationEmail(UserInvitation invitation, User inviter) {
    String url = invitationService.buildInviteUrl(invitation.getToken());
    String inviterName = HtmlUtils.htmlEscape(inviter.getUsername());
    String html = "<h2>Te invitaron a Easy Balance</h2>"
      + "<p><strong>" + inviterName + "</strong> te invitó a usar Easy Balance, una app de presupuesto personal.</p>"
      + "<p><a href=\"" + HtmlUtils.htmlEscape(url) + "\" style=\"display:inline-block;padding:10px 20px;"
      + "background:#2563eb;color:#ffffff;text-decoration:none;border-radius:6px;\">Aceptar invitación</a></p>"
      + "<p>Esta invitación vence en " + InvitationService.INVITATION_VALIDITY.toDays() + " días.</p>";
    return emailService.sendEmail(invitation.getEmail(), "Te invitaron a Easy Balance", html);
  }

  private AdminUserDTO toDto(User u) {
    return new AdminUserDTO(u.getId(), u.getUsername(), u.getEmail(), u.getRole(), u.isEnabled(), u.getCreatedAt());
  }

  private InvitationDTO toDto(UserInvitation i) {
    return new InvitationDTO(
      i.getId(),
      i.getEmail(),
      invitationService.buildInviteUrl(i.getToken()),
      i.getExpiresAt(),
      i.getExpiresAt().isBefore(LocalDateTime.now()),
      i.getCreatedAt(),
      i.getEmailSentAt() != null,
      i.getEmailSentAt());
  }
}
