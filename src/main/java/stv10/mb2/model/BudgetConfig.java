package stv10.mb2.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "budget_config", uniqueConstraints = @UniqueConstraint(columnNames = {"user_id"}))
@Data
public class BudgetConfig {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "user_id", nullable = false)
  @JsonIgnore
  @ToString.Exclude
  @EqualsAndHashCode.Exclude
  private User user;
    
    private BigDecimal totalAmount;
    
    private Integer vidaPercentage;
    
    private Integer ocioPercentage;
    
    private Integer inversionPercentage;
}
