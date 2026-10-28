# StartOrBench API Example Calls (Seed Data)

## Players

### Get by ID
GET http://localhost:8080/players/11111111-1111-1111-1111-111111111111
GET http://localhost:8080/players/22222222-2222-2222-2222-222222222222

### Search by Name
GET http://localhost:8080/players?playerName=Josh%20Allen
GET http://localhost:8080/players?playerName=Patrick%20Mahomes

## Season (native leagues)

A native (`SOB`) league moves through `status`: `PRE_DRAFT` → `DRAFTING` → `DRAFT_COMPLETE` → `IN_SEASON` →
`REGULAR_SEASON_COMPLETE`. When the last draft pick is made the API generates the regular-season schedule on its
own (the pick is already saved by then). Needs an even number of teams, at least 2; a league with an odd count
can't start its draft (409). Regular season only: no playoffs, no byes. `current_week` is the first week that
hasn't been settled yet.

All three calls need a user token. Members of the league and ADMINs can read; a service token gets 403.

### Matchups
GET http://localhost:8080/fantasy/leagues/7/matchups
GET http://localhost:8080/fantasy/leagues/7/matchups?week=6

`week` defaults to the league's current week. Response 200:
```json
{
  "leagueId": 7,
  "week": 6,
  "matchups": [
    {
      "matchupId": 41,
      "homeTeamId": "6f1c0a52-0f4e-4a4b-9c36-1f0b0a1d2e11",
      "homeTeamName": "Team One",
      "awayTeamId": "b2d8c6a4-5e91-4b5e-8f77-0c3d9a7e4a22",
      "awayTeamName": "Team Two",
      "homePoints": null,
      "awayPoints": null,
      "result": "P",
      "settledAt": null
    }
  ]
}
```
`result` is `P` (pending), `H` (home won), `A` (away won) or `T` (tie). `homePoints`, `awayPoints` and `settledAt`
stay `null` until the week is settled. Before the schedule exists the list is empty (200).

| Status | When |
| --- | --- |
| 403 | caller is not in the league (also for a league id that doesn't exist) |
| 404 | the league is imported from Sleeper/ESPN (it has no schedule here) |
| 400 | `week` is outside the scheduled weeks |

### Standings
GET http://localhost:8080/fantasy/leagues/7/standings

Response 200, best team first:
```json
[
  {
    "rank": 1,
    "teamId": "6f1c0a52-0f4e-4a4b-9c36-1f0b0a1d2e11",
    "teamName": "Team One",
    "wins": 0, "losses": 0, "ties": 0,
    "pointsFor": 0, "pointsAgainst": 0
  }
]
```
Ordered by wins + half a win per tie, then `pointsFor`, then team id, so the order never changes between reads;
`rank` is the position in that order. All zeros until the first week is settled. 403 and 404 as above.

### Retry starting the season
POST http://localhost:8080/fantasy/leagues/7/season/generate

For the commissioner (or an ADMIN) when the automatic start after the draft failed: the league stays
`DRAFT_COMPLETE`, a commissioner-only `SCHEDULE_GENERATION_FAILED` event in the league history says why, and the
draft's picks are all saved. Safe to repeat: a league that is already in season is returned unchanged.
Response 200:
```json
{ "leagueId": 7, "status": "IN_SEASON", "startWeek": 5, "numWeeks": 14, "currentWeek": 5 }
```

| Status | When |
| --- | --- |
| 403 | caller is not the commissioner or an ADMIN |
| 404 | no such league |
| 409 | the draft isn't complete, the league is imported, or no NFL week is left to schedule |

### Weekly settlement (pipeline only)
POST http://localhost:8080/fantasy/leagues/weekly/settle

Called by the pipeline with a SERVICE token (a user or ADMIN token gets 403). Scores and advances every native
league whose current week is the one given. Request:
```json
{ "season": 2026, "week": 5 }
```
`week` is 1 to 18; any other field is rejected with 400. Response 200:
```json
{
  "settled": [ { "leagueId": 7, "week": 5, "newCurrentWeek": 6, "leagueStatus": "IN_SEASON" } ],
  "skipped": [ { "leagueId": 9, "reason": "GAMES_NOT_FINAL" } ]
}
```
After the last scheduled week `leagueStatus` is `REGULAR_SEASON_COMPLETE` and `newCurrentWeek` stays at that week.

| `reason` | Meaning |
| --- | --- |
| `GAMES_NOT_FINAL` | an NFL game of the week isn't over (or is postponed/canceled), or no games are loaded. Expected; try again later |
| `STATS_NOT_FINAL` | a starter's final stats aren't in yet. Expected; try again later |
| `ERROR` | unexpected failure for that league (others are unaffected) |

Only leagues waiting on that exact week are listed; none waiting gives 200 with both lists empty. Calling it again for
a settled week changes nothing. Scoring: players use the stored full-PPR points minus the catch points the league
doesn't pay; kickers score 3/4/5 for a field goal under 40/40-49/50+ yards, 1 per extra point and -1 per missed field
goal; defenses use their stored fantasy points.

