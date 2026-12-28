package com.example.lab.web;

import com.example.lab.model.User;
import com.example.lab.service.AuthService;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.sql.SQLException;

/** 登录/注销。登录成功后换一个新会话，防止会话固定攻击。 */
public class LoginServlet extends HttpServlet {

    private final AuthService authService = new AuthService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        HttpSession session = req.getSession(false);
        if (session != null && session.getAttribute(BaseServlet.SESSION_USER) != null) {
            resp.sendRedirect(req.getContextPath() + "/borrow/list");
            return;
        }
        req.getRequestDispatcher("/WEB-INF/views/login.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        String username = req.getParameter("username");
        String password = req.getParameter("password");

        String redirect = null;
        HttpSession old = req.getSession(false);
        if (old != null) {
            Object saved = old.getAttribute("redirectAfterLogin");
            redirect = saved == null ? null : saved.toString();
        }

        try {
            User user = authService.login(username, password);
            // 登录成功后才废弃旧会话并新建（防会话固定）；失败时保留会话，表单里的 CSRF 令牌仍然有效，
            // 用户可以带着错误提示直接重试，不需要刷新页面
            if (old != null) {
                old.invalidate();
            }
            HttpSession session = req.getSession(true);
            session.setAttribute(BaseServlet.SESSION_USER, user);
            session.setAttribute("loginTime", new java.util.Date());
            resp.sendRedirect(redirect != null ? redirect : req.getContextPath() + "/borrow/list");
        } catch (com.example.lab.service.BusinessException e) {
            req.setAttribute("error", e.getMessage());
            req.setAttribute("username", username == null ? "" : username);
            req.getRequestDispatcher("/WEB-INF/views/login.jsp").forward(req, resp);
        } catch (SQLException e) {
            req.setAttribute("error", "数据库连接失败，请检查数据库是否已启动");
            req.getRequestDispatcher("/WEB-INF/views/login.jsp").forward(req, resp);
        }
    }
}
