# School Management API Guide

This document describes the REST API provided by the Spring Boot backend. Controller-specific exception handlers format API errors consistently.

## Base URL and request format

When running locally, the base URL is:

```text
http://localhost:8080
```

Send JSON request bodies with:

```http
Content-Type: application/json
```

Endpoints marked **Bearer token required** must include the JWT returned by register or login:

```http
Authorization: Bearer <token>
```

The routes below have different access requirements:

- `POST /api/auth/login` is public. `POST /api/auth/register` requires an administrator bearer token.
- Student `GET` routes are public. Student create, update, and delete routes require an administrator bearer token. Student phone numbers and dates of birth are returned only to admins; they are `null` in public and non-admin responses.
- All teacher routes require a valid bearer token. Any authenticated role may access them; there is no separate teacher/admin role check.
- `GET /api/auth/me` and `POST /api/auth/logout` require a valid bearer token.

## Endpoint overview

`{id}` is the numeric database ID. Singular and plural paths are aliases for the same operation. The table lists every API path alias implemented by the controllers.

| Method | Path | Access | Purpose |
| --- | --- | --- | --- |
| `POST` | `/api/auth/register` | Admin bearer token | Create a `USER` account and receive a JWT |
| `POST` | `/api/auth/login` | Public | Sign in and receive a JWT |
| `GET` | `/api/auth/me` | Bearer token required | Get the current account profile |
| `POST` | `/api/auth/logout` | Bearer token required | Revoke the current JWT |
| `GET` | `/api/students` | Public | List students |
| `GET` | `/api/student/{id}`, `/api/students/{id}` | Public | Get one student |
| `POST` | `/api/students`, `/api/student` | Admin bearer token | Create a student |
| `PUT` | `/api/student/{id}`, `/api/students/{id}` | Admin bearer token | Replace a student's editable fields |
| `DELETE` | `/api/student/{id}`, `/api/students/{id}` | Admin bearer token | Delete a student |
| `GET` | `/api/teachers` | Bearer token required | List teachers |
| `GET` | `/api/teacher/{id}`, `/api/teachers/{id}` | Bearer token required | Get one teacher |
| `POST` | `/api/teachers`, `/api/teacher` | Bearer token required | Create a teacher |
| `PUT` | `/api/teacher/{id}`, `/api/teachers/{id}` | Bearer token required | Replace a teacher's editable fields |
| `DELETE` | `/api/teacher/{id}`, `/api/teachers/{id}` | Bearer token required | Delete a teacher |

The application also permits CORS `OPTIONS` preflight requests globally; these are browser preflight requests, not business API operations.

## Authentication

### Administrator account

The application does not automatically create an administrator account or sample records. An administrator account must be provisioned separately before signing in to use admin-only features. Use that account's **username** and **password** on the login page or in `POST /api/auth/login`.

### Register

`POST /api/auth/register` — **Admin bearer token required**. The account created by this endpoint always has the `USER` role.

Request fields:

| Field | Required | Rules |
| --- | --- | --- |
| `username` | Yes | Trimmed; 1–80 characters |
| `password` | Yes | At least 8 characters and no more than 72 UTF-8 bytes |
| `email` | No | Maximum 254 characters; blank is treated as omitted |

Example:

```bash
curl -i -X POST http://localhost:8080/api/auth/register \
  -H 'Authorization: Bearer <admin-token>' \
  -H 'Content-Type: application/json' \
  -d '{"username":"sam","email":"sam@example.com","password":"my-password-123"}'
```

Success is `201 Created`:

```json
{
  "token": "<signed-jwt>",
  "tokenType": "Bearer",
  "expiresIn": 3600,
  "username": "sam",
  "role": "USER",
  "message": "Account created successfully"
}
```

The token lifetime is configured in seconds by `APP_JWT_EXPIRATION_MS` (default: 3600 seconds). Passwords are stored as BCrypt hashes.

### Login

`POST /api/auth/login`

Request fields:

| Field | Required | Description |
| --- | --- | --- |
| `username` | Yes | The account username |
| `password` | Yes | The account password |

The current login endpoint does **not** accept email as the login identifier. Email is optional during registration; sign in using the registered username and password.

```bash
curl -i -X POST http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"sam","password":"my-password-123"}'
```

On success, the response is `200 OK` and has the same token fields as registration, with `"message": "Login successful"`. Missing credentials return `400`; invalid credentials return `401`.

### Get the current account

`GET /api/auth/me` — **Bearer token required**

```bash
curl -i http://localhost:8080/api/auth/me \
  -H 'Authorization: Bearer <token>'
```

Success is `200 OK`:

```json
{
  "id": 1,
  "username": "sam",
  "email": "sam@example.com",
  "role": "USER"
}
```

### Logout

`POST /api/auth/logout` — **Bearer token required**

```bash
curl -i -X POST http://localhost:8080/api/auth/logout \
  -H 'Authorization: Bearer <token>'
```

Success is `204 No Content` with an empty response body. The token is revoked until it expires. Token revocation is kept in application memory, so it does not persist across backend restarts.

## Students

Student `GET` requests are public; creating, updating, or deleting a student requires an admin bearer token. A student has these fields:

| Field | Required for create/update | Description |
| --- | --- | --- |
| `name` | Yes | Student name; whitespace is trimmed |
| `email` | No | Email address |
| `phone` | No | Phone number; maximum 32 characters |
| `grade` | No | Grade or class; maximum 80 characters |
| `dateOfBirth` | No | Date of birth in `YYYY-MM-DD` format |

Phone numbers and dates of birth are returned only to admins. Public and non-admin reads include these fields as `null`; other student fields remain available according to the existing public-read policy.

### List students

`GET /api/students` returns `200 OK` with a JSON array. Public and non-admin responses have `phone` and `dateOfBirth` set to `null`; an admin bearer token allows these fields to be returned:

```bash
curl -i http://localhost:8080/api/students
```

```json
[
  {
    "id": 1,
    "name": "Jordan Lee",
    "email": "jordan@example.com",
    "phone": null,
    "grade": "Grade 8",
    "dateOfBirth": null
  }
]
```

### Get one student

`GET /api/student/{id}` (also available as `/api/students/{id}`) returns `200 OK` with the student object. If the ID does not exist, the API returns `404 Not Found`.

```bash
curl -i http://localhost:8080/api/student/1
```

### Create a student

`POST /api/students` (also available as `/api/student`) — **Admin bearer token required**. Returns `201 Created` with the saved student, including its generated `id`.

```bash
curl -i -X POST http://localhost:8080/api/students \
  -H 'Authorization: Bearer <admin-token>' \
  -H 'Content-Type: application/json' \
  -d '{"name":"Jordan Lee","email":"jordan@example.com","phone":"+1 555 0100","grade":"Grade 8","dateOfBirth":"2012-04-15"}'
```

### Update a student

`PUT /api/student/{id}` (also available as `/api/students/{id}`) — **Admin bearer token required**. Returns `200 OK` with the updated student. Send all editable fields: fields omitted from the JSON body are set to `null`.

```bash
curl -i -X PUT http://localhost:8080/api/student/1 \
  -H 'Authorization: Bearer <admin-token>' \
  -H 'Content-Type: application/json' \
  -d '{"name":"Jordan Lee","email":"jordan@example.com","phone":"+1 555 0100","grade":"Grade 8","dateOfBirth":"2012-04-15"}'
```

An empty/blank name returns `400 Bad Request`; an unknown ID returns `404 Not Found`.

### Delete a student

`DELETE /api/student/{id}` (also available as `/api/students/{id}`) — **Admin bearer token required**. Returns `204 No Content` when deleted. An unknown ID returns `404 Not Found`.

```bash
curl -i -X DELETE http://localhost:8080/api/student/1 \
  -H 'Authorization: Bearer <admin-token>'
```

## Teachers

All teacher endpoints require a bearer token. For the examples below, set the token received from register/login:

```bash
TOKEN='<signed-jwt>'
```

A teacher has these fields:

| Field | Required for create/update | Description |
| --- | --- | --- |
| `name` | Yes | Teacher name; whitespace is trimmed |
| `email` | No | Email address |
| `subject` | No | Subject taught |
| `phone` | No | Phone number; maximum 32 characters |
| `department` | No | Department; maximum 100 characters |
| `qualification` | No | Qualification; maximum 120 characters |

### List teachers

`GET /api/teachers` returns `200 OK` with a JSON array.

```bash
curl -i http://localhost:8080/api/teachers \
  -H "Authorization: Bearer $TOKEN"
```

### Get one teacher

`GET /api/teacher/{id}` (also available as `/api/teachers/{id}`) returns `200 OK` with the teacher object, or `404 Not Found` if the ID does not exist.

```bash
curl -i http://localhost:8080/api/teacher/1 \
  -H "Authorization: Bearer $TOKEN"
```

### Create a teacher

`POST /api/teachers` (also available as `/api/teacher`) — **Bearer token required**. Returns `201 Created` with the saved teacher and generated `id`.

```bash
curl -i -X POST http://localhost:8080/api/teachers \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"name":"Taylor Kim","email":"taylor@example.com","subject":"Mathematics","phone":"+1 555 0200","department":"Science","qualification":"M.Ed."}'
```

An empty/blank name returns `400 Bad Request`.

### Update a teacher

`PUT /api/teacher/{id}` (also available as `/api/teachers/{id}`) — **Bearer token required**. Returns `200 OK` with the updated teacher. Send all editable fields: omitted fields are set to `null`.

```bash
curl -i -X PUT http://localhost:8080/api/teacher/1 \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"name":"Taylor Kim","email":"taylor@example.com","subject":"Science","phone":"+1 555 0200","department":"Science","qualification":"M.Ed."}'
```

An empty/blank name returns `400 Bad Request`; an unknown ID returns `404 Not Found`.

### Delete a teacher

`DELETE /api/teacher/{id}` (also available as `/api/teachers/{id}`) — **Bearer token required**. Returns `204 No Content` when deleted, or `404 Not Found` if the ID does not exist.

```bash
curl -i -X DELETE http://localhost:8080/api/teacher/1 \
  -H "Authorization: Bearer $TOKEN"
```

## Error responses

API errors use a consistent JSON format:

```json
{
  "timestamp": "2026-12-11T08:00:00Z",
  "status": 404,
  "error": "Not Found",
  "message": "Student with ID 999 was not found",
  "path": "/api/student/999"
}
```

Common statuses:

| Status | Meaning / common cause |
| --- | --- |
| `400 Bad Request` | Missing/invalid JSON, invalid request parameter, invalid field length/date, or a required name/credential is blank |
| `401 Unauthorized` | Missing/invalid/expired token, or invalid login credentials |
| `403 Forbidden` | Authenticated non-admin attempts an admin-only operation, such as registering an account or writing student records |
| `404 Not Found` | Requested student/teacher ID does not exist |
| `405 Method Not Allowed` | HTTP method is not supported on that endpoint |
| `409 Conflict` | Duplicate username/email or database data conflict |
| `500 Internal Server Error` | Unexpected backend error; details are logged server-side |

## Starting the backend

From the project root, configure the database and JWT settings as described in `README.md`, then start Spring Boot:

```bash
./mvnw spring-boot:run
```

The integration tests can be run with:

```bash
./mvnw test
```
