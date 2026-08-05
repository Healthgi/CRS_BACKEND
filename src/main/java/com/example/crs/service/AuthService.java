package com.example.crs.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.crs.dto.LoginRequest;
import com.example.crs.dto.LoginResponse;
import com.example.crs.entity.Credential;
import com.example.crs.entity.User;
import com.example.crs.repository.CredentialRepository;
import com.example.crs.repository.UserRepository;
import com.example.crs.util.JwtUtil;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class AuthService {
    
    private final CredentialRepository credentialRepository;
    private final UserRepository userRepository;
    private final JwtUtil jwtUtil;
    private final PasswordEncoder passwordEncoder;
    
    public LoginResponse login(LoginRequest loginRequest) {
        // Find credential by username
        Credential credential = credentialRepository.findByUsername(loginRequest.getUsername())
                .orElseThrow(() -> new IllegalArgumentException("Invalid username or password"));
        
        // Check if credential is active
        if (!Boolean.TRUE.equals(credential.getIsActive())) {
            throw new IllegalArgumentException("Account is inactive");
        }
        
        // Verify password using BCrypt
        if (!passwordEncoder.matches(loginRequest.getPassword(), credential.getPassword())) {
            throw new IllegalArgumentException("Invalid username or password");
        }
        
        // Load role if not already loaded
        String roleName = credential.getRole() != null ? credential.getRole().getRoleName() : "USER";
        Long roleId = credential.getRole() != null ? credential.getRole().getRoleId() : null;
        
        // Find user by credential_id to get user_id
        Long userId = null;
        User user = userRepository.findByCredentialId(credential.getCredentialId())
                .orElse(null);
        if (user != null) {
            userId = user.getUserId();
        }
        
        // Generate JWT token
        String token = jwtUtil.generateToken(loginRequest.getUsername(), roleName, roleId);
        
        // Return login response
        LoginResponse response = new LoginResponse();
        response.setToken(token);
        response.setUsername(loginRequest.getUsername());
        response.setRoleName(roleName);
        response.setRoleId(roleId);
        response.setUserId(userId);
        
        return response;
    }
}

