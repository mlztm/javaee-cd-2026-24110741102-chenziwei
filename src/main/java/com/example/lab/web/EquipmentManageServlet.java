package com.example.lab.web;

import com.example.lab.model.User;
import com.example.lab.model.UserRole;
import com.example.lab.service.BusinessException;
import com.example.lab.service.EquipmentService;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** 设备台账管理页（仅管理员）：清单 + 新增/编辑表单 + 送修/恢复入口。 */
public class EquipmentManageServlet extends BaseServlet {

    private final EquipmentService equipmentService = new EquipmentService();

    @Override
    protected void handle(HttpServletRequest req, HttpServletResponse resp, User user) throws Exception {
        if (user.getRole() != UserRole.ADMIN) {
            throw new BusinessException("只有管理员可以维护设备台账");
        }
        String keyword = param(req, "keyword");
        req.setAttribute("equipments", equipmentService.list(keyword));
        req.setAttribute("keyword", keyword);
        req.setAttribute("flash", flash(req));
        render(req, resp, "/WEB-INF/views/equipment-manage.jsp");
    }
}
