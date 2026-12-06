package stv10.mb2.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.RestClient;
import stv10.mb2.config.ResendProperties;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailServiceTest {

  @Mock
  private ResendProperties resendProperties;

  @Mock(answer = Answers.RETURNS_DEEP_STUBS)
  private RestClient restClient;

  @InjectMocks
  private EmailService emailService;

  @Test
  void sendEmail_BlankApiKey_SkipsWithoutCallingResend() {
    when(resendProperties.getApiKey()).thenReturn("");

    assertFalse(emailService.sendEmail("a@b.com", "subj", "<p>hi</p>"));

    verifyNoInteractions(restClient);
  }

  @Test
  void sendEmail_Success_SendsPayloadAndReturnsTrue() {
    when(resendProperties.getApiKey()).thenReturn("key");
    when(resendProperties.getFromEmail()).thenReturn("noreply@x.com");

    assertTrue(emailService.sendEmail("a@b.com", "subj", "<p>hi</p>"));

    ArgumentCaptor<Object> body = ArgumentCaptor.forClass(Object.class);
    verify(restClient.post().uri("https://api.resend.com/emails").contentType(any()).headers(any()))
      .body(body.capture());
    @SuppressWarnings("unchecked")
    Map<String, Object> payload = (Map<String, Object>) body.getValue();
    assertEquals("noreply@x.com", payload.get("from"));
    assertEquals(List.of("a@b.com"), payload.get("to"));
    assertEquals("subj", payload.get("subject"));
    assertEquals("<p>hi</p>", payload.get("html"));
  }

  @Test
  void sendEmail_HttpFailure_IsSwallowed() {
    when(resendProperties.getApiKey()).thenReturn("key");
    when(restClient.post()).thenThrow(new RuntimeException("boom"));

    assertFalse(emailService.sendEmail("a@b.com", "subj", "<p>hi</p>"));
  }
}
