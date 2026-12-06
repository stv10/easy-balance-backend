package stv10.mb2.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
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
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FixedExpenseService {

  public static final String FIXED_EXPENSE_NOT_FOUND = "Fixed expense not found: ";
  public static final String TAG_NOT_FOUND = "Tag not found: ";

  private final FixedExpenseRepository fixedExpenseRepository;
  private final TagRepository tagRepository;
  private final CurrentUserService currentUserService;

  public List<FixedExpense> getFixedExpenses() {
    return fixedExpenseRepository.findAllByUserId(currentUserService.getCurrentUserId());
  }

  @Transactional
  public FixedExpense createFixedExpense(CreateFixedExpenseDTO dto) {
    User user = currentUserService.getCurrentUser();
    FixedExpense fixedExpense = new FixedExpense();
    fixedExpense.setUser(user);
    return apply(fixedExpense, user.getId(), dto.description(), dto.amount(), dto.category(), dto.dueDay(), dto.tagId());
  }

  @Transactional
  public FixedExpense updateFixedExpense(UUID id, UpdateFixedExpenseDTO dto) {
    UUID userId = currentUserService.getCurrentUserId();
    FixedExpense fixedExpense = findOwned(id, userId);
    return apply(fixedExpense, userId, dto.description(), dto.amount(), dto.category(), dto.dueDay(), dto.tagId());
  }

  @Transactional
  public void deleteFixedExpense(UUID id) {
    fixedExpenseRepository.delete(findOwned(id, currentUserService.getCurrentUserId()));
  }

  private FixedExpense findOwned(UUID id, UUID userId) {
    return fixedExpenseRepository.findByIdAndUserId(id, userId)
      .orElseThrow(() -> new ResourceNotFoundException(FIXED_EXPENSE_NOT_FOUND + id));
  }

  private FixedExpense apply(FixedExpense fixedExpense, UUID userId, String description, BigDecimal amount,
                             ExpenseCategory category, Integer dueDay, UUID tagId) {
    Tag tag = null;
    if (tagId != null) {
      tag = tagRepository.findByIdAndUserId(tagId, userId)
        .orElseThrow(() -> new ResourceNotFoundException(TAG_NOT_FOUND + tagId));
    }
    fixedExpense.setDescription(description);
    fixedExpense.setAmount(amount);
    fixedExpense.setCategory(category);
    fixedExpense.setDueDay(dueDay);
    fixedExpense.setTag(tag);
    return fixedExpenseRepository.save(fixedExpense);
  }
}
