package com.example.lab.web;

import com.example.lab.model.User;
import com.example.lab.service.ReminderService;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * 手动触发到期扫描（FR-21）。
 * 定时任务默认每 10 分钟跑一次；本入口让教师/管理员在演示或运维时立即执行同一套扫描逻辑，
 * 扫描本身幂等（状态迁移带前置条件、提醒按申请 + 类型去重），重复点击不会重复标记或重复提醒。
 */
public class ReminderScanServlet extends BaseServlet {

    private final ReminderService reminderService = new ReminderService();

    @Override
    protected void handle(HttpServletRequest req, HttpServletResponse resp, User user) throws Exception {
        ReminderService.SweepResult result = reminderService.sweep(user);
        flash(req, "到期扫描完成：新标记逾期 " + result.getOverdueMarked()
                + " 条，新生成到期提醒 " + result.getDueSoonCreated() + " 条");
        resp.sendRedirect(req.getContextPath() + "/borrow/list");
    }
}
