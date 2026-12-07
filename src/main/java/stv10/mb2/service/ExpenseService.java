package stv10.mb2.service;

import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import stv10.mb2.exception.ResourceNotFoundException;
import stv10.mb2.model.Account;
import stv10.mb2.model.Expense;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import stv10.mb2.dto.SSPRequest;
import stv10.mb2.dto.SSPResponse;
import stv10.mb2.repository.AccountRepository;
import stv10.mb2.repository.ExpenseRepository;
import stv10.mb2.repository.MonthlyFixedExpenseRepository;
import stv10.mb2.strategy.ExpenseSpecificationBuilder;

import stv10.mb2.repository.TagRepository;
import stv10.mb2.dto.MonthlyExpensesAnalyticsDTO;
import stv10.mb2.dto.MonthlyTagSummaryDTO;
import stv10.mb2.dto.TagMonthHistoryDTO;
import stv10.mb2.model.Tag;
import stv10.mb2.model.User;

import stv10.mb2.dto.CreateExpenseDTO;
import stv10.mb2.dto.UpdateExpenseDTO;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ExpenseService {

  public static final String ACCOUNT_NOT_FOUND = "Account not found: ";
  public static final String EXPENSE_NOT_FOUND = "Expense not found: ";
  public static final String TAG_NOT_FOUND = "Tag not found: ";
  public static final String FIXED_EXPENSE_NOT_FOUND = "Fixed expense not found: ";
  private final ExpenseRepository expenseRepository;
    private final AccountRepository accountRepository;
    private final TagRepository tagRepository;
    private final MonthlyFixedExpenseRepository monthlyFixedExpenseRepository;
    private final ExpenseSpecificationBuilder specificationBuilder;
    private final CurrentUserService currentUserService;

    private static final UUID UNTAGGED_KEY = new UUID(0L, 0L);

    @Transactional
    public List<Expense> createExpenses(List<CreateExpenseDTO> dtos) {
        if (dtos == null || dtos.isEmpty()) {
            return List.of();
        }

        User user = currentUserService.getCurrentUser();
        UUID userId = user.getId();
        List<Expense> expensesToSave = new ArrayList<>();

        for (CreateExpenseDTO dto : dtos) {
            // Validate ownership of every referenced resource before touching any balance
            Tag tag = resolveTag(dto.tagId(), userId);
            validateFixedExpense(dto.fixedExpenseId(), userId);
            Account account = dto.accountId() != null ? loadAccount(dto.accountId(), userId) : null;

            Expense expense = new Expense();
            expense.setUser(user);
            expense.setDescription(dto.description());
            expense.setAmount(getAmountFromNullable(dto.amount()));
            expense.setCategory(dto.category());
            expense.setCreatedAt(Optional.ofNullable(dto.createdAt()).orElseGet(LocalDateTime::now));
            expense.setAccountId(dto.accountId());
            expense.setFixedExpenseId(dto.fixedExpenseId());

            expense.setTag(tag);

            expensesToSave.add(expense);

            if (account != null) {
                account.setBalance(account.getBalance().subtract(expense.getAmount()));
                accountRepository.save(account);
            }
        }

        return expenseRepository.saveAll(expensesToSave);
    }

    @Transactional
    public List<Expense> updateExpenses(List<UpdateExpenseDTO> dtos) {
        if (dtos == null || dtos.isEmpty()) {
            return List.of();
        }

        UUID userId = currentUserService.getCurrentUserId();
        List<Expense> updatedExpenses = new ArrayList<>();

        for (UpdateExpenseDTO dto : dtos) {
            Expense expense = expenseRepository.findByIdAndUserId(dto.id(), userId)
                    .orElseThrow(() -> new ResourceNotFoundException(EXPENSE_NOT_FOUND + dto.id()));

            // Validate ownership of every referenced resource before touching any balance
            Tag tag = resolveTag(dto.tagId(), userId);
            validateFixedExpense(dto.fixedExpenseId(), userId);
            if (dto.accountId() != null) {
                loadAccount(dto.accountId(), userId);
            }

            BigDecimal oldAmount = getAmountFromNullable(expense.getAmount());
            UUID oldAccountId = expense.getAccountId();

            BigDecimal newAmount = getAmountFromNullable(dto.amount());
            UUID newAccountId = dto.accountId();

            // Refund the old amount, then charge the new one. Also correct when the account is unchanged.
            tryAddAmountToAccount(oldAccountId, oldAmount, userId);
            trySubtractAmountToAccount(newAccountId, newAmount, userId);

            expense.setDescription(dto.description());
            expense.setAmount(newAmount);
            expense.setCategory(dto.category());

            if (dto.createdAt() != null) {
                expense.setCreatedAt(dto.createdAt());
            }
            expense.setAccountId(newAccountId);
            expense.setFixedExpenseId(dto.fixedExpenseId());

            expense.setTag(tag);

            updatedExpenses.add(expense);
        }

        return expenseRepository.saveAll(updatedExpenses);
    }

  private static @NonNull BigDecimal getAmountFromNullable(BigDecimal expense) {
    return expense != null ? expense : BigDecimal.ZERO;
  }

  private Account loadAccount(UUID accountId, UUID userId) {
    return accountRepository.findByIdAndUserId(accountId, userId)
      .orElseThrow(() -> new ResourceNotFoundException(ACCOUNT_NOT_FOUND + accountId));
  }

  private void validateFixedExpense(UUID fixedExpenseId, UUID userId) {
    if (fixedExpenseId != null) {
      monthlyFixedExpenseRepository.findByIdAndUserId(fixedExpenseId, userId)
        .orElseThrow(() -> new ResourceNotFoundException(FIXED_EXPENSE_NOT_FOUND + fixedExpenseId));
    }
  }

  private Tag resolveTag(UUID tagId, UUID userId) {
    if (tagId == null) {
      return null;
    }
    return tagRepository.findByIdAndUserId(tagId, userId)
      .orElseThrow(() -> new ResourceNotFoundException(TAG_NOT_FOUND + tagId));
  }

  private void tryAddAmountToAccount(UUID accountId, BigDecimal amount, UUID userId) {
    if (accountId != null) {
      Account oldAccount = loadAccount(accountId, userId);
      oldAccount.setBalance(oldAccount.getBalance().add(amount));
      accountRepository.save(oldAccount);
    }
  }

  private void trySubtractAmountToAccount(UUID accountId, BigDecimal amount, UUID userId) {
      if(accountId != null) {
        Account oldAccount = loadAccount(accountId, userId);
        oldAccount.setBalance(oldAccount.getBalance().subtract(amount));
        accountRepository.save(oldAccount);
      }
  }

    public List<Expense> getAllExpenses() {
        return expenseRepository.findAllByUserId(currentUserService.getCurrentUserId());
    }

    public SSPResponse<Expense> getExpensesSSP(SSPRequest request) {
        UUID userId = currentUserService.getCurrentUserId();
        Specification<Expense> ownedByUser = (root, query, cb) -> cb.equal(root.get("user").get("id"), userId);
        Specification<Expense> spec = ownedByUser.and(specificationBuilder.build(request.getFilters()));
        Pageable pageable = PageRequest.of(request.getPageIndex(), request.getPageSize(), Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Expense> page = expenseRepository.findAll(spec, pageable);

        return SSPResponse.<Expense>builder()
                .pageIndex(page.getNumber())
                .pageSize(page.getSize())
                .totalItems(page.getTotalElements())
                .data(page.getContent())
                .build();
    }

    @Transactional
    public void deleteExpense(UUID id) {
        deleteExpense(id, currentUserService.getCurrentUserId());
    }

    @Transactional
    public void deleteExpense(UUID id, UUID userId) {
        // Missing and foreign expenses are both silently ignored (as before for missing ones)
        expenseRepository.findByIdAndUserId(id, userId).ifPresent(expense -> {
            Optional.ofNullable(expense.getAccountId())
                .flatMap(accountId -> accountRepository.findByIdAndUserId(accountId, userId))
                .ifPresent(account -> {
                    account.setBalance(account.getBalance().add(expense.getAmount()));
                    accountRepository.save(account);
                });
            expenseRepository.delete(expense);
        });
    }

    public MonthlyExpensesAnalyticsDTO getMonthlyAnalytics(String yearMonthStr) {
        YearMonth ym = parseYearMonth(yearMonthStr);
        LocalDateTime start = ym.atDay(1).atStartOfDay();
        LocalDateTime end = ym.atEndOfMonth().atTime(23, 59, 59, 999999999);

        List<Expense> expenses = expenseRepository.findByUserIdAndCreatedAtBetween(currentUserService.getCurrentUserId(), start, end);
        BigDecimal totalAmount = expenses.stream()
                .map(Expense::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<UUID, List<Expense>> groupedByTagId = expenses.stream()
                .collect(Collectors.groupingBy(e -> e.getTag() != null ? e.getTag().getId() : UNTAGGED_KEY));

        List<MonthlyTagSummaryDTO> summaries = new ArrayList<>();

        for (Map.Entry<UUID, List<Expense>> entry : groupedByTagId.entrySet()) {
            List<Expense> groupExpenses = entry.getValue();
            BigDecimal groupTotal = groupExpenses.stream()
                    .map(Expense::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            double percentage = 0.0;
            if (totalAmount.compareTo(BigDecimal.ZERO) > 0) {
                percentage = groupTotal.multiply(BigDecimal.valueOf(100))
                        .divide(totalAmount, 2, RoundingMode.HALF_UP)
                        .doubleValue();
            }

            Expense firstWithTag = groupExpenses.stream()
                    .filter(e -> e.getTag() != null)
                    .findFirst()
                    .orElse(null);

            if (firstWithTag != null && firstWithTag.getTag() != null) {
                Tag tag = firstWithTag.getTag();
                summaries.add(MonthlyTagSummaryDTO.builder()
                        .tagId(tag.getId())
                        .tagName(tag.getName())
                        .tagIcon(tag.getIcon())
                        .tagColor(tag.getColor())
                        .totalAmount(groupTotal)
                        .percentage(percentage)
                        .count(groupExpenses.size())
                        .build());
            } else {
                summaries.add(MonthlyTagSummaryDTO.builder()
                        .tagId(null)
                        .tagName("Sin etiqueta")
                        .tagIcon("HelpCircle")
                        .tagColor("#94a3b8")
                        .totalAmount(groupTotal)
                        .percentage(percentage)
                        .count(groupExpenses.size())
                        .build());
            }
        }

        summaries.sort((a, b) -> b.getTotalAmount().compareTo(a.getTotalAmount()));

        return MonthlyExpensesAnalyticsDTO.builder()
                .yearMonth(ym.toString())
                .totalAmount(totalAmount)
                .tagSummaries(summaries)
                .build();
    }

    public List<TagMonthHistoryDTO> getTagHistory(UUID tagId, String yearMonthStr) {
        UUID userId = currentUserService.getCurrentUserId();
        YearMonth centerYm = parseYearMonth(yearMonthStr);
        List<TagMonthHistoryDTO> history = new ArrayList<>();

        for (int i = -3; i <= 2; i++) {
            YearMonth targetYm = centerYm.plusMonths(i);
            LocalDateTime start = targetYm.atDay(1).atStartOfDay();
            LocalDateTime end = targetYm.atEndOfMonth().atTime(23, 59, 59, 999999999);

            List<Expense> monthExpenses;
            if (tagId != null) {
                monthExpenses = expenseRepository.findByUserIdAndTagIdAndCreatedAtBetween(userId, tagId, start, end);
            } else {
                monthExpenses = expenseRepository.findByUserIdAndTagIsNullAndCreatedAtBetween(userId, start, end);
            }

            BigDecimal monthTotal = monthExpenses.stream()
                    .map(Expense::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            history.add(TagMonthHistoryDTO.builder()
                    .yearMonth(targetYm.toString())
                    .label(formatMonthLabel(targetYm))
                    .amount(monthTotal)
                    .isCurrent(i == 0)
                    .build());
        }

        return history;
    }

    public List<Expense> getExpensesByTag(UUID tagId, String yearMonthStr) {
        YearMonth ym = parseYearMonth(yearMonthStr);
        LocalDateTime start = ym.atDay(1).atStartOfDay();
        LocalDateTime end = ym.atEndOfMonth().atTime(23, 59, 59, 999999999);

        UUID userId = currentUserService.getCurrentUserId();
        if (tagId != null) {
            return expenseRepository.findByUserIdAndTagIdAndCreatedAtBetween(userId, tagId, start, end);
        } else {
            return expenseRepository.findByUserIdAndTagIsNullAndCreatedAtBetween(userId, start, end);
        }
    }

    @Transactional
    public Expense updateExpenseTag(UUID expenseId, UUID tagId) {
        UUID userId = currentUserService.getCurrentUserId();
        Expense expense = expenseRepository.findByIdAndUserId(expenseId, userId)
                .orElseThrow(() -> new ResourceNotFoundException(EXPENSE_NOT_FOUND + expenseId));

        expense.setTag(resolveTag(tagId, userId));

        return expenseRepository.save(expense);
    }

    @Transactional
    public List<Expense> bulkUpdateExpenseTag(List<UUID> expenseIds, UUID tagId) {
        UUID userId = currentUserService.getCurrentUserId();
        Tag tag = resolveTag(tagId, userId);

        List<Expense> expenses = expenseRepository.findAllByIdInAndUserId(expenseIds, userId);
        for (Expense expense : expenses) {
            expense.setTag(tag);
        }

        return expenseRepository.saveAll(expenses);
    }

    private YearMonth parseYearMonth(String yearMonthStr) {
        if (yearMonthStr != null && !yearMonthStr.trim().isEmpty()) {
            try {
                return YearMonth.parse(yearMonthStr.trim());
            } catch (Exception _) { /*Dejar que vaya el default*/}
        }
        return YearMonth.now(ZoneId.systemDefault());
    }

    static String formatMonthLabel(YearMonth ym) {
        String formatted = ym.format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.getDefault()));
        return formatted.substring(0, 1).toUpperCase(Locale.ROOT) + formatted.substring(1).replace(".", "");
    }
}
