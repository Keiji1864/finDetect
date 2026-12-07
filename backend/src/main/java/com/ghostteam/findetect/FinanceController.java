package com.ghostteam.findetect;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatterBuilder;
import java.util.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@RestController
@RequestMapping("/api/v1")
public class FinanceController {
    private record Table(String name, List<String> columns) {
        Table(String name, String fields) { this(name, List.of(fields.split(" "))); }
        String key() { return columns.get(0); }
        String projection() { return String.join(",", columns.stream().map(FinanceController::quote).toList()); }
    }

    private static final List<Table> TABLES = List.of(
            new Table("categories", "id key nameRu nameEn iconId isIncome isArchived legacyEmoji"),
            new Table("accounts", "id name iconId currency initialBalanceMinor modifiedAt includeInForecast createdAt updatedAt deletedAt legacyEmoji"),
            new Table("transactions", "id accountId categoryId amountMinor transactionDate enteredAt modifiedAt comment createdAt updatedAt deletedAt"),
            new Table("balance_adjustments", "id accountId amountMinor occurredAt createdAt"),
            new Table("balance_confirmations", "requestId accountId currency actualMinor adjustmentId"),
            new Table("activity_days", "date hadTransaction noSpendingConfirmed enteredAt modifiedAt"),
            new Table("xp_state", "id startedAt legacyBestStreak"),
            new Table("achievement_state", "id startedAt startedOn zoneId freshStartDate"),
            new Table("achievement_transaction_facts", "transactionId enteredOn transactionOn zoneId enteredAt"),
            new Table("xp_events", "id reason sourceId reasonRef amount counted localDate occurredAt createdAt"),
            new Table("achievements", "code earnedAt earnedOn isLegacy xpEventId createdAt"),
            new Table("forecast_plans", "currency savingsMinor paymentsMinor paymentDate manualDailyMinor modifiedAt"),
            new Table("forecast_days", "id currency day stamp accountIds fromUtc untilUtc limitMinor"),
            new Table("forecast_balances", "id currency stamp localDay targetDay rule accountIds balanceMinor"),
            new Table("personal_settings", "id gameEnabled reminderEnabled reminderHour modifiedAt nextIncomeDate incomeRepeat"));
    private static final String STARTER_HEADER = "X-FinDetect-Starter-Achievements";
    private static final String STARTER_CODES = "('FIRST_ACCOUNT','NO_SPEND_DAY','CUSTOM_CATEGORY')";

    private enum StarterMode {
        LEGACY, DELTA, FULL;

        static StarterMode from(String header, HttpServletResponse response) {
            if ("full".equals(header) || "delta".equals(header)) {
                response.setHeader(STARTER_HEADER, "1");
                return "full".equals(header) ? FULL : DELTA;
            }
            return LEGACY;
        }

        String revisionFilter(String starter) {
            return this == FULL && starter != null ? " OR (" + starter + ")" : "";
        }

        String compatibilityFilter(String starter) {
            return this == LEGACY && starter != null ? " AND NOT (" + starter + ")" : "";
        }
    }

    private static String starterCondition(Table table) {
        return switch (table.name()) {
            case "achievements" -> "code IN " + STARTER_CODES;
            case "xp_events" -> "reason='ACHIEVEMENT' AND coalesce(\"reasonRef\",'') IN " + STARTER_CODES;
            default -> null;
        };
    }

    private static final Set<String> FLAGS = Set.of("isIncome","isArchived","includeInForecast","hadTransaction",
            "noSpendingConfirmed","counted","isLegacy","gameEnabled","reminderEnabled");
    private static final Set<String> TIMES = Set.of("modifiedAt","createdAt","updatedAt","deletedAt",
            "transactionDate","enteredAt","occurredAt","startedAt","earnedAt","fromUtc","untilUtc");
    private static final java.time.format.DateTimeFormatter UTC = new DateTimeFormatterBuilder().appendInstant(9).toFormatter();
    private static final long MAX_INPUT_MINOR = 99_999_999_999L;
    private static final Instant FIRST_DATE = Instant.parse("0001-01-01T00:00:00Z");
    private static final Instant END_DATE = Instant.parse("+10000-01-01T00:00:00Z");
    private static final Map<String,Integer> MILESTONE_POINTS = Map.of("3",20,"7",50,"14",100,"30",200,"100",500);
    private static final Map<String,Integer> ACHIEVEMENT_POINTS = Map.ofEntries(
            Map.entry("FIRST_CLUE",20), Map.entry("STREAK_3",20), Map.entry("STREAK_7",30),
            Map.entry("STREAK_14",50), Map.entry("STREAK_30",70), Map.entry("STREAK_100",100),
            Map.entry("BACK_IN_ACTION",30), Map.entry("FRESH_CLUES",50), Map.entry("WITHIN_LIMIT",70),
            Map.entry("REACHED_INCOME",100), Map.entry("FORECASTER",20),
            Map.entry("FIRST_ACCOUNT",10), Map.entry("NO_SPEND_DAY",10), Map.entry("CUSTOM_CATEGORY",10));
    private static final int MAX_BODY_BYTES = 4 * 1024 * 1024;
    private static final int PAGE_ROWS = 100;
    private static final int LEGACY_ROWS = 5_000;
    private static final Set<String> DATES = Set.of("date","enteredOn","transactionOn","earnedOn","localDate",
            "startedOn","freshStartDate","nextIncomeDate","paymentDate","day","localDay","targetDay");
    private static final Set<String> SYNC_TIMES = Set.of("modifiedAt","createdAt","updatedAt","deletedAt");
    private final JdbcTemplate db;
    private final AuthController auth;
    private final ObjectMapper json;

    public FinanceController(JdbcTemplate db, AuthController auth, ObjectMapper json) {
        this.db=db;
        this.auth=auth;
        this.json=json;
    }

    record Changes(long revision, Map<String,List<Map<String,String>>> tables) {}
    record Page(long revision, Map<String,List<Map<String,String>>> tables, Integer nextSection, String nextAfter) {}

    @PostMapping("/sync")
    @Transactional
    public Changes exchange(@RequestHeader(value="Authorization",required=false) String header,
                            HttpServletRequest body, HttpServletResponse response) {
        StarterMode mode = StarterMode.from(body.getHeader(STARTER_HEADER), response);
        UUID owner = auth.owner(header);
        Changes request = readChanges(body, LEGACY_ROWS);
        long current = lockedRevision(header, owner);
        long next = save(owner, current, request);
        int remaining = LEGACY_ROWS;
        var result = new LinkedHashMap<String,List<Map<String,String>>>();
        for (Table table : TABLES) {
            var ids = submittedIds(table, request);
            var delta = matchingRows(table, owner, request.revision(), ids, remaining + 1, mode);
            remaining -= delta.size();
            if (remaining < 0) throw tooLarge();
            result.put(table.name(), delta);
        }
        return new Changes(next, result);
    }

    @PostMapping("/sync/push")
    @Transactional
    public Changes push(@RequestHeader(value="Authorization",required=false) String header,
                            HttpServletRequest body, HttpServletResponse response) {
        StarterMode mode = StarterMode.from(body.getHeader(STARTER_HEADER), response);
        UUID owner = auth.owner(header);
        Changes request = readChanges(body, PAGE_ROWS);
        long next = save(owner, lockedRevision(header, owner), request);
        var result = new LinkedHashMap<String,List<Map<String,String>>>();
        for (Table table : TABLES) {
            var ids = submittedIds(table, request);
            if (!ids.isEmpty()) result.put(table.name(), matchingRows(table, owner, next, ids, PAGE_ROWS, mode == StarterMode.LEGACY ? mode : StarterMode.DELTA));
        }
        return new Changes(next, result);
    }

    @GetMapping("/sync/page")
    @Transactional
    public Page page(@RequestHeader(value="Authorization",required=false) String header,
                     @RequestHeader(value=STARTER_HEADER,required=false) String starterHeader,
                     HttpServletResponse response, @RequestParam long revision, @RequestParam(required=false) Long snapshot,
                     @RequestParam(defaultValue="0") int section, @RequestParam(required=false) String after) {
        UUID owner = auth.owner(header);
        long current = lockedRevision(header, owner);
        if (revision < 0 || revision > current || section < 0 || section >= TABLES.size() ||
                (after != null && (after.isBlank() || after.length() > 256)) ||
                (snapshot == null && (section != 0 || after != null))) throw invalid();
        if (snapshot != null && snapshot != current) throw new ResponseStatusException(HttpStatus.CONFLICT);
        StarterMode mode = StarterMode.from(starterHeader, response);
        for (int i = section; i < TABLES.size(); i++) {
            Table table = TABLES.get(i);
            String key = quote(table.key()) + "::text COLLATE \"C\"";
            String lowerBound = after != null ? " AND " + key + ">?" : "";
            String starter = starterCondition(table);
            String sql = "SELECT " + table.projection() + " FROM " + table.name() +
                    " WHERE user_id=? AND (revision>?" + mode.revisionFilter(starter) + ")" +
                    mode.compatibilityFilter(starter) + lowerBound + " ORDER BY " + key + " LIMIT " + (PAGE_ROWS + 1);
            Object[] args = after != null ? new Object[]{owner, revision, after} : new Object[]{owner, revision};
            var rows = db.query(sql, (rs,n) -> read(table,rs), args);
            if (rows.size() > PAGE_ROWS) {
                var chunk = rows.subList(0, PAGE_ROWS);
                return new Page(current, Map.of(table.name(), chunk), i, chunk.get(PAGE_ROWS - 1).get(table.key()));
            }
            if (!rows.isEmpty()) {
                Integer nextSection = i + 1 < TABLES.size() ? i + 1 : null;
                return new Page(current, Map.of(table.name(), rows), nextSection, null);
            }
            after = null;
        }
        return new Page(current, Map.of(), null, null);
    }

    private long lockedRevision(String header, UUID owner) {
        var revisions = db.queryForList("SELECT revision FROM users WHERE id=? FOR UPDATE", Long.class, owner);
        if (revisions.isEmpty() || !owner.equals(auth.owner(header))) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return revisions.get(0);
    }

    private Changes readChanges(HttpServletRequest body, int rowLimit) {
        if (body.getContentLengthLong() > MAX_BODY_BYTES) throw tooLarge();
        Changes request;
        try {
            byte[] bytes = body.getInputStream().readNBytes(MAX_BODY_BYTES + 1);
            if (bytes.length > MAX_BODY_BYTES) throw tooLarge();
            request = json.readerFor(Changes.class).with(tools.jackson.databind.DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                    .readValue(bytes);
        } catch (IOException | JacksonException ex) {
            throw invalid();
        }
        if (request == null || request.tables() == null ||
                !TABLES.stream().map(Table::name).toList().containsAll(request.tables().keySet())) throw invalid();
        int remaining = rowLimit;
        for (var rows : request.tables().values()) {
            if (rows == null) throw invalid();
            remaining -= rows.size();
            if (remaining < 0) throw tooLarge();
        }
        return request;
    }

    private long save(UUID owner, long current, Changes request) {
        if (request.revision() < 0 || request.revision() > current) throw invalid();
        long next = current;
        Instant now = Instant.now();
        for (Table table : TABLES) {
            var seen = new HashSet<String>();
            for (var row : request.tables().getOrDefault(table.name(), List.of())) {
                if (row == null || !row.keySet().equals(new HashSet<>(table.columns())) ||
                        row.get(table.key()) == null || row.get(table.key()).isBlank() ||
                        !seen.add(row.get(table.key()))) throw invalid();
                validate(table, row);
                if (write(table, owner, current + 1, request.revision(), row, now)) next = current + 1;
            }
        }
        if (next != current) db.update("UPDATE users SET revision=? WHERE id=?", next, owner);
        return next;
    }

    private static List<String> submittedIds(Table table, Changes request) {
        return request.tables().getOrDefault(table.name(), List.of()).stream()
                .map(row -> row.get(table.key())).toList();
    }

    private List<Map<String,String>> matchingRows(Table table, UUID owner, long revision, List<String> ids,
                                                  int limit, StarterMode mode) {
        String starter = starterCondition(table);
        return db.query("SELECT "+table.projection()+" FROM "+table.name()+
                " WHERE user_id=? AND (revision>? OR "+quote(table.key())+
                "::text IN (SELECT jsonb_array_elements_text(CAST(? AS jsonb)))"+mode.revisionFilter(starter)+")"+
                mode.compatibilityFilter(starter)+" ORDER BY "+quote(table.key())+" LIMIT ?",
                (rs,i)->read(table,rs), owner, revision, json.writeValueAsString(ids), limit);
    }

    private boolean write(Table t, UUID owner, long next, long baseRevision, Map<String,String> input, Instant now) {
        String modified = input.get("modifiedAt");
        boolean incorrectClock = modified != null && Instant.parse(modified).isAfter(now.plusSeconds(300));
        var row = new LinkedHashMap<>(input);
        for (String column : SYNC_TIMES) {
            String value = row.get(column);
            if (value != null && Instant.parse(value).isAfter(now.plusSeconds(300))) row.put(column, UTC.format(now));
        }
        if (row.containsKey("createdAt") && row.get("createdAt")==null) row.put("createdAt",UTC.format(now));
        boolean tombstone = row.containsKey("deletedAt");
        if (row.containsKey("updatedAt")) row.put("updatedAt",row.get("modifiedAt"));
        if (t.name().equals("accounts") && row.get("deletedAt") == null) validateAccountUpdate(owner,row);
        if (t.name().equals("balance_confirmations") && row.get("adjustmentId") != null) {
            boolean linked = db.queryForObject("""
                    SELECT EXISTS(SELECT 1 FROM balance_adjustments WHERE user_id=? AND id=? AND "accountId"=?)
                    """, Boolean.class, owner, row.get("adjustmentId"), row.get("accountId"));
            if (!linked) throw invalid();
        }
        if (t.name().equals("xp_events")) validateReward(owner,row);
        String fields=t.projection();
        String updates=String.join(",", t.columns().stream().filter(c->!c.equals(t.key()) && !c.equals("createdAt"))
                .map(c->quote(c)+"=excluded."+quote(c)).toList());
        // Immutable journals keep the first receipt. Mutable records compare the captured modification time.
        String conflict="DO NOTHING";
        if (row.containsKey("modifiedAt")) {
            if (t.name().equals("activity_days")) {
                updates="\"hadTransaction\"=greatest(old.\"hadTransaction\",excluded.\"hadTransaction\"),"+
                        "\"noSpendingConfirmed\"=greatest(old.\"noSpendingConfirmed\",excluded.\"noSpendingConfirmed\"),"+
                        "\"enteredAt\"=least(old.\"enteredAt\",excluded.\"enteredAt\"),"+
                        "\"modifiedAt\"=greatest(old.\"modifiedAt\",excluded.\"modifiedAt\")";
                conflict="DO UPDATE SET "+updates+",revision=excluded.revision WHERE "+
                        "(excluded.\"hadTransaction\" AND NOT old.\"hadTransaction\") OR "+
                        "(excluded.\"noSpendingConfirmed\" AND NOT old.\"noSpendingConfirmed\") OR "+
                        "excluded.\"enteredAt\" < old.\"enteredAt\" OR excluded.\"modifiedAt\" > old.\"modifiedAt\"";
            } else {
                if (tombstone && row.get("deletedAt") != null) {
                    // A delete arriving from an older device must not overwrite edits made elsewhere.
                    updates = "\"deletedAt\"=excluded.\"deletedAt\", " +
                            "\"modifiedAt\"=greatest(old.\"modifiedAt\",excluded.\"modifiedAt\"), " +
                            "\"updatedAt\"=greatest(old.\"modifiedAt\",excluded.\"modifiedAt\")";
                }
                String newer = "old.\"modifiedAt\" <= excluded.\"modifiedAt\"";
                if (incorrectClock) newer += " AND old.revision<=?";

                String changed = String.join(" OR ", t.columns().stream()
                        .filter(c -> !c.equals(t.key()) && !c.equals("createdAt"))
                        .map(c -> "old."+quote(c)+" IS DISTINCT FROM excluded."+quote(c)).toList());
                String condition = tombstone
                        ? "old.\"deletedAt\" IS NULL AND (excluded.\"deletedAt\" IS NOT NULL OR "+newer+")"
                        : newer;
                conflict="DO UPDATE SET "+updates+",revision=excluded.revision WHERE ("+condition+") AND ("+changed+")";
            }
        }
        String sql="INSERT INTO "+t.name()+" AS old (user_id,revision,"+fields+") SELECT ?,?,"+fields+
                " FROM jsonb_populate_record(NULL::"+t.name()+",CAST(? AS jsonb)) ON CONFLICT (user_id,"+
                quote(t.key())+") "+conflict;
        try {
            String payload = json.writeValueAsString(row);
            if (incorrectClock && !t.name().equals("activity_days")) {
                return db.update(sql, owner, next, payload, baseRevision) > 0;
            }
            return db.update(sql, owner, next, payload) > 0;
        } catch (DataIntegrityViolationException ex) { throw invalid(); }
    }

    private void validateAccountUpdate(UUID owner, Map<String,String> row) {
        var previous = db.queryForList("""
                SELECT currency, "initialBalanceMinor" FROM accounts WHERE user_id=? AND id=?
                    AND "deletedAt" IS NULL AND "modifiedAt"<=CAST(? AS timestamptz)
                """,owner,row.get("id"),row.get("modifiedAt"));
        if (previous.isEmpty()) return;
        var old = previous.get(0);
        if (!old.get("initialBalanceMinor").toString().equals(row.get("initialBalanceMinor"))) throw invalid();
        if (Objects.equals(old.get("currency"),row.get("currency"))) return;
        boolean used = db.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM transactions WHERE user_id=? AND "accountId"=?)
                    OR EXISTS(SELECT 1 FROM balance_adjustments WHERE user_id=? AND "accountId"=?)
                """,Boolean.class,owner,row.get("id"),owner,row.get("id"));
        if (used) throw invalid();
    }

    private void validateReward(UUID owner, Map<String,String> row) {
        String reason = row.get("reason");
        String source = row.get("sourceId");
        String date = row.get("localDate");
        if (reason == null || source == null || source.isBlank() || date == null) throw invalid();
        if (reason.equals("STREAK_MILESTONE") || reason.equals("ACHIEVEMENT")) {
            Integer points = (reason.equals("STREAK_MILESTONE") ? MILESTONE_POINTS : ACHIEVEMENT_POINTS).get(source);
            if (points == null || !source.equals(row.get("reasonRef"))) throw invalid();
            row.put("counted", "1");
            row.put("amount", points.toString());
            return;
        }
        if ("TRANSACTION".equals(reason)) {
            boolean exists = db.queryForObject("SELECT EXISTS(SELECT 1 FROM transactions WHERE user_id=? AND id=?)",
                    Boolean.class, owner, source);
            if (!exists) throw invalid();
        } else if (!"NO_SPENDING_MARK".equals(reason) || !source.equals(date)) {
            throw invalid();
        }
        limitDailyReward(owner, row, reason);
    }

    private void limitDailyReward(UUID owner, Map<String,String> row, String reason) {
        int limit="TRANSACTION".equals(reason) ? 5 : 1;
        int points="TRANSACTION".equals(reason) ? 10 : 5;
        int previous=db.queryForObject("""
                SELECT count(*) FROM xp_events WHERE user_id=? AND reason=? AND "localDate"=CAST(? AS date)
                AND counted AND id<>?
                """,Integer.class,owner,reason,row.get("localDate"),row.get("id"));
        boolean counted=previous<limit && "1".equals(row.get("counted"));
        row.put("counted",counted ? "1" : "0");
        row.put("amount",counted ? Integer.toString(points) : "0");
    }

    private static void validate(Table t, Map<String,String> row) {
        for (var field : row.entrySet()) {
            String value = field.getValue();
            if (value == null) continue;
            String name = field.getKey();
            int maxLength = switch (name) {
                case "comment" -> 2048;
                case "accountIds" -> 16_384;
                default -> 256;
            };
            if (value.length() > maxLength || value.indexOf(0) >= 0) throw invalid();
            if (FLAGS.contains(name) && !value.equals("0") && !value.equals("1")) throw invalid();
        }
        for (String c : TIMES) {
            String value=row.get(c);
            if (value!=null) {
                try {
                    Instant stamp = Instant.parse(value);
                    if (stamp.isBefore(FIRST_DATE) || !stamp.isBefore(END_DATE)) throw invalid();
                } catch (java.time.DateTimeException ex) { throw invalid(); }
            }
        }
        for (String column : DATES) {
            String value = row.get(column);
            if (value != null) {
                try {
                    int year = LocalDate.parse(value).getYear();
                    if (year < 1 || year > 9999) throw invalid();
                } catch (java.time.DateTimeException ex) { throw invalid(); }
            }
        }
        if (row.get("zoneId") != null) {
            try { java.time.ZoneId.of(row.get("zoneId")); } catch (java.time.DateTimeException error) { throw invalid(); }
        }
        switch (t.name()) {
            case "accounts" -> validateMoney(row.get("initialBalanceMinor"), 0);
            case "transactions" -> validateMoney(row.get("amountMinor"), 1);
            case "balance_adjustments" -> {
                if (validateMoney(row.get("amountMinor"), -MAX_INPUT_MINOR) == 0) throw invalid();
            }
            case "balance_confirmations" -> validateMoney(row.get("actualMinor"), 0);
            default -> { }
        }
        if (t.name().equals("accounts") && (row.get("name")==null || row.get("name").isBlank())) throw invalid();
    }

    private static long validateMoney(String value, long minimum) {
        try {
            long amount = Long.parseLong(value);
            if (amount < minimum || amount > MAX_INPUT_MINOR) throw invalid();
            return amount;
        } catch (NumberFormatException ex) {
            throw invalid();
        }
    }

    private static Map<String,String> read(Table t,ResultSet rs) throws SQLException {
        Map<String,String> result = new LinkedHashMap<>();
        for (String c : t.columns()) {
            String value=rs.getString(c);
            if (value!=null && FLAGS.contains(c)) value=rs.getBoolean(c) ? "1" : "0";
            if (value!=null && TIMES.contains(c)) value=UTC.format(rs.getTimestamp(c).toInstant());
            result.put(c,value);
        }
        return result;
    }

    @GetMapping("/accounts")
    public Map<String,Object> accounts(@RequestHeader(value="Authorization",required=false) String header) {
        UUID owner=auth.owner(header);
        Table table=TABLES.stream().filter(t->t.name().equals("accounts")).findFirst().orElseThrow();
        var items=db.query("SELECT "+table.projection()+" FROM accounts WHERE user_id=? AND \"deletedAt\" IS NULL ORDER BY name,id",
                (rs,i)->{
                    var row=new LinkedHashMap<String,Object>(read(table,rs));
                    row.put("initialBalance",BigDecimal.valueOf(rs.getLong("initialBalanceMinor"),2).toPlainString());
                    row.remove("initialBalanceMinor");
                    row.put("includeInForecast",rs.getBoolean("includeInForecast"));
                    return row;
                },owner);
        Map<String,Object> page=new LinkedHashMap<>();
        page.put("items",items);
        page.put("nextCursor",null);
        return page;
    }

    private static String quote(String knownColumn) { return "\""+knownColumn+"\""; }
    private static ResponseStatusException tooLarge() { return new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE); }
    private static ResponseStatusException invalid() { return new ResponseStatusException(HttpStatus.BAD_REQUEST); }
}
