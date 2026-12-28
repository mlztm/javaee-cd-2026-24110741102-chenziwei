package com.example.lab.service;

import com.example.lab.dao.DBUtil;
import com.example.lab.dao.OperationLogDAO;
import com.example.lab.model.OperationLog;
import com.example.lab.model.PageResult;
import com.example.lab.model.User;
import com.example.lab.model.UserRole;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * 操作日志查询（管理员 / 教师）：
 *   - 三个可选筛选：动作精确匹配、操作人模糊匹配、日期范围（起止日均包含）；
 *   - 分页固定每页 10 条，页码越界由 PageResult 钳制；
 *   - 日期在 Service 层转成"左闭右开"的时间戳区间，数据库可以走 idx_log_time。
 */
public class LogService {

    public static final int PAGE_SIZE = 10;

    private final OperationLogDAO logDAO = new OperationLogDAO();

    public PageResult<OperationLog> search(User viewer, String action, String operator,
                                           String fromText, String toText, int page)
            throws BusinessException, SQLException {
        if (viewer == null || !viewer.getRole().canApprove()) {
            throw new BusinessException("只有管理员或教师可以查看操作日志");
        }
        LocalDate from = parseDate(fromText, "开始日期");
        LocalDate to = parseDate(toText, "结束日期");
        if (from != null && to != null && from.isAfter(to)) {
            throw new BusinessException("开始日期不能晚于结束日期");
        }
        Timestamp fromTs = from == null ? null : Timestamp.valueOf(from.atStartOfDay());
        Timestamp toExclusive = to == null ? null : Timestamp.valueOf(to.plusDays(1).atStartOfDay());

        int requested = page < 1 ? 1 : page;
        try (Connection conn = DBUtil.getConnection()) {
            long total = logDAO.count(conn, action, operator, fromTs, toExclusive);
            PageResult<OperationLog> probe = new PageResult<OperationLog>(null, requested, PAGE_SIZE, total);
            int safePage = probe.getPage(); // 先把越界页码钳到合法范围，再查对应偏移
            int offset = (safePage - 1) * PAGE_SIZE;
            List<OperationLog> items = total == 0
                    ? new java.util.ArrayList<OperationLog>()
                    : logDAO.search(conn, action, operator, fromTs, toExclusive, offset, PAGE_SIZE);
            return new PageResult<OperationLog>(items, safePage, PAGE_SIZE, total);
        }
    }

    public List<String> listActions() throws SQLException {
        try (Connection conn = DBUtil.getConnection()) {
            return logDAO.distinctActions(conn);
        }
    }

    private LocalDate parseDate(String text, String field) throws BusinessException {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(text.trim());
        } catch (DateTimeParseException e) {
            throw new BusinessException(field + "格式应为 yyyy-MM-dd");
        }
    }
}
