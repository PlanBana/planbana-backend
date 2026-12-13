package com.planbana.backend.config;

import com.planbana.backend.user.User;
import com.planbana.backend.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Set;

@Configuration
public class SeedAdminUser {

    private static final Logger log = LoggerFactory.getLogger(SeedAdminUser.class);

    @Bean
    CommandLineRunner createAdmin(
            UserRepository userRepo,
            PasswordEncoder encoder,
            @Value("${BOOTSTRAP_ADMIN_PHONE:}") String configuredPhone,
            @Value("${BOOTSTRAP_ADMIN_PASSWORD:}") String configuredPassword) {
        return args -> {
            if (configuredPhone == null || configuredPhone.isBlank()
                    || configuredPassword == null || configuredPassword.isBlank()) {
                log.warn("Bootstrap admin was not created; configure BOOTSTRAP_ADMIN_PHONE and "
                        + "BOOTSTRAP_ADMIN_PASSWORD to enable it.");
                return;
            }

            String adminPhone = configuredPhone.trim();
            User admin = userRepo.findByPhone(adminPhone).orElse(null);
            if (admin == null) {
                admin = new User();
                admin.setPhone(adminPhone);
                admin.setFirebaseUid("bootstrap-admin");
                admin.setPasswordHash(encoder.encode(configuredPassword));
                admin.setPhoneVerified(true);
            }

            admin.setRoles(Set.of("ADMIN", "USER"));
            admin.setGovIdVerificationStatus(User.VerificationStatus.VERIFIED);
            admin.setDisabled(false);
            userRepo.save(admin);
            log.info("Bootstrap admin account is ready.");
        };
    }
}