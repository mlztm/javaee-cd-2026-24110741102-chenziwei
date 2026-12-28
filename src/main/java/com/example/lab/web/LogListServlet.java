package com.example.lab.web;

import com.example.lab.model.OperationLog;
import com.example.lab.model.PageResult;
import com.example.lab.model.User;
import com.example.lab.service.LogService;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** 操作日志查询页（管理员 / 教师）：按动作、操作人、日期范围筛选并分页。 */
public class LogListServlet extends BaseServlet {

    private final LogService logService = new LogService();

    @Override
    protected void handle(HttpServletRequest req, HttpServletResponse resp, User user) throws Exception {
        String action = param(req, "action");
        String operator = param(req, "operator");
        String from = param(req, "from");
        String to = param(req, "to");
        int page = page(req);

        PageResult<OperationLog> result = logService.search(user, action, operator, from, to, page);

        req.setAttribute("result", result);
        req.setAttribute("actions", logService.listActions());
        req.setAttribute("action", action);
        req.setAttribute("operator", operator);
        req.setAttribute("from", from);
        req.setAttribute("to", to);
        req.setAttribute("flash", flash(req));
        render(req, resp, "/WEB-INF/views/log-list.jsp");
    }

    private int page(HttpServletRequest req) {
        try {
            return Integer.parseInt(param(req, "page"));
        } catch (NumberFormatException e) {
            return 1;
        }
    }
}
