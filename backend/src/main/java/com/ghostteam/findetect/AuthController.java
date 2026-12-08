package com.ghostteam.findetect;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1")
@Transactional
public class AuthController {
    record Register(@NotBlank @Size(max=50) String name, @NotBlank @Email @Size(max=254) String email,
                    @NotNull @Size(min=8,max=128) @Pattern(regexp="(?s)(?=.*\\p{L})(?=.*\\p{Nd}).*") String password,
                    @NotNull UUID requestId, @NotNull @Pattern(regexp="[0-9]{6}") String code) {}
    record Login(@NotBlank @Email @Size(max=254) String email, @NotNull @Size(max=128) String password) {}
    record Refresh(@NotBlank @Size(max=128) String refreshToken) {}
    record Rename(@NotBlank @Size(max=50) String name) {}
    record User(UUID id, String email, String name, Instant createdAt) {}
    record Tokens(String accessToken, String refreshToken, long expiresIn) {}
    record Result(User user, Tokens tokens) {}

    private final JdbcTemplate db;
    private final Secrets secrets = new Secrets();
    private final String dummyHash = secrets.hashPassword(secrets.token());

    private final RegistrationCodes codes;
    public AuthController(JdbcTemplate db, RegistrationCodes codes) { this.db = db; this.codes = codes; }

    @Transactional(noRollbackFor=PasswordError.class)
    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    public Result register(@Valid @RequestBody Register input) {
        UUID id = UUID.randomUUID();
        String email = email(input.email());
        String name = input.name().strip();
        codes.consume(email, input.requestId(), input.code());
        Instant createdAt;
        try {
            createdAt = db.queryForObject("INSERT INTO users(id,email,name,password_hash) VALUES(?,?,?,?) RETURNING created_at",
                    (rs, i) -> rs.getObject(1, OffsetDateTime.class).toInstant(),
                    id, email, name, secrets.hashPassword(input.password()));
        } catch (DuplicateKeyException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
        User user = new User(id, email, name, createdAt);
        return new Result(user, issue(user.id()));
    }

    @PostMapping("/auth/login")
    public Result login(@Valid @RequestBody Login input) {
        var rows = db.queryForList("SELECT id,email,name,password_hash,created_at FROM users WHERE email=? FOR UPDATE", email(input.email()));
        String hash = rows.isEmpty() ? dummyHash : (String) rows.get(0).get("password_hash");
        if (!secrets.verifyPassword(input.password(), hash) || rows.isEmpty()) throw unauthorized();
        var row = rows.get(0);
        User user = new User((UUID) row.get("id"), (String) row.get("email"), (String) row.get("name"),
                ((java.sql.Timestamp) row.get("created_at")).toInstant());
        return new Result(user, issue(user.id()));
    }

    @PostMapping("/auth/refresh")
    public Tokens refresh(@Valid @RequestBody Refresh input) {
        String hash = secrets.digest(input.refreshToken());
        lockSessionOwner(hash);
        var previous = db.queryForList("""
                SELECT rotation_nonce, greatest(1, floor(extract(epoch FROM access_until-clock_timestamp())))::bigint AS seconds
                FROM sessions WHERE previous_refresh_hash=? AND previous_refresh_until>clock_timestamp()
                """, hash);
        if (!previous.isEmpty()) {
            var row = previous.get(0);
            return rotatedTokens(input.refreshToken(), (String) row.get("rotation_nonce"),
                    ((Number) row.get("seconds")).longValue());
        }

        String nonce = secrets.token();
        Tokens pair = rotatedTokens(input.refreshToken(), nonce, 900);
        int updated = db.update("""
                UPDATE sessions SET access_hash=?, refresh_hash=?, access_until=clock_timestamp()+interval '15 minutes',
                    refresh_until=clock_timestamp()+interval '30 days', previous_refresh_hash=refresh_hash,
                    previous_refresh_until=least(refresh_until, clock_timestamp()+interval '5 minutes'), rotation_nonce=?
                WHERE refresh_hash=? AND refresh_until>clock_timestamp()
                """, secrets.digest(pair.accessToken()), secrets.digest(pair.refreshToken()), nonce, hash);
        if (updated != 1) throw unauthorized();
        return pair;
    }

    @PostMapping("/auth/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody Refresh input) {
        String hash = secrets.digest(input.refreshToken());
        lockSessionOwner(hash);
        db.update("""
                DELETE FROM sessions WHERE refresh_hash=?
                OR (previous_refresh_hash=? AND previous_refresh_until>clock_timestamp())
                """, hash, hash);
    }

    private void lockSessionOwner(String hash) {
        db.queryForList("""
                SELECT id FROM users WHERE id IN (
                    SELECT user_id FROM sessions WHERE refresh_hash=? OR previous_refresh_hash=?
                ) FOR UPDATE
                """, hash, hash);
    }

    private Tokens rotatedTokens(String previous, String nonce, long expiresIn) {
        return new Tokens(secrets.rotatedToken(previous, nonce, "access"),
                secrets.rotatedToken(previous, nonce, "refresh"), expiresIn);
    }

    @GetMapping("/me")
    public User me(@RequestHeader(value="Authorization",required=false) String header) {
        return profile(owner(header));
    }

    @PatchMapping("/me")
    public User rename(@RequestHeader(value="Authorization",required=false) String header, @Valid @RequestBody Rename input) {
        UUID id = owner(header);
        db.update("UPDATE users SET name=? WHERE id=?", input.name().strip(), id);
        return profile(id);
    }

    @DeleteMapping("/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@RequestHeader(value="Authorization",required=false) String header) {
        UUID id = owner(header);
        String email = db.queryForList("SELECT email FROM users WHERE id=?", String.class, id).stream()
                .findFirst().orElseThrow(AuthController::unauthorized);
        // Password recovery and registration take these locks before changing email-linked rows.
        db.queryForList("SELECT pg_advisory_xact_lock(hashtextextended(?,0))", email);
        db.queryForList("SELECT pg_advisory_xact_lock(hashtextextended(?,2))", email);
        db.queryForList("SELECT id FROM users WHERE id=? FOR UPDATE", id);
        owner(header);
        db.update("DELETE FROM registration_codes WHERE email=?", email);
        db.update("DELETE FROM registration_failures WHERE email=?", email);
        db.update("DELETE FROM password_attempts WHERE email=?", email);
        db.update("DELETE FROM password_requests WHERE email=?", email);
        db.update("DELETE FROM password_mail WHERE email=?", email);
        db.update("DELETE FROM users WHERE id=?", id);
    }

    UUID owner(String header) {
        if (header == null || !header.startsWith("Bearer ") || header.length()>140) throw unauthorized();
        return db.queryForList("SELECT user_id FROM sessions WHERE access_hash=? AND access_until>now()",
                UUID.class, secrets.digest(header.substring(7))).stream().findFirst().orElseThrow(AuthController::unauthorized);
    }

    private User profile(UUID id) {
        return db.queryForObject("SELECT id,email,name,created_at FROM users WHERE id=?", (rs,i) ->
                new User(id,rs.getString("email"),rs.getString("name"),
                        rs.getObject("created_at", OffsetDateTime.class).toInstant()),id);
    }

    private Tokens issue(UUID id) {
        Tokens pair = new Tokens(secrets.token(), secrets.token(), 900);
        db.update("DELETE FROM sessions WHERE user_id=? AND refresh_until<=now()", id);
        db.update("""
                INSERT INTO sessions(access_hash,refresh_hash,user_id,access_until,refresh_until)
                VALUES(?,?,?,now()+interval '15 minutes',now()+interval '30 days')
                """,secrets.digest(pair.accessToken()),secrets.digest(pair.refreshToken()),id);
        return pair;
    }

    private static String email(String value) { return value.strip().toLowerCase(Locale.ROOT); }
    private static ResponseStatusException unauthorized() { return new ResponseStatusException(HttpStatus.UNAUTHORIZED); }
}