# FinLedger — End-to-End Testing Guide

> **Base URL:** `http://localhost:8081/api`  
> **Default port:** `8081` (set via `SERVER_PORT` env var; falls back to `8080`)  
> **Context path:** `/api` (already set in `application.yml`)  
> All requests require `Content-Type: application/json` unless noted otherwise.

---

## Prerequisites

1. App is running: `./mvnw spring-boot:run`
2. PostgreSQL is up and the `finledger` database exists
3. Flyway migration `V1__init.sql` has been applied (confirmed in startup logs)
4. `DataSeeder` has run and logged: `Default admin user created: admin@finledger.com`

---

## Environment Setup (Postman)

Create a Postman **Environment** with these variables — update them as you run through the steps:

| Variable       | Initial Value              | Updated During           |
|----------------|----------------------------|--------------------------|
| `base_url`     | `http://localhost:8081/api` | Never                    |
| `admin_token`  | _(empty)_                  | Step 1.1                 |
| `analyst_token`| _(empty)_                  | Step 3.1                 |
| `viewer_token` | _(empty)_                  | Step 3.2                 |
| `user_id`      | _(empty)_                  | Step 2.1                 |
| `record_id`    | _(empty)_                  | Step 4.1                 |
| `idem_key`     | `a1b2c3d4-0001-0001-0001-000000000001` | Never      |

---

## 1. Authentication Flow

### 1.1 Login as Default Admin

```
POST {{base_url}}/auth/login
Content-Type: application/json

{
  "email": "admin@finledger.com",
  "password": "admin123"
}
```

**Expected:** `200 OK`

```json
{
  "accessToken": "eyJhbGci...",
  "tokenType": "Bearer",
  "expiresAt": 1712345678000,
  "email": "admin@finledger.com",
  "role": "ADMIN"
}
```

**Action:** Copy `accessToken` → save as `{{admin_token}}`.

---

### 1.2 Verify Token Works

```
GET {{base_url}}/users
Authorization: Bearer {{admin_token}}
```

**Expected:** `200 OK` with a list containing at least the admin user.

---

### 1.3 Verify Missing Token is Rejected

```
GET {{base_url}}/users
(no Authorization header)
```

**Expected:** `403 Forbidden`

```json
{
  "type": "about:blank",
  "title": "Access denied",
  "status": 403,
  "detail": "You do not have permission to perform this action"
}
```

---

### 1.4 Verify Invalid Token is Rejected

```
GET {{base_url}}/users
Authorization: Bearer invalidtoken123
```

**Expected:** `403 Forbidden`

---

## 2. User Management (Admin Only)

### 2.1 Create an Analyst User

```
POST {{base_url}}/users
Authorization: Bearer {{admin_token}}
Content-Type: application/json

{
  "email": "analyst@finledger.com",
  "password": "analyst123",
  "role": "ANALYST"
}
```

**Expected:** `201 Created`

```json
{
  "id": "550e8400-...",
  "email": "analyst@finledger.com",
  "role": "ANALYST",
  "status": "ACTIVE",
  "createdAt": "2024-01-01T00:00:00Z",
  "updatedAt": "2024-01-01T00:00:00Z"
}
```

**Action:** Copy `id` → save as `{{user_id}}`.

> **Edge case:** Sending the same email twice returns `409 Conflict`.

---

### 2.2 Create a Viewer User

```
POST {{base_url}}/users
Authorization: Bearer {{admin_token}}
Content-Type: application/json

{
  "email": "viewer@finledger.com",
  "password": "viewer123",
  "role": "VIEWER"
}
```

**Expected:** `201 Created`

---

### 2.3 Fetch All Users

```
GET {{base_url}}/users
Authorization: Bearer {{admin_token}}
```

**Expected:** `200 OK` — array of 3 users (admin + analyst + viewer), no passwords.

---

### 2.4 Deactivate the Analyst User

```
PATCH {{base_url}}/users/{{user_id}}/deactivate
Authorization: Bearer {{admin_token}}
```

**Expected:** `200 OK` with `"status": "INACTIVE"`.

---

### 2.5 Verify Deactivated User Cannot Login

```
POST {{base_url}}/auth/login
Content-Type: application/json

{
  "email": "analyst@finledger.com",
  "password": "analyst123"
}
```

**Expected:** `401 Unauthorized`

```json
{
  "title": "Account disabled",
  "status": 401,
  "detail": "This account is inactive"
}
```

---

### 2.6 Reactivate the Analyst User

```
PATCH {{base_url}}/users/{{user_id}}/activate
Authorization: Bearer {{admin_token}}
```

**Expected:** `200 OK` with `"status": "ACTIVE"`.

---

## 3. Login as Analyst and Viewer

### 3.1 Login as Analyst

```
POST {{base_url}}/auth/login
Content-Type: application/json

{
  "email": "analyst@finledger.com",
  "password": "analyst123"
}
```

**Expected:** `200 OK`  
**Action:** Save `accessToken` as `{{analyst_token}}`.

---

### 3.2 Login as Viewer

```
POST {{base_url}}/auth/login
Content-Type: application/json

{
  "email": "viewer@finledger.com",
  "password": "viewer123"
}
```

**Expected:** `200 OK`  
**Action:** Save `accessToken` as `{{viewer_token}}`.

---

## 4. Financial Record Flow

### 4.1 Create a Record (First Time)

```
POST {{base_url}}/records
Authorization: Bearer {{admin_token}}
Content-Type: application/json
Idempotency-Key: {{idem_key}}

{
  "amount": 5000.00,
  "type": "INCOME",
  "category": "Consulting",
  "date": "2024-06-15",
  "description": "Q2 consulting retainer"
}
```

**Expected:** `201 Created`

```json
{
  "id": "...",
  "amount": 5000.0000,
  "type": "INCOME",
  "category": "Consulting",
  "date": "2024-06-15",
  "description": "Q2 consulting retainer",
  "idempotencyKey": "a1b2c3d4-0001-0001-0001-000000000001",
  "createdByEmail": "admin@finledger.com",
  "version": 0,
  "createdAt": "...",
  "updatedAt": "..."
}
```

**Action:** Copy `id` → save as `{{record_id}}`.

---

### 4.2 Repeat Same Request — Idempotency Check

Send **the identical request** from 4.1 again (same body, same `Idempotency-Key`).

```
POST {{base_url}}/records
Authorization: Bearer {{admin_token}}
Content-Type: application/json
Idempotency-Key: {{idem_key}}

{
  "amount": 5000.00,
  "type": "INCOME",
  "category": "Consulting",
  "date": "2024-06-15",
  "description": "Q2 consulting retainer"
}
```

**Expected:** `200 OK` (not 201) with the **same record** returned.  
**Verify:** The `id` in the response matches `{{record_id}}` — no duplicate was created.

---

### 4.3 Create an Expense Record

```
POST {{base_url}}/records
Authorization: Bearer {{admin_token}}
Content-Type: application/json
Idempotency-Key: a1b2c3d4-0001-0001-0001-000000000002

{
  "amount": 1200.00,
  "type": "EXPENSE",
  "category": "Payroll",
  "date": "2024-06-30",
  "description": "June payroll"
}
```

**Expected:** `201 Created`

---

### 4.4 Create a Second Expense Record

```
POST {{base_url}}/records
Authorization: Bearer {{admin_token}}
Content-Type: application/json
Idempotency-Key: a1b2c3d4-0001-0001-0001-000000000003

{
  "amount": 300.00,
  "type": "EXPENSE",
  "category": "Infrastructure",
  "date": "2024-06-20",
  "description": "AWS June bill"
}
```

**Expected:** `201 Created`

---

### 4.5 Fetch All Records (No Filter)

```
GET {{base_url}}/records
Authorization: Bearer {{admin_token}}
```

**Expected:** `200 OK` — paginated response with 3 records.

```json
{
  "content": [ ... ],
  "page": 0,
  "size": 20,
  "totalElements": 3,
  "totalPages": 1,
  "last": true
}
```

---

### 4.6 Fetch Records with Filters

**By type:**
```
GET {{base_url}}/records?type=EXPENSE
Authorization: Bearer {{admin_token}}
```
**Expected:** 2 records (Payroll + Infrastructure).

**By category:**
```
GET {{base_url}}/records?category=Payroll
Authorization: Bearer {{admin_token}}
```
**Expected:** 1 record.

**By date range:**
```
GET {{base_url}}/records?dateFrom=2024-06-15&dateTo=2024-06-20
Authorization: Bearer {{admin_token}}
```
**Expected:** Records with dates between Jun 15 and Jun 20.

**Combined:**
```
GET {{base_url}}/records?type=EXPENSE&dateFrom=2024-06-01&dateTo=2024-06-30
Authorization: Bearer {{admin_token}}
```
**Expected:** Both expense records.

**With pagination:**
```
GET {{base_url}}/records?page=0&size=2&sort=amount,desc
Authorization: Bearer {{admin_token}}
```
**Expected:** 2 records, sorted by amount descending.

---

### 4.7 Fetch a Single Record

```
GET {{base_url}}/records/{{record_id}}
Authorization: Bearer {{admin_token}}
```

**Expected:** `200 OK` — the consulting income record.

---

### 4.8 Update a Record

```
PUT {{base_url}}/records/{{record_id}}
Authorization: Bearer {{admin_token}}
Content-Type: application/json

{
  "amount": 5500.00,
  "description": "Q2 consulting retainer (revised)"
}
```

**Expected:** `200 OK` — response shows `"amount": 5500.0000` and `"version": 1`.

> **Note:** Only supplied fields are updated. `category` and `date` remain unchanged.

---

### 4.9 Soft Delete a Record

```
DELETE {{base_url}}/records/{{record_id}}
Authorization: Bearer {{admin_token}}
```

**Expected:** `204 No Content`

---

### 4.10 Verify Deleted Record is Gone

```
GET {{base_url}}/records/{{record_id}}
Authorization: Bearer {{admin_token}}
```

**Expected:** `404 Not Found`

```json
{
  "title": "Resource not found",
  "status": 404,
  "detail": "FinancialRecord not found with id: ..."
}
```

---

### 4.11 Verify Deleted Record Excluded from List

```
GET {{base_url}}/records
Authorization: Bearer {{admin_token}}
```

**Expected:** `totalElements: 2` — only the two expense records remain.

---

## 5. Dashboard Testing

> Requires at least 2 active records. If you deleted the income record in 4.9, create a new one first (with a different `Idempotency-Key`).

### 5.1 Get Full Summary (Admin)

```
GET {{base_url}}/dashboard/summary
Authorization: Bearer {{admin_token}}
```

**Expected:** `200 OK`

```json
{
  "totalIncome": 5000.0000,
  "totalExpense": 1500.0000,
  "netBalance": 3500.0000,
  "categoryTotals": [
    { "category": "Consulting",    "type": "INCOME",  "total": 5000.0000 },
    { "category": "Infrastructure","type": "EXPENSE", "total": 300.0000  },
    { "category": "Payroll",       "type": "EXPENSE", "total": 1200.0000 }
  ]
}
```

---

### 5.2 Get Summary (Analyst)

```
GET {{base_url}}/dashboard/summary
Authorization: Bearer {{analyst_token}}
```

**Expected:** `200 OK` — analysts can read the dashboard.

---

### 5.3 Get Category Breakdown

```
GET {{base_url}}/dashboard/categories
Authorization: Bearer {{admin_token}}
```

**Expected:** `200 OK` — same category totals as above, without the headline figures.

---

## 6. Audit Log Testing

### 6.1 Fetch All Audit Logs

```
GET {{base_url}}/audit
Authorization: Bearer {{admin_token}}
```

**Expected:** `200 OK` — paginated list of audit entries for every action taken so far.

```json
{
  "content": [
    {
      "id": 5,
      "actorEmail": "admin@finledger.com",
      "action": "DELETE",
      "entityType": "FinancialRecord",
      "entityId": "...",
      "payload": "{\"deletedAt\":\"...\"}",
      "timestamp": "...",
      "ipAddress": "127.0.0.1"
    },
    ...
  ],
  "page": 0,
  "size": 20,
  "totalElements": 5,
  "totalPages": 1,
  "last": true
}
```

---

### 6.2 Verify Specific Audit Events Exist

After the steps above, you should see these `action` values in the log:

| Action   | entityType        | Triggered by                  |
|----------|-------------------|-------------------------------|
| `CREATE` | `FinancialRecord` | Steps 4.1, 4.3, 4.4           |
| `UPDATE` | `FinancialRecord` | Step 4.8                      |
| `DELETE` | `FinancialRecord` | Step 4.9                      |
| `CREATE` | `User`            | Steps 2.1, 2.2                |
| `UPDATE` | `User`            | Steps 2.4, 2.6                |

---

### 6.3 Fetch with Pagination

```
GET {{base_url}}/audit?page=0&size=5&sort=timestamp,desc
Authorization: Bearer {{admin_token}}
```

**Expected:** Most recent 5 entries returned.

---

## 7. Access Control Testing

This section verifies the RBAC matrix is enforced correctly.

### 7.1 Analyst Cannot Create Records

```
POST {{base_url}}/records
Authorization: Bearer {{analyst_token}}
Content-Type: application/json
Idempotency-Key: a1b2c3d4-9999-9999-9999-000000000099

{
  "amount": 100.00,
  "type": "INCOME",
  "category": "Test",
  "date": "2024-01-01"
}
```

**Expected:** `403 Forbidden`

---

### 7.2 Analyst Can Read Records

```
GET {{base_url}}/records
Authorization: Bearer {{analyst_token}}
```

**Expected:** `200 OK`

---

### 7.3 Viewer Can Read Records

```
GET {{base_url}}/records
Authorization: Bearer {{viewer_token}}
```

**Expected:** `200 OK`

---

### 7.4 Viewer Cannot Access Dashboard

```
GET {{base_url}}/dashboard/summary
Authorization: Bearer {{viewer_token}}
```

**Expected:** `403 Forbidden`

---

### 7.5 Viewer Cannot Access Audit Logs

```
GET {{base_url}}/audit
Authorization: Bearer {{viewer_token}}
```

**Expected:** `403 Forbidden`

---

### 7.6 Analyst Cannot Access Audit Logs

```
GET {{base_url}}/audit
Authorization: Bearer {{analyst_token}}
```

**Expected:** `403 Forbidden`

---

### 7.7 Analyst Cannot Manage Users

```
POST {{base_url}}/users
Authorization: Bearer {{analyst_token}}
Content-Type: application/json

{
  "email": "hacker@finledger.com",
  "password": "password123",
  "role": "ADMIN"
}
```

**Expected:** `403 Forbidden`

---

### RBAC Summary

| Endpoint                          | ADMIN | ANALYST | VIEWER |
|-----------------------------------|-------|---------|--------|
| `POST /auth/login`                | ✅    | ✅      | ✅     |
| `POST /auth/register`             | ✅    | ✅      | ✅     |
| `POST /users`                     | ✅    | ❌ 403  | ❌ 403 |
| `GET /users`                      | ✅    | ❌ 403  | ❌ 403 |
| `PATCH /users/{id}/activate`      | ✅    | ❌ 403  | ❌ 403 |
| `POST /records`                   | ✅    | ❌ 403  | ❌ 403 |
| `GET /records`                    | ✅    | ✅      | ✅     |
| `PUT /records/{id}`               | ✅    | ❌ 403  | ❌ 403 |
| `DELETE /records/{id}`            | ✅    | ❌ 403  | ❌ 403 |
| `GET /dashboard/summary`          | ✅    | ✅      | ❌ 403 |
| `GET /dashboard/categories`       | ✅    | ✅      | ❌ 403 |
| `GET /audit`                      | ✅    | ❌ 403  | ❌ 403 |

---

## 8. Error Handling

All error responses follow RFC 7807 Problem Details format:

```json
{
  "type": "about:blank",
  "title": "<title>",
  "status": <code>,
  "detail": "<detail>",
  "timestamp": "2024-01-01T00:00:00Z"
}
```

### 8.1 Validation Error — Missing Required Field

```
POST {{base_url}}/records
Authorization: Bearer {{admin_token}}
Content-Type: application/json
Idempotency-Key: a1b2c3d4-0001-0001-0001-000000000099

{
  "type": "INCOME",
  "category": "Test",
  "date": "2024-01-01"
}
```

**Expected:** `400 Bad Request`

```json
{
  "title": "Validation failed",
  "status": 400,
  "detail": "amount: Amount is required"
}
```

---

### 8.2 Validation Error — Invalid Enum Value

```
POST {{base_url}}/records
Authorization: Bearer {{admin_token}}
Content-Type: application/json
Idempotency-Key: a1b2c3d4-0001-0001-0001-000000000099

{
  "amount": 100.00,
  "type": "INVALID_TYPE",
  "category": "Test",
  "date": "2024-01-01"
}
```

**Expected:** `400 Bad Request`

---

### 8.3 Missing Idempotency-Key Header

```
POST {{base_url}}/records
Authorization: Bearer {{admin_token}}
Content-Type: application/json

{
  "amount": 100.00,
  "type": "INCOME",
  "category": "Test",
  "date": "2024-01-01"
}
```

**Expected:** `400 Bad Request`

```json
{
  "title": "Missing required header",
  "status": 400,
  "detail": "Required header 'Idempotency-Key' is not present"
}
```

---

### 8.4 Record Not Found

```
GET {{base_url}}/records/00000000-0000-0000-0000-000000000000
Authorization: Bearer {{admin_token}}
```

**Expected:** `404 Not Found`

```json
{
  "title": "Resource not found",
  "status": 404,
  "detail": "FinancialRecord not found with id: 00000000-0000-0000-0000-000000000000"
}
```

---

### 8.5 Duplicate Email

```
POST {{base_url}}/users
Authorization: Bearer {{admin_token}}
Content-Type: application/json

{
  "email": "analyst@finledger.com",
  "password": "newpass123",
  "role": "VIEWER"
}
```

**Expected:** `409 Conflict`

```json
{
  "title": "Duplicate resource",
  "status": 409,
  "detail": "A user with email 'analyst@finledger.com' already exists"
}
```

---

### 8.6 Wrong Credentials

```
POST {{base_url}}/auth/login
Content-Type: application/json

{
  "email": "admin@finledger.com",
  "password": "wrongpassword"
}
```

**Expected:** `401 Unauthorized`

```json
{
  "title": "Authentication failed",
  "status": 401,
  "detail": "Invalid email or password"
}
```

---

### 8.7 Invalid Date Format

```
POST {{base_url}}/records
Authorization: Bearer {{admin_token}}
Content-Type: application/json
Idempotency-Key: a1b2c3d4-0001-0001-0001-000000000099

{
  "amount": 100.00,
  "type": "INCOME",
  "category": "Test",
  "date": "15-06-2024"
}
```

**Expected:** `400 Bad Request` (date must be `yyyy-MM-dd` format)

---

## 9. Database Verification (Optional)

Connect to PostgreSQL: `psql -U <user> -d finledger`

### Verify all active records

```sql
SELECT id, amount, type, category, date, deleted_at
FROM financial_records
ORDER BY created_at DESC;
```

### Verify soft-deleted records are present but flagged

```sql
SELECT id, amount, category, deleted_at
FROM financial_records
WHERE deleted_at IS NOT NULL;
```

> The application's `@SQLRestriction("deleted_at IS NULL")` hides these rows from all JPA queries, but they remain physically in the database.

### Verify all audit entries

```sql
SELECT a.id, u.email as actor, a.action, a.entity_type, a.entity_id, a.timestamp
FROM audit_log a
LEFT JOIN users u ON u.id = a.actor_id
ORDER BY a.timestamp DESC;
```

### Count audit events by action type

```sql
SELECT action, entity_type, COUNT(*) as total
FROM audit_log
GROUP BY action, entity_type
ORDER BY entity_type, action;
```

### Verify seeded admin user

```sql
SELECT id, email, role, status, created_at
FROM users
WHERE email = 'admin@finledger.com';
```

### Verify dashboard totals match the API response

```sql
SELECT
    SUM(CASE WHEN type = 'INCOME'  THEN amount ELSE 0 END) AS total_income,
    SUM(CASE WHEN type = 'EXPENSE' THEN amount ELSE 0 END) AS total_expense,
    SUM(CASE WHEN type = 'INCOME'  THEN amount ELSE -amount END) AS net_balance
FROM financial_records
WHERE deleted_at IS NULL;
```

### Category breakdown

```sql
SELECT category, type, SUM(amount) AS total
FROM financial_records
WHERE deleted_at IS NULL
GROUP BY category, type
ORDER BY category;
```

---

## 10. Quick Smoke Test Sequence

Run these in order to verify the app is healthy in under 2 minutes:

```
1.  POST /auth/login              → 200, get token
2.  GET  /users                   → 200, see admin user
3.  POST /users                   → 201, create analyst
4.  POST /records (key=KEY-001)   → 201, record created
5.  POST /records (key=KEY-001)   → 200, same record returned (idempotency)
6.  GET  /records                 → 200, totalElements=1
7.  PUT  /records/{id}            → 200, version incremented
8.  GET  /dashboard/summary       → 200, totals match
9.  DELETE /records/{id}          → 204
10. GET  /records/{id}            → 404 (soft deleted)
11. GET  /audit                   → 200, 3 entries (CREATE, UPDATE, DELETE)
12. GET  /records (analyst token) → 200 (read allowed)
13. POST /records (analyst token) → 403 (write blocked)
```

All 13 checks passing = system is working end-to-end. ✅
