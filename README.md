# Spring API

A Spring Boot REST API backed by a local PostgreSQL database.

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
