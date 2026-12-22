package com.sreeyasewu.assetlending.category;

import com.sreeyasewu.assetlending.asset.AssetRepository;
import com.sreeyasewu.assetlending.common.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class CategoryService {
    public record CategoryView(Long id, String name, long activeAssetCount) {}
    private final CategoryRepository categories;
    private final AssetRepository assets;
    private final BusinessTime time;
    public CategoryService(CategoryRepository categories, AssetRepository assets, BusinessTime time) {
        this.categories = categories;
        this.assets = assets;
        this.time = time;
    }
    public List<CategoryView> list(String search) {
        String literal = search == null ? "" : search.strip().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return categories.listWithCounts(literal).stream()
            .map(c -> new CategoryView(c.getId(), c.getName(), c.getActiveAssetCount())).toList();
    }
    @Transactional
    public CategoryView create(String name) {
        return view(categories.saveAndFlush(new Category(TextRules.required(name, TextRules.CATEGORY_NAME))));
    }
    @Transactional
    public CategoryView update(long id, String name) {
        var category = require(id);
        category.rename(TextRules.required(name, TextRules.CATEGORY_NAME));
        categories.flush();
        return view(category);
    }
    @Transactional
    public void delete(long id) {
        var category = require(id);
        if (assets.countByCategoryIdAndDeletedAtIsNull(id) != 0) throw inUse();
        if (assets.countByCategoryId(id) != 0) {
            category.softDelete(time.now());
            categories.flush();
            return;
        }
        try {
            categories.delete(category);
            categories.flush(); // Surface a raced FK failure within this operation's boundary.
        } catch (DataIntegrityViolationException e) {
            throw inUse();
        }
    }
    private Category require(long id) {
        return categories.lockActiveById(QueryConventions.positiveId(id)).orElseThrow(() -> DomainException.notFound("Category"));
    }
    private CategoryView view(Category category) {
        return new CategoryView(category.getId(), category.getName(), assets.countByCategoryIdAndDeletedAtIsNull(category.getId()));
    }
    private DomainException inUse() {
        return DomainException.conflict("CATEGORY_IN_USE", "The category is referenced by active assets.");
    }
}
