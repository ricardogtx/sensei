package dev.sensei.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.util.Locale;
import java.util.Set;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Defends the loopback-only app against other websites open in the same browser:
 * <ul>
 *   <li><b>DNS rebinding</b>: the Host header must be a loopback name, otherwise 421.</li>
 *   <li><b>Cross-site requests</b>: state-changing requests must carry an Origin (or Referer)
 *       equal to our own origin, otherwise 403. This is on top of Spring Security's CSRF token.</li>
 * </ul>
 *
 * @author ricardogtx
 */
public class LocalRequestFilter extends OncePerRequestFilter {

    private static final Set<String> LOOPBACK_HOSTS = Set.of("localhost", "127.0.0.1", "[::1]", "::1");
    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String host = hostWithoutPort(request.getHeader("Host"));
        if (host == null || !LOOPBACK_HOSTS.contains(host)) {
            reject(response, 421, "Misdirected request");
            return;
        }
        if (!SAFE_METHODS.contains(request.getMethod().toUpperCase(Locale.ROOT)) && !sameOrigin(request)) {
            reject(response, HttpServletResponse.SC_FORBIDDEN, "Cross-origin request refused");
            return;
        }
        chain.doFilter(request, response);
    }

    /** Writes the status directly (no error dispatch, which would turn it into a login redirect). */
    private static void reject(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("text/plain;charset=UTF-8");
        response.getWriter().write(message);
    }

    static String hostWithoutPort(String hostHeader) {
        if (hostHeader == null || hostHeader.isBlank()) {
            return null;
        }
        String h = hostHeader.trim().toLowerCase(Locale.ROOT);
        if (h.startsWith("[")) {
            int end = h.indexOf(']');
            return end > 0 ? h.substring(0, end + 1) : null;
        }
        int colon = h.indexOf(':');
        return colon >= 0 ? h.substring(0, colon) : h;
    }

    static boolean sameOrigin(HttpServletRequest request) {
        String source = request.getHeader("Origin");
        if (source == null || source.isBlank() || "null".equals(source)) {
            source = request.getHeader("Referer");
        }
        if (source == null || source.isBlank()) {
            return false;
        }
        try {
            URI uri = URI.create(source.trim());
            String expectedHost = hostWithoutPort(request.getHeader("Host"));
            String sourceHost = uri.getHost() == null ? null : uri.getHost().toLowerCase(Locale.ROOT);
            if (sourceHost != null && sourceHost.contains(":") && !sourceHost.startsWith("[")) {
                sourceHost = "[" + sourceHost + "]";
            }
            int sourcePort = uri.getPort() == -1 ? defaultPort(uri.getScheme()) : uri.getPort();
            return expectedHost != null && expectedHost.equals(sourceHost)
                    && sourcePort == request.getServerPort()
                    && request.getScheme().equalsIgnoreCase(uri.getScheme());
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static int defaultPort(String scheme) {
        return "https".equalsIgnoreCase(scheme) ? 443 : 80;
    }
}
