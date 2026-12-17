package com.scholarfinder.gateway.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * R6 / ISP-06 (and R1 for sign-in): fixed-window request limits per client address.
 * Authentication endpoints get a much stricter limit to slow down password guessing.
 * Limits are kept in memory per gateway instance; see the action plan for the move to Redis.
 */
@Component
public class RateLimitFilter implements GlobalFilter, Ordered {

    private static final Logger AUDIT = LoggerFactory.getLogger("SECURITY_AUDIT");
    private static final long WINDOW_MILLIS = 60_000L;
    private static final int MAX_TRACKED_CLIENTS = 50_000;

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final int generalLimit;
    private final int authLimit;

    public RateLimitFilter(@Value("${RATE_LIMIT_PER_MINUTE:120}") int generalLimit,
                           @Value("${AUTH_RATE_LIMIT_PER_MINUTE:10}") int authLimit) {
        this.generalLimit = generalLimit;
        this.authLimit = authLimit;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();
        boolean sensitiveAuth = path.startsWith("/api/auth/login")
                || path.startsWith("/api/auth/register")
                || path.startsWith("/api/auth/forgot-password")
                || path.startsWith("/api/auth/reset-password")
                || path.startsWith("/api/auth/students/");
        int limit = sensitiveAuth ? authLimit : generalLimit;
        String key = (sensitiveAuth ? "auth:" : "api:") + clientAddress(request);

        if (windows.size() > MAX_TRACKED_CLIENTS) {
            long now = System.currentTimeMillis();
            windows.entrySet().removeIf(e -> now - e.getValue().start > WINDOW_MILLIS);
        }

        Window window = windows.compute(key, (k, w) -> {
            long now = System.currentTimeMillis();
            if (w == null || now - w.start > WINDOW_MILLIS) {
                return new Window(now, 1);
            }
            return new Window(w.start, w.count + 1);
        });

        if (window.count > limit) {
            AUDIT.warn("event=RATE_LIMITED path={} bucket={}", path.replaceAll("[\\r\\n]", "_"),
                    sensitiveAuth ? "auth" : "api");
            exchange.getResponse().setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
            exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
            exchange.getResponse().getHeaders().set("Retry-After", "60");
            byte[] body = "{\"success\":false,\"message\":\"Too many requests. Please try again later.\"}"
                    .getBytes(StandardCharsets.UTF_8);
            return exchange.getResponse().writeWith(Mono.just(exchange.getResponse().bufferFactory().wrap(body)));
        }
        return chain.filter(exchange);
    }

    private static String clientAddress(ServerHttpRequest request) {
        InetSocketAddress remote = request.getRemoteAddress();
        if (remote == null || remote.getAddress() == null) {
            return "unknown";
        }
        return remote.getAddress().getHostAddress();
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }

    private record Window(long start, int count) {
    }
}
