package com.example.crs.service;

import com.example.crs.dto.RoleDTO;
import com.example.crs.entity.Role;
import com.example.crs.repository.RoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class RoleService {
    
    private final RoleRepository roleRepository;
    
    public RoleDTO createRole(RoleDTO roleDTO) {
        if (roleRepository.existsByRoleName(roleDTO.getRoleName())) {
            throw new IllegalArgumentException("Role with name '" + roleDTO.getRoleName() + "' already exists");
        }
        
        Role role = new Role();
        role.setRoleName(roleDTO.getRoleName());
        Role savedRole = roleRepository.save(role);
        return convertToDTO(savedRole);
    }
    
    @Transactional(readOnly = true)
    public List<RoleDTO> getAllRoles() {
        return roleRepository.findAll().stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }
    
    @Transactional(readOnly = true)
    public RoleDTO getRoleById(Long id) {
        Role role = roleRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Role not found with id: " + id));
        return convertToDTO(role);
    }
    
    public RoleDTO updateRole(Long id, RoleDTO roleDTO) {
        Role role = roleRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Role not found with id: " + id));
        
        if (!role.getRoleName().equals(roleDTO.getRoleName()) && 
            roleRepository.existsByRoleName(roleDTO.getRoleName())) {
            throw new IllegalArgumentException("Role with name '" + roleDTO.getRoleName() + "' already exists");
        }
        
        role.setRoleName(roleDTO.getRoleName());
        Role updatedRole = roleRepository.save(role);
        return convertToDTO(updatedRole);
    }
    
    public void deleteRole(Long id) {
        if (!roleRepository.existsById(id)) {
            throw new IllegalArgumentException("Role not found with id: " + id);
        }
        roleRepository.deleteById(id);
    }
    
    private RoleDTO convertToDTO(Role role) {
        return new RoleDTO(role.getRoleId(), role.getRoleName());
    }
}

