package com.campus.groupbuy.service.impl;

import com.campus.groupbuy.common.BizException;
import com.campus.groupbuy.common.PageResult;
import com.campus.groupbuy.common.ResultCode;
import com.campus.groupbuy.dto.NoticeForm;
import com.campus.groupbuy.dto.NoticeQuery;
import com.campus.groupbuy.entity.Notice;
import com.campus.groupbuy.mapper.NoticeMapper;
import com.campus.groupbuy.service.NoticeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class NoticeServiceImpl implements NoticeService {

    private final NoticeMapper noticeMapper;

    @Override
    public List<Notice> latest(int limit) {
        int size = Math.max(1, Math.min(limit, 20));
        return noticeMapper.selectPublished(size);
    }

    @Override
    public PageResult<Notice> adminPage(NoticeQuery query) {
        long total = noticeMapper.countByQuery(query);
        if (total == 0) {
            return PageResult.of(0, 0, List.of());
        }
        int offset = (query.getPageNum() - 1) * query.getPageSize();
        List<Notice> list = noticeMapper.pageByQuery(query, offset, query.getPageSize());
        int pages = (int) ((total + query.getPageSize() - 1) / query.getPageSize());
        return PageResult.of(total, pages, list);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(NoticeForm form) {
        Notice notice = toEntity(null, form);
        noticeMapper.insert(notice);
        return notice.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, NoticeForm form) {
        if (noticeMapper.selectById(id) == null) {
            throw new BizException(ResultCode.NOT_FOUND, "公告不存在");
        }
        noticeMapper.update(toEntity(id, form));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (noticeMapper.selectById(id) == null) {
            throw new BizException(ResultCode.NOT_FOUND, "公告不存在");
        }
        noticeMapper.deleteById(id);
    }

    private Notice toEntity(Long id, NoticeForm form) {
        Notice notice = new Notice();
        notice.setId(id);
        notice.setTitle(form.getTitle().trim());
        notice.setContent(form.getContent().trim());
        notice.setTopFlag(form.getTopFlag() == null ? 0 : (form.getTopFlag() == 1 ? 1 : 0));
        notice.setStatus(form.getStatus() == null ? 1 : (form.getStatus() == 0 ? 0 : 1));
        return notice;
    }
}
