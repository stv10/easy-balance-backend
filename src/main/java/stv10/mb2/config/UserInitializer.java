package stv10.mb2.config;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.time.LocalDateTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import stv10.mb2.model.Role;
import stv10.mb2.model.User;
import stv10.mb2.repository.UserRepository;

@Component
@RequiredArgsConstructor
public class UserInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(UserInitializer.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${admin.username:admin}")
    private String adminUsername;

    @Value("${admin.password:admin}")
    private String adminPassword;

    @Value("${admin.email:}")
    private String adminEmail;

    @Override
    public void run(String... args) {
        if (userRepository.count() == 0) {
            log.info("No users found in database. Initializing default admin user...");
            User user = new User();
            user.setUsername(adminUsername);
            user.setPassword(passwordEncoder.encode(adminPassword));
            if (adminEmail != null && !adminEmail.isBlank()) {
                user.setEmail(adminEmail.trim());
            }
            user.setRole(Role.ADMIN);
            user.setEnabled(true);
            user.setEmailAlertsEnabled(true);
            user.setCreatedAt(LocalDateTime.now());
            userRepository.save(user);
            log.info("Default admin user created successfully with username: {}", adminUsername);
        } else {
            log.info("Database already contains users. Skipping initialization.");
        }
    }
}
