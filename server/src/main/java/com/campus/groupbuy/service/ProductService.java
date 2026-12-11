package com.campus.groupbuy.service;

import com.campus.groupbuy.common.PageResult;
import com.campus.groupbuy.dto.ProductForm;
import com.campus.groupbuy.dto.ProductQuery;
import com.campus.groupbuy.entity.Product;
import com.campus.groupbuy.vo.CategoryVO;

import java.util.List;

public interface ProductService {

    /** 居民 / 团长可见的在售商品 */
    List<Product> listOnSale(String category, String keyword);

    /** 分类及在售数量 */
    List<CategoryVO> categories();

    /** 商品详情（团长查看商品信息用） */
    Product detail(Long id);

    /** 团长开团时自建商品：直接上架，立即可用来开团 */
    Long createByLeader(ProductForm form);

    /** 后台分页（含下架） */
    PageResult<Product> adminPage(ProductQuery query);

    Long create(ProductForm form);

    void update(Long id, ProductForm form);

    void changeStatus(Long id, Integer status);

    /** 删除前先看是否被活动引用，被引用就不允许删 */
    void delete(Long id);
}
