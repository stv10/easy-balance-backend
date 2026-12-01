package stv10.mb2.controller;

import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.web.bind.annotation.*;
import stv10.mb2.dto.CreateFixedExpenseDTO;
import stv10.mb2.dto.UpdateFixedExpenseDTO;
import stv10.mb2.model.ExpenseCategory;
import stv10.mb2.model.FixedExpense;
import stv10.mb2.repository.FixedExpenseRepository;
import stv10.mb2.repository.TagRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/fixed-expenses")
@RequiredArgsConstructor
public class FixedExpenseController {

  private final FixedExpenseRepository repository;
  private final TagRepository tagRepository;

  @GetMapping
  public List<FixedExpense> getFixedExpenses() {
    return repository.findAll();
  }

  @PostMapping
  public FixedExpense addFixedExpense(@RequestBody CreateFixedExpenseDTO dto) {
    FixedExpense fixedExpense = new FixedExpense();
    return createFixedExpense(fixedExpense, dto.description(), dto.amount(), dto.category(), dto.dueDay(), dto.tagId());
  }

  @PutMapping("/{id}")
  public FixedExpense updateFixedExpense(@PathVariable UUID id, @RequestBody UpdateFixedExpenseDTO dto) {
    FixedExpense fixedExpense = repository.findById(id)
      .orElseThrow(() -> new IllegalArgumentException("Fixed expense not found: " + id));
    return createFixedExpense(fixedExpense, dto.description(), dto.amount(), dto.category(), dto.dueDay(), dto.tagId());
  }

  @DeleteMapping("/{id}")
  public void deleteFixedExpense(@PathVariable UUID id) {
    repository.deleteById(id);
  }

  @NonNull
  private FixedExpense createFixedExpense(FixedExpense fixedExpense, String description, BigDecimal amount, ExpenseCategory category, Integer integer, UUID uuid) {
    fixedExpense.setDescription(description);
    fixedExpense.setAmount(amount);
    fixedExpense.setCategory(category);
    fixedExpense.setDueDay(integer);
    if (uuid != null) {
      fixedExpense.setTag(tagRepository.findById(uuid).orElse(null));
    } else {
      fixedExpense.setTag(null);
    }
    return repository.save(fixedExpense);
  }
}
