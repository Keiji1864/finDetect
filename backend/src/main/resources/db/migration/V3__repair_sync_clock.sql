-- Publish corrected modification times as new revisions, including to existing devices.
CREATE TEMP TABLE corrected_sync_owners ON COMMIT DROP AS
SELECT user_id FROM accounts
 WHERE greatest("modifiedAt", "createdAt", "updatedAt", "deletedAt") > now() + interval '5 minutes'
UNION
SELECT user_id FROM transactions
 WHERE greatest("modifiedAt", "createdAt", "updatedAt", "deletedAt") > now() + interval '5 minutes'
UNION
SELECT user_id FROM activity_days WHERE "modifiedAt" > now() + interval '5 minutes'
UNION
SELECT user_id FROM personal_settings WHERE "modifiedAt" > now() + interval '5 minutes'
UNION
SELECT user_id FROM forecast_plans WHERE "modifiedAt" > now() + interval '5 minutes';

UPDATE users SET revision = revision + 1 WHERE id IN (SELECT user_id FROM corrected_sync_owners);

UPDATE accounts AS item
SET "modifiedAt" = least(item."modifiedAt", now()),
    "createdAt" = CASE WHEN item."createdAt" > now() + interval '5 minutes' THEN now() ELSE item."createdAt" END,
    "updatedAt" = CASE WHEN item."updatedAt" > now() + interval '5 minutes' THEN now() ELSE item."updatedAt" END,
    "deletedAt" = CASE WHEN item."deletedAt" > now() + interval '5 minutes' THEN now() ELSE item."deletedAt" END,
    revision = users.revision
FROM users WHERE item.user_id = users.id
  AND greatest(item."modifiedAt", item."createdAt", item."updatedAt", item."deletedAt") > now() + interval '5 minutes';

UPDATE transactions AS item
SET "modifiedAt" = least(item."modifiedAt", now()),
    "createdAt" = CASE WHEN item."createdAt" > now() + interval '5 minutes' THEN now() ELSE item."createdAt" END,
    "updatedAt" = CASE WHEN item."updatedAt" > now() + interval '5 minutes' THEN now() ELSE item."updatedAt" END,
    "deletedAt" = CASE WHEN item."deletedAt" > now() + interval '5 minutes' THEN now() ELSE item."deletedAt" END,
    revision = users.revision
FROM users WHERE item.user_id = users.id
  AND greatest(item."modifiedAt", item."createdAt", item."updatedAt", item."deletedAt") > now() + interval '5 minutes';

UPDATE activity_days AS item SET "modifiedAt" = now(), revision = users.revision
FROM users WHERE item.user_id = users.id AND item."modifiedAt" > now() + interval '5 minutes';

UPDATE personal_settings AS item SET "modifiedAt" = now(), revision = users.revision
FROM users WHERE item.user_id = users.id AND item."modifiedAt" > now() + interval '5 minutes';

UPDATE forecast_plans AS item SET "modifiedAt" = now(), revision = users.revision
FROM users WHERE item.user_id = users.id AND item."modifiedAt" > now() + interval '5 minutes';
