package stv10.mb2.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminUserServiceTest {

  @Mock
  private UserRepository userRepository;

  @Mock
  private UserInvitationRepository invitationRepository;

  @Mock
  private CurrentUserService currentUserService;

  @Mock
  private InvitationService invitationService;

  @Mock
  private EmailService emailService;

  @Mock
  private TransactionTemplate transactionTemplate;

  @InjectMocks
  private AdminUserService service;

  private User admin;
  private User other;

  @BeforeEach
  void setUp() {
    admin = user("admin", "admin@x.com", Role.ADMIN);
    other = user("maria", "maria@x.com", Role.USER);
  }

  private User user(String username, String email, Role role) {
    User u = new User();
    u.setId(UUID.randomUUID());
    u.setUsername(username);
    u.setEmail(email);
    u.setRole(role);
    u.setCreatedAt(LocalDateTime.now());
    return u;
  }

  private UserInvitation invitation(String email, LocalDateTime expiresAt, LocalDateTime usedAt) {
    UserInvitation i = new UserInvitation();
    i.setId(UUID.randomUUID());
    i.setEmail(email);
    i.setToken("tok-" + email);
    i.setExpiresAt(expiresAt);
    i.setUsedAt(usedAt);
    return i;
  }

  @SuppressWarnings("unchecked")
  private void stubTransactionRunsCallback() {
    when(transactionTemplate.execute(any())).thenAnswer(a ->
      ((TransactionCallback<Object>) a.getArgument(0)).doInTransaction(null));
  }

  private void stubInviteBasics() {
    stubTransactionRunsCallback();
    when(currentUserService.getCurrentUser()).thenReturn(admin);
    when(invitationService.createToken()).thenReturn("newtoken");
    when(invitationService.buildInviteUrl("newtoken")).thenReturn("http://app/invite?token=newtoken");
    when(invitationRepository.save(any(UserInvitation.class))).thenAnswer(a -> {
      UserInvitation i = a.getArgument(0);
      i.setId(UUID.randomUUID());
      return i;
    });
  }

  @Test
  void listUsers_ReturnsMappedUsersInRepositoryOrder() {
    when(userRepository.findAllByOrderByCreatedAtAsc()).thenReturn(List.of(admin, other));

    List<AdminUserDTO> result = service.listUsers();

    assertEquals(2, result.size());
    assertEquals("admin", result.get(0).username());
    assertEquals(Role.ADMIN, result.get(0).role());
    assertEquals("maria@x.com", result.get(1).email());
  }

  @Test
  void updateUserStatus_TogglesEnabled() {
    when(currentUserService.getCurrentUserId()).thenReturn(admin.getId());
    when(userRepository.findById(other.getId())).thenReturn(Optional.of(other));
    when(userRepository.save(other)).thenReturn(other);

    AdminUserDTO result = service.updateUserStatus(other.getId(), false);

    assertFalse(result.enabled());
    assertFalse(other.isEnabled());
  }

  @Test
  void updateUserStatus_SelfThrowsIllegalArgument() {
    when(currentUserService.getCurrentUserId()).thenReturn(admin.getId());
    when(userRepository.findById(admin.getId())).thenReturn(Optional.of(admin));

    IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
      () -> service.updateUserStatus(admin.getId(), false));

    assertEquals("No puedes desactivar tu propio usuario", ex.getMessage());
    verify(userRepository, never()).save(any());
  }

  @Test
  void updateUserStatus_UnknownThrowsNotFound() {
    UUID id = UUID.randomUUID();
    when(userRepository.findById(id)).thenReturn(Optional.empty());

    assertThrows(ResourceNotFoundException.class, () -> service.updateUserStatus(id, false));
  }

  @Test
  void deleteUser_DeletesOtherUser() {
    when(currentUserService.getCurrentUserId()).thenReturn(admin.getId());
    when(userRepository.findById(other.getId())).thenReturn(Optional.of(other));

    service.deleteUser(other.getId());

    verify(userRepository).delete(other);
  }

  @Test
  void deleteUser_SelfThrowsIllegalArgument() {
    when(currentUserService.getCurrentUserId()).thenReturn(admin.getId());
    when(userRepository.findById(admin.getId())).thenReturn(Optional.of(admin));

    IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
      () -> service.deleteUser(admin.getId()));

    assertEquals("No puedes eliminar tu propio usuario", ex.getMessage());
    verify(userRepository, never()).delete(any(User.class));
  }

  @Test
  void deleteUser_UnknownThrowsNotFound() {
    UUID id = UUID.randomUUID();
    when(userRepository.findById(id)).thenReturn(Optional.empty());

    assertThrows(ResourceNotFoundException.class, () -> service.deleteUser(id));
  }

  @Test
  void updateUserStatus_AdminTargetThrowsIllegalArgument() {
    User otherAdmin = user("root", "root@x.com", Role.ADMIN);
    when(currentUserService.getCurrentUserId()).thenReturn(admin.getId());
    when(userRepository.findById(otherAdmin.getId())).thenReturn(Optional.of(otherAdmin));

    IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
      () -> service.updateUserStatus(otherAdmin.getId(), false));

    assertEquals("No se puede modificar a un administrador", ex.getMessage());
    verify(userRepository, never()).save(any());
  }

  @Test
  void deleteUser_AdminTargetThrowsIllegalArgument() {
    User otherAdmin = user("root", "root@x.com", Role.ADMIN);
    when(currentUserService.getCurrentUserId()).thenReturn(admin.getId());
    when(userRepository.findById(otherAdmin.getId())).thenReturn(Optional.of(otherAdmin));

    IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
      () -> service.deleteUser(otherAdmin.getId()));

    assertEquals("No se puede modificar a un administrador", ex.getMessage());
    verify(userRepository, never()).delete(any(User.class));
  }

  @Test
  void createInvitation_SaveFailureDoesNotSendEmail() {
    stubTransactionRunsCallback();
    when(userRepository.existsByEmailIgnoreCase("new@x.com")).thenReturn(false);
    when(invitationRepository.findAllByEmailIgnoreCaseAndUsedAtIsNull("new@x.com")).thenReturn(List.of());
    when(currentUserService.getCurrentUser()).thenReturn(admin);
    when(invitationService.createToken()).thenReturn("newtoken");
    when(invitationRepository.save(any(UserInvitation.class))).thenThrow(new IllegalStateException("db down"));

    assertThrows(IllegalStateException.class,
      () -> service.createInvitation(new CreateInvitationRequest("new@x.com")));

    verify(emailService, never()).sendEmail(anyString(), anyString(), anyString());
  }

  @Test
  void createInvitation_EmailBodyDerivesValidityFromConstant() {
    stubInviteBasics();
    when(userRepository.existsByEmailIgnoreCase("new@x.com")).thenReturn(false);
    when(invitationRepository.findAllByEmailIgnoreCaseAndUsedAtIsNull("new@x.com")).thenReturn(List.of());
    when(emailService.sendEmail(anyString(), anyString(), anyString())).thenReturn(true);

    service.createInvitation(new CreateInvitationRequest("new@x.com"));

    ArgumentCaptor<String> html = ArgumentCaptor.forClass(String.class);
    verify(emailService).sendEmail(eq("new@x.com"), anyString(), html.capture());
    assertTrue(html.getValue().contains("vence en " + InvitationService.INVITATION_VALIDITY.toDays() + " días"));
  }

  @Test
  void listPendingInvitations_MapsUrlAndExpiredFlag() {
    UserInvitation active = invitation("a@x.com", LocalDateTime.now().plusDays(1), null);
    UserInvitation expired = invitation("b@x.com", LocalDateTime.now().minusDays(1), null);
    when(invitationRepository.findAllByUsedAtIsNullOrderByCreatedAtDesc()).thenReturn(List.of(active, expired));
    when(invitationService.buildInviteUrl(anyString())).thenAnswer(a -> "http://app/invite?token=" + a.getArgument(0));

    List<InvitationDTO> result = service.listPendingInvitations();

    assertEquals(2, result.size());
    assertFalse(result.get(0).expired());
    assertTrue(result.get(1).expired());
    assertEquals("http://app/invite?token=tok-a@x.com", result.get(0).inviteUrl());
    assertFalse(result.get(0).emailSent());
    assertNull(result.get(0).emailSentAt());
  }

  @Test
  void createInvitation_NormalizesEmailSavesAndSendsEmail() {
    stubInviteBasics();
    when(userRepository.existsByEmailIgnoreCase("new@x.com")).thenReturn(false);
    when(invitationRepository.findAllByEmailIgnoreCaseAndUsedAtIsNull("new@x.com")).thenReturn(List.of());
    when(emailService.sendEmail(eq("new@x.com"), anyString(), anyString())).thenReturn(true);

    InvitationDTO result = service.createInvitation(new CreateInvitationRequest("  New@X.com "));

    ArgumentCaptor<UserInvitation> captor = ArgumentCaptor.forClass(UserInvitation.class);
    verify(invitationRepository, times(1)).save(captor.capture());
    UserInvitation saved = captor.getValue();
    assertEquals("new@x.com", saved.getEmail());
    assertEquals("newtoken", saved.getToken());
    assertEquals(admin, saved.getInvitedBy());
    assertTrue(saved.getExpiresAt().isAfter(LocalDateTime.now().plusDays(6)));
    assertTrue(result.emailSent());
    assertNotNull(result.emailSentAt());
    assertEquals("http://app/invite?token=newtoken", result.inviteUrl());
  }

  @Test
  void createInvitation_RegisteredEmailThrowsConflict() {
    stubTransactionRunsCallback();
    when(userRepository.existsByEmailIgnoreCase("maria@x.com")).thenReturn(true);

    ConflictException ex = assertThrows(ConflictException.class,
      () -> service.createInvitation(new CreateInvitationRequest("maria@x.com")));

    assertEquals("Ya existe un usuario con ese email", ex.getMessage());
    verify(invitationRepository, never()).save(any());
  }

  @Test
  void createInvitation_ReplacesPendingInvitationForSameEmail() {
    stubInviteBasics();
    UserInvitation old = invitation("new@x.com", LocalDateTime.now().plusDays(2), null);
    when(userRepository.existsByEmailIgnoreCase("new@x.com")).thenReturn(false);
    when(invitationRepository.findAllByEmailIgnoreCaseAndUsedAtIsNull("new@x.com")).thenReturn(List.of(old));
    when(emailService.sendEmail(anyString(), anyString(), anyString())).thenReturn(true);

    service.createInvitation(new CreateInvitationRequest("new@x.com"));

    verify(invitationRepository).deleteAll(List.of(old));
    verify(invitationRepository, times(1)).save(any(UserInvitation.class));
  }

  @Test
  void createInvitation_InvalidEmailThrowsIllegalArgument() {
    assertThrows(IllegalArgumentException.class,
      () -> service.createInvitation(new CreateInvitationRequest("not-an-email")));
    assertThrows(IllegalArgumentException.class,
      () -> service.createInvitation(new CreateInvitationRequest(null)));

    verify(invitationRepository, never()).save(any());
  }

  @Test
  void createInvitation_EmailFailureStillReturnsDtoWithEmailSentFalse() {
    stubInviteBasics();
    when(userRepository.existsByEmailIgnoreCase("new@x.com")).thenReturn(false);
    when(invitationRepository.findAllByEmailIgnoreCaseAndUsedAtIsNull("new@x.com")).thenReturn(List.of());
    when(emailService.sendEmail(anyString(), anyString(), anyString())).thenReturn(false);

    InvitationDTO result = service.createInvitation(new CreateInvitationRequest("new@x.com"));

    assertFalse(result.emailSent());
    assertNull(result.emailSentAt());
    assertEquals("http://app/invite?token=newtoken", result.inviteUrl());
  }

  @Test
  void resendInvitation_RenewsExpiryKeepsTokenAndSendsEmail() {
    stubTransactionRunsCallback();
    UserInvitation pending = invitation("a@x.com", LocalDateTime.now().minusDays(1), null);
    when(invitationRepository.findById(pending.getId())).thenReturn(Optional.of(pending));
    when(currentUserService.getCurrentUser()).thenReturn(admin);
    when(invitationRepository.save(pending)).thenReturn(pending);
    when(invitationService.buildInviteUrl("tok-a@x.com")).thenReturn("http://app/invite?token=tok-a@x.com");
    when(emailService.sendEmail(eq("a@x.com"), anyString(), anyString())).thenReturn(true);

    InvitationDTO result = service.resendInvitation(pending.getId());

    assertTrue(pending.getExpiresAt().isAfter(LocalDateTime.now().plusDays(6)));
    assertEquals("tok-a@x.com", pending.getToken());
    assertFalse(result.expired());
    assertTrue(result.emailSent());
    assertNotNull(result.emailSentAt());
  }

  @Test
  void listPendingInvitations_ReportsEmailSentFromPersistedState() {
    UserInvitation sent = invitation("a@x.com", LocalDateTime.now().plusDays(1), null);
    sent.setEmailSentAt(LocalDateTime.now().minusHours(1));
    UserInvitation notSent = invitation("b@x.com", LocalDateTime.now().plusDays(1), null);
    when(invitationRepository.findAllByUsedAtIsNullOrderByCreatedAtDesc()).thenReturn(List.of(sent, notSent));
    when(invitationService.buildInviteUrl(anyString())).thenReturn("http://app/invite");

    List<InvitationDTO> result = service.listPendingInvitations();

    assertTrue(result.get(0).emailSent());
    assertEquals(sent.getEmailSentAt(), result.get(0).emailSentAt());
    assertFalse(result.get(1).emailSent());
  }

  @Test
  void createInvitation_SuccessfulSendPersistsEmailSentAt() {
    stubInviteBasics();
    when(userRepository.existsByEmailIgnoreCase("new@x.com")).thenReturn(false);
    when(invitationRepository.findAllByEmailIgnoreCaseAndUsedAtIsNull("new@x.com")).thenReturn(List.of());
    when(emailService.sendEmail(anyString(), anyString(), anyString())).thenReturn(true);

    service.createInvitation(new CreateInvitationRequest("new@x.com"));

    verify(invitationRepository, times(1)).save(any(UserInvitation.class));
    verify(invitationRepository).updateEmailSentAt(any(UUID.class), argThat(d -> d != null));
  }

  @Test
  void createInvitation_FailedSendLeavesEmailSentAtNull() {
    stubInviteBasics();
    when(userRepository.existsByEmailIgnoreCase("new@x.com")).thenReturn(false);
    when(invitationRepository.findAllByEmailIgnoreCaseAndUsedAtIsNull("new@x.com")).thenReturn(List.of());
    when(emailService.sendEmail(anyString(), anyString(), anyString())).thenReturn(false);

    service.createInvitation(new CreateInvitationRequest("new@x.com"));

    verify(invitationRepository, times(1)).save(any(UserInvitation.class));
    verify(invitationRepository).updateEmailSentAt(any(UUID.class), isNull());
  }

  @Test
  void resendInvitation_SuccessUpdatesEmailSentAt() {
    stubTransactionRunsCallback();
    UserInvitation pending = invitation("a@x.com", LocalDateTime.now().plusDays(1), null);
    pending.setEmailSentAt(LocalDateTime.now().minusDays(3));
    when(invitationRepository.findById(pending.getId())).thenReturn(Optional.of(pending));
    when(currentUserService.getCurrentUser()).thenReturn(admin);
    when(invitationRepository.save(pending)).thenReturn(pending);
    when(invitationService.buildInviteUrl(anyString())).thenReturn("http://app/invite");
    when(emailService.sendEmail(anyString(), anyString(), anyString())).thenReturn(true);

    InvitationDTO result = service.resendInvitation(pending.getId());

    verify(invitationRepository, times(1)).save(pending);
    verify(invitationRepository).updateEmailSentAt(eq(pending.getId()), argThat(d -> d != null));
    assertTrue(result.emailSent());
    assertNotNull(result.emailSentAt());
  }

  @Test
  void resendInvitation_FailedSendClearsEmailSentAt() {
    stubTransactionRunsCallback();
    UserInvitation pending = invitation("a@x.com", LocalDateTime.now().plusDays(1), null);
    pending.setEmailSentAt(LocalDateTime.now().minusDays(3));
    when(invitationRepository.findById(pending.getId())).thenReturn(Optional.of(pending));
    when(currentUserService.getCurrentUser()).thenReturn(admin);
    when(invitationRepository.save(pending)).thenReturn(pending);
    when(invitationService.buildInviteUrl(anyString())).thenReturn("http://app/invite");
    when(emailService.sendEmail(anyString(), anyString(), anyString())).thenReturn(false);

    InvitationDTO result = service.resendInvitation(pending.getId());

    verify(invitationRepository, times(1)).save(pending);
    verify(invitationRepository).updateEmailSentAt(pending.getId(), null);
    assertFalse(result.emailSent());
    assertNull(result.emailSentAt());
  }

  @Test
  void resendInvitation_UsedThrowsGone() {
    stubTransactionRunsCallback();
    UserInvitation used = invitation("a@x.com", LocalDateTime.now().plusDays(1), LocalDateTime.now());
    when(invitationRepository.findById(used.getId())).thenReturn(Optional.of(used));

    assertThrows(InvitationGoneException.class, () -> service.resendInvitation(used.getId()));
    verify(emailService, never()).sendEmail(anyString(), anyString(), anyString());
  }

  @Test
  void resendInvitation_UnknownThrowsNotFound() {
    stubTransactionRunsCallback();
    UUID id = UUID.randomUUID();
    when(invitationRepository.findById(id)).thenReturn(Optional.empty());

    assertThrows(ResourceNotFoundException.class, () -> service.resendInvitation(id));
  }

  @Test
  void deleteInvitation_DeletesPending() {
    UserInvitation pending = invitation("a@x.com", LocalDateTime.now().plusDays(1), null);
    when(invitationRepository.findById(pending.getId())).thenReturn(Optional.of(pending));

    service.deleteInvitation(pending.getId());

    verify(invitationRepository).delete(pending);
  }

  @Test
  void deleteInvitation_UnknownThrowsNotFound() {
    UUID id = UUID.randomUUID();
    when(invitationRepository.findById(id)).thenReturn(Optional.empty());

    assertThrows(ResourceNotFoundException.class, () -> service.deleteInvitation(id));
  }

  @Test
  void deleteInvitation_UsedThrowsGone() {
    UserInvitation used = invitation("a@x.com", LocalDateTime.now().plusDays(1), LocalDateTime.now());
    when(invitationRepository.findById(used.getId())).thenReturn(Optional.of(used));

    assertThrows(InvitationGoneException.class, () -> service.deleteInvitation(used.getId()));
    verify(invitationRepository, never()).delete(any(UserInvitation.class));
  }
}
