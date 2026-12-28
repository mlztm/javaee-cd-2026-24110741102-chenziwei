<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>操作日志 - 校园实验室设备借用系统</title>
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
    <c:set var="activeMenu" value="logs"/>
    <%@ include file="nav.jspf" %>
</div>

<div class="container">
    <c:forEach var="msg" items="${flash}">
        <div class="flash"><c:out value="${msg}"/></div>
    </c:forEach>

    <div class="card">
        <h2>操作日志（管理员 / 教师可见，每页 ${result.pageSize} 条）</h2>
        <form class="toolbar" method="get" action="${pageContext.request.contextPath}/log/list">
            <select name="action">
                <option value="">全部动作</option>
                <c:forEach var="a" items="${actions}">
                    <option value="<c:out value='${a}'/>" ${action == a ? 'selected' : ''}><c:out value="${a}"/></option>
                </c:forEach>
            </select>
            <input type="text" name="operator" value="<c:out value='${operator}'/>" placeholder="操作人（模糊匹配）">
            <label class="inline-label" for="from">从</label>
            <input type="date" id="from" name="from" value="<c:out value='${from}'/>">
            <label class="inline-label" for="to">到</label>
            <input type="date" id="to" name="to" value="<c:out value='${to}'/>">
            <button type="submit">查询</button>
            <a class="btn ghost" href="${pageContext.request.contextPath}/log/list">重置</a>
        </form>

        <table>
            <thead>
            <tr>
                <th>时间</th><th>动作</th><th>操作人</th><th>对象</th><th>详情</th>
            </tr>
            </thead>
            <tbody>
            <c:choose>
                <c:when test="${empty result.items}">
                    <tr>
                        <td colspan="5"><span class="hint">没有符合条件的日志记录</span></td>
                    </tr>
                </c:when>
                <c:otherwise>
                    <c:forEach var="l" items="${result.items}">
                        <tr>
                            <td><fmt:formatDate value="${l.createTime}" pattern="yyyy-MM-dd HH:mm:ss"/></td>
                            <td><span class="tag info"><c:out value="${l.action}"/></span></td>
                            <td><c:out value="${l.operator}"/></td>
                            <td>${l.targetType}#${l.targetId}</td>
                            <td><c:out value="${l.detail}"/></td>
                        </tr>
                    </c:forEach>
                </c:otherwise>
            </c:choose>
            </tbody>
        </table>

        <div class="pager">
            <span class="hint">共 ${result.total} 条 · 第 ${result.page} / ${result.totalPages} 页</span>
            <c:url var="prevUrl" value="/log/list">
                <c:param name="action" value="${action}"/>
                <c:param name="operator" value="${operator}"/>
                <c:param name="from" value="${from}"/>
                <c:param name="to" value="${to}"/>
                <c:param name="page" value="${result.prevPage}"/>
            </c:url>
            <c:url var="nextUrl" value="/log/list">
                <c:param name="action" value="${action}"/>
                <c:param name="operator" value="${operator}"/>
                <c:param name="from" value="${from}"/>
                <c:param name="to" value="${to}"/>
                <c:param name="page" value="${result.nextPage}"/>
            </c:url>
            <c:choose>
                <c:when test="${result.hasPrev}">
                    <a class="btn ghost mini" href="${prevUrl}">上一页</a>
                </c:when>
                <c:otherwise>
                    <span class="btn ghost mini disabled">上一页</span>
                </c:otherwise>
            </c:choose>
            <c:choose>
                <c:when test="${result.hasNext}">
                    <a class="btn ghost mini" href="${nextUrl}">下一页</a>
                </c:when>
                <c:otherwise>
                    <span class="btn ghost mini disabled">下一页</span>
                </c:otherwise>
            </c:choose>
        </div>
    </div>
</div>
</body>
</html>
