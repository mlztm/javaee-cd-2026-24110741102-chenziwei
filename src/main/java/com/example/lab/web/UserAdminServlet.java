package com.example.lab.web;

import com.example.lab.model.User;
import com.example.lab.service.BusinessException;
import com.example.lab.service.UserService;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** 用户管理写操作统一入口：action = create | disable | enable | resetpwd。 */
public class UserAdminServlet extends BaseServlet {

    private final UserService userService = new UserService();

    @Override
    protected void handle(HttpServletRequest req, HttpServletResponse resp, User user) throws Exception {
        String action = param(req, "action");
        if ("create".equals(action)) {
            long id = userService.createUser(user, param(req, "username"), param(req, "displayName"),
                    param(req, "role"), param(req, "studentNo"), param(req, "password"));
            flash(req, "账号已创建，编号 #" + id + "，初始口令仅本次设置时可见");
        } else if ("disable".equals(action) || "enable".equals(action)) {
            long id = longParam(req, "id");
            boolean enable = "enable".equals(action);
            userService.changeEnabled(user, id, enable);
            flash(req, "账号 #" + id + " 已" + (enable ? "启用" : "停用"));
        } else if ("resetpwd".equals(action)) {
            long id = longParam(req, "id");
            userService.resetPassword(user, id, param(req, "password"));
            flash(req, "账号 #" + id + " 的口令已重置");
        } else {
            throw new BusinessException("未知的用户管理操作：" + action);
        }
        resp.sendRedirect(req.getContextPath() + "/user/manage");
    }

    private long longParam(HttpServletRequest req, String name) throws BusinessException {
        try {
            return Long.parseLong(param(req, name));
        } catch (NumberFormatException e) {
            throw new BusinessException("参数 " + name + " 不合法");
        }
    }
}
