# School Management

Vue 3 + Spring Boot school management application. Student and Teacher records use MariaDB. Student records are publicly viewable and can only be changed by an admin; Teacher endpoints require a JWT.

## Architecture

```text
Vue 3 (Vite) ── /api requests ──> Spring Boot REST API ── Spring Data JPA ──> MariaDB
                                      │
                                      ├── /api/auth/login (public), /api/auth/register (admin only)
                                      ├── /api/students/** (public read, admin write)
                                      ├── /api/teachers/** (JWT required)
                                      └── users table (BCrypt password hashes)
```

Students have `name`, `email`, `phone`, `grade`, and `dateOfBirth`; Teachers have `name`, `email`, `subject`, `phone`, `department`, and `qualification`. The additional contact and school-specific fields are optional. Student phone numbers and dates of birth are returned only to admins; public and non-admin reads redact them. Hibernate creates or updates the `users`, `students`, and `teachers` tables. The application does not automatically create sample records or an admin account.

## Exception handling

Each REST controller has local `@ExceptionHandler` methods for its exceptions. Expected API errors use `ApiException` with an HTTP status; malformed JSON, invalid parameters, unsupported methods, and database constraint conflicts are also translated into consistent responses. Unexpected exceptions are logged on the server and return a generic message so internal details are not exposed. Authentication failures from the Spring Security filter are formatted the same way.

Error responses have this shape:

```json
{
  "timestamp": "2026-12-11T08:00:00Z",
  "status": 404,
  "error": "Not Found",
  "message": "Student with ID 999 was not found",
  "path": "/api/student/999"
}
```

## MariaDB setup

Create the database once in MariaDB:

```sql
CREATE DATABASE school_management CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

The default connection is `jdbc:mariadb://localhost:3306/school_management`, user `root`, with an empty password. Configure your credentials in the ignored root `.env` file or environment variables. `.env.example` lists all supported settings:

```properties
DB_URL=jdbc:mariadb://localhost:3306/school_management
DB_USERNAME=root
DB_PASSWORD=your-mariadb-password
APP_JWT_SECRET=replace-with-a-random-secret-at-least-32-characters-long
APP_JWT_EXPIRATION_MS=3600000
```

No administrator account is created automatically. Provision an admin account before using admin-only features; only an authenticated admin can create user accounts, and each created account has the `USER` role.

## API reference

Base URL: `http://localhost:8080`

| Module | Method and paths | Access |
| --- | --- | --- |
| Register | `POST /api/auth/register` | Admin bearer token; creates a `USER` account |
| Login | `POST /api/auth/login` | Public |
| Current profile | `GET /api/auth/me` | Bearer token |
| Logout | `POST /api/auth/logout` | Bearer token |
| Students | `GET /api/students`, `GET /api/student/{id}` | Public |
| Students | `POST /api/students`, `PUT /api/student/{id}`, `DELETE /api/student/{id}` | Admin bearer token |
| Teachers | `GET /api/teachers`, `GET /api/teacher/{id}` | Bearer token |
| Teachers | `POST /api/teachers`, `PUT /api/teacher/{id}`, `DELETE /api/teacher/{id}` | Bearer token |

Both singular and plural item routes are accepted (for example, `/api/student/1` and `/api/students/1`). Create returns `201 Created`, missing records return `404 Not Found`, and successful delete returns `204 No Content`.

Sign in with JSON. An admin can create user accounts from the Users page:

```json
{"username":"admin","email":"admin@example.com","password":"a-long-password"}
```

The response contains a signed JWT. Send it on protected calls using:

```text
Authorization: Bearer <token>
```

Student read endpoints are public. Creating, updating, and deleting students requires signing in with the configured admin account; self-registered accounts have the `USER` role and cannot modify students. All Teacher endpoints and `/api/auth/me` require a valid token. Passwords are never returned by API responses.

## Run

Start the backend from the project root (with MariaDB running):

```bash
./mvnw spring-boot:run
```

In another terminal, run the Vue frontend:

```bash
cd frontend
bun install
bun run dev
```

Open <http://localhost:5173>. Student records are available without signing in. Sign in or register to manage teacher records. The Vite development server proxies `/api` requests to Spring Boot on port 8080.

## Verify

Run the backend integration tests against an isolated in-memory H2 database (production remains MariaDB):

```bash
./mvnw test
```

Build the Vue app:

```bash
cd frontend
bun run build
```

The integration test exercises Student CRUD without a token, Teacher route rejection without/with an invalid token, registration, `/me`, Teacher CRUD with a valid token, and logout revocation.
