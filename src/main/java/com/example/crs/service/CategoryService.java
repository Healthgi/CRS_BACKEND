package com.example.crs.service;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.crs.dto.CategoryDTO;
import com.example.crs.entity.Category;
import com.example.crs.repository.CategoryRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class CategoryService {
    
    private final CategoryRepository categoryRepository;
    
    public CategoryDTO createCategory(CategoryDTO categoryDTO) {
        if (categoryDTO.getCategoryName() != null && 
            categoryRepository.existsByCategoryName(categoryDTO.getCategoryName())) {
            throw new IllegalArgumentException("Category with name '" + categoryDTO.getCategoryName() + "' already exists");
        }
        
        Category category = new Category();
        category.setCategoryName(categoryDTO.getCategoryName());
        Category savedCategory = categoryRepository.save(category);
        return convertToDTO(savedCategory);
    }
    
    @Transactional(readOnly = true)
    public List<CategoryDTO> getAllCategories() {
        return categoryRepository.findAll().stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }
    
    @Transactional(readOnly = true)
    public CategoryDTO getCategoryById(Long id) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Category not found with id: " + id));
        return convertToDTO(category);
    }
    
    public CategoryDTO updateCategory(Long id, CategoryDTO categoryDTO) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Category not found with id: " + id));
        
        if (categoryDTO.getCategoryName() != null && 
            !category.getCategoryName().equals(categoryDTO.getCategoryName()) && 
            categoryRepository.existsByCategoryName(categoryDTO.getCategoryName())) {
            throw new IllegalArgumentException("Category with name '" + categoryDTO.getCategoryName() + "' already exists");
        }
        
        category.setCategoryName(categoryDTO.getCategoryName());
        Category updatedCategory = categoryRepository.save(category);
        return convertToDTO(updatedCategory);
    }
    
    private CategoryDTO convertToDTO(Category category) {
        return new CategoryDTO(category.getCategoryId(), category.getCategoryName());
    }
}

