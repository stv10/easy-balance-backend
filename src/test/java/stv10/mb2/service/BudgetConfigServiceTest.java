package stv10.mb2.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import stv10.mb2.dto.UpdateBudgetConfigDTO;
import stv10.mb2.model.BudgetConfig;
import stv10.mb2.model.User;
import stv10.mb2.repository.BudgetConfigRepository;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BudgetConfigServiceTest {

  @Mock
  private BudgetConfigRepository budgetConfigRepository;

  @Mock
  private CurrentUserService currentUserService;

  @InjectMocks
  private BudgetConfigService budgetConfigService;

  private User user;
  private UUID userId;

  @BeforeEach
  void setUp() {
    userId = UUID.randomUUID();
    user = new User();
    user.setId(userId);
    lenient().when(currentUserService.getCurrentUser()).thenReturn(user);
    lenient().when(currentUserService.getCurrentUserId()).thenReturn(userId);
  }

  @Test
  void getConfig_ReturnsUserConfig() {
    BudgetConfig config = new BudgetConfig();
    when(budgetConfigRepository.findByUserId(userId)).thenReturn(Optional.of(config));

    assertSame(config, budgetConfigService.getConfig());
  }

  @Test
  void getConfig_ReturnsNewDefaultWhenUserHasNone() {
    when(budgetConfigRepository.findByUserId(userId)).thenReturn(Optional.empty());

    BudgetConfig config = budgetConfigService.getConfig();

    assertNotNull(config);
    assertNull(config.getId());
    assertNull(config.getTotalAmount());
  }

  @Test
  void updateConfig_NoExisting_CreatesOwnedConfig() {
    when(budgetConfigRepository.findByUserId(userId)).thenReturn(Optional.empty());
    when(budgetConfigRepository.save(any(BudgetConfig.class))).thenAnswer(inv -> inv.getArgument(0));

    BudgetConfig saved = budgetConfigService.updateConfig(
        new UpdateBudgetConfigDTO(new BigDecimal("1000.00"), 50, 30, 20));

    assertSame(user, saved.getUser());
    assertEquals(new BigDecimal("1000.00"), saved.getTotalAmount());
    assertEquals(50, saved.getVidaPercentage());
    assertEquals(30, saved.getOcioPercentage());
    assertEquals(20, saved.getInversionPercentage());
  }

  @Test
  void updateConfig_Existing_UpdatesInPlace() {
    BudgetConfig existing = new BudgetConfig();
    existing.setId(UUID.randomUUID());
    when(budgetConfigRepository.findByUserId(userId)).thenReturn(Optional.of(existing));
    when(budgetConfigRepository.save(existing)).thenReturn(existing);

    BudgetConfig saved = budgetConfigService.updateConfig(
        new UpdateBudgetConfigDTO(new BigDecimal("500.00"), 60, 20, 20));

    assertSame(existing, saved);
    assertEquals(new BigDecimal("500.00"), saved.getTotalAmount());
  }
}
