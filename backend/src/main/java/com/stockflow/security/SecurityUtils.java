package com.stockflow.security;

import com.stockflow.entity.User;
import com.stockflow.repository.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;

public final class SecurityUtils {
    private SecurityUtils() {}

    public static String currentUsername() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserDetails ud) {
            return ud.getUsername();
        }
        return null;
    }

    public static User currentUser(UserRepository userRepository) {
        String username = currentUsername();
        if (username == null) return null;
        return userRepository.findByUsername(username).orElse(null);
    }
}
