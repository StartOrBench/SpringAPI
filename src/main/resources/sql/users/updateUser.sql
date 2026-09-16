UPDATE users
SET email      = ?,
    first_name = ?,
    last_name  = ?,
    username   = ?,
    updated_at = now()
WHERE user_id = ?
