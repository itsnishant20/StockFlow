package com.stockflow.service;

import com.stockflow.dto.AuthDtos.AuthResponse;
import com.stockflow.dto.AuthDtos.LoginRequest;
import com.stockflow.entity.User;
import com.stockflow.exception.BusinessException;
import com.stockflow.repository.UserRepository;
import com.stockflow.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final JwtUtil jwtUtil;

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.username(), request.password()));

        User user = userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new BusinessException("User not found"));
        if (!user.isActive()) {
            throw new BusinessException("Account is disabled");
        }

        List<String> roles = user.getRoles().stream().map(r -> r.getName()).sorted().toList();
        String token = jwtUtil.generateToken(user.getUsername(), roles);
        return new AuthResponse(token, user.getUsername(), user.getFullName(), roles, 86400000L);
    }
}
