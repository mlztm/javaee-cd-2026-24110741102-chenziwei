package com.example.lab.web;

import com.example.lab.model.BorrowRequest;
import com.example.lab.model.RequestStatus;
import com.example.lab.model.User;
import com.example.lab.service.BorrowService;
import com.example.lab.service.ReminderService;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.ArrayList;
import java.util.List;

/**
 * 申请列表：学生只看自己的，管理员/教师看全部；审批入口只对管理员/教师渲染。
 * FR-21 起同页展示：当前用户的未读站内提醒、逾期/即将到期统计（学生仅本人，教师/管理员为全部），
 * 逾期行与即将到期行在页面突出显示，状态筛选含「已逾期」。
 */
public class BorrowListServlet extends BaseServlet {

    private final BorrowService borrowService = new BorrowService();
    private final ReminderService reminderService = new ReminderService();

    @Override
    protected void handle(HttpServletRequest req, HttpServletResponse resp, User user) throws Exception {
        String statusText = param(req, "status");
        RequestStatus status = statusText.isEmpty() ? null : RequestStatus.valueOf(statusText);

        req.setAttribute("requests", borrowService.listRequests(user, status));
        req.setAttribute("statuses", RequestStatus.values());
        req.setAttribute("currentStatus", status);
        req.setAttribute("canApprove", user.getRole().canApprove());
        req.setAttribute("logs", user.getRole().canApprove() ? borrowService.recentLogs(6) : new ArrayList<>());
        req.setAttribute("notifications", reminderService.listUnread(user));
        req.setAttribute("overdueCount", reminderService.countOverdue(user));
        req.setAttribute("dueSoonCount", reminderService.countDueSoon(user));
        req.setAttribute("remindDaysBefore", BorrowRequest.REMIND_DAYS_BEFORE);
        req.setAttribute("flash", flash(req));
        render(req, resp, "/WEB-INF/views/borrow-list.jsp");
    }
}
