package stv10.mb2.service;

import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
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
import stv10.mb2.strategy.ExpenseSpecificationBuilder;

import stv10.mb2.repository.TagRepository;
import stv10.mb2.dto.MonthlyExpensesAnalyticsDTO;
import stv10.mb2.dto.MonthlyTagSummaryDTO;
import stv10.mb2.dto.TagMonthHistoryDTO;
import stv10.mb2.model.Tag;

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
  private final ExpenseRepository expenseRepository;
    private final AccountRepository accountRepository;
    private final TagRepository tagRepository;
    private final ExpenseSpecificationBuilder specificationBuilder;

    private static final UUID UNTAGGED_KEY = new UUID(0L, 0L);

    @Transactional
    public List<Expense> createExpenses(List<CreateExpenseDTO> dtos) {
        if (dtos == null || dtos.isEmpty()) {
            return List.of();
        }

        List<Expense> expensesToSave = new ArrayList<>();

        for (CreateExpenseDTO dto : dtos) {
            Expense expense = new Expense();
            expense.setDescription(dto.description());
            expense.setAmount(getAmountFromNullable(dto.amount()));
            expense.setCategory(dto.category());
            expense.setCreatedAt(Optional.ofNullable(dto.createdAt()).orElseGet(LocalDateTime::now));
            expense.setAccountId(dto.accountId());
            expense.setFixedExpenseId(dto.fixedExpenseId());

            if (dto.tagId() != null) {
                expense.setTag(tagRepository.findById(dto.tagId()).orElse(null));
            } else {
                expense.setTag(null);
            }

            expensesToSave.add(expense);

            if (dto.accountId() != null) {
                Account account = accountRepository.findById(dto.accountId())
                        .orElseThrow(() -> new IllegalArgumentException(ACCOUNT_NOT_FOUND + dto.accountId()));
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

        List<Expense> updatedExpenses = new ArrayList<>();

        for (UpdateExpenseDTO dto : dtos) {
            Expense expense = expenseRepository.findById(dto.id())
                    .orElseThrow(() -> new IllegalArgumentException("Expense not found: " + dto.id()));

            BigDecimal oldAmount = getAmountFromNullable(expense.getAmount());
            UUID oldAccountId = expense.getAccountId();

            BigDecimal newAmount = getAmountFromNullable(dto.amount());
            UUID newAccountId = dto.accountId();

            tryUpdateSameAccountAmount(newAmount, oldAmount, oldAccountId, newAccountId);
            tryAddAmountToAccount(oldAccountId, oldAmount);
            trySubtractAmountToAccount(newAccountId,newAmount);


            expense.setDescription(dto.description());
            expense.setAmount(newAmount);
            expense.setCategory(dto.category());

            if (dto.createdAt() != null) {
                expense.setCreatedAt(dto.createdAt());
            }
            expense.setAccountId(newAccountId);
            expense.setFixedExpenseId(dto.fixedExpenseId());

            if (dto.tagId() != null) {
                expense.setTag(tagRepository.findById(dto.tagId()).orElse(null));
            } else {
                expense.setTag(null);
            }

            updatedExpenses.add(expense);
        }

        return expenseRepository.saveAll(updatedExpenses);
    }

  private static @NonNull BigDecimal getAmountFromNullable(BigDecimal expense) {
    return expense != null ? expense : BigDecimal.ZERO;
  }

  private void tryAddAmountToAccount(UUID accountId, BigDecimal amount) {
    if (accountId != null) {
      Account oldAccount = accountRepository.findById(accountId)
        .orElseThrow(() -> new IllegalArgumentException(ACCOUNT_NOT_FOUND + accountId));
      oldAccount.setBalance(oldAccount.getBalance().add(amount));
      accountRepository.save(oldAccount);
    }
  }

  private void trySubtractAmountToAccount(UUID accountId, BigDecimal amount) {
      if(accountId != null) {
        Account oldAccount = accountRepository.findById(accountId)
          .orElseThrow(() -> new IllegalArgumentException(ACCOUNT_NOT_FOUND + accountId));
        oldAccount.setBalance(oldAccount.getBalance().subtract(amount));
        accountRepository.save(oldAccount);
      }
  }

  private void tryUpdateSameAccountAmount(BigDecimal newAmount, BigDecimal oldAmount, UUID oldAccountId, UUID newAccountId) {
    if (oldAccountId != null && oldAccountId.equals(newAccountId)) {
      BigDecimal difference = newAmount.subtract(oldAmount);
      if (difference.compareTo(BigDecimal.ZERO) != 0) {
        Account account = accountRepository.findById(oldAccountId)
          .orElseThrow(() -> new IllegalArgumentException(ACCOUNT_NOT_FOUND + oldAccountId));
        account.setBalance(account.getBalance().subtract(difference));
        accountRepository.save(account);
      }
    }
  }

    public List<Expense> getAllExpenses() {
        return expenseRepository.findAll();
    }

    public SSPResponse<Expense> getExpensesSSP(SSPRequest request) {
        Specification<Expense> spec = specificationBuilder.build(request.getFilters());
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
        expenseRepository.findById(id).ifPresent(expense -> Optional.ofNullable(expense.getAccountId())
                .flatMap(accountRepository::findById)
                .ifPresent(account -> {
                    account.setBalance(account.getBalance().add(expense.getAmount()));
                    accountRepository.save(account);
                }));
        expenseRepository.deleteById(id);
    }

    public MonthlyExpensesAnalyticsDTO getMonthlyAnalytics(String yearMonthStr) {
        YearMonth ym = parseYearMonth(yearMonthStr);
        LocalDateTime start = ym.atDay(1).atStartOfDay();
        LocalDateTime end = ym.atEndOfMonth().atTime(23, 59, 59, 999999999);

        List<Expense> expenses = expenseRepository.findByCreatedAtBetween(start, end);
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
        YearMonth centerYm = parseYearMonth(yearMonthStr);
        List<TagMonthHistoryDTO> history = new ArrayList<>();

        for (int i = -3; i <= 2; i++) {
            YearMonth targetYm = centerYm.plusMonths(i);
            LocalDateTime start = targetYm.atDay(1).atStartOfDay();
            LocalDateTime end = targetYm.atEndOfMonth().atTime(23, 59, 59, 999999999);

            List<Expense> monthExpenses;
            if (tagId != null) {
                monthExpenses = expenseRepository.findByTagIdAndCreatedAtBetween(tagId, start, end);
            } else {
                monthExpenses = expenseRepository.findByTagIsNullAndCreatedAtBetween(start, end);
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

        if (tagId != null) {
            return expenseRepository.findByTagIdAndCreatedAtBetween(tagId, start, end);
        } else {
            return expenseRepository.findByTagIsNullAndCreatedAtBetween(start, end);
        }
    }

    @Transactional
    public Expense updateExpenseTag(UUID expenseId, UUID tagId) {
        Expense expense = expenseRepository.findById(expenseId)
                .orElseThrow(() -> new IllegalArgumentException("Expense not found: " + expenseId));

        if (tagId != null) {
            Tag tag = tagRepository.findById(tagId)
                    .orElseThrow(() -> new IllegalArgumentException("Tag not found: " + tagId));
            expense.setTag(tag);
        } else {
            expense.setTag(null);
        }

        return expenseRepository.save(expense);
    }

    @Transactional
    public List<Expense> bulkUpdateExpenseTag(List<UUID> expenseIds, UUID tagId) {
        Tag tag = null;
        if (tagId != null) {
            tag = tagRepository.findById(tagId)
                    .orElseThrow(() -> new IllegalArgumentException("Tag not found: " + tagId));
        }

        List<Expense> expenses = expenseRepository.findAllById(expenseIds);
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

    private String formatMonthLabel(YearMonth ym) {
        String formatted = ym.format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.getDefault()));
        return formatted.substring(0, 1).toUpperCase(Locale.ROOT) + formatted.substring(1).replace(".", "");
    }
}
