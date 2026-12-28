package com.example.lab.filter;

import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * CSRF 防护（TD-02）：Session 级同步令牌。
 *
 * 工作方式：
 *   1. 每个需要页面的请求（跳过静态资源与 /health）确保会话里有一个随机令牌，并放进
 *      session 属性 csrfToken，页面表单以隐藏字段 csrfToken 回传；
 *   2. 所有会改变状态的请求（POST / PUT / DELETE / PATCH）必须携带与 session 中一致的令牌，
 *      缺失或不一致直接 403，转发错误页，不进入任何 Servlet / Service，更不会改数据；
 *   3. 令牌用 SecureRandom 生成（32 字节，URL 安全 Base64），比较用 MessageDigest.isEqual
 *      做等时比较，避免按字节短路带来的时序侧信道。
 *
 * 为什么放 Filter 而不是 BaseServlet：登录页的 POST /login 与退出不经过 BaseServlet，
 * 放过滤器里所有入口一视同仁，新加 Servlet 也不会漏。
 */
public class CsrfFilter implements Filter {

    /** 令牌在 Session 中的属性名，也是表单隐藏字段名与请求参数名。 */
    public static final String TOKEN_NAME = "csrfToken";

    /** 令牌校验失败时的提示文案，页面与测试共用同一常量，避免两边各写一份。 */
    public static final String FAILURE_MESSAGE = "表单校验失败：安全令牌缺失或已过期，请返回上一页刷新后重试";

    private static final int TOKEN_BYTES = 32;
    private static final SecureRandom RANDOM = new SecureRandom();

    @Override
    public void init(FilterConfig config) {
        // 无需初始化参数
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if (!(request instanceof HttpServletRequest) || !(response instanceof HttpServletResponse)) {
            chain.doFilter(request, response);
            return;
        }
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;

        // 静态资源与健康检查不需要令牌；其余请求（含登录页）都确保会话里有令牌
        String path = req.getRequestURI().substring(req.getContextPath().length());
        if (path.startsWith("/css/") || "/health".equals(path) || "/favicon.ico".equals(path)) {
            chain.doFilter(request, response);
            return;
        }

        HttpSession session = req.getSession(true);
        String token = (String) session.getAttribute(TOKEN_NAME);
        if (token == null) {
            token = newToken();
            session.setAttribute(TOKEN_NAME, token);
        }
        req.setAttribute(TOKEN_NAME, token);

        if (isStateChanging(req.getMethod())) {
            String submitted = req.getParameter(TOKEN_NAME);
            if (submitted == null || !tokenMatches(token, submitted)) {
                resp.setStatus(HttpServletResponse.SC_FORBIDDEN);
                req.setAttribute("error", FAILURE_MESSAGE);
                req.getRequestDispatcher("/WEB-INF/views/error.jsp").forward(req, resp);
                return;
            }
        }
        chain.doFilter(request, response);
    }

    @Override
    public void destroy() {
        // 无需释放资源
    }

    /** 只放行幂等方法；状态变更方法一律要求令牌。 */
    private boolean isStateChanging(String method) {
        return "POST".equalsIgnoreCase(method)
                || "PUT".equalsIgnoreCase(method)
                || "DELETE".equalsIgnoreCase(method)
                || "PATCH".equalsIgnoreCase(method);
    }

    private boolean tokenMatches(String expected, String submitted) {
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                submitted.getBytes(StandardCharsets.UTF_8));
    }

    private String newToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
