# ShopKart E-Commerce Platform

> A full-stack clothing and apparel e-commerce web application built with **Java 17, Spring Boot 3, React (Vite), and PostgreSQL (Aiven)**—featuring JWT authentication, size-wise inventory tracking, order-time Email OTP verification, PDF payment slips, PIN-code address auto-fill, a customer support chatbot, and an Admin Analytics Dashboard.

---

## 🔗 Live Demo

| Part | Link |
|---|---|
| **Website (Frontend)** | https://shopkard001.vercel.app |
| **Backend API** | https://shopkart-backend-en3p.onrender.com |
| **API Health Check** | https://shopkart-backend-en3p.onrender.com/api/health/db |
| **Products API** | https://shopkart-backend-en3p.onrender.com/api/products |

> Note: The backend runs on a free tier, so the first request after a long idle period can take a minute while the server wakes up. After that, responses are fast (products API ~2-4 seconds for 120 products).

![ShopKart product](https://images.unsplash.com/photo-1596755094514-f87e34085b2c?auto=format&fit=crop&w=1000&q=85)

---

## 🏗️ Architecture

```mermaid
flowchart LR
    User([User Browser]) --> FE[React + Vite Frontend<br/>Vercel]
    FE -->|REST API / JSON| BE[Spring Boot 3 Backend<br/>Java 17 · Render · Docker]
    BE -->|Spring Data JPA| DB[(PostgreSQL<br/>Aiven)]
    BE --> JWT[JWT Auth<br/>HTTP-only cookie]
    BE --> Pay[Razorpay Test Mode<br/>+ Cash on Delivery]
```

**Request flow example — viewing products:**
1. React frontend calls `GET /api/products` on the Spring Boot backend.
2. Controller → Service → Spring Data JPA Repository.
3. Products, images, reviews and size-wise stock are loaded in bulk queries from PostgreSQL (no per-product N+1 queries).
4. JSON response is rendered as product cards in React.

---

## 🛠️ Tech Stack

| Layer | Technology |
|---|---|
| Frontend | React 18, Vite, JavaScript, CSS |
| Backend | Java 17, Spring Boot 3, Spring Security, Spring Data JPA |
| Database | PostgreSQL (Aiven), Flyway migrations, HikariCP |
| Authentication | JWT in HTTP-only cookies, BCrypt password hashing, role-based access (ADMIN / CUSTOMER) |
| Build & Deploy | Maven, Docker, Render (backend), Vercel (frontend) |
| Testing | JUnit / Spring Boot integration tests (34 tests) |

---

## 📈 Engineering Highlights

- **MySQL → PostgreSQL migration:** converted the full backend (driver, Flyway migration SQL, dialect, deployment config) from MySQL to PostgreSQL for cloud deployment, verified with tests and a real PostgreSQL run before deploying.
- **Performance fix (N+1 queries):** the products API initially took ~89 seconds because images, reviews and size stock were queried per product. Rewrote it with bulk loading (EntityGraph + single queries for reviews/size stock), bringing it down to ~4 seconds.
- **Progressive data seeding:** sample catalog (6 categories, 120 products, coupons) seeds in committed batches with progress logs, so a slow cloud database does not block startup.
- **Security:** no hardcoded passwords or JWT secrets in code — all secrets come from environment variables; admin account is seeded only when `ADMIN_PASSWORD` is set in the host settings.
- **SEO:** meta description, `robots.txt`, `sitemap.xml`, and Google Search Console verification — the live site is indexed on Google.

---

## 🌟 Features Overview

- **Authentication & Security:**
  - Customer registration and login via username or email with **BCrypt** password hashing.
  - Stateful JWT authentication stored in HTTP-only cookies and `jwt_tokens` database table with logout revocation.
  - Password change and OTP-based password reset flows (`AuthController`, `OtpService`).
  - Role-based access control (`ADMIN` / `CUSTOMER`) enforced server-side.

- **Catalog, Size-Wise Inventory & Reviews:**
  - 6 curated apparel categories (`Men`, `Women`, `Kids`, `Ethnic Wear`, `Hoodies & Tees`, `Winter Wear`) with `120` seeded sample products (`20` per category when empty).
  - Multi-image product carousel (`product_images`), normalized per-size stock tracking (`product_sizes`), wishlist (`wishlist`), and verified-purchase customer reviews (`reviews`).

- **Cart, PIN Auto-Fill & Atomic Checkout:**
  - Real-time bag management (`cart_items`) with size-aware stock validation and tiered/promotional coupons (`coupons`, including `FIRST10`, `ORDER10`, `ORDER15`, `ORDER20`).
  - 6-digit Indian PIN code lookup (`/api/pincode/{pin}`) with backend caching across Checkout, Saved Addresses (`saved_addresses`), and Product Delivery checks.
  - Order-time **Email OTP verification** (hashed OTPs in `otp_verifications` with 5-minute expiry, 3 attempts, and resend rate limiting).
  - Server-side price verification and atomic stock deduction across `orders`, `order_items`, `payments`, and `product_sizes` inside a single database transaction.
  - Razorpay Test Mode & Cash on Delivery (`COD`) payment flows + downloadable **PDF payment slips** (`PaymentSlipPdfService`) and email receipts with retry support.

- **Customer Support Chatbot & Ticketing:**
  - Interactive storefront chatbot (`POST /api/chat`) supporting product search, price filters, order tracking, FAQ lookup (`faqs`), unanswered question logging (`chat_messages`), and optional Google Gemini integration.
  - Customer-to-Admin support ticketing (`help_queries`) for queries, order issues, and replies.

- **Admin Dashboard & Monitoring:**
  - Live database-backed KPIs, low-stock & out-of-stock alerts, category stock distribution, Day/Month/Year best-selling product rankings, order fulfillment & return/refund management, review moderation, real-time order notifications, audit logs, and CSV/PDF report exports.
  - Database health endpoint at `GET /api/health/db` (HikariCP + PostgreSQL status without exposing credentials).

---

## 🚀 Quick Start Guide

### 1. Configure Environment Variables
Copy `.env.example` to `.env` at the project root and set your local values (never commit `.env`):
```env
DB_HOST=localhost
DB_PORT=5432
DB_NAME=defaultdb
DB_USER=avnadmin
DB_PASSWORD=your_postgres_password
```
*(Optional email, Razorpay Test Mode, and Gemini keys are documented in `.env.example`.)*

### 2. Start the Java Backend (`backend/`)
```bash
cd backend
mvn spring-boot:run
```
- **Backend URL:** `http://localhost:8080`
- **DB Health Check:** `http://localhost:8080/api/health/db`

### 3. Start the React Frontend (`frontend/`)
In a separate terminal:
```bash
cd frontend
npm install
npm run dev
```
- **Frontend URL:** `http://localhost:3000` (built with **React 18 + Vite**, proxying `/api/*` and `/admin/*` to port `8080`).
- New accounts created from the registration page are automatically assigned the `CUSTOMER` role.

---

## 🗄️ PostgreSQL Database Tables

Flyway (`db/migration/V1__init_schema.sql`) creates the relational schema in PostgreSQL `defaultdb` on Aiven (Hibernate validates it in prod with `ddl-auto=validate`) with primary keys, foreign keys, and indexes:
- **Core Commerce:** `users`, `categories`, `products`, `product_sizes`, `product_images`, `cart_items`, `wishlist`, `saved_addresses`, `coupons`
- **Orders & Payments:** `orders`, `order_items`, `payments`, `otp_verifications`
- **Support & Reviews:** `reviews`, `help_queries`, `faqs`, `chat_sessions`, `chat_messages`
- **Auth & Admin:** `jwt_tokens`, `store_settings`, `admin_notifications`, `admin_audit_logs`, `admin_report_logs`

---

## 📁 Project Directory Structure

```text
Project-03/
├── .env.example                 # Required environment variable names (DB, Email, Razorpay, Gemini)
├── .gitignore                   # Excludes .env, secrets, DB files, build outputs & node_modules
├── schema.sql                   # Base PostgreSQL database schema
├── ARCHITECTURE.md              # System architecture overview
├── README.md                    # Documentation and setup guide
├── backend/                     # Spring Boot 3 Java Application
│   ├── pom.xml                  # Maven build configuration
│   └── src/main/
│       ├── java/com/urbanthreads/ecommerce/
│       │   ├── config/          # Seeders & startup failure analyzer
│       │   ├── controller/      # REST APIs (/api/*, /admin/*, /api/health/db)
│       │   ├── dto/             # Request/Response DTOs
│       │   ├── entity/          # JPA entities with PKs, FKs, and indexes
│       │   ├── repository/      # Spring Data JPA repositories
│       │   ├── security/        # JWT filter, SecurityConfig, CORS
│       │   └── service/         # Business logic & transactional services
│       └── resources/
│           └── application.properties
└── frontend/                    # React 18 + Vite Web Application
    ├── package.json
    └── src/
        ├── components/          # Header, Footer, ProductCard, ChatbotWidget, Modals
        ├── context/             # AuthContext
        ├── pages/               # Home, ProductDetail, Cart, Orders, Wishlist, Addresses, Support, Admin
        └── services/            # API client helpers
```
