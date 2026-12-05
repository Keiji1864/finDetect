package com.ghostteam.findetect;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.security.SecureRandom;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth/password")
public class PasswordController {
    record Change(@NotNull @Size(max=128) String currentPassword,
                  @NotNull @Size(min=8,max=128) String newPassword) {}
    record Request(@NotBlank @Email @Size(max=254) String email) {}
    record Verify(@NotNull UUID requestId, @NotNull @Pattern(regexp="[0-9]{6}") String code) {}
    record Complete(@NotNull @Pattern(regexp="[A-Za-z0-9_-]{43}") String resetToken,
                    @NotNull @Size(min=8,max=128) String newPassword) {}
    record Challenge(UUID requestId, int expiresInSeconds, int resendAfterSeconds) {}
    record Grant(String resetToken, int expiresInSeconds) {}
    record Result(Object body, String error, int status, int retry) {
        static Result ok(Object body) { return new Result(body,null,200,0); }
        static Result fail(String code, int status) { return new Result(null,code,status,0); }
    }

    private final JdbcTemplate db;
    private final TransactionTemplate tx;
    private final AuthController auth;
    private final PasswordMail mail;
    private final Secrets secrets = new Secrets();
    private final SecureRandom random = new SecureRandom();

    public PasswordController(JdbcTemplate db, TransactionTemplate tx, AuthController auth, PasswordMail mail) {
        this.db=db;
        this.tx=tx;
        this.auth=auth;
        this.mail=mail;
    }

    @PostMapping("/change")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void change(@RequestHeader(value="Authorization",required=false) String header,
                       @Valid @RequestBody Change input) {
        unwrap(tx.execute(status -> {
            UUID id=auth.owner(header);
            var emails=db.queryForList("SELECT email FROM users WHERE id=?",String.class,id);
            if (emails.isEmpty()) return Result.fail("UNAUTHORIZED",401);
            lockEmail(emails.get(0));
            lockUser(id);
            // Recheck after the lock: another password operation may have revoked this session.
            auth.owner(header);
            String hash=db.queryForObject("SELECT password_hash FROM users WHERE id=?",String.class,id);
            if (!secrets.verifyPassword(input.currentPassword(),hash))
                return Result.fail("CURRENT_PASSWORD_INVALID",403);
            return replace(id,input.newPassword(),hash);
        }));
    }

    @PostMapping("/reset/request")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Challenge request(@Valid @RequestBody Request input) {
        if (!mail.enabled()) throw new PasswordError("SERVICE_UNAVAILABLE",503,0);
        String email=input.email().strip().toLowerCase(Locale.ROOT);
        return (Challenge) unwrap(tx.execute(status -> {
            lockEmail(email);
            int recent=count("SELECT count(*) FROM password_requests WHERE email=? AND created_at>now()-interval '1 hour'",email);
            int cooldown=count("SELECT count(*) FROM password_requests WHERE email=? AND created_at>now()-interval '60 seconds'",email);
            if (recent>=5 || cooldown>0) return new Result(null,"RATE_LIMITED",429,cooldown>0 ? 60 : 3600);
            var users=db.queryForList("SELECT id FROM users WHERE email=?",UUID.class,email);
            UUID user=users.isEmpty() ? null : users.get(0);
            UUID request=UUID.randomUUID();
            String code=String.format(Locale.ROOT,"%06d",random.nextInt(1_000_000));
            db.update("UPDATE password_requests SET consumed=true WHERE email=? AND NOT consumed",email);
            db.update("INSERT INTO password_requests(id,email,user_id,code_hash) VALUES(?,?,?,?)",
                    request,email,user,mail.codeHash(request,code));
            if (user!=null) {
                db.update("DELETE FROM password_mail WHERE user_id=? AND subject=?",user,"Код восстановления FinDetect");
                mail.enqueue(user,email,"Код восстановления FinDetect",
                        "Ваш код восстановления: "+code+". Он действует 10 минут. Если вы не запрашивали код, проигнорируйте письмо.",600);
            }
            return Result.ok(new Challenge(request,600,60));
        }));
    }

    @PostMapping("/reset/verify")
    public Grant verify(@Valid @RequestBody Verify input) {
        if (!mail.enabled()) throw new PasswordError("SERVICE_UNAVAILABLE",503,0);
        return (Grant) unwrap(tx.execute(status -> {
            var emails=db.queryForList("SELECT email FROM password_requests WHERE id=?",String.class,input.requestId());
            if (emails.isEmpty()) return Result.fail("RESET_CODE_INVALID",400);
            String email=emails.get(0);
            lockEmail(email);
            int attempts=count("SELECT count(*) FROM password_attempts WHERE email=? AND created_at>now()-interval '10 minutes'",email);
            if (attempts>=5) return new Result(null,"RATE_LIMITED",429,600);
            var requests=db.queryForList("SELECT *,expires_at<=now() AS expired FROM password_requests WHERE id=?",input.requestId());
            if (requests.isEmpty()) return Result.fail("RESET_CODE_INVALID",400);
            var row=requests.get(0);
            if (Boolean.TRUE.equals(row.get("consumed"))) return Result.fail("RESET_CODE_INVALID",400);
            if (Boolean.TRUE.equals(row.get("expired"))) return Result.fail("RESET_CODE_EXPIRED",400);
            boolean matches=java.security.MessageDigest.isEqual(
                    mail.codeHash(input.requestId(),input.code()).getBytes(java.nio.charset.StandardCharsets.US_ASCII),
                    row.get("code_hash").toString().getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            if (!matches || row.get("user_id")==null) {
                db.update("INSERT INTO password_attempts(email) VALUES(?)",email);
                return attempts>=4 ? new Result(null,"RATE_LIMITED",429,600) : Result.fail("RESET_CODE_INVALID",400);
            }
            UUID id=(UUID)row.get("user_id");
            lockUser(id);
            // Password change can invalidate the challenge while verification waits for this lock.
            if (count("SELECT count(*) FROM password_requests WHERE id=? AND NOT consumed",input.requestId())==0)
                return Result.fail("RESET_CODE_INVALID",400);
            String token=secrets.token();
            db.update("UPDATE password_requests SET consumed=true WHERE id=?",input.requestId());
            db.update("INSERT INTO password_grants(token_hash,user_id) VALUES(?,?)",secrets.digest(token),id);
            return Result.ok(new Grant(token,600));
        }));
    }

    @PostMapping("/reset/complete")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void complete(@Valid @RequestBody Complete input) {
        unwrap(tx.execute(status -> {
            String digest=secrets.digest(input.resetToken());
            var ids=db.queryForList("SELECT user_id FROM password_grants WHERE token_hash=?",UUID.class,digest);
            if (ids.isEmpty()) return Result.fail("RESET_TOKEN_INVALID",400);
            UUID id=ids.get(0);
            var emails=db.queryForList("SELECT email FROM users WHERE id=?",String.class,id);
            if (emails.isEmpty()) return Result.fail("RESET_TOKEN_INVALID",400);
            lockEmail(emails.get(0));
            lockUser(id);
            if (count("SELECT count(*) FROM password_grants WHERE token_hash=? AND expires_at>now()",digest)==0)
                return Result.fail("RESET_TOKEN_INVALID",400);
            String hash=db.queryForObject("SELECT password_hash FROM users WHERE id=?",String.class,id);
            return replace(id,input.newPassword(),hash);
        }));
    }

    private Result replace(UUID id,String password,String hash) {
        if (secrets.verifyPassword(password,hash)) return Result.fail("NEW_PASSWORD_SAME_AS_OLD",400);
        db.update("UPDATE users SET password_hash=? WHERE id=?",secrets.hashPassword(password),id);
        db.update("DELETE FROM sessions WHERE user_id=?",id);
        db.update("DELETE FROM password_grants WHERE user_id=?",id);
        db.update("UPDATE password_requests SET consumed=true WHERE user_id=?",id);
        db.update("DELETE FROM password_mail WHERE user_id=?",id);
        if (mail.enabled()) {
            String email=db.queryForObject("SELECT email FROM users WHERE id=?",String.class,id);
            mail.enqueue(id,email,"Пароль FinDetect изменён",
                    "Пароль вашего аккаунта FinDetect изменён. Все прежние сессии завершены. Если это сделали не вы, восстановите доступ через приложение.",86400);
        }
        return Result.ok(null);
    }

    private void lockEmail(String email) {
        db.queryForList("SELECT pg_advisory_xact_lock(hashtextextended(?,0))",email);
    }
    private void lockUser(UUID id) {
        db.queryForList("SELECT id FROM users WHERE id=? FOR UPDATE",id);
    }
    private int count(String sql,Object... args) { return db.queryForObject(sql,Integer.class,args); }
    private Object unwrap(Result result) {
        if (result.error()!=null) throw new PasswordError(result.error(),result.status(),result.retry());
        return result.body();
    }
}
