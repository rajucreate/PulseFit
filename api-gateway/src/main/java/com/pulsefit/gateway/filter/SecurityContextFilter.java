package com.pulsefit.gateway.filter;

import com.pulsefit.gateway.security.JwtTokenValidator;
import com.pulsefit.gateway.security.TokenRevocationValidator;
import io.jsonwebtoken.Claims;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

@Component
public class SecurityContextFilter implements WebFilter, Ordered {

  private final JwtTokenValidator jwtTokenValidator;
  private final TokenRevocationValidator revocationService;

  public SecurityContextFilter(
      JwtTokenValidator jwtTokenValidator, TokenRevocationValidator revocationService) {
    this.jwtTokenValidator = jwtTokenValidator;
    this.revocationService = revocationService;
  }

  @Override
  public int getOrder() {
    return -100;
  }

  @Override
  public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
    ServerHttpRequest request = exchange.getRequest();
    String path = request.getURI().getPath();
    HttpMethod method = request.getMethod();

    // 1. Sanitize incoming request by stripping client-supplied identity headers
    ServerHttpRequest.Builder requestBuilder =
        request.mutate()
            .headers(
                httpHeaders -> {
                  httpHeaders.remove("X-User-Id");
                  httpHeaders.remove("X-User-Role");
                  httpHeaders.remove("X-Member-Id");
                  httpHeaders.remove("X-Caller-Service");
                });

    // Browser preflight has no bearer token. Let the gateway CORS config answer it.
    if (HttpMethod.OPTIONS.equals(method)) {
      return chain.filter(exchange.mutate().request(requestBuilder.build()).build());
    }

    // 2. Check if route is explicitly public
    if (isPublicRoute(path, method)) {
      return chain.filter(exchange.mutate().request(requestBuilder.build()).build());
    }

    // 3. Extract and validate Bearer token
    String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
    if (authHeader == null || !authHeader.startsWith("Bearer ")) {
      return onError(exchange, HttpStatus.UNAUTHORIZED, "AUTH_MISSING_TOKEN", "Missing or malformed Authorization header.");
    }

    String token = authHeader.substring(7).trim();
    Claims claims;
    try {
      claims = jwtTokenValidator.validateAndExtractClaims(token);
    } catch (Exception e) {
      return onError(exchange, HttpStatus.UNAUTHORIZED, "AUTH_INVALID_TOKEN", "Invalid or expired token: " + e.getMessage());
    }

    Long userId = Long.valueOf(claims.getSubject());
    String role = claims.get("role", String.class);
    Number verNum = claims.get("ver", Number.class);
    Long tokenVersion = verNum != null ? verNum.longValue() : 1L;

    Long memberId = null;
    if (claims.get("memberId") != null) {
      memberId = ((Number) claims.get("memberId")).longValue();
    }

    // 4. Token Revocation & Status Check (Fail-Closed)
    final Long finalMemberId = memberId;
    return revocationService
        .isTokenActive(userId, tokenVersion)
        .flatMap(
            isActive -> {
              if (!isActive) {
                return onError(
                    exchange,
                    HttpStatus.UNAUTHORIZED,
                    "AUTH_TOKEN_REVOKED",
                    "Token has been revoked or user account is disabled.");
              }

              if (Boolean.TRUE.equals(claims.get("mustChangePassword", Boolean.class))
                  && !allowedDuringPasswordChange(path, method)) {
                return onError(
                    exchange,
                    HttpStatus.FORBIDDEN,
                    "PASSWORD_CHANGE_REQUIRED",
                    "Change your password before continuing.");
              }

              // 5. Gateway Route Authorization
              if (!isAuthorized(path, method, role)) {
                return onError(
                    exchange,
                    HttpStatus.FORBIDDEN,
                    "AUTH_FORBIDDEN",
                    "Access denied: Role " + role + " is not authorized for " + method + " " + path);
              }

              // 6. Inject verified identity headers and proceed downstream
              requestBuilder.header("X-User-Id", userId.toString());
              requestBuilder.header("X-User-Role", role);
              requestBuilder.header("X-Caller-Service", "api-gateway");
              if (finalMemberId != null) {
                requestBuilder.header("X-Member-Id", finalMemberId.toString());
              }

              return chain.filter(exchange.mutate().request(requestBuilder.build()).build());
            });
  }

  private boolean isPublicRoute(String path, HttpMethod method) {
    if (path.equals("/actuator/health")
        || path.startsWith("/actuator/health/")
        || path.equals("/actuator/info")) {
      return true;
    }
    if (path.startsWith("/api/auth/register")
        || path.startsWith("/api/auth/login")
        || path.startsWith("/api/auth/password/")
        || path.startsWith("/api/auth/invitations/preview")
        || path.startsWith("/api/auth/invitations/accept")) {
      return true;
    }
    if (HttpMethod.GET.equals(method) && (path.equals("/api/plans") || path.startsWith("/api/plans/"))) {
      return true;
    }
    return false;
  }

  private boolean isAuthorized(String path, HttpMethod method, String role) {
    // Service-to-service routes are called directly, not through the public gateway.
    if (path.contains("/internal")) {
      return false;
    }

    if ("TRAINEE".equalsIgnoreCase(role)) {
      return traineeAllowed(path, method);
    }

    // Admin only routes
    if (path.startsWith("/api/auth/users")
        || path.startsWith("/api/auth/invitations")
        || path.startsWith("/api/auth/audit-logs")
    if (path.startsWith("/api/auth/users")
        || path.startsWith("/api/auth/invitations")
        || path.startsWith("/api/auth/audit-logs")
        || path.startsWith("/api/auth/member-invitations")
        || path.startsWith("/api/reports/analytics")
        || (path.startsWith("/api/plans") && !HttpMethod.GET.equals(method))
        || (HttpMethod.DELETE.equals(method) && (path.startsWith("/api/members/") || path.startsWith("/api/subscriptions/")))) {
      return "ADMIN".equalsIgnoreCase(role);
    }

    boolean desk = "STAFF".equalsIgnoreCase(role) || "ADMIN".equalsIgnoreCase(role);
    if (path.startsWith("/api/services")) {
      return desk || "MEMBER".equalsIgnoreCase(role) || "TRAINEE".equalsIgnoreCase(role);
    }
    if (path.startsWith("/api/reports")) {
      return desk;
    }
    if (path.startsWith("/api/facilities") && !HttpMethod.GET.equals(method)) {
      return desk;
    }
    if (path.startsWith("/api/trainers")
        && !HttpMethod.GET.equals(method)
        && !path.matches("/api/trainers/\\d+/members/\\d+")) {
      return desk;
    }
    if ((HttpMethod.POST.equals(method) || HttpMethod.DELETE.equals(method))
        && path.matches("/api/trainers/\\d+/members/\\d+")) {
      return desk;
    }
    if (HttpMethod.GET.equals(method) && path.matches("/api/trainers/\\d+/members")) {
      return desk;
    }
    if (HttpMethod.POST.equals(method) && path.equals("/api/payments")) {
      return desk;
    }
    if (HttpMethod.POST.equals(method) && path.matches("/api/payments/\\d+/retry")) {
      return desk;
    }
    if (HttpMethod.POST.equals(method) && path.matches("/api/payments/\\d+/refund")) {
      return desk;
    }
    if (HttpMethod.POST.equals(method)
        && path.equals("/api/notifications")
        && !path.startsWith("/api/notifications/internal")) {
      return desk;
    }
    if (HttpMethod.POST.equals(method) && path.matches("/api/notifications/\\d+/retry")) {
      return desk;
    }

    // Staff or Admin routes (bulk listings)
    if (HttpMethod.GET.equals(method)) {
      if (path.equals("/api/members")
          || path.equals("/api/subscriptions")
          || path.equals("/api/attendance")
          || path.equals("/api/payments")
          || path.equals("/api/notifications")) {
        return desk;
      }
    }

    // Front-desk creation of member profiles
    if (HttpMethod.POST.equals(method) && path.equals("/api/members")) {
      return "STAFF".equalsIgnoreCase(role) || "ADMIN".equalsIgnoreCase(role);
    }

    // Member self-service and operations
    return true;
  }

  private boolean allowedDuringPasswordChange(String path, HttpMethod method) {
    if (HttpMethod.POST.equals(method) && "/api/auth/password-change".equals(path)) return true;
    if (HttpMethod.POST.equals(method) && "/api/auth/logout".equals(path)) return true;
    return HttpMethod.GET.equals(method) && "/api/auth/me".equals(path);
  }

  private boolean traineeAllowed(String path, HttpMethod method) {
    if (!HttpMethod.GET.equals(method)) {
      return false;
    }
    if (path.equals("/api/plans") || path.matches("/api/plans/\\d+")) {
      return true;
    }
    if (path.equals("/api/facilities") || path.matches("/api/facilities/\\d+")) {
      return true;
    }
    if (path.equals("/api/trainers/me/roster")) {
      return true;
    }
    if (path.equals("/api/services/status") || path.equals("/api/services/registry")) {
      return true;
    }
    if (path.matches("/api/members/\\d+/subscriptions")) {
      return true;
    }
    if (path.matches("/api/subscriptions/member/\\d+")
        || path.matches("/api/subscriptions/member/\\d+/valid")) {
      return true;
    }
    return path.matches("/api/attendance/member/\\d+");
  }

  private Mono<Void> onError(
      ServerWebExchange exchange, HttpStatus status, String errorCode, String message) {
    ServerHttpResponse response = exchange.getResponse();
    response.setStatusCode(status);
    response.getHeaders().setContentType(MediaType.APPLICATION_JSON);

    String json =
        String.format(
            "{\"timestamp\":\"%s\",\"status\":%d,\"error\":\"%s\",\"code\":\"%s\",\"message\":\"%s\",\"path\":\"%s\"}",
            LocalDateTime.now(),
            status.value(),
            status.getReasonPhrase(),
            errorCode,
            message.replace("\"", "'"),
            exchange.getRequest().getURI().getPath());

    DataBuffer buffer = response.bufferFactory().wrap(json.getBytes(StandardCharsets.UTF_8));
    return response.writeWith(Mono.just(buffer));
  }
}
