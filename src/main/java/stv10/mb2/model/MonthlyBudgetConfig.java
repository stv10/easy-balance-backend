package stv10.mb2.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "monthly_budget_config", uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "year_month"}))
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MonthlyBudgetConfig {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "user_id", nullable = false)
  @JsonIgnore
  @ToString.Exclude
  @EqualsAndHashCode.Exclude
  private User user;

    @Column(nullable = false)
    private String yearMonth;

    @Column(nullable = false)
    private BigDecimal totalAmount;

    @Column(nullable = false)
    private Integer vidaPercentage;

    @Column(nullable = false)
    private Integer ocioPercentage;

    @Column(nullable = false)
    private Integer inversionPercentage;
}
