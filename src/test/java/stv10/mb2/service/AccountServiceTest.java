package stv10.mb2.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import stv10.mb2.dto.CreateAccountDTO;
import stv10.mb2.dto.UpdateAccountDTO;
import stv10.mb2.exception.ResourceNotFoundException;
import stv10.mb2.model.Account;
import stv10.mb2.model.User;
import stv10.mb2.repository.AccountRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

  @Mock
  private AccountRepository accountRepository;

  @Mock
  private CurrentUserService currentUserService;

  @InjectMocks
  private AccountService accountService;

  private User user;
  private UUID userId;

  @BeforeEach
  void setUp() {
    userId = UUID.randomUUID();
    user = new User();
    user.setId(userId);
    lenient().when(currentUserService.getCurrentUser()).thenReturn(user);
    lenient().when(currentUserService.getCurrentUserId()).thenReturn(userId);
  }

  @Test
  void getAccounts_ReturnsOnlyCurrentUserAccounts() {
    Account account = new Account();
    when(accountRepository.findAllByUserId(userId)).thenReturn(List.of(account));

    assertEquals(List.of(account), accountService.getAccounts());
  }

  @Test
  void createAccount_SetsCurrentUser() {
    when(accountRepository.save(any(Account.class))).thenAnswer(inv -> inv.getArgument(0));

    Account created = accountService.createAccount(new CreateAccountDTO("Cash", new BigDecimal("10.00")));

    assertSame(user, created.getUser());
    assertEquals("Cash", created.getName());
    assertEquals(new BigDecimal("10.00"), created.getBalance());
  }

  @Test
  void updateAccount_Owned_UpdatesFields() {
    UUID id = UUID.randomUUID();
    Account account = new Account();
    account.setId(id);
    when(accountRepository.findByIdAndUserId(id, userId)).thenReturn(Optional.of(account));
    when(accountRepository.save(account)).thenReturn(account);

    Account updated = accountService.updateAccount(id, new UpdateAccountDTO("Bank", new BigDecimal("99.00")));

    assertEquals("Bank", updated.getName());
    assertEquals(new BigDecimal("99.00"), updated.getBalance());
  }

  @Test
  void updateAccount_ForeignAccount_ThrowsNotFound() {
    UUID id = UUID.randomUUID();
    when(accountRepository.findByIdAndUserId(id, userId)).thenReturn(Optional.empty());

    assertThrows(ResourceNotFoundException.class,
        () -> accountService.updateAccount(id, new UpdateAccountDTO("Bank", BigDecimal.ONE)));
    verify(accountRepository, never()).save(any());
  }

  @Test
  void deleteAccount_Owned_Deletes() {
    UUID id = UUID.randomUUID();
    Account account = new Account();
    when(accountRepository.findByIdAndUserId(id, userId)).thenReturn(Optional.of(account));

    accountService.deleteAccount(id);

    verify(accountRepository).delete(account);
  }

  @Test
  void deleteAccount_ForeignAccount_ThrowsNotFound() {
    UUID id = UUID.randomUUID();
    when(accountRepository.findByIdAndUserId(id, userId)).thenReturn(Optional.empty());

    assertThrows(ResourceNotFoundException.class, () -> accountService.deleteAccount(id));
    verify(accountRepository, never()).delete(any(Account.class));
  }
}
