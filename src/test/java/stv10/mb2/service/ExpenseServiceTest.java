package stv10.mb2.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import stv10.mb2.dto.MonthlyExpensesAnalyticsDTO;
import stv10.mb2.dto.TagMonthHistoryDTO;
import stv10.mb2.model.Expense;
import stv10.mb2.model.ExpenseCategory;
import stv10.mb2.model.Tag;
import stv10.mb2.model.User;
import stv10.mb2.dto.SSPRequest;
import stv10.mb2.dto.SSPResponse;
import stv10.mb2.dto.CreateExpenseDTO;
import stv10.mb2.dto.UpdateExpenseDTO;
import stv10.mb2.exception.ResourceNotFoundException;
import stv10.mb2.strategy.ExpenseSpecificationBuilder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import stv10.mb2.repository.AccountRepository;
import stv10.mb2.repository.ExpenseRepository;
import stv10.mb2.repository.MonthlyFixedExpenseRepository;
import stv10.mb2.repository.TagRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExpenseServiceTest {

    @Mock
    private ExpenseRepository expenseRepository;

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TagRepository tagRepository;

    @Mock
    private MonthlyFixedExpenseRepository monthlyFixedExpenseRepository;

    @Mock
    private ExpenseSpecificationBuilder specificationBuilder;

    @Mock
    private CurrentUserService currentUserService;

    @InjectMocks
    private ExpenseService expenseService;

    private User user;
    private UUID userId;
    private Tag foodTag;
    private UUID foodTagId;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        user = new User();
        user.setId(userId);
        user.setUsername("alice");
        lenient().when(currentUserService.getCurrentUser()).thenReturn(user);
        lenient().when(currentUserService.getCurrentUserId()).thenReturn(userId);
        foodTagId = UUID.randomUUID();
        foodTag = Tag.builder()
                .id(foodTagId)
                .name("Comida")
                .icon("Utensils")
                .color("#10B981")
                .build();
    }

    @Test
    void getMonthlyAnalytics_CalculatesTotalsAndPercentages() {
        Expense e1 = new Expense();
        e1.setId(UUID.randomUUID());
        e1.setAmount(new BigDecimal("300.00"));
        e1.setCategory(ExpenseCategory.VIDA);
        e1.setTag(foodTag);
        e1.setCreatedAt(LocalDateTime.of(2026, 10, 5, 12, 0));

        Expense e2 = new Expense();
        e2.setId(UUID.randomUUID());
        e2.setAmount(new BigDecimal("100.00"));
        e2.setCategory(ExpenseCategory.OCIO);
        e2.setTag(null); // Untagged
        e2.setCreatedAt(LocalDateTime.of(2026, 10, 10, 14, 0));

        when(expenseRepository.findByUserIdAndCreatedAtBetween(eq(userId), any(), any())).thenReturn(List.of(e1, e2));

        MonthlyExpensesAnalyticsDTO analytics = expenseService.getMonthlyAnalytics("2026-10");

        assertNotNull(analytics);
        assertEquals(new BigDecimal("400.00"), analytics.getTotalAmount());
        assertEquals(2, analytics.getTagSummaries().size());

        // First should be food tag with 300 (75%)
        assertEquals(foodTagId, analytics.getTagSummaries().get(0).getTagId());
        assertEquals("Comida", analytics.getTagSummaries().get(0).getTagName());
        assertEquals(new BigDecimal("300.00"), analytics.getTagSummaries().get(0).getTotalAmount());
        assertEquals(75.0, analytics.getTagSummaries().get(0).getPercentage());

        // Second should be untagged with 100 (25%)
        assertNull(analytics.getTagSummaries().get(1).getTagId());
        assertEquals("Sin etiqueta", analytics.getTagSummaries().get(1).getTagName());
        assertEquals(new BigDecimal("100.00"), analytics.getTagSummaries().get(1).getTotalAmount());
        assertEquals(25.0, analytics.getTagSummaries().get(1).getPercentage());
    }

    @Test
    void getTagHistory_Returns6MonthsWithCurrentInMiddle() {
        when(expenseRepository.findByUserIdAndTagIdAndCreatedAtBetween(eq(userId), eq(foodTagId), any(), any()))
                .thenReturn(List.of());

        List<TagMonthHistoryDTO> history = expenseService.getTagHistory(foodTagId, "2026-10");

        assertNotNull(history);
        assertEquals(6, history.size());
        assertEquals("2026-07", history.get(0).getYearMonth());
        assertFalse(history.get(0).isCurrent());

        // Month 3 (4th item, index 3) is 2026-10 (current)
        assertEquals("2026-10", history.get(3).getYearMonth());
        assertTrue(history.get(3).isCurrent());

        assertEquals("2026-12", history.get(5).getYearMonth());
        assertFalse(history.get(5).isCurrent());
    }

    @Test
    void bulkUpdateExpenseTag_UpdatesTagsCorrectly() {
        UUID e1Id = UUID.randomUUID();
        UUID e2Id = UUID.randomUUID();

        Expense e1 = new Expense();
        e1.setId(e1Id);
        Expense e2 = new Expense();
        e2.setId(e2Id);

        when(tagRepository.findByIdAndUserId(foodTagId, userId)).thenReturn(Optional.of(foodTag));
        when(expenseRepository.findAllByIdInAndUserId(List.of(e1Id, e2Id), userId)).thenReturn(List.of(e1, e2));
        when(expenseRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        List<Expense> updated = expenseService.bulkUpdateExpenseTag(List.of(e1Id, e2Id), foodTagId);

        assertEquals(2, updated.size());
        assertEquals(foodTag, e1.getTag());
        assertEquals(foodTag, e2.getTag());
        verify(expenseRepository).saveAll(any());
    }

    @Test
    void createExpenses_SavesExpensesAndDeductsAccountBalance() {
        UUID accountId = UUID.randomUUID();
        stv10.mb2.model.Account account = new stv10.mb2.model.Account();
        account.setId(accountId);
        account.setBalance(new BigDecimal("1000.00"));

        when(accountRepository.findByIdAndUserId(accountId, userId)).thenReturn(Optional.of(account));
        when(tagRepository.findByIdAndUserId(foodTagId, userId)).thenReturn(Optional.of(foodTag));
        when(expenseRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        stv10.mb2.dto.CreateExpenseDTO dto = new stv10.mb2.dto.CreateExpenseDTO(
                "Supermercado",
                new BigDecimal("250.00"),
                ExpenseCategory.VIDA,
                LocalDateTime.now(),
                accountId,
                foodTagId,
                null
        );

        List<Expense> saved = expenseService.createExpenses(List.of(dto));

        assertEquals(1, saved.size());
        assertEquals("Supermercado", saved.get(0).getDescription());
        assertEquals(new BigDecimal("750.00"), account.getBalance());
        verify(accountRepository).save(account);
        verify(expenseRepository).saveAll(any());
    }

    @Test
    void updateExpenses_RebalancesAccountBalanceCorrectly() {
        UUID oldAccountId = UUID.randomUUID();
        stv10.mb2.model.Account oldAccount = new stv10.mb2.model.Account();
        oldAccount.setId(oldAccountId);
        oldAccount.setBalance(new BigDecimal("500.00"));

        UUID newAccountId = UUID.randomUUID();
        stv10.mb2.model.Account newAccount = new stv10.mb2.model.Account();
        newAccount.setId(newAccountId);
        newAccount.setBalance(new BigDecimal("1000.00"));

        UUID expenseId = UUID.randomUUID();
        Expense existingExpense = new Expense();
        existingExpense.setId(expenseId);
        existingExpense.setDescription("Old Description");
        existingExpense.setAmount(new BigDecimal("100.00"));
        existingExpense.setAccountId(oldAccountId);

        when(expenseRepository.findByIdAndUserId(expenseId, userId)).thenReturn(Optional.of(existingExpense));
        when(accountRepository.findByIdAndUserId(oldAccountId, userId)).thenReturn(Optional.of(oldAccount));
        when(accountRepository.findByIdAndUserId(newAccountId, userId)).thenReturn(Optional.of(newAccount));
        when(expenseRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        stv10.mb2.dto.UpdateExpenseDTO updateDto = new stv10.mb2.dto.UpdateExpenseDTO(
                expenseId,
                "New Description",
                new BigDecimal("150.00"),
                ExpenseCategory.OCIO,
                LocalDateTime.now(),
                newAccountId,
                null,
                null
        );

        List<Expense> updated = expenseService.updateExpenses(List.of(updateDto));

        assertEquals(1, updated.size());
        assertEquals("New Description", updated.get(0).getDescription());
        assertEquals(new BigDecimal("600.00"), oldAccount.getBalance()); // Reverted old 100
        assertEquals(new BigDecimal("850.00"), newAccount.getBalance()); // Deducted new 150
        verify(accountRepository).save(oldAccount);
        verify(accountRepository).save(newAccount);
    }

    @Test
    void updateExpenses_SameAccount_AppliesAmountDifferenceOnce() {
        UUID accountId = UUID.randomUUID();
        stv10.mb2.model.Account account = new stv10.mb2.model.Account();
        account.setId(accountId);
        account.setBalance(new BigDecimal("1000.00"));

        UUID expenseId = UUID.randomUUID();
        Expense existingExpense = new Expense();
        existingExpense.setId(expenseId);
        existingExpense.setAmount(new BigDecimal("100.00"));
        existingExpense.setAccountId(accountId);

        when(expenseRepository.findByIdAndUserId(expenseId, userId)).thenReturn(Optional.of(existingExpense));
        when(accountRepository.findByIdAndUserId(accountId, userId)).thenReturn(Optional.of(account));
        when(expenseRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        stv10.mb2.dto.UpdateExpenseDTO updateDto = new stv10.mb2.dto.UpdateExpenseDTO(
                expenseId,
                "Same account",
                new BigDecimal("150.00"),
                ExpenseCategory.OCIO,
                LocalDateTime.now(),
                accountId,
                null,
                null
        );

        expenseService.updateExpenses(List.of(updateDto));

        // 1000 + 100 (refund old) - 150 (charge new) = 950
        assertEquals(new BigDecimal("950.00"), account.getBalance());
    }

    @Test
    void createExpenses_SetsCurrentUserOnExpense() {
        when(expenseRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        CreateExpenseDTO dto = new CreateExpenseDTO(
                "Cafe", new BigDecimal("10.00"), ExpenseCategory.OCIO, LocalDateTime.now(), null, null, null);

        List<Expense> saved = expenseService.createExpenses(List.of(dto));

        assertSame(user, saved.get(0).getUser());
    }

    @Test
    void createExpenses_ForeignAccount_ThrowsNotFoundAndSavesNothing() {
        UUID foreignAccountId = UUID.randomUUID();
        when(accountRepository.findByIdAndUserId(foreignAccountId, userId)).thenReturn(Optional.empty());

        CreateExpenseDTO dto = new CreateExpenseDTO(
                "Cafe", new BigDecimal("10.00"), ExpenseCategory.OCIO, LocalDateTime.now(), foreignAccountId, null, null);

        assertThrows(ResourceNotFoundException.class, () -> expenseService.createExpenses(List.of(dto)));
        verify(accountRepository, never()).save(any());
        verify(expenseRepository, never()).saveAll(any());
    }

    @Test
    void createExpenses_ForeignTag_ThrowsNotFound() {
        UUID foreignTagId = UUID.randomUUID();
        when(tagRepository.findByIdAndUserId(foreignTagId, userId)).thenReturn(Optional.empty());

        CreateExpenseDTO dto = new CreateExpenseDTO(
                "Cafe", new BigDecimal("10.00"), ExpenseCategory.OCIO, LocalDateTime.now(), null, foreignTagId, null);

        assertThrows(ResourceNotFoundException.class, () -> expenseService.createExpenses(List.of(dto)));
        verify(expenseRepository, never()).saveAll(any());
    }

    @Test
    void updateExpenses_ForeignExpense_ThrowsNotFound() {
        UUID foreignExpenseId = UUID.randomUUID();
        when(expenseRepository.findByIdAndUserId(foreignExpenseId, userId)).thenReturn(Optional.empty());

        UpdateExpenseDTO dto = new UpdateExpenseDTO(
                foreignExpenseId, "x", new BigDecimal("1.00"), ExpenseCategory.VIDA, null, null, null, null);

        assertThrows(ResourceNotFoundException.class, () -> expenseService.updateExpenses(List.of(dto)));
        verify(expenseRepository, never()).saveAll(any());
    }

    @Test
    void updateExpenses_ForeignTargetAccount_ThrowsNotFoundBeforeTouchingBalances() {
        UUID expenseId = UUID.randomUUID();
        UUID ownAccountId = UUID.randomUUID();
        UUID foreignAccountId = UUID.randomUUID();
        Expense existing = new Expense();
        existing.setId(expenseId);
        existing.setAmount(new BigDecimal("100.00"));
        existing.setAccountId(ownAccountId);

        when(expenseRepository.findByIdAndUserId(expenseId, userId)).thenReturn(Optional.of(existing));
        when(accountRepository.findByIdAndUserId(foreignAccountId, userId)).thenReturn(Optional.empty());

        UpdateExpenseDTO dto = new UpdateExpenseDTO(
                expenseId, "x", new BigDecimal("50.00"), ExpenseCategory.VIDA, null, foreignAccountId, null, null);

        assertThrows(ResourceNotFoundException.class, () -> expenseService.updateExpenses(List.of(dto)));
        verify(accountRepository, never()).save(any());
    }

    @Test
    void bulkUpdateExpenseTag_ForeignTag_ThrowsNotFound() {
        UUID foreignTagId = UUID.randomUUID();
        when(tagRepository.findByIdAndUserId(foreignTagId, userId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> expenseService.bulkUpdateExpenseTag(List.of(UUID.randomUUID()), foreignTagId));
        verify(expenseRepository, never()).saveAll(any());
    }

    @Test
    void updateExpenseTag_ForeignExpense_ThrowsNotFound() {
        UUID expenseId = UUID.randomUUID();
        when(expenseRepository.findByIdAndUserId(expenseId, userId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> expenseService.updateExpenseTag(expenseId, null));
    }

    @Test
    void deleteExpense_ForeignOrMissing_IsIgnored() {
        UUID expenseId = UUID.randomUUID();
        when(expenseRepository.findByIdAndUserId(expenseId, userId)).thenReturn(Optional.empty());

        expenseService.deleteExpense(expenseId);

        verify(expenseRepository, never()).delete(any(Expense.class));
        verify(accountRepository, never()).save(any());
    }

    @Test
    void deleteExpense_Owned_RestoresBalanceAndDeletes() {
        UUID expenseId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();
        Expense expense = new Expense();
        expense.setId(expenseId);
        expense.setAmount(new BigDecimal("40.00"));
        expense.setAccountId(accountId);
        stv10.mb2.model.Account account = new stv10.mb2.model.Account();
        account.setId(accountId);
        account.setBalance(new BigDecimal("100.00"));

        when(expenseRepository.findByIdAndUserId(expenseId, userId)).thenReturn(Optional.of(expense));
        when(accountRepository.findByIdAndUserId(accountId, userId)).thenReturn(Optional.of(account));

        expenseService.deleteExpense(expenseId);

        assertEquals(new BigDecimal("140.00"), account.getBalance());
        verify(accountRepository).save(account);
        verify(expenseRepository).delete(expense);
    }

    @Test
    @SuppressWarnings("unchecked")
    void getExpensesSSP_ComposesUserSpecWithFilterSpecAndQueriesPaged() {
        SSPRequest request = new SSPRequest();
        request.setPageIndex(0);
        request.setPageSize(10);
        Specification<Expense> filterSpec = (root, query, cb) -> null;
        when(specificationBuilder.build(any())).thenReturn(filterSpec);
        when(expenseRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        SSPResponse<Expense> response = expenseService.getExpensesSSP(request);

        assertNotNull(response);
        verify(specificationBuilder).build(request.getFilters());
        verify(currentUserService).getCurrentUserId();
        verify(expenseRepository).findAll(any(Specification.class), any(Pageable.class));
    }

    @Test
    void getAllExpenses_ReturnsOnlyCurrentUserExpenses() {
        when(expenseRepository.findAllByUserId(userId)).thenReturn(List.of(new Expense()));

        assertEquals(1, expenseService.getAllExpenses().size());
        verify(expenseRepository).findAllByUserId(userId);
    }

    @Test
    void createExpenses_ForeignFixedExpense_ThrowsNotFound() {
        UUID foreignFixedId = UUID.randomUUID();
        when(monthlyFixedExpenseRepository.findByIdAndUserId(foreignFixedId, userId)).thenReturn(Optional.empty());
        CreateExpenseDTO dto = new CreateExpenseDTO("x", new BigDecimal("10"), ExpenseCategory.VIDA, null, null, null, foreignFixedId);

        assertThrows(ResourceNotFoundException.class, () -> expenseService.createExpenses(List.of(dto)));
        verify(expenseRepository, never()).saveAll(any());
    }

    @Test
    void updateExpenses_ForeignFixedExpense_ThrowsNotFound() {
        UUID expenseId = UUID.randomUUID();
        UUID foreignFixedId = UUID.randomUUID();
        Expense existing = new Expense();
        existing.setId(expenseId);
        existing.setAmount(new BigDecimal("5"));
        when(expenseRepository.findByIdAndUserId(expenseId, userId)).thenReturn(Optional.of(existing));
        when(monthlyFixedExpenseRepository.findByIdAndUserId(foreignFixedId, userId)).thenReturn(Optional.empty());
        UpdateExpenseDTO dto = new UpdateExpenseDTO(expenseId, "x", new BigDecimal("10"), ExpenseCategory.VIDA, null, null, null, foreignFixedId);

        assertThrows(ResourceNotFoundException.class, () -> expenseService.updateExpenses(List.of(dto)));
        verify(expenseRepository, never()).saveAll(any());
    }
}
