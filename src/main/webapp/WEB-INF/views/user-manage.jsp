<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>用户管理 - 校园实验室设备借用系统</title>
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
    <c:set var="activeMenu" value="userManage"/>
    <%@ include file="nav.jspf" %>
</div>

<div class="container">
    <c:forEach var="msg" items="${flash}">
        <div class="flash"><c:out value="${msg}"/></div>
    </c:forEach>

    <div class="card">
        <h2>用户账号（仅管理员可维护，系统不提供自助注册）</h2>
        <table>
            <thead>
            <tr>
                <th>ID</th><th>用户名</th><th>姓名</th><th>角色</th><th>学号</th><th>状态</th><th>操作</th>
            </tr>
            </thead>
            <tbody>
            <c:forEach var="u" items="${users}">
                <tr>
                    <td>${u.id}</td>
                    <td><c:out value="${u.username}"/></td>
                    <td><c:out value="${u.displayName}"/></td>
                    <td><c:out value="${u.roleLabel}"/></td>
                    <td>
                        <c:choose>
                            <c:when test="${empty u.studentNo}"><span class="hint">—</span></c:when>
                            <c:otherwise><c:out value="${u.studentNo}"/></c:otherwise>
                        </c:choose>
                    </td>
                    <td>
                        <c:choose>
                            <c:when test="${u.enabled}"><span class="tag ok">启用</span></c:when>
                            <c:otherwise><span class="tag off">停用</span></c:otherwise>
                        </c:choose>
                    </td>
                    <td>
                        <c:choose>
                            <c:when test="${u.enabled}">
                                <form method="post" action="${pageContext.request.contextPath}/user/admin" style="display:inline">
                                    <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                    <input type="hidden" name="action" value="disable">
                                    <input type="hidden" name="id" value="${u.id}">
                                    <button class="mini danger" type="submit">停用</button>
                                </form>
                            </c:when>
                            <c:otherwise>
                                <form method="post" action="${pageContext.request.contextPath}/user/admin" style="display:inline">
                                    <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                    <input type="hidden" name="action" value="enable">
                                    <input type="hidden" name="id" value="${u.id}">
                                    <button class="mini" type="submit">启用</button>
                                </form>
                            </c:otherwise>
                        </c:choose>
                        <form method="post" action="${pageContext.request.contextPath}/user/admin" style="display:inline">
                            <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                            <input type="hidden" name="action" value="resetpwd">
                            <input type="hidden" name="id" value="${u.id}">
                            <input type="password" name="password" class="mini-input" placeholder="新口令（≥6 位）"
                                   minlength="6" maxlength="64" required autocomplete="new-password">
                            <button class="mini ghost" type="submit">重置口令</button>
                        </form>
                    </td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
        <p class="hint">不能停用自己的账号；系统至少保留一个启用状态的管理员。口令在数据库中只保存 SHA-256 摘要，重置后旧口令立即失效。</p>
    </div>

    <div class="card">
        <h2>新增账号</h2>
        <form method="post" action="${pageContext.request.contextPath}/user/admin">
            <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
            <input type="hidden" name="action" value="create">
            <div class="grid">
                <div class="field">
                    <label for="username">用户名（3~30 位字母、数字或下划线，登录用）</label>
                    <input type="text" id="username" name="username" maxlength="30" required autocomplete="off">
                </div>
                <div class="field">
                    <label for="displayName">姓名（不超过 30 字）</label>
                    <input type="text" id="displayName" name="displayName" maxlength="30" required>
                </div>
                <div class="field">
                    <label for="role">角色</label>
                    <select id="role" name="role">
                        <c:forEach var="r" items="${roles}">
                            <option value="${r}" ${r == 'STUDENT' ? 'selected' : ''}><c:out value="${r.label}"/></option>
                        </c:forEach>
                    </select>
                </div>
                <div class="field">
                    <label for="studentNo">学号（学生账号必填，教职工留空）</label>
                    <input type="text" id="studentNo" name="studentNo" maxlength="20">
                </div>
                <div class="field">
                    <label for="password">初始口令（6~64 位）</label>
                    <input type="password" id="password" name="password" minlength="6" maxlength="64" required autocomplete="new-password">
                </div>
            </div>
            <div style="margin-top:12px">
                <button type="submit">创建账号</button>
            </div>
        </form>
    </div>
</div>
</body>
</html>
