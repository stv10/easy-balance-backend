package stv10.mb2.service;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;
import stv10.mb2.config.ResendProperties;
import stv10.mb2.model.FixedExpense;
import stv10.mb2.repository.FixedExpenseRepository;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class EmailAlertService {

  private static final Logger log = LoggerFactory.getLogger(EmailAlertService.class);
  private static final ZoneId ZONE = ZoneId.of("America/Argentina/Buenos_Aires");
  private static final String SUBJECT = "⚠️ Recordatorio de Vencimientos Hoy";

  private final FixedExpenseRepository fixedExpenseRepository;
  private final ResendProperties resendProperties;
  private final EmailService emailService;

  @Scheduled(cron = "0 0 9 * * *", zone = "America/Argentina/Buenos_Aires") // Todos los días a las 9 AM
  public void checkAndSendAlerts() {
    String apiKey = resendProperties.getApiKey();
    if (apiKey == null || apiKey.isEmpty()) {
      log.warn("Resend API Key is not configured. Skipping email alerts.");
      return;
    }

    int todayDay = LocalDate.now(ZONE).getDayOfMonth();
    List<FixedExpense> dueToday = fixedExpenseRepository.findByDueDayWithActiveEmailAlerts(todayDay);
    if (dueToday.isEmpty()) {
      log.info("No fixed expenses due today (day {}).", todayDay);
      return;
    }

    Map<UUID, List<FixedExpense>> byUser = dueToday.stream()
      .collect(Collectors.groupingBy(fe -> fe.getUser().getId(), LinkedHashMap::new, Collectors.toList()));

    int sent = 0;
    for (List<FixedExpense> expenses : byUser.values()) {
      try {
        if (emailService.sendEmail(expenses.getFirst().getUser().getEmail(), SUBJECT, buildHtml(expenses))) {
          sent++;
        }
      } catch (Exception e) {
        log.error("Failed to send due-today alert to user {}", expenses.getFirst().getUser().getId(), e);
      }
    }
    log.info("Sent due-today alerts: {} of {} user(s) (day {}).", sent, byUser.size(), todayDay);
  }

  private String buildHtml(List<FixedExpense> expenses) {
    StringBuilder html = new StringBuilder();
    html.append("<h2>⚠️ Recordatorio de Vencimientos Hoy</h2>");
    html.append("<p>Los siguientes gastos vencen el día de hoy:</p>");
    html.append("<ul>");
    for (FixedExpense fe : expenses) {
      html.append("<li><strong>")
        .append(HtmlUtils.htmlEscape(String.valueOf(fe.getDescription())))
        .append("</strong>: $")
        .append(fe.getAmount())
        .append(" (")
        .append(fe.getCategory())
        .append(")</li>");
    }
    html.append("</ul>");
    return html.toString();
  }
}
