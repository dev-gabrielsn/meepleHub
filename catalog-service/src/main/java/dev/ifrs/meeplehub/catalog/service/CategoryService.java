package dev.ifrs.meeplehub.catalog.service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

import dev.ifrs.meeplehub.catalog.dto.CategoryResponse;
import dev.ifrs.meeplehub.catalog.entity.Category;

@ApplicationScoped
public class CategoryService {

    @Transactional
    public List<Category> resolve(List<String> names) {
        if (names == null || names.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<String> uniqueNames = new LinkedHashSet<>();
        for (String name : names) {
            uniqueNames.add(name.trim());
        }
        List<Category> resolved = new ArrayList<>();
        for (String name : uniqueNames) {
            Category category = Category.find("name", name).firstResult();
            if (category == null) {
                category = new Category();
                category.name = name;
                category.persist();
            }
            resolved.add(category);
        }
        return resolved;
    }

    @Transactional
    public List<CategoryResponse> list() {
        return Category.<Category>list("order by name").stream()
                .map(CategoryService::toResponse)
                .toList();
    }

    static CategoryResponse toResponse(Category category) {
        CategoryResponse response = new CategoryResponse();
        response.id = category.id;
        response.name = category.name;
        return response;
    }
}
