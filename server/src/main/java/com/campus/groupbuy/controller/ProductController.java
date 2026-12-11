package com.campus.groupbuy.controller;

import com.campus.groupbuy.common.PageResult;
import com.campus.groupbuy.common.Result;
import com.campus.groupbuy.dto.ProductForm;
import com.campus.groupbuy.dto.ProductQuery;
import com.campus.groupbuy.entity.Product;
import com.campus.groupbuy.service.ProductService;
import com.campus.groupbuy.vo.CategoryVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "01 商品")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    @Operation(summary = "在售商品列表（团长开团选择、首页分类筛选用）")
    @GetMapping("/products")
    public Result<List<Product>> list(@RequestParam(required = false) String category,
                                      @RequestParam(required = false) String keyword) {
        return Result.ok(productService.listOnSale(category, keyword));
    }

    @Operation(summary = "商品分类及在售数量")
    @GetMapping("/products/categories")
    public Result<List<CategoryVO>> categories() {
        return Result.ok(productService.categories());
    }

    @Operation(summary = "商品详情（团长点商品图查看用）")
    @GetMapping("/products/{id}")
    public Result<Product> detail(@PathVariable Long id) {
        return Result.ok(productService.detail(id));
    }

    @Operation(summary = "团长开团时自己上架商品")
    @PreAuthorize("hasRole('LEADER')")
    @PostMapping("/leader/products")
    public Result<Long> leaderCreate(@Valid @RequestBody ProductForm form) {
        return Result.ok(productService.createByLeader(form));
    }

    @Operation(summary = "后台商品分页（含下架商品）")
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/admin/products")
    public Result<PageResult<Product>> adminPage(ProductQuery query) {
        return Result.ok(productService.adminPage(query));
    }

    @Operation(summary = "新增商品")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/admin/products")
    public Result<Long> create(@Valid @RequestBody ProductForm form) {
        return Result.ok(productService.create(form));
    }

    @Operation(summary = "编辑商品")
    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/admin/products/{id}")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody ProductForm form) {
        productService.update(id, form);
        return Result.ok();
    }

    @Operation(summary = "上架 / 下架")
    @PreAuthorize("hasRole('ADMIN')")
    @PatchMapping("/admin/products/{id}/status")
    public Result<Void> changeStatus(@PathVariable Long id, @RequestParam Integer status) {
        productService.changeStatus(id, status);
        return Result.ok();
    }

    @Operation(summary = "删除商品（已被团购使用的只能下架）")
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/admin/products/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        productService.delete(id);
        return Result.ok();
    }
}
