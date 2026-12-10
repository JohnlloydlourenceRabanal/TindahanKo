# TindahanKo

<p align="center">
  <img src="assets/tindahanko-logo.jpg" alt="TindahanKo Logo" width="420" style="border-radius: 8px;"/>
</p>

> **A Web-Based Inventory and Customer Credit Management System with SMS Reminders and Digital Payment Integration for Neighborhood Sari-Sari Stores**  
> *Course:* IT342 - Systems Integration and Architecture 1  
> *Author:* John Lloyd Lourence C. Rabanal  
> *Submission:* Project Hardening – Core Feature and External Integrations (Increments 1, 2 & 3 Hardened)  
> *Branch:* `main` (Consolidated via `develop` integration branch & feature/hardening/test Pull Requests)

---

## Project Hardening Deliverables & Verification Checklist
All core features, account/security modules, and external system integrations have been hardened, verified with 17 automated JUnit 5 + MockMvc tests, and documented in [`docs/TindahanKo-Rabanal-JohnLloydLourence-G01-Hardening.pdf`](docs/TindahanKo-Rabanal-JohnLloydLourence-G01-Hardening.pdf):

| Hardening Area | Status | Key Safeguards Implemented |
|---|---|---|
| **1. Previous Issues Resolved (`ISS-01`)** | ✅ Complete | Added live External Gateway Health & Fallback Diagnostics across backend and React UI (`/owner/analytics`, `/forgot-password`, `/owner/ledger`) so operators and users clearly distinguish live carrier/SMTP delivery from resilient audit fallback. |
| **2. Validation & Error Handling** | ✅ Complete | Strict Jakarta Bean Validation (`@Valid`, `@NotBlank`, `@Size`, `@Email`, `@Pattern`, `@DecimalMin`, `@Min`, `@Max`) on all request DTOs; `@RestControllerAdvice` returning consistent stack-trace-free JSON for HTTP `400`, `401`, `403`, `404`, `409`, and `500`; dedicated React `404 Not Found` and `403 Access Denied` pages. |
| **3. Security & Access Control** | ✅ Complete | Spring Security + `@PreAuthorize` backend RBAC; IDOR cross-user record ownership checks (`403 Forbidden` on `/api/user/{userId}/profile` and `/api/customer/portal/{customerId}`); BCrypt factor 10; automatic React logout & `/login?expired=1` redirect on expired JWTs; wildcard `*` CORS blocked; 100% DTO responses (no entity or password hash leakage). |
| **4. Data Integrity & Pagination** | ✅ Complete | JPA & DB column constraints (`nullable`, `unique`, `length`), `@Transactional` ACID rollbacks on multi-step sales/payments, safe product archiving & debtor delete protection (`409 Conflict`), server-side pagination (`page`, `size`) on growing list endpoints (`products`, `customers`, `sales`, `sms/logs`), and React duplicate-submit locks + delete confirmations. |
| **5. External Integration Resilience** | ✅ Complete | Explicit `5000ms` connect and read timeouts (`HttpClientConfig` + SMTP timeouts) on **1) Semaphore SMS API v4** and **2) Gmail SMTP / Resend REST Email API**; structured backend `logger.error` logging; non-crashing graceful fallbacks with clear user-facing messages. |
| **6. Automated Backend Tests** | ✅ Complete | **17 passing JUnit 5 + Spring Boot Test + MockMvc tests** (`HardeningIntegrationTests` [12], `Increment3IntegrationTests` [4], `TindahankoBackendApplicationTests` [1]) covering valid flows, `400`, `401`, `403` RBAC & IDOR, `404`, `409`, pagination, and external SMS & Email failure simulation. |

---

## Increment 3 Deliverables & Verification Checklist
All mandatory core features and additional SRS features for **Increment 3** are fully operational, integrated across ReactJS + Spring Boot + PostgreSQL, and verified with automated end-to-end integration tests:

| Requirement / Deliverable | SRS FR IDs | Status | Implementation Details |
|---|---|---|---|
| **1. Product & Stock Management** | `FR-002` – `FR-006` | ✅ Complete | Full product CRUD, category/status filtering (`IN_STOCK`, `LOW_STOCK`, `OUT_OF_STOCK`), reorder threshold highlighting, manual stock restock/deduction with negative-stock prevention, and safe archiving when referenced by sales or SMS logs. |
| **2. Point of Sale & Credit Recording** | `FR-007` – `FR-011` | ✅ Complete | Interactive split-pane POS terminal with automatic subtotal & total calculation, Cash vs. Credit (*Utang*) recording, atomic `@Transactional` inventory deduction (`NFR-001`, `NFR-010`), and strict server/client credit limit overflow blocking (`FR-011`). |
| **3. Customer Utang Ledger** | `FR-012` – `FR-016` | ✅ Complete | Customer profile CRUD (validated Philippine mobile number, address/note, credit limit, due date), 3-step cash repayment recording, automatic running balance updates, chronological ledger history, and status reconciliation (`Paid`, `Partially Paid`, `Unpaid`). |
| **4. Customer Balance Portal** | `FR-017` – `FR-020` | ✅ Complete | Dual access: authenticated Customer Dashboard (`/customer/dashboard`) automatically synced by registered mobile number AND public 11-digit Philippine mobile lookup portal (`/portal`) showing live balance, credit limit, due date, itemized credit purchases, and payment history. |
| **5. Automated SMS Notification System** | `FR-021` – `FR-025` | ✅ Complete | Semaphore SMS API v4 integration with graceful console simulation fallback for Utang Purchase Alerts (`FR-021`), Manual & Bulk Due Date Reminders (`FR-022`), Low Stock Owner Alerts (`FR-023`), Payment Confirmation Receipts (`FR-024`), and persistent `sms_logs` audit trail (`FR-025`). |
| **6. Sales & Receivables Analytics + 1-Click Export** | `FR-029` – `FR-031` | ✅ Complete | Live analytics dashboard showing today's revenue, 7-day sales trend chart, top-selling products chart, highest unpaid debtors, collection rate, inventory valuation, and 1-click CSV & PDF report exports (`sales`, `inventory`, `receivables`). |
| **7. Increment 3 Completion Report** | — | ✅ Complete | Formal completion report generated using the official IT342 template and committed at [`docs/Increment-3-Completion-Report.pdf`](docs/Increment-3-Completion-Report.pdf). |

---

## Increment 2 Deliverables & Verification Checklist
All core functional and architectural requirements for **Increment 2** are fully operational, tested, and integrated on the `main` branch:

| Requirement / Deliverable | Status | Implementation Details |
|---|---|---|
| **1. User Profile Management** | ✅ Complete | Authenticated users can view and edit their own profile (`fullName`, `mobileNumber`). Inputs validated with Philippine phone regex (`^(09\|\+639)\d{9}$`). Strict uniqueness check prevents mobile number duplicates across users. |
| **2. Reset Password (Forgot Password)** | ✅ Complete | Self-service password recovery available via login page. Issues a secure, single-use, 15-minute expiring verification token. Hashes new password with BCrypt (work factor 10) and permanently invalidates used tokens. |
| **3. Change Password** | ✅ Complete | Authenticated users can update their password. Enforces mandatory current password verification, minimum 8 characters, confirmation matching, and prevents reusing the current password. |
| **4. Database Schema Extension** | ✅ Complete | Created `password_reset_tokens` table in PostgreSQL with foreign key cascade to `users`, indexed token, and expiry management. |
| **5. Increment 2 Completion Report** | ✅ Complete | Formal 4-page report generated and committed at [`docs/Increment-2-Completion-Report.pdf`](docs/Increment-2-Completion-Report.pdf). |

---

## Increment 1 Deliverables & Verification Checklist
All core functional and architectural requirements for **Increment 1** remain fully operational:

| Requirement / Deliverable | Status | Implementation Details |
|---|---|---|
| **1. User Account Creation** | ✅ Complete | Public customer registration with mobile number regex (`^(09\|\+639)\d{9}$`), duplicate prevention, and BCrypt work factor 10 password hashing. |
| **2. User Login & Logout** | ✅ Complete | Stateless JJWT (HS512/HS256) authentication, authenticated session persistence via React Context, and clean logout / account switching. |
| **3. Role-Based Dashboards** | ✅ Complete | Dedicated dashboards for **Store Owner** (management hub) and **Customer** (credit overview) with client-side route guards and backend `@PreAuthorize` security. |
| **4. Database Integration** | ✅ Complete | PostgreSQL cloud instance hosted on Supabase connected via pooled connection with auto-table mapping. |
| **5. Brand & UI Consistency** | ✅ Complete | Official TindahanKo logo branding and harmonized color palette integrated across navigation, forms, and headers. |
| **6. Repository & Branch Integrity** | ✅ Complete | All project files, documentation, backend, and frontend fully merged on the `main` branch. |

---

## 1. Project Overview
**TindahanKo** is designed for community sari-sari stores in the Philippines to replace vulnerable paper notebooks (*kuwaderno*) with an automated, web-based system. 

For **Increment 1**, the system delivers a complete, secure **User Accounts and Authentication** module with:
* **User Account Creation:** Validated registration for Store Owners and Customers with BCrypt password hashing.
* **User Login and Logout:** Stateless JWT authentication, secure session handling, and protected routes.
* **Role-Based User Dashboards:** Separate dashboards for `STORE_OWNER` (Admin) and `CUSTOMER` (Borrower) with strict Role-Based Access Control (RBAC) enforced on both the React frontend and Spring Boot backend.

---

## 2. Tech Stack
* **Backend:** Spring Boot (Java 17+), Spring Security, Spring Data JPA, Hibernate, JJWT (io.jsonwebtoken 0.12.6)
* **Frontend:** ReactJS (Vite, React Router v6, Context API, CSS3)
* **Database:** PostgreSQL (Cloud-hosted on Supabase)
* **Architecture:** Decoupled 3-tier RESTful API with stateless JWT session management

---

## 3. Prerequisites
Ensure you have the following installed on your machine:
* **Java Development Kit (JDK):** Version 17 or higher (`java -version`, `javac -version`)
* **Node.js:** Version 18 or higher with npm (`node -v`, `npm -v`)
* **Git:** Version 2.x (`git --version`)
* *(Maven is included via the provided `./mvnw.cmd` wrapper; no global Maven installation required)*

---

## 4. Supabase Database Setup
1. Create a free PostgreSQL project on [Supabase](https://supabase.com).
2. Open the **SQL Editor** in your Supabase dashboard and execute the following DDL script:

```sql
CREATE TABLE IF NOT EXISTS users (
    user_id BIGSERIAL PRIMARY KEY,
    username VARCHAR(50) UNIQUE NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(100) NOT NULL,
    mobile_number VARCHAR(15) NOT NULL,
    role VARCHAR(20) NOT NULL CHECK (role IN ('STORE_OWNER', 'CUSTOMER')),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_users_username ON users(username);
```

---

## 5. Environment Configuration

### Backend Configuration (`backend/.env`)
Copy `backend/.env.example` to `backend/.env` and update with your Supabase credentials:

```properties
PORT=8080
SPRING_DATASOURCE_URL=jdbc:postgresql://<YOUR_SUPABASE_POOLER_HOST>:5432/postgres?sslmode=require
SPRING_DATASOURCE_USERNAME=postgres.<YOUR_PROJECT_REF>
SPRING_DATASOURCE_PASSWORD=your_actual_db_password
JWT_SECRET=TindahanKoSuperSecretKeyForJwtAuthenticationSecurityWorkFactor2026
JWT_EXPIRATION_MS=86400000
CORS_ALLOWED_ORIGINS=http://localhost:5173
```
> **Security Note:** Real `.env` files are strictly excluded from version control via `.gitignore`. Never commit passwords to GitHub.

### Frontend Configuration (`frontend/.env`)
Copy `frontend/.env.example` to `frontend/.env`:

```properties
VITE_API_BASE_URL=http://localhost:8080/api
```

---

## 6. How to Run the Application

### Running the Backend (Spring Boot)
1. Open a terminal and navigate to the `backend` directory:
   ```bash
   cd backend
   ```
2. Start the Spring Boot application using the Maven Wrapper:
   ```bash
   # Windows PowerShell / CMD
   .\mvnw.cmd spring-boot:run

   # macOS / Linux
   ./mvnw spring-boot:run
   ```
3. The backend will boot up and listen on: **`http://localhost:8080`**.

### Running the Frontend (React Vite)
1. Open a second terminal and navigate to the `frontend` directory:
   ```bash
   cd frontend
   ```
2. Install dependencies (first-time only):
   ```bash
   npm install
   ```
3. Start the Vite development server:
   ```bash
   npm run dev
   ```
4. Access the web app in your browser at: **`http://localhost:5173`**.

### Running the Automated Backend Tests (JUnit 5 + MockMvc)
All automated unit, integration, security (RBAC & IDOR), validation, pagination, and external-failure resilience tests run against an isolated in-memory H2 database (PostgreSQL compatibility mode) with zero external network dependencies required:

1. Navigate to the `backend` directory:
   ```bash
   cd backend
   ```
2. Run the Maven test suite:
   ```bash
   # macOS / Linux / Git Bash
   ./mvnw test

   # Windows PowerShell / CMD
   .\mvnw.cmd test
   ```
3. Expected output: **`Tests run: 17, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS`**.

---

## 7. Default Ports & Service Summary

| Service | Technology | Port / URL | Description |
| :--- | :--- | :--- | :--- |
| **Frontend Client** | ReactJS + Vite | `http://localhost:5173` | Single-Page Application (Login, Register, Dashboards) |
| **Backend API** | Spring Boot | `http://localhost:8080` | REST API, Spring Security, JWT Validation |
| **Database** | PostgreSQL | Supabase Cloud (`:5432`) | Persistent transactional user & ledger storage |

---

## 8. User Roles & Verification Guide

### System Roles Defined in SRS

| Role | Target Actor | Accessible Dashboard | Responsibilities & Permissions |
| :--- | :--- | :--- | :--- |
| **`STORE_OWNER`** | Sari-Sari Store Owner (Admin) | `/owner/dashboard` | Full store administration, product catalog, POS cash/utang sales recording, customer profile management, and analytics overview. |
| **`CUSTOMER`** | Store Customer (Borrower) | `/customer/dashboard` | Access to Customer Balance Portal, views running debt balance, credit limit, due date, and payment status. |

### How to Test Each Role
1. **Test Registration:**
   * Open `http://localhost:5173/register`.
   * Fill in Full Name, Username, Philippine Mobile Number (`09XXXXXXXXX`), and Password.
   * Choose role: **Sari-Sari Store Owner** or **Store Customer**.
   * Click **Create Account** $\rightarrow$ User is saved to PostgreSQL with a BCrypt hash, JWT is issued, and user is redirected to their specific dashboard.
2. **Test Duplicate Prevention:**
   * Try registering again with the exact same username or mobile number.
   * Verify that an inline validation error appears: *"Username '...' is already registered"*.
3. **Test Bad Credentials:**
   * Go to `http://localhost:5173/login`.
   * Enter an incorrect password $\rightarrow$ Verify error: *"Invalid username or password"*.
4. **Test Role-Based Access Control (RBAC):**
   * Log in as a **Customer** (`customer_ana`).
   * Manually type `http://localhost:5173/owner/dashboard` into the browser URL bar.
   * Verify you are blocked by the route guard and redirected to the `/unauthorized` (403 Access Denied) page.
   * Verify the Spring Boot backend returns HTTP 403 Forbidden if a Customer tries to fetch `/api/owner/dashboard`.
5. **Test Logout:**
   * Click the **Logout** button in the top navigation bar.
   * Verify that your token and user data are purged from `localStorage`.
   * Try navigating directly to `/owner/dashboard` $\rightarrow$ You are redirected to `/login`.

---

## 9. Authentication & RBAC API Endpoint Reference

| Method | Endpoint | Access Level | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/auth/register` | Public | Registers a new user (`STORE_OWNER` or `CUSTOMER`) with BCrypt password hashing. Returns JWT token. |
| `POST` | `/api/auth/login` | Public | Authenticates credentials and returns JWT Bearer token + user role profile. |
| `GET` | `/api/auth/me` | Authenticated | Retrieves current authenticated user profile using JWT token. |
| `GET` | `/api/owner/dashboard` | `ROLE_STORE_OWNER` | Retrieves Store Owner command center metrics. Rejects non-owners with HTTP 403. |
| `GET` | `/api/customer/dashboard`| `ROLE_CUSTOMER` | Retrieves Customer balance portal overview. Rejects non-customers with HTTP 403. |

---

## 10. Security Compliance
* **NFR-007 (Password Encryption):** Passwords are encrypted before storage using `BCryptPasswordEncoder` with a work factor of 10. Exactly 0 plaintext passwords stored.
* **NFR-009 (Role-Based Access Control):** All administrative and customer endpoints are strictly protected by Spring Security filters and JWT claims.
