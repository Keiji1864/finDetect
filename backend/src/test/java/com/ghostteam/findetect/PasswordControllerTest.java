package com.ghostteam.findetect;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

class PasswordControllerTest {
    private final JdbcTemplate db=mock(JdbcTemplate.class);
    private final PlatformTransactionManager transactions=mock(PlatformTransactionManager.class);
    private final AuthController auth=mock(AuthController.class);
    private final PasswordMail mail=mock(PasswordMail.class);
    private final UUID user=UUID.randomUUID();
    private final UUID request=UUID.randomUUID();
    private final String email="test@example.org";
    private final Secrets secrets=new Secrets();
    private PasswordController controller;

    @BeforeEach void setup() {
        when(transactions.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        when(mail.enabled()).thenReturn(true);
        when(auth.owner("Bearer test")).thenReturn(user);
        when(db.queryForList("SELECT email FROM users WHERE id=?",String.class,user)).thenReturn(List.of(email));
        controller=new PasswordController(db,new TransactionTemplate(transactions),auth,mail);
    }

    @Test void wrongCurrentPasswordKeepsSessions() {
        when(db.queryForObject("SELECT password_hash FROM users WHERE id=?",String.class,user))
                .thenReturn(secrets.hashPassword("current-pass"));
        PasswordError error=assertThrows(PasswordError.class,()->controller.change("Bearer test",
                new PasswordController.Change("wrong-pass","new-password")));
        assertEquals("CURRENT_PASSWORD_INVALID",error.code);
        assertEquals(403,error.status);
        verify(db,never()).update("DELETE FROM sessions WHERE user_id=?",user);
    }

    @Test void successfulChangeRevokesAllSessionsAndRecoveryGrants() {
        when(db.queryForObject("SELECT password_hash FROM users WHERE id=?",String.class,user))
                .thenReturn(secrets.hashPassword("current-pass"));
        controller.change("Bearer test",new PasswordController.Change("current-pass","new-password"));
        verify(db).update("DELETE FROM sessions WHERE user_id=?",user);
        verify(db).update("DELETE FROM password_grants WHERE user_id=?",user);
        verify(db).update("UPDATE password_requests SET consumed=true WHERE user_id=?",user);
        verify(transactions).commit(any());
        verify(transactions,never()).rollback(any());
    }

    @Test void samePasswordKeepsSessions() {
        when(db.queryForObject("SELECT password_hash FROM users WHERE id=?",String.class,user))
                .thenReturn(secrets.hashPassword("current-pass"));
        PasswordError error=assertThrows(PasswordError.class,()->controller.change("Bearer test",
                new PasswordController.Change("current-pass","current-pass")));
        assertEquals("NEW_PASSWORD_SAME_AS_OLD",error.code);
        verify(db,never()).update("DELETE FROM sessions WHERE user_id=?",user);
    }

    @Test void invalidCodeCommitsAttemptEvenThoughHttpRequestFails() {
        challenge(0);
        PasswordError error=assertThrows(PasswordError.class,()->controller.verify(
                new PasswordController.Verify(request,"000001")));
        assertEquals("RESET_CODE_INVALID",error.code);
        verify(db).update("INSERT INTO password_attempts(email) VALUES(?)",email);
        verify(transactions).commit(any());
        verify(transactions,never()).rollback(any());
    }

    @Test void fifthInvalidAttemptReturns429AndPersistsAttempt() {
        challenge(4);
        PasswordError error=assertThrows(PasswordError.class,()->controller.verify(
                new PasswordController.Verify(request,"000001")));
        assertEquals(429,error.status);
        assertEquals(600,error.retry);
        verify(db).update("INSERT INTO password_attempts(email) VALUES(?)",email);
        verify(transactions).commit(any());
    }

    @Test void consumedCodeCannotIssueAnotherGrant() {
        challenge(0);
        when(db.queryForList("SELECT *,expires_at<=now() AS expired FROM password_requests WHERE id=?",request))
                .thenReturn(List.of(Map.of("consumed",true,"expired",false,"code_hash","expected","user_id",user)));
        PasswordError error=assertThrows(PasswordError.class,()->controller.verify(
                new PasswordController.Verify(request,"000001")));
        assertEquals("RESET_CODE_INVALID",error.code);
        verify(db,never()).update("UPDATE password_requests SET consumed=true WHERE id=?",request);
    }

    @Test void disabledMailDoesNotAcceptRecoveryRequest() {
        when(mail.enabled()).thenReturn(false);
        PasswordError error=assertThrows(PasswordError.class,()->controller.request(new PasswordController.Request(email)));
        assertEquals(503,error.status);
        verifyNoInteractions(db);
    }

    private void challenge(int attempts) {
        when(db.queryForList("SELECT email FROM password_requests WHERE id=?",String.class,request)).thenReturn(List.of(email));
        when(db.queryForObject("SELECT count(*) FROM password_attempts WHERE email=? AND created_at>now()-interval '10 minutes'",
                Integer.class,email)).thenReturn(attempts);
        when(db.queryForList("SELECT *,expires_at<=now() AS expired FROM password_requests WHERE id=?",request))
                .thenReturn(List.of(Map.of("consumed",false,"expired",false,"code_hash","expected","user_id",user)));
        when(mail.codeHash(request,"000001")).thenReturn("wrong");
    }
}
