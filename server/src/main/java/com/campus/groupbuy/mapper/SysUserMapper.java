package com.campus.groupbuy.mapper;

import com.campus.groupbuy.entity.SysUser;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

public interface SysUserMapper {

    @Select("SELECT * FROM sys_user WHERE username = #{username} LIMIT 1")
    SysUser selectByUsername(String username);

    @Select("SELECT * FROM sys_user WHERE phone = #{phone} LIMIT 1")
    SysUser selectByPhone(String phone);

    @Select("SELECT * FROM sys_user WHERE id = #{id}")
    SysUser selectById(Long id);

    @Insert("INSERT INTO sys_user(username, password, phone, real_name, status) "
            + "VALUES(#{username}, #{password}, #{phone}, #{realName}, 1)")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(SysUser user);

    /** 个人资料更新：用户名、昵称、手机号、头像 */
    @Update("UPDATE sys_user SET username = #{username}, real_name = #{realName}, "
            + "phone = #{phone}, avatar = #{avatar} WHERE id = #{id}")
    int updateProfile(SysUser user);

    @Update("UPDATE sys_user SET password = #{password} WHERE id = #{id}")
    int updatePassword(@Param("id") Long id, @Param("password") String password);

    @Select("SELECT r.role_code FROM sys_role r "
            + "JOIN sys_user_role ur ON ur.role_id = r.id WHERE ur.user_id = #{userId}")
    List<String> selectRoleCodes(@Param("userId") Long userId);

    @Select("SELECT id FROM sys_role WHERE role_code = #{roleCode}")
    Long selectRoleId(String roleCode);

    @Insert("INSERT INTO sys_user_role(user_id, role_id) VALUES(#{userId}, #{roleId})")
    int insertUserRole(@Param("userId") Long userId, @Param("roleId") Long roleId);

    /** 后台用户分页：按用户名 / 姓名 / 手机号模糊搜索（PageHelper 负责分页） */
    @Select("<script>SELECT * FROM sys_user "
            + "<where><if test='keyword != null and keyword != \"\"'>"
            + "(username LIKE CONCAT('%', #{keyword}, '%') "
            + "OR real_name LIKE CONCAT('%', #{keyword}, '%') "
            + "OR phone LIKE CONCAT('%', #{keyword}, '%'))"
            + "</if></where> ORDER BY id</script>")
    List<SysUser> pageUsers(@Param("keyword") String keyword);

    @Update("UPDATE sys_user SET status = #{status} WHERE id = #{id}")
    int updateStatus(@Param("id") Long id, @Param("status") Integer status);
}
