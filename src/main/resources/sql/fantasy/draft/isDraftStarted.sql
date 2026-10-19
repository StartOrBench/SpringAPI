SELECT EXISTS (
    SELECT 1 FROM drafts WHERE league_id = ? AND status <> 'NOT_STARTED'
)
