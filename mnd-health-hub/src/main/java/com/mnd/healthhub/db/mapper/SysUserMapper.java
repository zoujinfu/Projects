package com.mnd.healthhub.db.mapper;

import com.mnd.healthhub.db.entity.SysUserEntity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
* @author sky
* @description 针对表【sys_user(系统用户表)】的数据库操作Mapper
* @createDate 2026-09-10 17:06:14
* @Entity com.mnd.healthhub.db.entity.SysUserEntity
*/
public interface SysUserMapper {

    // Query user permissions based on user ID
    Set<String> selectPermissionsByUserId(int userId);

    // Query user ID based on username and encrypted password
    Integer findUserIdByCredentials(String username, String encryptedPassword);

    // Query username based on user ID
    String findUsernameByUserId(Integer userId);

    // Update password by on user ID and old password
    int updatePasswordByUserId(Integer userId, String encryptedOldPassword, String encryptedNewPassword);

    // Query user information based on paging information
    List<Map<String, Object>> selectPageList(Map<String, Object> params);

    // Query total number based on paging information
    Long selectPageCount(Map<String, Object> params);

    // save user information
    int save(SysUserEntity user);

    // Query user ID based on username
    Integer findUserIdByUsername(@Pattern(regexp = "^[a-zA-Z0-9]{5,20}$",message = "用户名只能包含字母、数字") @NotBlank(message = "用户名不能为空") String username);

    // Query user information based on user ID
    Map<String, Object> selectById(Integer userId);

    // Update user information based on user ID
    int updateById(SysUserEntity user);

    // Delete user information based on user ID list
    int deleteByIds(@NotEmpty(message = "用户ID列表不能为空") Integer[] ids);

    // Update user status based on user ID
    int updateStatus(Integer userId);

    Map<String, Object> getDoctorProfile(int userId);
}






