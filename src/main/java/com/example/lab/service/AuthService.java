package com.example.lab.service;

import com.example.lab.dao.UserDAO;
import com.example.lab.model.User;

import java.sql.Connection;
import java.sql.SQLException;

/** 登录校验：用户名不存在与口令错误返回同一句提示，不泄露账号是否存在。 */
public class AuthService {

    private final UserDAO userDAO = new UserDAO();

    public User login(String username, String rawPassword) throws BusinessException, SQLException {
        if (username == null || username.trim().isEmpty() || rawPassword == null || rawPassword.isEmpty()) {
            throw new BusinessException("用户名和密码都不能为空");
        }
        try (Connection conn = com.example.lab.dao.DBUtil.getConnection()) {
            User user = userDAO.findByUsername(conn, username.trim());
            if (user == null || !PasswordDigest.matches(rawPassword, user.getPasswordHash())) {
                throw new BusinessException("用户名或密码错误");
            }
            // 口令正确后才提示停用，避免通过"账号已停用"枚举出系统里有哪些账号
            if (!user.isEnabled()) {
                throw new BusinessException("账号已停用，请联系管理员");
            }
            user.setPasswordHash(null);
            return user;
        }
    }
}
