package stv10.mb2.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import stv10.mb2.dto.CreateAccountDTO;
import stv10.mb2.dto.UpdateAccountDTO;
import stv10.mb2.exception.ResourceNotFoundException;
import stv10.mb2.model.Account;
import stv10.mb2.repository.AccountRepository;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AccountService {

  public static final String ACCOUNT_NOT_FOUND = "Account not found: ";

  private final AccountRepository accountRepository;
  private final CurrentUserService currentUserService;

  public List<Account> getAccounts() {
    return accountRepository.findAllByUserId(currentUserService.getCurrentUserId());
  }

  @Transactional
  public Account createAccount(CreateAccountDTO dto) {
    Account account = new Account();
    account.setUser(currentUserService.getCurrentUser());
    account.setName(dto.name());
    account.setBalance(dto.balance());
    return accountRepository.save(account);
  }

  @Transactional
  public Account updateAccount(UUID id, UpdateAccountDTO dto) {
    Account account = findOwned(id);
    account.setName(dto.name());
    account.setBalance(dto.balance());
    return accountRepository.save(account);
  }

  @Transactional
  public void deleteAccount(UUID id) {
    accountRepository.delete(findOwned(id));
  }

  private Account findOwned(UUID id) {
    return accountRepository.findByIdAndUserId(id, currentUserService.getCurrentUserId())
      .orElseThrow(() -> new ResourceNotFoundException(ACCOUNT_NOT_FOUND + id));
  }
}
