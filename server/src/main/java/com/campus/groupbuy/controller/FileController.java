package com.campus.groupbuy.controller;

import com.campus.groupbuy.common.BizException;
import com.campus.groupbuy.common.Result;
import com.campus.groupbuy.common.ResultCode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 图片上传：头像、商品封面、活动封面共用
 * 只做基本校验（类型 / 大小 / 扩展名），文件名重命名为 UUID，避免覆盖与路径穿越
 */
@Slf4j
@Tag(name = "08 文件上传")
@RestController
@RequestMapping("/api/files")
public class FileController {

    private static final long MAX_SIZE = 5L * 1024 * 1024;
    private static final Set<String> ALLOWED_TYPES = Set.of(
            "image/jpeg", "image/png", "image/webp", "image/gif");
    private static final Map<String, String> TYPE_EXT = Map.of(
            "image/jpeg", ".jpg",
            "image/png", ".png",
            "image/webp", ".webp",
            "image/gif", ".gif");

    @Value("${app.upload.dir:./uploads}")
    private String uploadDir;

    @Operation(summary = "上传图片，返回可直接访问的相对地址")
    @PostMapping("/upload")
    public Result<String> upload(@RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ResultCode.PARAM_ERROR, "请选择要上传的图片");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new BizException(ResultCode.PARAM_ERROR, "图片不能超过 5MB");
        }
        String contentType = file.getContentType() == null
                ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        String ext = TYPE_EXT.get(contentType);
        if (ext == null) {
            // 有些浏览器上传 webp/移动端图片时 contentType 不准，回落到扩展名判断
            String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
            String lower = name.toLowerCase(Locale.ROOT);
            if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
                ext = ".jpg";
            } else if (lower.endsWith(".png")) {
                ext = ".png";
            } else if (lower.endsWith(".webp")) {
                ext = ".webp";
            } else if (lower.endsWith(".gif")) {
                ext = ".gif";
            } else {
                throw new BizException(ResultCode.PARAM_ERROR, "只支持 jpg / png / webp / gif 格式");
            }
        }
        try {
            Path dir = Paths.get(uploadDir).toAbsolutePath().normalize();
            Files.createDirectories(dir);
            String filename = UUID.randomUUID().toString().replace("-", "") + ext;
            file.transferTo(dir.resolve(filename).toFile());
            String url = "/uploads/" + filename;
            log.info("图片上传成功 file={} size={} url={}", filename, file.getSize(), url);
            return Result.ok(url);
        } catch (IOException e) {
            log.error("图片上传失败", e);
            throw new BizException(ResultCode.SYSTEM_ERROR, "图片保存失败，请稍后重试");
        }
    }

    /** 判断文件是否在允许的类型内（供单元测试直接复用） */
    static boolean isAllowedType(String contentType) {
        return contentType != null && ALLOWED_TYPES.contains(contentType.toLowerCase(Locale.ROOT));
    }
}
