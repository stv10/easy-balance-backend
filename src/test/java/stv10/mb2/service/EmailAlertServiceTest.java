package stv10.mb2.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import stv10.mb2.config.ResendProperties;
import stv10.mb2.model.ExpenseCategory;
import stv10.mb2.model.FixedExpense;
import stv10.mb2.model.User;
import stv10.mb2.repository.FixedExpenseRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailAlertServiceTest {

  @Mock
  private FixedExpenseRepository fixedExpenseRepository;

  @Mock
  private ResendProperties resendProperties;

  @Mock
  private EmailService emailService;

  @InjectMocks
  private EmailAlertService service;

  @BeforeEach
  void setUp() {
    when(resendProperties.getApiKey()).thenReturn("re_key");
  }

  private User user(String email) {
    User u = new User();
    u.setId(UUID.randomUUID());
    u.setEmail(email);
    return u;
  }

  private FixedExpense expense(User owner, String description) {
    FixedExpense fe = new FixedExpense();
    fe.setUser(owner);
    fe.setDescription(description);
    fe.setAmount(new BigDecimal("100"));
    fe.setCategory(ExpenseCategory.VIDA);
    return fe;
  }

  @Test
  void checkAndSendAlerts_SendsOneEmailPerUserWithOnlyTheirExpenses() {
    User ana = user("ana@x.com");
    User beto = user("beto@x.com");
    when(fixedExpenseRepository.findByDueDayWithActiveEmailAlertsAndNotPaid(anyInt(),anyInt(),anyInt())).thenReturn(List.of(
      expense(ana, "Alquiler"), expense(beto, "Gimnasio"), expense(ana, "Internet")));

    service.checkAndSendAlerts();

    ArgumentCaptor<String> html = ArgumentCaptor.forClass(String.class);
    verify(emailService).sendEmail(org.mockito.ArgumentMatchers.eq("ana@x.com"), anyString(), html.capture());
    assertTrue(html.getValue().contains("Alquiler"));
    assertTrue(html.getValue().contains("Internet"));
    assertFalse(html.getValue().contains("Gimnasio"));

    ArgumentCaptor<String> htmlBeto = ArgumentCaptor.forClass(String.class);
    verify(emailService).sendEmail(org.mockito.ArgumentMatchers.eq("beto@x.com"), anyString(), htmlBeto.capture());
    assertTrue(htmlBeto.getValue().contains("Gimnasio"));
    assertFalse(htmlBeto.getValue().contains("Alquiler"));
    verifyNoMoreInteractions(emailService);
  }

  @Test
  void checkAndSendAlerts_OneUserFailingDoesNotBlockOthers() {
    User ana = user("ana@x.com");
    User beto = user("beto@x.com");
    when(fixedExpenseRepository.findByDueDayWithActiveEmailAlertsAndNotPaid(anyInt(),anyInt(),anyInt())).thenReturn(List.of(
      expense(ana, "Alquiler"), expense(beto, "Gimnasio")));
    when(emailService.sendEmail(org.mockito.ArgumentMatchers.eq("ana@x.com"), anyString(), anyString()))
      .thenThrow(new RuntimeException("boom"));
    when(emailService.sendEmail(org.mockito.ArgumentMatchers.eq("beto@x.com"), anyString(), anyString()))
      .thenReturn(true);

    assertDoesNotThrow(() -> service.checkAndSendAlerts());

    verify(emailService).sendEmail(org.mockito.ArgumentMatchers.eq("beto@x.com"), anyString(), anyString());
  }

  @Test
  void checkAndSendAlerts_SendReturningFalseDoesNotBlockOthers() {
    User ana = user("ana@x.com");
    User beto = user("beto@x.com");
    when(fixedExpenseRepository.findByDueDayWithActiveEmailAlertsAndNotPaid(anyInt(),anyInt(),anyInt())).thenReturn(List.of(
      expense(ana, "Alquiler"), expense(beto, "Gimnasio")));
    when(emailService.sendEmail(org.mockito.ArgumentMatchers.eq("ana@x.com"), anyString(), anyString()))
      .thenReturn(false);
    when(emailService.sendEmail(org.mockito.ArgumentMatchers.eq("beto@x.com"), anyString(), anyString()))
      .thenReturn(true);

    service.checkAndSendAlerts();

    verify(emailService).sendEmail(org.mockito.ArgumentMatchers.eq("beto@x.com"), anyString(), anyString());
  }

  @Test
  void checkAndSendAlerts_NoEmailWhenNothingDue() {
    when(fixedExpenseRepository.findByDueDayWithActiveEmailAlertsAndNotPaid(anyInt(),anyInt(),anyInt())).thenReturn(List.of());

    service.checkAndSendAlerts();

    verifyNoInteractions(emailService);
  }

  @Test
  void checkAndSendAlerts_SkipsWhenApiKeyMissing() {
    when(resendProperties.getApiKey()).thenReturn("");

    service.checkAndSendAlerts();

    verifyNoInteractions(fixedExpenseRepository, emailService);
  }
}
