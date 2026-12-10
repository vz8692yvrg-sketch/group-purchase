package com.campus.groupbuy.controller;

import com.campus.groupbuy.common.PageResult;
import com.campus.groupbuy.common.Result;
import com.campus.groupbuy.dto.NoticeForm;
import com.campus.groupbuy.dto.NoticeQuery;
import com.campus.groupbuy.entity.Notice;
import com.campus.groupbuy.service.NoticeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "02 公告")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class NoticeController {

    private final NoticeService noticeService;

    @Operation(summary = "首页公告（置顶优先，默认 5 条）")
    @GetMapping("/notices")
    public Result<List<Notice>> latest(@RequestParam(defaultValue = "5") int limit) {
        return Result.ok(noticeService.latest(limit));
    }

    @Operation(summary = "后台公告分页")
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/admin/notices")
    public Result<PageResult<Notice>> adminPage(NoticeQuery query) {
        return Result.ok(noticeService.adminPage(query));
    }

    @Operation(summary = "发布公告")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/admin/notices")
    public Result<Long> create(@Valid @RequestBody NoticeForm form) {
        return Result.ok(noticeService.create(form));
    }

    @Operation(summary = "编辑公告")
    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/admin/notices/{id}")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody NoticeForm form) {
        noticeService.update(id, form);
        return Result.ok();
    }

    @Operation(summary = "删除公告")
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/admin/notices/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        noticeService.delete(id);
        return Result.ok();
    }
}
