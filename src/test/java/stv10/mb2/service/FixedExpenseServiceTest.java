package stv10.mb2.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import stv10.mb2.dto.CreateFixedExpenseDTO;
import stv10.mb2.dto.UpdateFixedExpenseDTO;
import stv10.mb2.exception.ResourceNotFoundException;
import stv10.mb2.model.ExpenseCategory;
import stv10.mb2.model.FixedExpense;
import stv10.mb2.model.Tag;
import stv10.mb2.model.User;
import stv10.mb2.repository.FixedExpenseRepository;
import stv10.mb2.repository.TagRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FixedExpenseServiceTest {

  @Mock
  private FixedExpenseRepository fixedExpenseRepository;

  @Mock
  private TagRepository tagRepository;

  @Mock
  private CurrentUserService currentUserService;

  @InjectMocks
  private FixedExpenseService fixedExpenseService;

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
  void getFixedExpenses_ReturnsOnlyCurrentUserFixedExpenses() {
    FixedExpense fixed = new FixedExpense();
    when(fixedExpenseRepository.findAllByUserId(userId)).thenReturn(List.of(fixed));

    assertEquals(List.of(fixed), fixedExpenseService.getFixedExpenses());
  }

  @Test
  void createFixedExpense_SetsUserAndOwnedTag() {
    UUID tagId = UUID.randomUUID();
    Tag tag = Tag.builder().id(tagId).name("Casa").build();
    when(tagRepository.findByIdAndUserId(tagId, userId)).thenReturn(Optional.of(tag));
    when(fixedExpenseRepository.save(any(FixedExpense.class))).thenAnswer(inv -> inv.getArgument(0));

    FixedExpense created = fixedExpenseService.createFixedExpense(
        new CreateFixedExpenseDTO("Rent", new BigDecimal("300.00"), ExpenseCategory.VIDA, 5, tagId));

    assertSame(user, created.getUser());
    assertSame(tag, created.getTag());
    assertEquals("Rent", created.getDescription());
    assertEquals(5, created.getDueDay());
  }

  @Test
  void createFixedExpense_WithoutTag_LeavesTagNull() {
    when(fixedExpenseRepository.save(any(FixedExpense.class))).thenAnswer(inv -> inv.getArgument(0));

    FixedExpense created = fixedExpenseService.createFixedExpense(
        new CreateFixedExpenseDTO("Rent", new BigDecimal("300.00"), ExpenseCategory.VIDA, 5, null));

    assertNull(created.getTag());
    verifyNoInteractions(tagRepository);
  }

  @Test
  void createFixedExpense_ForeignTag_ThrowsNotFound() {
    UUID tagId = UUID.randomUUID();
    when(tagRepository.findByIdAndUserId(tagId, userId)).thenReturn(Optional.empty());

    assertThrows(ResourceNotFoundException.class, () -> fixedExpenseService.createFixedExpense(
        new CreateFixedExpenseDTO("Rent", BigDecimal.ONE, ExpenseCategory.VIDA, 5, tagId)));
    verify(fixedExpenseRepository, never()).save(any());
  }

  @Test
  void updateFixedExpense_ForeignFixedExpense_ThrowsNotFound() {
    UUID id = UUID.randomUUID();
    when(fixedExpenseRepository.findByIdAndUserId(id, userId)).thenReturn(Optional.empty());

    assertThrows(ResourceNotFoundException.class, () -> fixedExpenseService.updateFixedExpense(id,
        new UpdateFixedExpenseDTO("Rent", BigDecimal.ONE, ExpenseCategory.VIDA, 5, null)));
    verify(fixedExpenseRepository, never()).save(any());
  }

  @Test
  void updateFixedExpense_ForeignTag_ThrowsNotFound() {
    UUID id = UUID.randomUUID();
    UUID tagId = UUID.randomUUID();
    when(fixedExpenseRepository.findByIdAndUserId(id, userId)).thenReturn(Optional.of(new FixedExpense()));
    when(tagRepository.findByIdAndUserId(tagId, userId)).thenReturn(Optional.empty());

    assertThrows(ResourceNotFoundException.class, () -> fixedExpenseService.updateFixedExpense(id,
        new UpdateFixedExpenseDTO("Rent", BigDecimal.ONE, ExpenseCategory.VIDA, 5, tagId)));
    verify(fixedExpenseRepository, never()).save(any());
  }

  @Test
  void deleteFixedExpense_Owned_Deletes() {
    UUID id = UUID.randomUUID();
    FixedExpense fixed = new FixedExpense();
    when(fixedExpenseRepository.findByIdAndUserId(id, userId)).thenReturn(Optional.of(fixed));

    fixedExpenseService.deleteFixedExpense(id);

    verify(fixedExpenseRepository).delete(fixed);
  }

  @Test
  void deleteFixedExpense_ForeignFixedExpense_ThrowsNotFound() {
    UUID id = UUID.randomUUID();
    when(fixedExpenseRepository.findByIdAndUserId(id, userId)).thenReturn(Optional.empty());

    assertThrows(ResourceNotFoundException.class, () -> fixedExpenseService.deleteFixedExpense(id));
    verify(fixedExpenseRepository, never()).delete(any(FixedExpense.class));
  }
}
