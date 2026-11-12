package com.mnd.healthhub.mis.service.Impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.bean.copier.CopyOptions;
import com.mnd.healthhub.common.JsonUtil;
import com.mnd.healthhub.common.PageResult;
import com.mnd.healthhub.common.PasswordEncryptor;
import com.mnd.healthhub.db.entity.SysUserEntity;
import com.mnd.healthhub.db.mapper.SysUserMapper;
import com.mnd.healthhub.exception.HisException;

import com.mnd.healthhub.mis.controller.form.SysUserForm;
import com.mnd.healthhub.mis.controller.form.UpdateUserForm;
import com.mnd.healthhub.mis.service.SysUserService;
import jakarta.validation.constraints.NotEmpty;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
@RequiredArgsConstructor
public class SysUserServiceImpl implements SysUserService {
    
    private final SysUserMapper sysUserMapper;

    @Override
    public Integer login(String username, String password) {
        // 加密密码
        String encryptedPassword = PasswordEncryptor.encryptWithUsernameSalt(username, password);
        // 验证用户名和密码
        Integer userId = sysUserMapper.findUserIdByCredentials(username, encryptedPassword);
        // 登录失败时抛业务异常
        if (userId == null) {
            throw new HisException("用户名或密码错误", 401);
        }
        // 登录成功时记录日志
        log.info("登录成功：userId={}", userId);
        // 返回userId
        return userId;
    }

    @Transactional
    @Override
    public void updatePassword(Integer userId, String oldPassword, String newPassword) {
        // get username by userId
        String username = sysUserMapper.findUsernameByUserId(userId);
        if (username == null) {
            throw new HisException("用户不存在", 404);
        }

        // encrypt ole password and new password
        String encryptedOldPassword = PasswordEncryptor.encryptWithUsernameSalt(username, oldPassword);
        String encryptedNewPassword = PasswordEncryptor.encryptWithUsernameSalt(username, newPassword);

        // update password by userId and old password
        int rows = sysUserMapper.updatePasswordByUserId(userId,encryptedOldPassword, encryptedNewPassword);

        if (rows != 1) {
            throw new HisException("密码更新失败", 400);
        }

        log.info("密码更新成功：userId={}", userId);
    }

    @Override
    public PageResult<Map<String, Object>> queryPage(Map<String, Object> params) {
        long count = sysUserMapper.selectPageCount(params);
        List<Map<String, Object>> records = new ArrayList<>();
        if (count > 0) {
            records = sysUserMapper.selectPageList(params);
        }
        return PageResult.of(count,records);
    }

    @Transactional
    @Override
    public void save(SysUserForm form) {
        SysUserEntity user = BeanUtil.toBean(form, SysUserEntity.class,
                CopyOptions.create().setIgnoreProperties("roleIds"));
        user.setRoleIds(JsonUtil.toJsonStr(form.getRoleIds()));
        Integer userId = sysUserMapper.findUserIdByUsername(user.getUsername());
        if (userId != null) {
            throw new HisException("用户名已存在", 400);
        }
        String password = PasswordEncryptor.encryptWithUsernameSalt(user.getUsername(), user.getPassword());
        user.setPassword(password);
        int rows = sysUserMapper.save(user);
        if (rows != 1) {
            throw new HisException("新增用户失败", 400);
        }
        log.info("新增用户成功：{}", user);
    }

    @Override
    public Map<String, Object> getUserById(Integer userId) {
        Map<String, Object> user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new HisException("用户不存在", 404);
        }
        Object roleIds = user.get("roleIds");
        if (roleIds != null) {
            user.put("roleIds", JsonUtil.toArray(roleIds.toString(), Integer.class));
        }
        return user;
    }

    @Override
    @Transactional
    public void update(UpdateUserForm form) {
        SysUserEntity user = BeanUtil.toBean(form, SysUserEntity.class,
                CopyOptions.create().setIgnoreProperties("roleIds"));
        user.setRoleIds(JsonUtil.toJsonStr(form.getRoleIds()));
        int rows = sysUserMapper.updateById(user);
        if (rows != 1) {
            throw new HisException("修改用户信息失败", 400);
        }
        log.info("修改用户信息成功：{}", user);
    }

    @Override
    @Transactional
    public int removeByIds(@NotEmpty(message = "用户ID列表不能为空") Integer[] ids) {
        return sysUserMapper.deleteByIds(ids);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void dismiss(Integer userId) {
        int rows = sysUserMapper.updateStatus(userId);
        if (rows != 1) {
            throw new HisException("用户离职失败", 400);
        }
        log.info("用户离职成功：userId={}", userId);
    }

    @Override
    public Map<String, Object> getDoctorProfile(int userId) {
        Map<String, Object> result = sysUserMapper.getDoctorProfile(userId);
        if (result == null) {
            throw new HisException("用户不存在", 404);
        }
        return result;
    }
}
