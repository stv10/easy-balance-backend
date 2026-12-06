package stv10.mb2.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import stv10.mb2.dto.UpdateBudgetConfigDTO;
import stv10.mb2.model.BudgetConfig;
import stv10.mb2.service.BudgetConfigService;

@RestController
@RequestMapping("/api/config")
@RequiredArgsConstructor
public class ConfigController {

  private final BudgetConfigService budgetConfigService;

  @GetMapping
  public BudgetConfig getConfig() {
    return budgetConfigService.getConfig();
  }

  @PutMapping
  public BudgetConfig updateConfig(@RequestBody UpdateBudgetConfigDTO dto) {
    return budgetConfigService.updateConfig(dto);
  }
}
