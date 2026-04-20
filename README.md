# StartOrBenchAPI

A Spring Boot REST API backed by a local PostgreSQL database, built as part of a senior capstone project.

---

## Overview

API serves as the backend for Start or Bench, handling user authentication data persistence and business logic for {website here.}
---

## Tech Stack

| Layer | Technology |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot |
| Database | PostgreSQL |
| IDE | IntelliJ IDEA |
| Build Tool | Maven |

---

## Prerequisites

- Java SDK 21 or higher
- IntelliJ IDEA
- PostgreSQL running locally

---

## Environment Variables

Set the following in your IntelliJ Run Configuration under **Run > Edit Configurations > Environment Variables**:

| Variable | Description | Example |
|---|---|---|
| `DB_URL` | JDBC connection URL to your local Postgres instance | `jdbc:postgresql://localhost:5432/yourdbname` |
| `DB_USER` | Postgres username | `postgres` |
| `DB_PASSWORD` | Postgres password | `yourpassword` |

---

## Running Locally

1. Make sure PostgreSQL is running locally and your database exists
2. Open the project in IntelliJ IDEA
3. Set the environment variables above in your Run Configuration
4. Run the application via the IntelliJ Run button or `Main` class

---

## Project Structure

```
springapi/
├── docs/
└── src/
    ├── main/
    │   ├── java/com/example/StartOrBenchAPI/
    │   │   ├── nflPlayers/                # Player domain (controller, repository, dto)
    │   │   ├── nflTeams/
    │   │   │   ├── dto/
    │   │   │   │   └── NflTeamDto.java
    │   │   │   ├── NflTeamController.java
    │   │   │   └── NflTeamRepository.java
    │   │   └── StartOrBenchApiApplication.java
    │   └── resources/
└── test/
```

---

## API Endpoints
Best way to look at the endpoints is via the swagger documentation at


http://localhost:8080/swagger-ui/index.html#/

| Method | Endpoint | Description | Auth Required |
|---|---|---|---|
| `GET` | `/api/example` | Returns a list of examples | No |
| `POST` | `/api/example` | Creates a new example | No |

---

## Database Schema

## Known Issues / Limitations
- No authentication/authorization implemented (future scope)
- Runs locally only, not deployed
---

## Authors

<!-- Your name(s) and any relevant links -->
- [Jacek Hacking] — [Jacekhacking@gmail.com]
- [Alex] - [email]
- [Arnaud] - [email]
---

## Acknowledgements
