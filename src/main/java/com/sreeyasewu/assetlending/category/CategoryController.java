package com.sreeyasewu.assetlending.category;

import com.sreeyasewu.assetlending.common.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api")
public class CategoryController {
    public record CategoryWrite(String name) {}
    private final CategoryService service;
    public CategoryController(CategoryService service) { this.service = service; }
    @GetMapping("/categories")
    public ApiResponse<List<CategoryService.CategoryView>> list(@RequestParam(required = false) String search) {
        return ApiResponse.success(service.list(search));
    }
    @PostMapping("/admin/categories") @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<CategoryService.CategoryView> create(@RequestBody CategoryWrite body) {
        return ApiResponse.success(service.create(body.name()));
    }
    @PutMapping("/admin/categories/{id}")
    public ApiResponse<CategoryService.CategoryView> update(@PathVariable long id, @RequestBody CategoryWrite body) {
        return ApiResponse.success(service.update(id, body.name()));
    }
    @DeleteMapping("/admin/categories/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) { service.delete(id); }
}
