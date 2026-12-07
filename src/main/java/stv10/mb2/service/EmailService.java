package stv10.mb2.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import stv10.mb2.config.ResendProperties;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Sends transactional emails through Resend. Never throws: failures are logged. */
@Service
public class EmailService {

  private static final Logger log = LoggerFactory.getLogger(EmailService.class);
  private static final String RESEND_URL = "https://api.resend.com/emails";

  private final ResendProperties resendProperties;
  private final RestClient restClient;

  @Autowired
  public EmailService(ResendProperties resendProperties) {
    this(resendProperties, defaultRestClient());
  }

  EmailService(ResendProperties resendProperties, RestClient restClient) {
    this.resendProperties = resendProperties;
    this.restClient = restClient;
  }

  private static RestClient defaultRestClient() {
    SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout(Duration.ofSeconds(5));
    factory.setReadTimeout(Duration.ofSeconds(10));
    return RestClient.builder().requestFactory(factory).build();
  }

  /** Returns true when Resend accepted the email; false when skipped or failed. */
  public boolean sendEmail(String to, String subject, String html) {
    String apiKey = resendProperties.getApiKey();
    if (apiKey == null || apiKey.isEmpty()) {
      log.warn("Resend API Key is not configured. Skipping email.");
      return false;
    }
    try {
      String from = Optional.ofNullable(resendProperties.getFromEmail())
        .filter(s -> !s.isEmpty())
        .orElse("onboarding@resend.dev");

      Map<String, Object> payload = new HashMap<>();
      payload.put("from", from);
      payload.put("to", List.of(to));
      payload.put("subject", subject);
      payload.put("html", html);

      log.info("Sending email to {} via Resend...", to);
      restClient.post()
        .uri(RESEND_URL)
        .contentType(MediaType.APPLICATION_JSON)
        .headers(h -> h.setBearerAuth(apiKey))
        .body(payload)
        .retrieve()
        .toBodilessEntity();
      log.info("Email sent successfully.");
      return true;
    } catch (Exception e) {
      log.error("Failed to send email via Resend", e);
      return false;
    }
  }
}
