package com.example.lab.web;

import com.example.lab.model.User;
import com.example.lab.model.UserRole;
import com.example.lab.service.BusinessException;
import com.example.lab.service.UserService;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.Collections;

/** 用户管理页（仅管理员）：账号清单 + 新增表单 + 停用/启用/重置口令入口。 */
public class UserManageServlet extends BaseServlet {

    private final UserService userService = new UserService();

    @Override
    protected void handle(HttpServletRequest req, HttpServletResponse resp, User user) throws Exception {
        if (user.getRole() != UserRole.ADMIN) {
            throw new BusinessException("只有管理员可以管理用户");
        }
        req.setAttribute("users", userService.listUsers());
        req.setAttribute("roles", Collections.unmodifiableList(java.util.Arrays.asList(UserRole.values())));
        req.setAttribute("flash", flash(req));
        render(req, resp, "/WEB-INF/views/user-manage.jsp");
    }
}
