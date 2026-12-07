package stv10.mb2.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import stv10.mb2.dto.CreateAccountDTO;
import stv10.mb2.dto.UpdateAccountDTO;
import stv10.mb2.model.Account;
import stv10.mb2.service.AccountService;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/accounts")
@RequiredArgsConstructor
public class AccountController {

  private final AccountService accountService;

  @GetMapping
  public List<Account> getAccounts() {
    return accountService.getAccounts();
  }

  @PostMapping
  public Account addAccount(@RequestBody CreateAccountDTO dto) {
    return accountService.createAccount(dto);
  }

  @PutMapping("/{id}")
  public Account updateAccount(@PathVariable UUID id, @RequestBody UpdateAccountDTO dto) {
    return accountService.updateAccount(id, dto);
  }

  @DeleteMapping("/{id}")
  public void deleteAccount(@PathVariable UUID id) {
    accountService.deleteAccount(id);
  }
}
