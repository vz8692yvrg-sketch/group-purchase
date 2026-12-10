package com.campus.groupbuy.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 后台新增 / 编辑公告的入参
 */
@Data
public class NoticeForm {

    @NotBlank(message = "标题不能为空")
    @Size(max = 100, message = "标题最多 100 个字")
    private String title;

    @NotBlank(message = "正文不能为空")
    @Size(max = 1000, message = "正文最多 1000 个字")
    private String content;

    /** 1 置顶 0 普通 */
    private Integer topFlag;

    /** 1 发布 0 下线 */
    private Integer status;
}
