package com.example.lab.web;

import com.example.lab.model.User;
import com.example.lab.service.BusinessException;
import com.example.lab.service.ReminderService;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * 把站内提醒标记为已读（FR-21）。
 *   id  指定单条提醒（只能标记本人的，Service 以 user_id 条件兜底）；
 *   all=1 把当前用户全部未读提醒标为已读。
 * 成功后回到借用申请列表。
 */
public class NotificationReadServlet extends BaseServlet {

    private final ReminderService reminderService = new ReminderService();

    @Override
    protected void handle(HttpServletRequest req, HttpServletResponse resp, User user) throws Exception {
        if ("1".equals(param(req, "all"))) {
            int changed = reminderService.markAllRead(user);
            flash(req, "已将 " + changed + " 条提醒标为已读");
        } else {
            long id;
            try {
                id = Long.parseLong(param(req, "id"));
            } catch (NumberFormatException e) {
                throw new BusinessException("提醒编号参数不合法");
            }
            reminderService.markRead(user, id);
            flash(req, "提醒已标为已读");
        }
        resp.sendRedirect(req.getContextPath() + "/borrow/list");
    }
}
