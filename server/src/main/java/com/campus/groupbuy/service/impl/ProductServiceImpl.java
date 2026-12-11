package com.campus.groupbuy.service.impl;

import com.campus.groupbuy.common.BizException;
import com.campus.groupbuy.common.PageResult;
import com.campus.groupbuy.common.ResultCode;
import com.campus.groupbuy.dto.ProductForm;
import com.campus.groupbuy.dto.ProductQuery;
import com.campus.groupbuy.entity.Product;
import com.campus.groupbuy.mapper.GroupActivityMapper;
import com.campus.groupbuy.mapper.ProductMapper;
import com.campus.groupbuy.service.ActivityService;
import com.campus.groupbuy.service.ProductService;
import com.campus.groupbuy.vo.CategoryVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {

    private final ProductMapper productMapper;
    private final GroupActivityMapper activityMapper;
    private final ActivityService activityService;

    @Override
    public List<Product> listOnSale(String category, String keyword) {
        return productMapper.selectOnSale(category, keyword);
    }

    @Override
    public List<CategoryVO> categories() {
        return productMapper.selectCategories();
    }

    @Override
    public PageResult<Product> adminPage(ProductQuery query) {
        long total = productMapper.countByQuery(query);
        if (total == 0) {
            return PageResult.of(0, 0, List.of());
        }
        int offset = (query.getPageNum() - 1) * query.getPageSize();
        List<Product> list = productMapper.pageByQuery(query, offset, query.getPageSize());
        int pages = (int) ((total + query.getPageSize() - 1) / query.getPageSize());
        return PageResult.of(total, pages, list);
    }

    @Override
    public Product detail(Long id) {
        Product product = productMapper.selectById(id);
        if (product == null) {
            throw new BizException(ResultCode.NOT_FOUND, "商品不存在");
        }
        return product;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createByLeader(ProductForm form) {
        // 团长自己上架的商品：直接按在售处理，不用等管理员审核，创建完马上能开团
        Product product = toEntity(null, form);
        product.setStatus(1);
        productMapper.insert(product);
        return product.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(ProductForm form) {
        Product product = toEntity(null, form);
        productMapper.insert(product);
        return product.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, ProductForm form) {
        Product exists = productMapper.selectById(id);
        if (exists == null) {
            throw new BizException(ResultCode.NOT_FOUND, "商品不存在");
        }
        Product product = toEntity(id, form);
        productMapper.update(product);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long id, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BizException(ResultCode.PARAM_ERROR, "状态只能是 0（下架）或 1（上架）");
        }
        Product exists = productMapper.selectById(id);
        if (exists == null) {
            throw new BizException(ResultCode.NOT_FOUND, "商品不存在");
        }
        productMapper.updateStatus(id, status);
        if (status == 0) {
            // 下架即停止接单：待开始的团取消，进行中的团按成团与否分别收团 / 退款
            activityService.offShelfByProduct(id);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Product exists = productMapper.selectById(id);
        if (exists == null) {
            throw new BizException(ResultCode.NOT_FOUND, "商品不存在");
        }
        long used = activityMapper.countByProduct(id);
        if (used > 0) {
            throw new BizException(ResultCode.ILLEGAL_STATE,
                    "该商品已被 " + used + " 场团购使用，不能删除，可以改为下架");
        }
        productMapper.deleteById(id);
    }

    private Product toEntity(Long id, ProductForm form) {
        Product product = new Product();
        product.setId(id);
        product.setName(form.getName().trim());
        product.setCoverImg(form.getCoverImg());
        product.setOriginPrice(form.getOriginPrice());
        product.setCategory(form.getCategory().trim());
        product.setDescription(form.getDescription());
        product.setUnit(form.getUnit() == null || form.getUnit().isBlank() ? "份" : form.getUnit().trim());
        product.setStatus(form.getStatus() == null ? 1 : form.getStatus());
        return product;
    }
}
