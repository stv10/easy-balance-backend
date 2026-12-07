package stv10.mb2;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import stv10.mb2.config.AppProperties;
import stv10.mb2.config.ResendProperties;
import java.time.ZoneId;
import java.util.Locale;
import java.util.TimeZone;

@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties({ResendProperties.class, AppProperties.class})
public class Mb2Application {

	static void main(String[] args) {
    TimeZone.setDefault(TimeZone.getTimeZone(devolverTimeZoneId()));
    Locale.setDefault(Locale.forLanguageTag("es-AR"));
    SpringApplication.run(Mb2Application.class, args);
	}

  static ZoneId devolverTimeZoneId() {
    return TimeZone.getTimeZone("America/Argentina/Buenos_Aires").toZoneId();
  }

}
