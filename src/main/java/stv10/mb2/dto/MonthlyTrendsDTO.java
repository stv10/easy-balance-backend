package stv10.mb2.dto;

import java.util.List;

/**
 *
 * @param months
 * @param startYearMonth
 * @param endYearMonth
 * @param series
 */
public record MonthlyTrendsDTO(
  int months,
  String startYearMonth,
  String endYearMonth,
  List<MonthlyTrendDTO> series
) {}
