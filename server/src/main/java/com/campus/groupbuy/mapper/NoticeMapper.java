package com.campus.groupbuy.mapper;

import com.campus.groupbuy.dto.NoticeQuery;
import com.campus.groupbuy.entity.Notice;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

public interface NoticeMapper {

    /** 首页展示：已发布，置顶优先，新的在前 */
    @Select("SELECT * FROM notice WHERE status = 1 ORDER BY top_flag DESC, id DESC LIMIT #{limit}")
    List<Notice> selectPublished(@Param("limit") int limit);

    @Select("SELECT * FROM notice WHERE id = #{id}")
    Notice selectById(@Param("id") Long id);

    @Select("<script>"
            + "SELECT COUNT(*) FROM notice WHERE 1 = 1 "
            + "<if test='q.status != null'>AND status = #{q.status} </if>"
            + "<if test='q.keyword != null and q.keyword != \"\"'>"
            + "AND (title LIKE CONCAT('%', #{q.keyword}, '%') OR content LIKE CONCAT('%', #{q.keyword}, '%')) </if>"
            + "</script>")
    long countByQuery(@Param("q") NoticeQuery query);

    @Select("<script>"
            + "SELECT * FROM notice WHERE 1 = 1 "
            + "<if test='q.status != null'>AND status = #{q.status} </if>"
            + "<if test='q.keyword != null and q.keyword != \"\"'>"
            + "AND (title LIKE CONCAT('%', #{q.keyword}, '%') OR content LIKE CONCAT('%', #{q.keyword}, '%')) </if>"
            + "ORDER BY top_flag DESC, id DESC LIMIT #{offset}, #{size}"
            + "</script>")
    List<Notice> pageByQuery(@Param("q") NoticeQuery query,
                             @Param("offset") int offset,
                             @Param("size") int size);

    @Insert("INSERT INTO notice(title, content, top_flag, status) "
            + "VALUES (#{title}, #{content}, #{topFlag}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Notice notice);

    @Update("UPDATE notice SET title = #{title}, content = #{content}, top_flag = #{topFlag}, "
            + "status = #{status} WHERE id = #{id}")
    int update(Notice notice);

    @Delete("DELETE FROM notice WHERE id = #{id}")
    int deleteById(@Param("id") Long id);
}
