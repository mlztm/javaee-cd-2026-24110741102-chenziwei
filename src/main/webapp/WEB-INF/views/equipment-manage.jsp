<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>设备台账 - 校园实验室设备借用系统</title>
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
    <c:set var="activeMenu" value="equipManage"/>
    <%@ include file="nav.jspf" %>
</div>

<div class="container">
    <c:forEach var="msg" items="${flash}">
        <div class="flash"><c:out value="${msg}"/></div>
    </c:forEach>

    <div class="card">
        <h2>设备台账（仅管理员可维护）</h2>
        <form class="toolbar" method="get" action="${pageContext.request.contextPath}/equipment/manage">
            <input type="text" name="keyword" value="<c:out value='${keyword}'/>" placeholder="按名称 / 类别 / 实验室搜索">
            <button type="submit">搜索</button>
            <a class="btn ghost" href="${pageContext.request.contextPath}/equipment/manage">重置</a>
            <span class="hint">共 ${fn:length(equipments)} 台</span>
        </form>

        <table>
            <thead>
            <tr>
                <th>ID</th><th>设备名称</th><th>类别</th><th>存放实验室</th>
                <th>总库存</th><th>可借</th><th>占用</th><th>状态</th><th>操作</th>
            </tr>
            </thead>
            <tbody>
            <c:forEach var="e" items="${equipments}">
                <tr>
                    <td>${e.id}</td>
                    <td><c:out value="${e.name}"/></td>
                    <td><c:out value="${e.category}"/></td>
                    <td><c:out value="${e.labRoom}"/></td>
                    <td>${e.totalQuantity}</td>
                    <td>${e.availableQuantity}</td>
                    <td>${e.totalQuantity - e.availableQuantity}</td>
                    <td><span class="tag ${e.status.tagClass}"><c:out value="${e.status.label}"/></span></td>
                    <td>
                        <button type="button" class="mini ghost"
                                data-id="${e.id}"
                                data-name="<c:out value='${e.name}'/>"
                                data-category="<c:out value='${e.category}'/>"
                                data-room="<c:out value='${e.labRoom}'/>"
                                data-total="${e.totalQuantity}"
                                onclick="editEq(this)">编辑</button>
                        <c:choose>
                            <c:when test="${e.status != 'UNDER_REPAIR'}">
                                <form method="post" action="${pageContext.request.contextPath}/equipment/admin" style="display:inline">
                                    <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                    <input type="hidden" name="action" value="repair">
                                    <input type="hidden" name="id" value="${e.id}">
                                    <button class="mini danger" type="submit">送修</button>
                                </form>
                            </c:when>
                            <c:otherwise>
                                <form method="post" action="${pageContext.request.contextPath}/equipment/admin" style="display:inline">
                                    <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
                                    <input type="hidden" name="action" value="restore">
                                    <input type="hidden" name="id" value="${e.id}">
                                    <button class="mini" type="submit">恢复可借</button>
                                </form>
                            </c:otherwise>
                        </c:choose>
                    </td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
        <p class="hint">占用 = 总库存 − 可借数量（已批准但尚未归还的数量）。编辑总库存时不能小于占用数量；送修后不可被申请，恢复可借时按当前可借数量重新派生状态。</p>
    </div>

    <div class="card">
        <h2 id="formTitle">新增设备</h2>
        <form id="eqForm" method="post" action="${pageContext.request.contextPath}/equipment/admin">
            <input type="hidden" name="csrfToken" value="${sessionScope.csrfToken}">
            <input type="hidden" id="eqId" name="id" value="">
            <input type="hidden" id="eqAction" name="action" value="create">
            <div class="grid">
                <div class="field">
                    <label for="eqName">设备名称（不超过 60 字）</label>
                    <input type="text" id="eqName" name="name" maxlength="60" required>
                </div>
                <div class="field">
                    <label for="eqCategory">类别（不超过 30 字）</label>
                    <input type="text" id="eqCategory" name="category" maxlength="30" required
                           placeholder="例如：电子测量 / 嵌入式 / 机械加工">
                </div>
                <div class="field">
                    <label for="eqRoom">存放实验室（不超过 30 字）</label>
                    <input type="text" id="eqRoom" name="labRoom" maxlength="30" required
                           placeholder="例如：A302">
                </div>
                <div class="field">
                    <label for="eqTotal">总库存（1 ~ 9999）</label>
                    <input type="number" id="eqTotal" name="totalQuantity" min="1" max="9999" value="1" required>
                </div>
            </div>
            <div style="margin-top:12px">
                <button type="submit" id="eqSubmit">新增设备</button>
                <button type="button" class="ghost" onclick="resetForm()">清空 / 取消编辑</button>
            </div>
        </form>
        <p class="hint">新增时可借数量自动等于总库存，状态由可借数量派生；编辑时只调整基础信息与总库存，可借数量按"新总库存 − 当前占用"重算。</p>
    </div>
</div>

<script>
    function editEq(btn) {
        document.getElementById('eqId').value = btn.getAttribute('data-id');
        document.getElementById('eqAction').value = 'update';
        document.getElementById('eqName').value = btn.getAttribute('data-name');
        document.getElementById('eqCategory').value = btn.getAttribute('data-category');
        document.getElementById('eqRoom').value = btn.getAttribute('data-room');
        document.getElementById('eqTotal').value = btn.getAttribute('data-total');
        document.getElementById('formTitle').innerText = '编辑设备 #' + btn.getAttribute('data-id');
        document.getElementById('eqSubmit').innerText = '保存修改';
        document.getElementById('eqName').focus();
    }

    function resetForm() {
        document.getElementById('eqId').value = '';
        document.getElementById('eqAction').value = 'create';
        document.getElementById('eqForm').reset();
        document.getElementById('eqTotal').value = 1;
        document.getElementById('formTitle').innerText = '新增设备';
        document.getElementById('eqSubmit').innerText = '新增设备';
    }
</script>
</body>
</html>
