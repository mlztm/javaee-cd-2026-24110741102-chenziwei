package com.example.lab.web;

import com.example.lab.model.User;
import com.example.lab.service.BorrowService;
import com.example.lab.service.BusinessException;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * 撤回本人待审批的借用申请（FR-14）。
 * 成功回到申请列表并给出 flash 提示；失败（非本人、非待审批、单据不存在）进入错误页显示原因。
 */
public class BorrowCancelServlet extends BaseServlet {

    private final BorrowService borrowService = new BorrowService();

    @Override
    protected void handle(HttpServletRequest req, HttpServletResponse resp, User user) throws Exception {
        long requestId;
        try {
            requestId = Long.parseLong(param(req, "id"));
        } catch (NumberFormatException e) {
            throw new BusinessException("申请单号参数不合法");
        }
        borrowService.cancel(user, requestId);
        flash(req, "申请 #" + requestId + " 已撤回");
        resp.sendRedirect(req.getContextPath() + "/borrow/list");
    }
}
