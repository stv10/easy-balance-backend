package stv10.mb2.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import stv10.mb2.dto.CreateFixedExpenseDTO;
import stv10.mb2.dto.UpdateFixedExpenseDTO;
import stv10.mb2.model.FixedExpense;
import stv10.mb2.service.FixedExpenseService;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/fixed-expenses")
@RequiredArgsConstructor
public class FixedExpenseController {

  private final FixedExpenseService fixedExpenseService;

  @GetMapping
  public List<FixedExpense> getFixedExpenses() {
    return fixedExpenseService.getFixedExpenses();
  }

  @PostMapping
  public FixedExpense addFixedExpense(@RequestBody CreateFixedExpenseDTO dto) {
    return fixedExpenseService.createFixedExpense(dto);
  }

  @PutMapping("/{id}")
  public FixedExpense updateFixedExpense(@PathVariable UUID id, @RequestBody UpdateFixedExpenseDTO dto) {
    return fixedExpenseService.updateFixedExpense(id, dto);
  }

  @DeleteMapping("/{id}")
  public void deleteFixedExpense(@PathVariable UUID id) {
    fixedExpenseService.deleteFixedExpense(id);
  }
}
