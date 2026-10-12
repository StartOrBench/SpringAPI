-- rounds is re-read from the league's roster size at start, in case the roster rules changed after creation
UPDATE drafts SET status = 'IN_PROGRESS', started_at = now(), rounds = ? WHERE draft_id = ?
