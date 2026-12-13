
package com.example.standupbot.config;

import com.example.standupbot.entity.UserAccount;
import com.example.standupbot.entity.UserRole;
import com.example.standupbot.repository.UserAccountRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class AdminInitializer {

    @Bean
    public CommandLineRunner createAdmin(
            UserAccountRepository userAccountRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.admin.email}") String adminEmail,
            @Value("${app.admin.password}") String adminPassword) {

        return args -> {

            if (userAccountRepository.findByEmail(adminEmail).isEmpty()) {

                UserAccount admin = new UserAccount();

                admin.setEmail(adminEmail);
                admin.setPasswordHash(
                        passwordEncoder.encode(adminPassword)
                );
                admin.setRole(UserRole.ADMIN);

                userAccountRepository.save(admin);

                System.out.println("Initial ADMIN account created!");
            }
        };
    }
}
