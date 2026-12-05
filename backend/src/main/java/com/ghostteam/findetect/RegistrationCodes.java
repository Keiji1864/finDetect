package com.ghostteam.findetect;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import java.security.SecureRandom;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/api/v1/auth/register")
public class RegistrationCodes {
    static final String SUBJECT = "Подтвердите почту для FinDetect";
    private final JdbcTemplate db;
    private final PasswordMail mail;
    private final SecureRandom random = new SecureRandom();

    public RegistrationCodes(JdbcTemplate db, PasswordMail mail) {
        this.db=db;
        this.mail=mail;
    }
    record Address(@NotBlank @Email @Size(max=254) String email) {}
    record Challenge(UUID requestId) {}

    @PostMapping("/code")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Transactional
    public Challenge send(@Valid @RequestBody Address input) {
        if (!mail.enabled()) throw new PasswordError("SERVICE_UNAVAILABLE",503,0);
        String email=input.email().strip().toLowerCase(Locale.ROOT);
        lock(email);
        if (count("SELECT count(*) FROM users WHERE email=?",email)>0)
            throw new PasswordError("EMAIL_TAKEN",409,0);
        if (count("SELECT count(*) FROM registration_codes WHERE email=? AND created_at>now()-interval '1 minute'",email)>0)
            throw new PasswordError("RATE_LIMITED",429,60);
        if (count("SELECT count(*) FROM registration_codes WHERE email=? AND created_at>now()-interval '1 hour'",email)>=5)
            throw new PasswordError("RATE_LIMITED",429,3600);
        UUID id=UUID.randomUUID();
        String code=String.format(Locale.ROOT,"%06d",random.nextInt(1000000));
        db.update("UPDATE registration_codes SET consumed=true WHERE email=? AND NOT consumed",email);
        db.update("DELETE FROM password_mail WHERE email=? AND subject=?",email,SUBJECT);
        db.update("INSERT INTO registration_codes(id,email,code_hash) VALUES(?,?,?)",id,email,mail.codeHash(id,code));
        mail.enqueue(null,email,SUBJECT,"Ваш код регистрации: "+code+". Он действует 10 минут. Если вы не создавали аккаунт, проигнорируйте письмо.",600);
        return new Challenge(id);
    }

    // Runs inside the same transaction that creates the user and issues the tokens.
    void consume(String email, UUID id, String code) {
        lock(email);
        if (count("SELECT count(*) FROM registration_failures WHERE email=? AND created_at>now()-interval '10 minutes'",email)>=5)
            throw new PasswordError("RATE_LIMITED",429,600);
        var hashes=db.queryForList("SELECT code_hash FROM registration_codes WHERE email=? AND id=? AND NOT consumed AND created_at>now()-interval '10 minutes'",String.class,email,id);
        if (hashes.isEmpty()) throw new PasswordError("REGISTRATION_CODE_INVALID",400,0);
        if (!java.security.MessageDigest.isEqual(hashes.get(0).getBytes(java.nio.charset.StandardCharsets.US_ASCII),
                mail.codeHash(id,code).getBytes(java.nio.charset.StandardCharsets.US_ASCII))) {
            db.update("INSERT INTO registration_failures(email) VALUES(?)",email);
            throw new PasswordError("REGISTRATION_CODE_INVALID",400,0);
        }
        db.update("UPDATE registration_codes SET consumed=true WHERE id=?",id);
        db.update("DELETE FROM password_mail WHERE email=? AND subject=?",email,SUBJECT);
    }

    private void lock(String email) {
        db.queryForList("SELECT pg_advisory_xact_lock(hashtextextended(?,2))",email);
    }
    private int count(String sql,String email) { return db.queryForObject(sql,Integer.class,email); }
}
