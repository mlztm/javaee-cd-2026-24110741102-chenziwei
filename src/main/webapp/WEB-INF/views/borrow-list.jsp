<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>借用申请 - 校园实验室设备借用系统</title>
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
    <c:set var="activeMenu" value="borrow"/>
    <%@ include file="nav.jspf" %>
</div>

<div class="container">
    <c:forEach var="msg" items="${flash}">
        <div class="flash"><c:out value="${msg}"/></div>
    </c:forEach>

    <c:if test="${not empty notifications}">
        <div class="card">
            <h2>我的未读提醒（${fn:length(notifications)} 条）
                <form class="more-link" method="post" action="${pageContext.request.contextPath}/notification/read">
                    <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                    <input type="hidden" name="all" value="1">
                    <button class="mini ghost" type="submit">全部标为已读</button>
                </form>
            </h2>
            <c:forEach var="n" items="${notifications}">
                <div class="notice ${n.type == 'OVERDUE' ? 'notice-danger' : 'notice-warn'}">
                    <span class="tag ${n.type == 'OVERDUE' ? 'danger' : 'warn'}"><c:out value="${n.typeLabel}"/></span>
                    <span class="notice-msg"><c:out value="${n.message}"/></span>
                    <form method="post" action="${pageContext.request.contextPath}/notification/read">
                        <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                        <input type="hidden" name="id" value="${n.id}">
                        <button class="mini ghost" type="submit">知道了</button>
                    </form>
                </div>
            </c:forEach>
        </div>
    </c:if>

    <div class="card">
        <h2>${canApprove ? '全部借用申请（审批队列）' : '我的借用申请'}</h2>
        <div class="stat-bar">
            <span>逾期未还 <b class="num-danger">${overdueCount}</b> 条</span>
            <span>即将到期（${remindDaysBefore} 天内） <b class="num-warn">${dueSoonCount}</b> 条</span>
            <c:if test="${canApprove}">
                <form method="post" action="${pageContext.request.contextPath}/reminder/scan" class="stat-action"
                      onsubmit="return confirm('立即执行到期扫描？将把已过应还日期的借用中申请标记为已逾期，并生成到期前提醒（重复执行不会重复提醒）。');">
                    <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                    <button class="mini ghost" type="submit">立即执行到期扫描</button>
                </form>
            </c:if>
        </div>
        <form class="toolbar" method="get" action="${pageContext.request.contextPath}/borrow/list">
            <select name="status" onchange="this.form.submit()">
                <option value="">全部状态</option>
                <c:forEach var="s" items="${statuses}">
                    <option value="${s}" ${currentStatus == s ? 'selected' : ''}><c:out value="${s.label}"/></option>
                </c:forEach>
            </select>
            <span class="hint">共 ${fn:length(requests)} 条</span>
        </form>

        <table>
            <thead>
            <tr>
                <th>单号</th><th>设备</th><th>数量</th><th>申请人</th><th>借用期间</th>
                <th>事由</th><th>状态</th><th>审批人 / 意见</th><th>操作</th>
            </tr>
            </thead>
            <tbody>
            <c:forEach var="r" items="${requests}">
                <tr class="${r.status == 'OVERDUE' ? 'row-overdue' : (r.dueSoon ? 'row-due-soon' : '')}">
                    <td>#${r.id}</td>
                    <td><c:out value="${r.equipmentName}"/></td>
                    <td>${r.quantity}</td>
                    <td><c:out value="${r.applicant}"/><c:if test="${not empty r.studentNo}"><br><span class="hint"><c:out value="${r.studentNo}"/></span></c:if></td>
                    <td>${r.expectedBorrowDate}<br><span class="hint">至 ${r.expectedReturnDate}</span></td>
                    <td style="max-width:180px"><c:out value="${r.reason}"/></td>
                    <td>
                        <span class="tag ${r.statusClass}"><c:out value="${r.statusLabel}"/></span>
                        <c:if test="${r.status == 'OVERDUE'}">
                            <div class="due-note overdue">已逾期 ${r.overdueDays} 天</div>
                        </c:if>
                        <c:if test="${r.dueSoon}">
                            <div class="due-note soon">
                                <c:choose>
                                    <c:when test="${r.daysUntilDue == 0}">今天到期</c:when>
                                    <c:otherwise>还剩 ${r.daysUntilDue} 天到期</c:otherwise>
                                </c:choose>
                            </div>
                        </c:if>
                    </td>
                    <td>
                        <c:choose>
                            <c:when test="${empty r.approver}"><span class="hint">—</span></c:when>
                            <c:otherwise>
                                <c:out value="${r.approver}"/>
                                <c:if test="${not empty r.approvalComment}"><br><span class="hint"><c:out value="${r.approvalComment}"/></span></c:if>
                            </c:otherwise>
                        </c:choose>
                    </td>
                    <td>
                        <c:choose>
                            <c:when test="${not canApprove and r.status == 'PENDING' and r.applicantId == sessionScope.loginUser.id}">
                                <form method="post" action="${pageContext.request.contextPath}/borrow/cancel" style="display:inline"
                                      onsubmit="return confirm('确认撤回申请 #${r.id}？撤回后不可恢复，需要重新提交申请。');">
                                    <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                    <input type="hidden" name="id" value="${r.id}">
                                    <button class="mini ghost" type="submit">撤回申请</button>
                                </form>
                            </c:when>
                            <c:when test="${canApprove and r.status == 'PENDING'}">
                                <form method="post" action="${pageContext.request.contextPath}/approval" style="display:inline">
                                    <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                    <input type="hidden" name="id" value="${r.id}">
                                    <input type="hidden" name="action" value="approve">
                                    <button class="mini" type="submit">批准</button>
                                </form>
                                <form method="post" action="${pageContext.request.contextPath}/approval" style="display:inline">
                                    <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                    <input type="hidden" name="id" value="${r.id}">
                                    <input type="hidden" name="action" value="reject">
                                    <input type="text" name="comment" class="mini-input" placeholder="驳回理由（必填）" required maxlength="300">
                                    <button class="mini danger" type="submit">驳回</button>
                                </form>
                            </c:when>
                            <c:when test="${canApprove and r.status == 'APPROVED'}">
                                <form method="post" action="${pageContext.request.contextPath}/approval" style="display:inline">
                                    <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                    <input type="hidden" name="id" value="${r.id}">
                                    <input type="hidden" name="action" value="borrow">
                                    <button class="mini ghost" type="submit">确认借出</button>
                                </form>
                            </c:when>
                            <c:when test="${canApprove and (r.status == 'BORROWED' or r.status == 'OVERDUE')}">
                                <form method="post" action="${pageContext.request.contextPath}/approval" style="display:inline">
                                    <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                    <input type="hidden" name="id" value="${r.id}">
                                    <input type="hidden" name="action" value="return">
                                    <button class="mini ghost" type="submit">归还入库</button>
                                </form>
                            </c:when>
                            <c:otherwise><span class="hint">—</span></c:otherwise>
                        </c:choose>
                    </td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
    </div>

    <c:if test="${canApprove}">
        <div class="card">
            <h2>最近操作日志（最近 6 条，由 Service 在事务内写入）
                <a class="more-link" href="${pageContext.request.contextPath}/log/list">查看全部日志 →</a>
            </h2>
            <c:forEach var="l" items="${logs}">
                <div class="log-item">
                    <b><c:out value="${l.action}"/></b> · <c:out value="${l.operator}"/> · ${l.targetType}#${l.targetId}
                    · <fmt:formatDate value="${l.createTime}" pattern="yyyy-MM-dd HH:mm:ss"/> — <c:out value="${l.detail}"/>
                </div>
            </c:forEach>
        </div>
    </c:if>
</div>
</body>
</html>
