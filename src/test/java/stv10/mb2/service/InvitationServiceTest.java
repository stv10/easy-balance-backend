package stv10.mb2.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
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

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InvitationServiceTest {

  @Mock
  private UserInvitationRepository invitationRepository;

  @Mock
  private UserRepository userRepository;

  @Mock
  private PasswordEncoder passwordEncoder;

  @Mock
  private JwtTokenProvider tokenProvider;

  @Mock
  private AppProperties appProperties;

  @InjectMocks
  private InvitationService invitationService;

  private UserInvitation invitation;

  @BeforeEach
  void setUp() {
    invitation = new UserInvitation();
    invitation.setId(UUID.randomUUID());
    invitation.setEmail("bob@example.com");
    invitation.setToken("tok");
    invitation.setCreatedAt(LocalDateTime.now().minusDays(1));
    invitation.setExpiresAt(LocalDateTime.now().plusDays(6));
  }

  @Test
  void validate_ValidToken_ReturnsEmailAndExpiry() {
    when(invitationRepository.findByToken("tok")).thenReturn(Optional.of(invitation));

    InvitationValidationDTO result = invitationService.validate("tok");

    assertEquals("bob@example.com", result.email());
    assertEquals(invitation.getExpiresAt(), result.expiresAt());
  }

  @Test
  void validate_UnknownToken_ThrowsNotFound() {
    when(invitationRepository.findByToken("nope")).thenReturn(Optional.empty());

    assertThrows(ResourceNotFoundException.class, () -> invitationService.validate("nope"));
  }

  @Test
  void validate_UsedToken_ThrowsGone() {
    invitation.setUsedAt(LocalDateTime.now().minusHours(1));
    when(invitationRepository.findByToken("tok")).thenReturn(Optional.of(invitation));

    InvitationGoneException ex = assertThrows(InvitationGoneException.class, () -> invitationService.validate("tok"));
    assertEquals("La invitación ya fue usada", ex.getMessage());
  }

  @Test
  void validate_ExpiredToken_ThrowsGone() {
    invitation.setExpiresAt(LocalDateTime.now().minusMinutes(1));
    when(invitationRepository.findByToken("tok")).thenReturn(Optional.of(invitation));

    InvitationGoneException ex = assertThrows(InvitationGoneException.class, () -> invitationService.validate("tok"));
    assertEquals("La invitación expiró", ex.getMessage());
  }

  @Test
  void accept_Valid_CreatesUserMarksUsedAndReturnsToken() {
    when(invitationRepository.findByToken("tok")).thenReturn(Optional.of(invitation));
    when(userRepository.existsByUsernameIgnoreCase("bob")).thenReturn(false);
    when(userRepository.existsByEmailIgnoreCase("bob@example.com")).thenReturn(false);
    when(passwordEncoder.encode("secret")).thenReturn("ENC");
    when(tokenProvider.generateToken("bob")).thenReturn("jwt");
    when(invitationRepository.markUsedIfUsable(eq(invitation.getId()), any(LocalDateTime.class))).thenReturn(1);

    LoginResponse response = invitationService.accept(new AcceptInvitationRequest("tok", " bob ", "secret"));

    ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
    verify(userRepository).save(captor.capture());
    User saved = captor.getValue();
    assertEquals("bob", saved.getUsername());
    assertEquals("ENC", saved.getPassword());
    assertEquals("bob@example.com", saved.getEmail());
    assertEquals(Role.USER, saved.getRole());
    assertTrue(saved.isEnabled());
    assertTrue(saved.isEmailAlertsEnabled());
    verify(invitationRepository).markUsedIfUsable(eq(invitation.getId()), any(LocalDateTime.class));
    assertEquals("jwt", response.token());
    assertEquals("bob", response.username());
    assertEquals(Role.USER, response.role());
  }

  @Test
  void accept_ClaimLost_ThrowsGoneAndSavesNoUser() {
    when(invitationRepository.findByToken("tok")).thenReturn(Optional.of(invitation));
    when(userRepository.existsByUsernameIgnoreCase("bob")).thenReturn(false);
    when(userRepository.existsByEmailIgnoreCase("bob@example.com")).thenReturn(false);
    when(invitationRepository.markUsedIfUsable(eq(invitation.getId()), any(LocalDateTime.class))).thenReturn(0);

    InvitationGoneException ex = assertThrows(InvitationGoneException.class,
      () -> invitationService.accept(new AcceptInvitationRequest("tok", "bob", "secret")));

    assertEquals("La invitación ya fue usada", ex.getMessage());
    verify(userRepository, never()).save(any());
  }

  @Test
  void accept_DuplicateUsername_ThrowsConflict() {
    when(invitationRepository.findByToken("tok")).thenReturn(Optional.of(invitation));
    when(userRepository.existsByUsernameIgnoreCase("bob")).thenReturn(true);

    assertThrows(ConflictException.class,
      () -> invitationService.accept(new AcceptInvitationRequest("tok", "bob", "secret")));
    verify(userRepository, never()).save(any());
  }

  @Test
  void accept_DuplicateEmail_ThrowsConflict() {
    when(invitationRepository.findByToken("tok")).thenReturn(Optional.of(invitation));
    when(userRepository.existsByUsernameIgnoreCase("bob")).thenReturn(false);
    when(userRepository.existsByEmailIgnoreCase("bob@example.com")).thenReturn(true);

    assertThrows(ConflictException.class,
      () -> invitationService.accept(new AcceptInvitationRequest("tok", "bob", "secret")));
    verify(userRepository, never()).save(any());
  }

  @Test
  void accept_ShortPassword_ThrowsIllegalArgument() {
    when(invitationRepository.findByToken("tok")).thenReturn(Optional.of(invitation));

    assertThrows(IllegalArgumentException.class,
      () -> invitationService.accept(new AcceptInvitationRequest("tok", "bob", "abc")));
    verify(userRepository, never()).save(any());
  }

  @Test
  void accept_BlankUsername_ThrowsIllegalArgument() {
    when(invitationRepository.findByToken("tok")).thenReturn(Optional.of(invitation));

    assertThrows(IllegalArgumentException.class,
      () -> invitationService.accept(new AcceptInvitationRequest("tok", "   ", "secret")));
    verify(userRepository, never()).save(any());
  }

  @Test
  void createToken_ReturnsUrlSafeUniqueTokens() {
    String a = invitationService.createToken();
    String b = invitationService.createToken();

    assertEquals(43, a.length());
    assertTrue(a.matches("[A-Za-z0-9_-]+"));
    assertNotEquals(a, b);
  }

  @Test
  void buildInviteUrl_StripsTrailingSlash() {
    when(appProperties.getFrontendUrl()).thenReturn("https://app.example.com/");

    assertEquals("https://app.example.com/invite?token=abc", invitationService.buildInviteUrl("abc"));
  }
}
