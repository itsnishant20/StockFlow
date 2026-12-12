package com.stockflow.config;

import com.stockflow.entity.Role;
import com.stockflow.entity.User;
import com.stockflow.repository.RoleRepository;
import com.stockflow.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

/**
 * Seeds the three system roles and an initial ADMIN user.
 * The admin password comes from ADMIN_INITIAL_PASSWORD (see .env.example).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements ApplicationRunner {

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.initial-password:}")
    private String adminPassword;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        Role admin = ensureRole("ADMIN", "Full system access");
        Role manager = ensureRole("MANAGER", "Manage products, inventory, orders, purchases");
        ensureRole("STAFF", "Create orders, receive stock, view data");

        if (!userRepository.existsByUsername("admin")) {
            String pwd = (adminPassword == null || adminPassword.isBlank())
                    ? "ChangeMe!" + System.currentTimeMillis() % 100000
                    : adminPassword;
            User adminUser = User.builder()
                    .username("admin")
                    .email("admin@stockflow.local")
                    .password(passwordEncoder.encode(pwd))
                    .firstName("System").lastName("Administrator")
                    .active(true)
                    .roles(Set.of(admin, manager))
                    .build();
            userRepository.save(adminUser);
            log.warn("============================================================");
            log.warn("  Initial admin user created. Username: admin");
            log.warn("  Password set via ADMIN_INITIAL_PASSWORD env var.");
            log.warn("  If unset, a random password was generated — set the env");
            log.warn("  var and restart, or update the user via the database.");
            log.warn("============================================================");
        }
    }

    private Role ensureRole(String name, String description) {
        return roleRepository.findByName(name)
                .orElseGet(() -> roleRepository.save(Role.builder()
                        .name(name).description(description).build()));
    }
}
