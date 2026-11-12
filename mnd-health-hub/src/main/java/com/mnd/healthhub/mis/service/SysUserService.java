package com.mnd.healthhub.mis.service;

import com.mnd.healthhub.common.PageResult;
import com.mnd.healthhub.mis.controller.form.SysUserForm;
import com.mnd.healthhub.mis.controller.form.UpdateUserForm;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.util.Map;

public interface SysUserService {

    // user login
    Integer login(String username, String password);

    // update password for user
    void updatePassword(Integer userId, @NotNull(message = "旧密码不能为空") @Pattern(regexp = "^[a-zA-Z0-9]{6,20}$",message = "旧密码只能包含字母、数字") String oldPassword, @NotNull(message = "新密码不能为空") @Pattern(regexp = "^[a-zA-Z0-9]{6,20}$",message = "新密码只能包含字母、数字") String newPassword);

    // query page of user
    PageResult<Map<String, Object>> queryPage(Map<String, Object> params);

    // save user
    void save(SysUserForm form);

    // get user by id
    Map<String, Object> getUserById(@NotNull(message = "用户ID不能为空") @Min(value = 1,message = "用户ID必须大于等于1") Integer userId);

    // update user
    void update(@Valid UpdateUserForm form);

    // remove user by ids
    int removeByIds(@NotEmpty(message = "用户ID列表不能为空") Integer[] ids);

    // dismiss user by id
    void dismiss(@NotNull(message = "用户ID不能为空") @Min(value = 1,message = "用户ID必须大于等于1") Integer userId);

    Map<String, Object> getDoctorProfile(int userId);
}
