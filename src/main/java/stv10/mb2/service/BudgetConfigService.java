package stv10.mb2.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import stv10.mb2.dto.UpdateBudgetConfigDTO;
import stv10.mb2.model.BudgetConfig;
import stv10.mb2.model.User;
import stv10.mb2.repository.BudgetConfigRepository;

@Service
@RequiredArgsConstructor
public class BudgetConfigService {

  private final BudgetConfigRepository budgetConfigRepository;
  private final CurrentUserService currentUserService;

  public BudgetConfig getConfig() {
    return budgetConfigRepository.findByUserId(currentUserService.getCurrentUserId())
      .orElseGet(BudgetConfig::new);
  }

  @Transactional
  public BudgetConfig updateConfig(UpdateBudgetConfigDTO dto) {
    User user = currentUserService.getCurrentUser();
    BudgetConfig config = budgetConfigRepository.findByUserId(user.getId())
      .orElseGet(BudgetConfig::new);
    config.setUser(user);
    config.setTotalAmount(dto.totalAmount());
    config.setVidaPercentage(dto.vidaPercentage());
    config.setOcioPercentage(dto.ocioPercentage());
    config.setInversionPercentage(dto.inversionPercentage());
    return budgetConfigRepository.save(config);
  }
}
