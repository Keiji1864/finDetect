package com.ghostteam.findetect;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Component
public class AuthRequestProtection implements HandlerInterceptor, WebMvcConfigurer {
    private final JdbcTemplate db;
    private final TransactionTemplate tx;
    private final Secrets secrets=new Secrets();
    public AuthRequestProtection(JdbcTemplate db,TransactionTemplate tx) {
        this.db=db;
        this.tx=tx;
    }
    @Override public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/api/v1/auth/**");
    }
    @Override public boolean preHandle(HttpServletRequest request,HttpServletResponse response,Object handler) {
        response.setHeader("Cache-Control","no-store");
        if (!"POST".equals(request.getMethod())) return true;
        String path=String.valueOf(request.getAttribute(org.springframework.web.servlet.HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE));
        int window=path.endsWith("/register") ? 3600 : 60;
        int limit=path.endsWith("/register") ? 10 : 30;
        String address=request.getRemoteAddr();
        // Caddy is local and appends the actual peer to X-Forwarded-For.
        if ("127.0.0.1".equals(address) || "0:0:0:0:0:0:0:1".equals(address) || "::1".equals(address)) {
            String forwarded=request.getHeader("X-Forwarded-For");
            if (forwarded!=null) address=forwarded.substring(forwarded.lastIndexOf(',')+1).strip();
        }
        String bucket=secrets.digest(address+":"+path);
        boolean allowed=Boolean.TRUE.equals(tx.execute(status -> {
            db.queryForList("SELECT pg_advisory_xact_lock(hashtextextended(?,1))",bucket);
            int count=db.queryForObject("SELECT count(*) FROM api_rate_events WHERE bucket=? AND created_at>now()-?*interval '1 second'",Integer.class,bucket,window);
            if (count>=limit) return false;
            db.update("INSERT INTO api_rate_events(bucket) VALUES(?)",bucket);
            return true;
        }));
        if (!allowed) throw new PasswordError("RATE_LIMITED",429,window);
        return true;
    }
}
