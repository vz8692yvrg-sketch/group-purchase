package com.campus.groupbuy.controller;

import com.campus.groupbuy.common.Result;
import com.campus.groupbuy.security.CurrentUser;
import com.campus.groupbuy.service.SortingService;
import com.campus.groupbuy.vo.SortingVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;

@Tag(name = "06 分拣与提货")
@RestController
@RequestMapping("/api/leader/activities")
@RequiredArgsConstructor
public class SortingController {

    private final SortingService sortingService;

    @Operation(summary = "分拣单：本场要备多少货、谁还没来取")
    @PreAuthorize("hasRole('LEADER')")
    @GetMapping("/{id}/sorting")
    public Result<SortingVO> sorting(@PathVariable Long id) {
        return Result.ok(sortingService.detail(id, CurrentUser.id()));
    }

    @Operation(summary = "导出分拣单 Excel")
    @PreAuthorize("hasRole('LEADER')")
    @GetMapping("/{id}/sorting/export")
    public void export(@PathVariable Long id, HttpServletResponse response) throws IOException {
        sortingService.export(id, CurrentUser.id(), response);
    }
}
