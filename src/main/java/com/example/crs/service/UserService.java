package com.example.crs.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.crs.dto.UserDTO;
import com.example.crs.entity.Category;
import com.example.crs.entity.Credential;
import com.example.crs.entity.Designation;
import com.example.crs.entity.Office;
import com.example.crs.entity.Role;
import com.example.crs.entity.User;
import com.example.crs.repository.CategoryRepository;
import com.example.crs.repository.CredentialRepository;
import com.example.crs.repository.DesignationRepository;
import com.example.crs.repository.OfficeRepository;
import com.example.crs.repository.RoleRepository;
import com.example.crs.repository.UserRepository;
import com.example.crs.util.PasswordGenerator;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class UserService {
    
    private final UserRepository userRepository;
    private final CredentialRepository credentialRepository;
    private final RoleRepository roleRepository;
    private final OfficeRepository officeRepository;
    private final DesignationRepository designationRepository;
    private final CategoryRepository categoryRepository;
    private final PasswordEncoder passwordEncoder;
    
    public UserDTO createUser(UserDTO userDTO) {
        // Validate employee_id uniqueness
        if (userRepository.existsByEmployeeId(userDTO.getEmployeeId())) {
            throw new IllegalArgumentException("Employee ID '" + userDTO.getEmployeeId() + "' already exists");
        }
        
        // Validate username uniqueness
        if (userRepository.existsByUsername(userDTO.getUsername())) {
            throw new IllegalArgumentException("Username '" + userDTO.getUsername() + "' already exists");
        }
        
        // Validate credential username uniqueness
        if (credentialRepository.existsByUsername(userDTO.getUsername())) {
            throw new IllegalArgumentException("Username '" + userDTO.getUsername() + "' already exists in credentials");
        }
        
        // Always use roleId 2 (USER) for new users, ignore provided roleId
        Role role = roleRepository.findById(2L)
                .orElseThrow(() -> new IllegalArgumentException("Role USER (id: 2) not found"));
        
        // Create user first (without credential_id)
        User user = new User();
        user.setEmployeeId(userDTO.getEmployeeId());
        user.setUsername(userDTO.getUsername());
        user.setActiveDate(java.time.LocalDate.now()); // Default to current date
        user.setDeactiveDate(null); // Default to null
        user.setActiveUser(true); // Default to true
        user.setUserCode(userDTO.getUserCode());
        user.setUserLabel(userDTO.getUserLabel());
        user.setUserType(userDTO.getUserType());
        user.setLicence(userDTO.getLicence());
        user.setSign(userDTO.getSign());
        user.setStamp(userDTO.getStamp());
        user.setArabicName(userDTO.getArabicName());
        user.setEmail(userDTO.getEmail());
        user.setMobile(userDTO.getMobile());
        user.setPermission(userDTO.getPermission());
        user.setCreatedAt(LocalDateTime.now());
        
        // Set office if provided
        if (userDTO.getOfficeId() != null) {
            Office office = officeRepository.findById(userDTO.getOfficeId())
                    .orElseThrow(() -> new IllegalArgumentException("Office not found with id: " + userDTO.getOfficeId()));
            user.setOffice(office);
        }
        
        // Set designation if provided
        if (userDTO.getDesignationId() != null) {
            Designation designation = designationRepository.findById(userDTO.getDesignationId())
                    .orElseThrow(() -> new IllegalArgumentException("Designation not found with id: " + userDTO.getDesignationId()));
            user.setDesignation(designation);
        }
        
        // Set category if provided
        if (userDTO.getCategoryId() != null) {
            Category category = categoryRepository.findById(userDTO.getCategoryId())
                    .orElseThrow(() -> new IllegalArgumentException("Category not found with id: " + userDTO.getCategoryId()));
            user.setCategory(category);
        }
        
        // Save user to get generated user_id
        User savedUser = userRepository.save(user);
        
        // Generate password using username, email, and mobile
        String generatedPassword = PasswordGenerator.generatePassword(userDTO.getUsername(), userDTO.getEmail(), userDTO.getMobile());
        
        // Create credential
        Credential credential = new Credential();
        credential.setUsername(userDTO.getUsername());
        // Hash password using BCrypt before storing
        credential.setPassword(passwordEncoder.encode(generatedPassword));
        credential.setRole(role);
        credential.setIsActive(true);
        
        Credential savedCredential = credentialRepository.save(credential);
        
        // Update user with credential_id
        savedUser.setCredential(savedCredential);
        userRepository.save(savedUser);
        
        return convertToDTO(savedUser, savedCredential);
    }
    
    @Transactional(readOnly = true)
    public List<UserDTO> getAllUsers() {
        return userRepository.findAll().stream()
                .map(user -> convertToDTO(user, user.getCredential()))
                .collect(Collectors.toList());
    }
    
    @Transactional(readOnly = true)
    public UserDTO getUserById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("User not found with id: " + id));
        return convertToDTO(user, user.getCredential());
    }
    
    public UserDTO deactivateUser(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("User not found with id: " + id));
        
        // Deactivate user
        user.setActiveUser(false);
        user.setDeactiveDate(java.time.LocalDate.now());
        
        // Deactivate credential if exists
        if (user.getCredential() != null) {
            Credential credential = user.getCredential();
            credential.setIsActive(false);
            credentialRepository.save(credential);
        }
        
        User savedUser = userRepository.save(user);
        return convertToDTO(savedUser, savedUser.getCredential());
    }
    
    public UserDTO activateUser(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("User not found with id: " + id));
        
        // Activate user
        user.setActiveUser(true);
        user.setActiveDate(java.time.LocalDate.now());
        user.setDeactiveDate(null);
        
        // Activate credential if exists
        if (user.getCredential() != null) {
            Credential credential = user.getCredential();
            credential.setIsActive(true);
            credentialRepository.save(credential);
        }
        
        User savedUser = userRepository.save(user);
        return convertToDTO(savedUser, savedUser.getCredential());
    }
    
    public UserDTO updateUser(Long id, UserDTO userDTO) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("User not found with id: " + id));
        
        // Update basic fields
        if (userDTO.getEmployeeId() != null && !userDTO.getEmployeeId().equals(user.getEmployeeId())) {
            if (userRepository.existsByEmployeeId(userDTO.getEmployeeId())) {
                throw new IllegalArgumentException("Employee ID '" + userDTO.getEmployeeId() + "' already exists");
            }
            user.setEmployeeId(userDTO.getEmployeeId());
        }
        
        if (userDTO.getUsername() != null && !userDTO.getUsername().equals(user.getUsername())) {
            if (userRepository.existsByUsername(userDTO.getUsername())) {
                throw new IllegalArgumentException("Username '" + userDTO.getUsername() + "' already exists");
            }
            user.setUsername(userDTO.getUsername());
        }
        
        if (userDTO.getUserCode() != null) {
            user.setUserCode(userDTO.getUserCode());
        }
        if (userDTO.getUserLabel() != null) {
            user.setUserLabel(userDTO.getUserLabel());
        }
        if (userDTO.getUserType() != null) {
            user.setUserType(userDTO.getUserType());
        }
        if (userDTO.getLicence() != null) {
            user.setLicence(userDTO.getLicence());
        }
        if (userDTO.getSign() != null) {
            user.setSign(userDTO.getSign());
        }
        if (userDTO.getStamp() != null) {
            user.setStamp(userDTO.getStamp());
        }
        if (userDTO.getArabicName() != null) {
            user.setArabicName(userDTO.getArabicName());
        }
        if (userDTO.getEmail() != null) {
            user.setEmail(userDTO.getEmail());
        }
        if (userDTO.getMobile() != null) {
            user.setMobile(userDTO.getMobile());
        }
        if (userDTO.getPermission() != null) {
            user.setPermission(userDTO.getPermission());
        }
        
        // Update office if provided
        if (userDTO.getOfficeId() != null) {
            Office office = officeRepository.findById(userDTO.getOfficeId())
                    .orElseThrow(() -> new IllegalArgumentException("Office not found with id: " + userDTO.getOfficeId()));
            user.setOffice(office);
        }
        
        // Update designation if provided
        if (userDTO.getDesignationId() != null) {
            Designation designation = designationRepository.findById(userDTO.getDesignationId())
                    .orElseThrow(() -> new IllegalArgumentException("Designation not found with id: " + userDTO.getDesignationId()));
            user.setDesignation(designation);
        }
        
        // Update category if provided
        if (userDTO.getCategoryId() != null) {
            Category category = categoryRepository.findById(userDTO.getCategoryId())
                    .orElseThrow(() -> new IllegalArgumentException("Category not found with id: " + userDTO.getCategoryId()));
            user.setCategory(category);
        }
        
        User savedUser = userRepository.save(user);
        return convertToDTO(savedUser, savedUser.getCredential());
    }
    
    private UserDTO convertToDTO(User user, Credential credential) {
        UserDTO dto = new UserDTO();
        dto.setUserId(user.getUserId());
        dto.setEmployeeId(user.getEmployeeId());
        dto.setUsername(user.getUsername());
        dto.setActiveDate(user.getActiveDate());
        dto.setDeactiveDate(user.getDeactiveDate());
        dto.setActiveUser(user.getActiveUser());
        dto.setUserCode(user.getUserCode());
        dto.setUserLabel(user.getUserLabel());
        dto.setUserType(user.getUserType());
        dto.setLicence(user.getLicence());
        dto.setSign(user.getSign());
        dto.setStamp(user.getStamp());
        dto.setArabicName(user.getArabicName());
        dto.setEmail(user.getEmail());
        dto.setMobile(user.getMobile());
        dto.setPermission(user.getPermission());
        
        if (user.getOffice() != null) {
            dto.setOfficeId(user.getOffice().getOfficeId());
            dto.setOfficeName(user.getOffice().getOfficeName());
            dto.setOfficeCode(user.getOffice().getOfficeCode());
        }
        if (user.getDesignation() != null) {
            dto.setDesignationId(user.getDesignation().getDesignationId());
            dto.setDesignationName(user.getDesignation().getDesignationName());
        }
        if (user.getCategory() != null) {
            dto.setCategoryId(user.getCategory().getCategoryId());
            dto.setCategoryName(user.getCategory().getCategoryName());
        }
        if (credential != null && credential.getRole() != null) {
            dto.setRoleId(credential.getRole().getRoleId());
            dto.setRoleName(credential.getRole().getRoleName());
        }
        
        return dto;
    }
}

