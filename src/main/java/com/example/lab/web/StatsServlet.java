package com.example.lab.web;

import com.example.lab.model.StatsReport;
import com.example.lab.model.User;
import com.example.lab.service.StatsService;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * 借用统计报表页（FR-24，UC-12）：仅管理员与教师可访问，学生访问由 Service 抛出业务异常。
 * 支持 from / to 日期范围（含起止日，留空不限）与 top 热门设备条数（默认 5，上限 20）。
 */
public class StatsServlet extends BaseServlet {

    private final StatsService statsService = new StatsService();

    @Override
    protected void handle(HttpServletRequest req, HttpServletResponse resp, User user) throws Exception {
        String from = param(req, "from");
        String to = param(req, "to");
        int top = StatsService.DEFAULT_TOP_N;
        String topText = param(req, "top");
        if (!topText.isEmpty()) {
            try {
                top = Integer.parseInt(topText);
            } catch (NumberFormatException e) {
                top = StatsService.DEFAULT_TOP_N;
            }
        }

        StatsReport report = statsService.report(user, from, to, top);
        req.setAttribute("report", report);
        req.setAttribute("from", from);
        req.setAttribute("to", to);
        req.setAttribute("flash", flash(req));
        render(req, resp, "/WEB-INF/views/stats.jsp");
    }
}
