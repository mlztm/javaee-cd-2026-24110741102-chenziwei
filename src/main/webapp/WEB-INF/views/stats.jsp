<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>统计报表 - 校园实验室设备借用系统</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/style.css">
</head>
<body>
<div class="topbar">
    <div class="brand">
        <span class="logo">LAB</span>
        <div>
            <h1>校园实验室设备借用系统</h1>
            <p class="sub">JavaEE8 + Tomcat9 + MySQL8</p>
        </div>
        <div class="who">
            <span><c:out value="${sessionScope.loginUser.displayName}"/>（<c:out value="${sessionScope.loginUser.roleLabel}"/>）</span>
            <a href="${pageContext.request.contextPath}/logout">退出</a>
        </div>
    </div>
    <c:set var="activeMenu" value="stats"/>
    <%@ include file="nav.jspf" %>
</div>

<div class="container">
    <c:forEach var="msg" items="${flash}">
        <div class="flash"><c:out value="${msg}"/></div>
    </c:forEach>

    <div class="card">
        <h2>借用统计报表（管理员 / 教师可见）</h2>
        <form class="toolbar" method="get" action="${pageContext.request.contextPath}/stats">
            <label class="inline-label" for="from">从</label>
            <input type="date" id="from" name="from" value="<c:out value='${from}'/>">
            <label class="inline-label" for="to">到</label>
            <input type="date" id="to" name="to" value="<c:out value='${to}'/>">
            <label class="inline-label" for="top">热门设备</label>
            <select id="top" name="top">
                <option value="5" ${report.topN == 5 ? 'selected' : ''}>Top 5</option>
                <option value="10" ${report.topN == 10 ? 'selected' : ''}>Top 10</option>
                <option value="20" ${report.topN == 20 ? 'selected' : ''}>Top 20</option>
            </select>
            <button type="submit">查询</button>
            <a class="btn ghost" href="${pageContext.request.contextPath}/stats">重置</a>
        </form>
        <p class="stats-note">
            统计口径：时间范围按申请提交时间筛选（含起止日，留空为不限）；借用次数只统计已确认借出的申请
            （含已归还、借用中、已逾期），不含待审批、已驳回与已撤回；当前借出（借用中 + 已逾期）与逾期数取申请当前状态。
        </p>
    </div>

    <div class="metrics">
        <div class="metric">
            <div class="metric-label">申请总数</div>
            <div class="metric-value">${report.totalApplications}</div>
        </div>
        <div class="metric">
            <div class="metric-label">借用次数</div>
            <div class="metric-value">${report.borrowCount}</div>
        </div>
        <div class="metric">
            <div class="metric-label">当前借出</div>
            <div class="metric-value">${report.currentBorrowed}</div>
        </div>
        <div class="metric danger">
            <div class="metric-label">逾期未还</div>
            <div class="metric-value">${report.overdueCount}</div>
        </div>
        <div class="metric warn">
            <div class="metric-label">待审批</div>
            <div class="metric-value">${report.pendingCount}</div>
        </div>
    </div>

    <div class="card">
        <h2>按设备类别统计</h2>
        <table>
            <thead>
            <tr>
                <th>类别</th><th>借用次数</th><th>借用数量合计</th><th>当前借出</th><th>逾期未还</th><th>次数占比</th>
            </tr>
            </thead>
            <tbody>
            <c:choose>
                <c:when test="${empty report.categories}">
                    <tr>
                        <td colspan="6"><span class="hint">当前筛选范围内暂无借用记录</span></td>
                    </tr>
                </c:when>
                <c:otherwise>
                    <c:forEach var="row" items="${report.categories}">
                        <tr>
                            <td><c:out value="${row.name}"/></td>
                            <td><b>${row.borrowCount}</b></td>
                            <td>${row.totalQuantity}</td>
                            <td>${row.currentBorrowed}</td>
                            <td class="${row.overdueCount > 0 ? 'num-danger' : ''}">${row.overdueCount}</td>
                            <td>
                                <div class="bar-cell">
                                    <div class="bar-track"><div class="bar-fill" style="width: ${row.barPercent}%"></div></div>
                                    <span class="bar-num">${row.barPercent}%</span>
                                </div>
                            </td>
                        </tr>
                    </c:forEach>
                </c:otherwise>
            </c:choose>
            </tbody>
        </table>
    </div>

    <div class="card">
        <h2>按存放实验室统计</h2>
        <table>
            <thead>
            <tr>
                <th>实验室</th><th>借用次数</th><th>借用数量合计</th><th>当前借出</th><th>逾期未还</th><th>次数占比</th>
            </tr>
            </thead>
            <tbody>
            <c:choose>
                <c:when test="${empty report.labRooms}">
                    <tr>
                        <td colspan="6"><span class="hint">当前筛选范围内暂无借用记录</span></td>
                    </tr>
                </c:when>
                <c:otherwise>
                    <c:forEach var="row" items="${report.labRooms}">
                        <tr>
                            <td><c:out value="${row.name}"/></td>
                            <td><b>${row.borrowCount}</b></td>
                            <td>${row.totalQuantity}</td>
                            <td>${row.currentBorrowed}</td>
                            <td class="${row.overdueCount > 0 ? 'num-danger' : ''}">${row.overdueCount}</td>
                            <td>
                                <div class="bar-cell">
                                    <div class="bar-track"><div class="bar-fill" style="width: ${row.barPercent}%"></div></div>
                                    <span class="bar-num">${row.barPercent}%</span>
                                </div>
                            </td>
                        </tr>
                    </c:forEach>
                </c:otherwise>
            </c:choose>
            </tbody>
        </table>
    </div>

    <div class="card">
        <h2>热门设备 Top ${report.topN}</h2>
        <table>
            <thead>
            <tr>
                <th>排名</th><th>设备</th><th>类别</th><th>实验室</th><th>借用次数</th><th>借用数量合计</th>
                <th>当前借出</th><th>逾期未还</th><th>热度</th>
            </tr>
            </thead>
            <tbody>
            <c:choose>
                <c:when test="${empty report.hotEquipments}">
                    <tr>
                        <td colspan="9"><span class="hint">暂无借用记录，无法生成热门设备排行</span></td>
                    </tr>
                </c:when>
                <c:otherwise>
                    <c:forEach var="h" items="${report.hotEquipments}" varStatus="st">
                        <tr>
                            <td>${st.count}</td>
                            <td><c:out value="${h.name}"/></td>
                            <td><c:out value="${h.category}"/></td>
                            <td><c:out value="${h.labRoom}"/></td>
                            <td><b>${h.borrowCount}</b></td>
                            <td>${h.totalQuantity}</td>
                            <td>${h.currentBorrowed}</td>
                            <td class="${h.overdueCount > 0 ? 'num-danger' : ''}">${h.overdueCount}</td>
                            <td>
                                <div class="bar-cell">
                                    <div class="bar-track"><div class="bar-fill warn" style="width: ${h.barPercent}%"></div></div>
                                    <span class="bar-num">${h.barPercent}%</span>
                                </div>
                            </td>
                        </tr>
                    </c:forEach>
                </c:otherwise>
            </c:choose>
            </tbody>
        </table>
        <p class="hint">数据由 tb_borrow_request 与 tb_equipment 实时聚合，与借用列表明细一致；条形长度按本报表内最大借用次数折算。</p>
    </div>
</div>
</body>
</html>
