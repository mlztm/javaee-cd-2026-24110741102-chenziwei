package com.example.lab.service;

import com.example.lab.dao.DBUtil;
import com.example.lab.dao.StatsDAO;
import com.example.lab.model.DimensionStat;
import com.example.lab.model.HotEquipmentStat;
import com.example.lab.model.StatsReport;
import com.example.lab.model.User;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * 借用统计报表（FR-24，UC-12）。仅管理员与教师可查看，学生在 Service 层被拒绝。
 *   - 时间范围：起止日期均包含，按申请提交时间 applied_at 过滤，对应 idx_borrow_applied；留空表示不限。
 *   - Top N：默认 5，超过上限按 20 截断，非正数回退默认值。
 *   - 汇总/类别/实验室/热门设备在同一个连接上依次查询；报表为只读统计，不开启写事务。
 *   - 条形宽度（barPercent）由 Service 按全报表最大借用次数统一折算，避免 JSP 里做除法与格式化。
 */
public class StatsService {

    public static final int DEFAULT_TOP_N = 5;
    public static final int MAX_TOP_N = 20;

    private final StatsDAO statsDAO = new StatsDAO();

    public StatsReport report(User viewer, String fromText, String toText, int topN)
            throws BusinessException, SQLException {
        if (viewer == null || !viewer.getRole().canApprove()) {
            throw new BusinessException("只有管理员或教师可以查看统计报表");
        }
        LocalDate from = parseDate(fromText, "开始日期");
        LocalDate to = parseDate(toText, "结束日期");
        if (from != null && to != null && from.isAfter(to)) {
            throw new BusinessException("开始日期不能晚于结束日期");
        }
        Timestamp fromTs = from == null ? null : Timestamp.valueOf(from.atStartOfDay());
        Timestamp toExclusive = to == null ? null : Timestamp.valueOf(to.plusDays(1).atStartOfDay());
        int top = normalizeTopN(topN);

        try (Connection conn = DBUtil.getConnection()) {
            StatsReport report = statsDAO.summary(conn, fromTs, toExclusive);
            report.setCategories(statsDAO.byCategory(conn, fromTs, toExclusive));
            report.setLabRooms(statsDAO.byLabRoom(conn, fromTs, toExclusive));
            report.setHotEquipments(statsDAO.hotEquipments(conn, fromTs, toExclusive, top));
            report.setTopN(top);
            applyBarPercent(report.getCategories(), report.getLabRooms(), report.getHotEquipments());
            return report;
        }
    }

    /** Top N 归一化：非正数用默认值，过大按上限截断。 */
    public int normalizeTopN(int topN) {
        if (topN <= 0) {
            return DEFAULT_TOP_N;
        }
        return Math.min(topN, MAX_TOP_N);
    }

    /** 以三张明细表中的最大借用次数为 100%，给每一行换算条形百分比（四舍五入取整）。 */
    private void applyBarPercent(List<DimensionStat> categories, List<DimensionStat> labRooms,
                                 List<HotEquipmentStat> hotEquipments) {
        int max = 0;
        for (DimensionStat s : categories) {
            max = Math.max(max, s.getBorrowCount());
        }
        for (DimensionStat s : labRooms) {
            max = Math.max(max, s.getBorrowCount());
        }
        for (DimensionStat s : hotEquipments) {
            max = Math.max(max, s.getBorrowCount());
        }
        fill(categories, max);
        fill(labRooms, max);
        fill(hotEquipments, max);
    }

    private void fill(List<? extends DimensionStat> rows, int max) {
        for (DimensionStat s : rows) {
            s.setBarPercent(max <= 0 ? 0 : (int) Math.round(s.getBorrowCount() * 100.0 / max));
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
