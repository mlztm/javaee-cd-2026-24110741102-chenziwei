package com.example.lab.web;

import com.example.lab.model.User;
import com.example.lab.service.BusinessException;
import com.example.lab.service.EquipmentService;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * 设备台账写操作统一入口：action = create | update | repair | restore。
 * 成功后 PRG 重定向回台账页；参数或业务规则不满足时由 BaseServlet 统一展示错误页。
 */
public class EquipmentAdminServlet extends BaseServlet {

    private final EquipmentService equipmentService = new EquipmentService();

    @Override
    protected void handle(HttpServletRequest req, HttpServletResponse resp, User user) throws Exception {
        String action = param(req, "action");
        if ("create".equals(action)) {
            long id = equipmentService.create(user, param(req, "name"), param(req, "category"),
                    param(req, "labRoom"), intParam(req, "totalQuantity"));
            flash(req, "设备已新增，编号 #" + id);
        } else if ("update".equals(action)) {
            long id = longParam(req, "id");
            equipmentService.update(user, id, param(req, "name"), param(req, "category"),
                    param(req, "labRoom"), intParam(req, "totalQuantity"));
            flash(req, "设备 #" + id + " 已更新，库存与状态已重新计算");
        } else if ("repair".equals(action)) {
            long id = longParam(req, "id");
            equipmentService.setUnderRepair(user, id);
            flash(req, "设备 #" + id + " 已置为维修中，维修期间不可申请");
        } else if ("restore".equals(action)) {
            long id = longParam(req, "id");
            equipmentService.restore(user, id);
            flash(req, "设备 #" + id + " 已恢复可借，状态按当前库存重新派生");
        } else {
            throw new BusinessException("未知的台账操作：" + action);
        }
        resp.sendRedirect(req.getContextPath() + "/equipment/manage");
    }

    private long longParam(HttpServletRequest req, String name) throws BusinessException {
        try {
            return Long.parseLong(param(req, name));
        } catch (NumberFormatException e) {
            throw new BusinessException("参数 " + name + " 不合法");
        }
    }

    private int intParam(HttpServletRequest req, String name) throws BusinessException {
        try {
            return Integer.parseInt(param(req, name));
        } catch (NumberFormatException e) {
            throw new BusinessException("总库存必须填写整数");
        }
    }
}
