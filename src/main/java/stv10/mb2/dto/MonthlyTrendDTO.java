package stv10.mb2.dto;

import java.math.BigDecimal;
import java.util.Map;
import stv10.mb2.model.ExpenseCategory;

/**
 *
 * @param yearMonth
 * @param label
 * @param totalBudget
 * @param totalSpent
 * @param hasBudgetSnapshot
 * @param categories
 */
public record MonthlyTrendDTO(
  String yearMonth,
  String label,
  BigDecimal totalBudget,
  BigDecimal totalSpent,
  boolean hasBudgetSnapshot,
  Map<ExpenseCategory, CategoryTrendDTO> categories
) {}
