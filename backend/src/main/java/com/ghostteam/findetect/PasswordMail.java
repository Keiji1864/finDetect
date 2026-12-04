package com.ghostteam.findetect;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.*;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class PasswordMail {
    private final JdbcTemplate db;
    private final TransactionTemplate tx;
    private final boolean enabled;
    private final String from;
    private final byte[] key;
    private final JavaMailSenderImpl sender=new JavaMailSenderImpl();
    private final SecureRandom random=new SecureRandom();

    public PasswordMail(JdbcTemplate db,TransactionTemplate tx,
            @Value("${findetect.mail.enabled:false}") boolean enabled,
            @Value("${findetect.mail.host:}") String host,
            @Value("${findetect.mail.port:587}") int port,
            @Value("${findetect.mail.username:}") String username,
            @Value("${findetect.mail.password:}") String password,
            @Value("${findetect.mail.from:}") String from,
            @Value("${findetect.mail.key:}") String encodedKey) {
        this.db=db;
        this.tx=tx;
        this.enabled=enabled;
        this.from=from;
        this.key=encodedKey.isBlank() ? new byte[0] : Base64.getDecoder().decode(encodedKey);
        if (enabled && (key.length!=32 || host.isBlank() || username.isBlank() || password.isBlank() || from.isBlank()))
            throw new IllegalStateException("Configure MAIL_HOST, MAIL_USERNAME, MAIL_PASSWORD, MAIL_FROM and MAIL_ENCRYPTION_KEY");
        sender.setHost(host);
        sender.setPort(port);
        sender.setUsername(username);
        sender.setPassword(password);
        sender.setDefaultEncoding("UTF-8");
        var props=sender.getJavaMailProperties();
        props.setProperty("mail.smtp.auth","true");
        props.setProperty("mail.smtp.starttls.enable","true");
        props.setProperty("mail.smtp.starttls.required","true");
        props.setProperty("mail.smtp.ssl.checkserveridentity","true");
        props.setProperty("mail.smtp.connectiontimeout","5000");
        props.setProperty("mail.smtp.timeout","5000");
        props.setProperty("mail.smtp.writetimeout","5000");
    }

    boolean enabled() { return enabled; }

    String codeHash(UUID request,String code) {
        try {
            Mac mac=Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key,"HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal((request+":"+code).getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) { throw new IllegalStateException("Cannot protect recovery code"); }
    }

    void enqueue(UUID user,String email,String subject,String body,int lifetime) {
        db.update("INSERT INTO password_mail(user_id,email,subject,encrypted_body,expires_at) VALUES(?,?,?,?,now()+?*interval '1 second')",
                user,email,subject,encrypt(body),lifetime);
    }

    @Scheduled(fixedDelay=5000)
    public void deliver() {
        if (!enabled) return;
        for (int i=0;i<10;i++) {
            Boolean delivered=tx.execute(status -> {
                var rows=db.queryForList("SELECT * FROM password_mail WHERE next_attempt<=now() AND expires_at>now() ORDER BY id LIMIT 1 FOR UPDATE SKIP LOCKED");
                if (rows.isEmpty()) return false;
                var row=rows.get(0);
                try {
                    var mime=sender.createMimeMessage();
                    var message=new MimeMessageHelper(mime,true,"UTF-8");
                    message.setFrom(from);
                    message.setTo(row.get("email").toString());
                    message.setSubject(row.get("subject").toString());
                    String plain=decrypt(row.get("encrypted_body").toString());
                    message.setText(plain,MailTemplate.render(row.get("subject").toString(),plain));
                    sender.send(mime);
                    db.update("DELETE FROM password_mail WHERE id=?",row.get("id"));
                } catch (Exception ex) {
                    // SMTP exceptions may contain credentials, recipient addresses or message content.
                    db.update("UPDATE password_mail SET attempts=attempts+1,next_attempt=now()+interval '30 seconds' WHERE id=?",row.get("id"));
                    org.slf4j.LoggerFactory.getLogger(PasswordMail.class).warn("Password email delivery failed; retry scheduled");
                }
                return true;
            });
            if (!Boolean.TRUE.equals(delivered)) break;
        }
    }

    @Scheduled(fixedDelay=3600000)
    public void cleanup() {
        db.update("DELETE FROM registration_codes WHERE created_at<now()-interval '2 hours'");
        db.update("DELETE FROM registration_failures WHERE created_at<now()-interval '1 hour'");
        db.update("DELETE FROM password_mail WHERE expires_at<=now()");
        db.update("DELETE FROM password_grants WHERE expires_at<=now()");
        db.update("DELETE FROM password_requests WHERE created_at<now()-interval '2 hours'");
        db.update("DELETE FROM password_attempts WHERE created_at<now()-interval '1 hour'");
        db.update("DELETE FROM sessions WHERE refresh_until<=now()");
        db.update("DELETE FROM api_rate_events WHERE created_at<now()-interval '2 hours'");
    }

    private String encrypt(String body) {
        try {
            byte[] iv=new byte[12];
            random.nextBytes(iv);
            var cipher=Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,iv));
            return Base64.getEncoder().encodeToString(iv)+":"+Base64.getEncoder().encodeToString(cipher.doFinal(body.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) { throw new IllegalStateException("Cannot encrypt password email"); }
    }

    private String decrypt(String value) throws Exception {
        String[] parts=value.split(":",2);
        var cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,Base64.getDecoder().decode(parts[0])));
        return new String(cipher.doFinal(Base64.getDecoder().decode(parts[1])),StandardCharsets.UTF_8);
    }
}
