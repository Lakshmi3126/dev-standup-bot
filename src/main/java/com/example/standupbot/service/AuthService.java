package com.example.standupbot.service;

import com.example.standupbot.dto.LoginResponse;
import com.example.standupbot.entity.UserAccount;
import com.example.standupbot.entity.UserRole;
import org.springframework.stereotype.Service;
import com.example.standupbot.repository.UserAccountRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;



    @Service
    public class AuthService {

        private final UserAccountRepository userAccountRepository;
        private final PasswordEncoder passwordEncoder;
        private final JwtService jwtService;

        public AuthService(UserAccountRepository userAccountRepository,
                           PasswordEncoder passwordEncoder,
                           JwtService jwtService) {

            this.userAccountRepository = userAccountRepository;
            this.passwordEncoder = passwordEncoder;
            this.jwtService=jwtService;
        }
        @Transactional
        public UserAccount register(String email, String password) {

            if (userAccountRepository.findByEmail(email).isPresent()) {
                throw new RuntimeException("Email already registered");
            }

            UserAccount user = new UserAccount();

            user.setEmail(email);
            user.setPasswordHash(passwordEncoder.encode(password));
            user.setRole(UserRole.EMPLOYEE);

            return userAccountRepository.save(user);
        }
        public LoginResponse login(String email, String password) {

            UserAccount user = userAccountRepository.findByEmail(email)
                    .orElseThrow(() -> new RuntimeException("User not found"));

            if (!passwordEncoder.matches(password, user.getPasswordHash())) {
                throw new RuntimeException("Invalid password");
            }

            String token = jwtService.generateToken(
                    user.getEmail(),
                    user.getRole()
            );

            return new LoginResponse(token);
        }
    }

