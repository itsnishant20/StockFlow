package com.stockflow.service;

import com.stockflow.dto.UserDtos.UserRequest;
import com.stockflow.dto.UserDtos.UserResponse;
import com.stockflow.entity.Role;
import com.stockflow.entity.User;
import com.stockflow.exception.BusinessException;
import com.stockflow.exception.ResourceNotFoundException;
import com.stockflow.repository.RoleRepository;
import com.stockflow.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public Page<UserResponse> list(Pageable pageable) {
        return userRepository.findAll(pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public UserResponse get(Long id) {
        return toResponse(find(id));
    }

    @Transactional
    public UserResponse create(UserRequest req) {
        if (userRepository.existsByUsername(req.username())) {
            throw new BusinessException("Username already exists");
        }
        if (userRepository.existsByEmail(req.email())) {
            throw new BusinessException("Email already exists");
        }
        if (req.password() == null || req.password().isBlank()) {
            throw new BusinessException("Password is required");
        }
        User user = User.builder()
                .username(req.username()).email(req.email())
                .password(passwordEncoder.encode(req.password()))
                .firstName(req.firstName()).lastName(req.lastName())
                .active(req.active() == null || req.active())
                .roles(resolveRoles(req.roleNames()))
                .build();
        User saved = userRepository.save(user);
        auditService.log("CREATE", "USER", saved.getId(), "Created user " + saved.getUsername());
        return toResponse(saved);
    }

    @Transactional
    public UserResponse update(Long id, UserRequest req) {
        User user = find(id);
        if (!user.getUsername().equals(req.username()) && userRepository.existsByUsername(req.username())) {
            throw new BusinessException("Username already exists");
        }
        if (!user.getEmail().equals(req.email()) && userRepository.existsByEmail(req.email())) {
            throw new BusinessException("Email already exists");
        }
        user.setUsername(req.username());
        user.setEmail(req.email());
        user.setFirstName(req.firstName());
        user.setLastName(req.lastName());
        if (req.active() != null) user.setActive(req.active());
        if (req.roleNames() != null) user.setRoles(resolveRoles(req.roleNames()));
        if (req.password() != null && !req.password().isBlank()) {
            user.setPassword(passwordEncoder.encode(req.password()));
        }
        User saved = userRepository.save(user);
        auditService.log("UPDATE", "USER", saved.getId(), "Updated user " + saved.getUsername());
        return toResponse(saved);
    }

    @Transactional
    public void delete(Long id) {
        User user = find(id);
        user.setActive(false);
        userRepository.save(user);
        auditService.log("DEACTIVATE", "USER", id, "Deactivated user " + user.getUsername());
    }

    @Transactional
    public void changePassword(Long userId, String currentPassword, String newPassword) {
        User user = find(userId);
        if (!passwordEncoder.matches(currentPassword, user.getPassword())) {
            throw new BusinessException("Current password is incorrect");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        auditService.log("CHANGE_PASSWORD", "USER", userId, "Password changed");
    }

    private User find(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + id));
    }

    private Set<Role> resolveRoles(Set<String> roleNames) {
        if (roleNames == null || roleNames.isEmpty()) {
            return Set.of(roleRepository.findByName("STAFF")
                    .orElseThrow(() -> new BusinessException("STAFF role missing — run data initialization")));
        }
        return roleNames.stream()
                .map(name -> roleRepository.findByName(name)
                        .orElseThrow(() -> new BusinessException("Unknown role: " + name)))
                .collect(Collectors.toSet());
    }

    private UserResponse toResponse(User u) {
        return new UserResponse(u.getId(), u.getUsername(), u.getEmail(), u.getFirstName(),
                u.getLastName(), u.isActive(),
                u.getRoles().stream().map(Role::getName).collect(Collectors.toSet()));
    }
}
