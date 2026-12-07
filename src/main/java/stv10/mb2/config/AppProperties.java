package stv10.mb2.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
@Data
public class AppProperties {
  private String frontendUrl = "http://localhost:5173";
}
