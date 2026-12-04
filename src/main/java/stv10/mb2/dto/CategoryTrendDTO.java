package stv10.mb2.dto;

import java.math.BigDecimal;

/**
 *
 * @param budgeted
 * @param spent
 * @param fixedSpent
 * @param variableSpent
 * @param unpaidFixed
 * @param difference
 */
public record CategoryTrendDTO (
  BigDecimal budgeted,
  BigDecimal spent,
  BigDecimal fixedSpent,
  BigDecimal variableSpent,
  BigDecimal unpaidFixed,
  BigDecimal difference
) { }
