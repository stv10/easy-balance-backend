package stv10.mb2.service;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import stv10.mb2.config.ResendProperties;
import stv10.mb2.model.FixedExpense;
import stv10.mb2.repository.FixedExpenseRepository;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class EmailAlertService {

    private static final Logger log = LoggerFactory.getLogger(EmailAlertService.class);

    private final FixedExpenseRepository fixedExpenseRepository;
    private final ResendProperties resendProperties;
    private final EmailService emailService;

    @Scheduled(cron = "0 0 9 * * *") // Todos los días a las 9 AM
    public void checkAndSendAlerts() {
        Optional.ofNullable(resendProperties.getApiKey())
                .filter(s -> !s.isEmpty())
                .ifPresentOrElse(
                        _ -> {
                            int todayDay = LocalDate.now(ZoneId.systemDefault()).getDayOfMonth();
                            List<FixedExpense> dueToday = fixedExpenseRepository.findByDueDay(todayDay);

                            if (dueToday.isEmpty()) {
                                log.info("No fixed expenses due today (day {}).", todayDay);
                                return;
                            }

                            // Construir el cuerpo del correo en HTML
                            StringBuilder htmlMessage = new StringBuilder();
                            htmlMessage.append("<h2>⚠️ Recordatorio de Vencimientos Hoy</h2>");
                            htmlMessage.append("<p>Los siguientes gastos vencen el día de hoy:</p>");
                            htmlMessage.append("<ul>");
                            for (FixedExpense fe : dueToday) {
                                htmlMessage.append("<li><strong>")
                                        .append(fe.getDescription())
                                        .append("</strong>: $")
                                        .append(fe.getAmount())
                                        .append(" (")
                                        .append(fe.getCategory())
                                        .append(")</li>");
                            }
                            htmlMessage.append("</ul>");

                            sendAlert(htmlMessage.toString());
                        },
                        () -> log.warn("Resend API Key is not configured. Skipping email alerts."));
    }

    private void sendAlert(String htmlContent) {
        String to = Optional.ofNullable(resendProperties.getToEmail())
                .filter(s -> !s.isEmpty())
                .orElse("test@example.com");
        emailService.sendEmail(to, "⚠️ Recordatorio de Vencimientos Hoy", htmlContent);
    }
}
