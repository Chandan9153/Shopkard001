# ARCHITECTURE.md - Shopkart E-Commerce Platform

> Clothing & Apparel E-Commerce Platform built strictly according to the Course PRD & Database Design specification.

---

## 1. Project Overview
- **Brand / Store Name:** Shopkart (Shopkart Apparel Co.)
- **Store Domain:** Men's, Women's, Streetwear, Ethnic Wear, and Winter Apparel & Accessories.
- **Goal:** A full-stack e-commerce web application featuring secure JWT authentication with session invalidation, category-based clothing catalog, shopping cart with stock enforcement, Razorpay payment integration with signature verification, historical order snapshots, and comprehensive Admin dashboard with business analytics.

---

## 2. Tech Stack

| Layer | Technology | Details |
|---|---|---|
| **Backend** | Java 17 + Spring Boot 3 | REST API, Spring Security, BCrypt, Spring Data JPA / JDBC, Maven |
| **Database** | MySQL (with H2 in-memory MySQL mode for zero-config dev) | 8 Normalized relational tables, foreign key constraints, cascade deletes |
| **Security** | JWT (JSON Web Tokens) + HTTP-only Cookies | Token stored in DB `jwt_tokens` table; stateful logout revocation; role-based access control |
| **Payment** | Razorpay Payment Gateway (Test Mode) | Server-side Razorpay SDK order creation, client-side Razorpay Checkout, HMAC SHA-256 signature verification |
| **Frontend** | React / Modern Responsive Web UI | Component-driven architecture (Header, Navbar, Product Grid, Modals, Cart, Order History, Admin Back-Office) |
| **Styling** | Modern CSS3 (Clean, responsive flexbox & grid design with luxury clothing aesthetic) |

---

## 3. Database Schema (8 Tables)

1. **`users`**:
   - `user_id` (INT, PK, AUTO_INCREMENT)
   - `username` (VARCHAR(255), UNIQUE, NOT NULL)
   - `email` (VARCHAR(255), UNIQUE, NOT NULL)
   - `password` (VARCHAR(255), NOT NULL, BCrypt hashed)
   - `role` (ENUM('ADMIN','CUSTOMER'), NOT NULL)
   - `created_at` (TIMESTAMP DEFAULT CURRENT_TIMESTAMP)
   - `updated_at` (TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP)

2. **`jwt_tokens`**:
   - `token_id` (INT, PK, AUTO_INCREMENT)
   - `user_id` (INT, FK -> `users(user_id)`)
   - `token` (VARCHAR(255), NOT NULL)
   - `created_at` (TIMESTAMP DEFAULT CURRENT_TIMESTAMP)
   - `expires_at` (TIMESTAMP NOT NULL)

3. **`categories`**:
   - `category_id` (INT, PK, AUTO_INCREMENT)
   - `category_name` (VARCHAR(255), UNIQUE, NOT NULL)
   - *Sample Clothing Categories:* "Men's Casuals", "Women's Collection", "Streetwear & Hoodies", "Ethnic & Festive", "Winter & Outerwear"

4. **`products`**:
   - `product_id` (INT, PK, AUTO_INCREMENT)
   - `name` (VARCHAR(255), NOT NULL)
   - `description` (TEXT)
   - `price` (DECIMAL(10,2), NOT NULL)
   - `stock` (INT, NOT NULL)
   - `category_id` (INT, FK -> `categories(category_id)`)
   - `created_at`, `updated_at` (TIMESTAMP)

5. **`product_images`**:
   - `image_id` (INT, PK, AUTO_INCREMENT)
   - `product_id` (INT, FK -> `products(product_id)` ON DELETE CASCADE)
   - `image_url` (TEXT, NOT NULL)

6. **`cart_items`**:
   - `id` (INT, PK, AUTO_INCREMENT)
   - `user_id` (INT, FK -> `users(user_id)`)
   - `product_id` (INT, FK -> `products(product_id)`)
   - `quantity` (INT, NOT NULL)

7. **`orders`**:
   - `order_id` (VARCHAR(255), PK, generated: ORD + YYYYMMDD + Sequence)
   - `user_id` (INT, FK -> `users(user_id)`)
   - `total_amount` (DECIMAL(10,2), NOT NULL)
   - `status` (ENUM('PENDING','SUCCESS','FAILED'), NOT NULL DEFAULT 'PENDING')
   - `razorpay_order_id` (VARCHAR(255))
   - `created_at`, `updated_at` (TIMESTAMP)

8. **`order_items`**:
   - `id` (INT, PK, AUTO_INCREMENT)
   - `order_id` (VARCHAR(255), FK -> `orders(order_id)`)
   - `product_id` (INT, FK -> `products(product_id)`)
   - `quantity` (INT, NOT NULL)
   - `price_per_unit` (DECIMAL(10,2), NOT NULL — captured historical snapshot)
   - `total_price` (DECIMAL(10,2), NOT NULL — quantity * price_per_unit)

---

## 4. API Conventions

### Catalog & Browsing Endpoints
- `GET /api/categories` - Public: List all clothing categories for browsing.
- `GET /api/products?category={name}` - Public: List apparel products with 5 distinct camera angles of the SAME garment (Front Look, Collar & Neck, Chest & Buttons, Hem & Stitching, Fit & Silhouette), Amazon/Flipkart style ratings, reviews, sizes, and specs.

### Customer & Auth Endpoints
- `POST /api/users/register` - Public: Register new customer (always role `CUSTOMER`).
- `POST /api/auth/login` - Public: Authenticate user, issue JWT token in `authToken` cookie and record in `jwt_tokens`.
- `POST /api/auth/logout` - Protected: Delete token from `jwt_tokens` and clear cookie.
- `GET /api/auth/me` - Protected: Return current authenticated user `{ username, role }`.
- `GET /api/cart/count` - Protected: Returns total item count (sum of quantities) for header badge.
- `GET /api/cart` - Protected: Get items in user's cart + order summary (subtotal, shipping, grand total).
- `POST /api/cart/add` - Protected: Add product to cart (or increment existing quantity).
- `PUT /api/cart/update` - Protected: Update quantity for an item (quantity 0 removes; stock limits enforced).
- `DELETE /api/cart/remove` - Protected: Remove product from user's cart.
- `POST /api/payment/create` - Protected: Create Razorpay order in paise, save PENDING order with `razorpay_order_id`.
- `POST /api/payment/verify` - Protected: Verify HMAC SHA-256 signature, mark order SUCCESS, snapshot order items, clear cart.
- `GET /api/orders` - Protected: Fetch logged-in customer's SUCCESS orders, newest first.

### Admin Endpoints (`/admin/**` - Role `ADMIN` Only)
- `POST /admin/products/add` - Add clothing product with images & category assignment.
- `DELETE /admin/products/delete` - Remove product from store catalog & current active carts (preserves old order records).
- `GET /admin/user/getbyid` - View user details (username, email, role, date) without password.
- `POST /admin/user/modify` - Update user username, email, or role.
- `GET /admin/business/daily` - Daily sales revenue & category-wise product count for date.
- `GET /admin/business/monthly` - Monthly sales revenue & category-wise product count for month/year.
- `GET /admin/business/yearly` - Yearly sales revenue & category-wise product count for year.
- `GET /admin/business/overall` - Lifetime sales revenue & category-wise breakdown.

---

## 5. Security & Business Rules Checklist
1. **Password Security:** BCrypt password hashing; passwords never exposed in responses or logs.
2. **Role Elevation Guard:** Registration form only creates `CUSTOMER`. `ADMIN` user created at system startup.
3. **HTTP Status Standards:** Unauthenticated calls return `401 Unauthorized`; unauthorized role access returns `403 Forbidden`.
4. **Stateful JWT Invalidation:** Logout explicitly deletes token from `jwt_tokens` table. Filter rejects expired or deleted tokens.
5. **Exact Price Integrity:** Calculations handled strictly on backend using database prices; decimal precision maintained.
6. **Immutable Orders:** `order_items` stores historical unit prices so future price changes do not distort historic order invoices.
7. **Payment Verification:** Orders only transition to `SUCCESS` upon cryptographic server-side signature validation.
8. **Admin Isolation:** All `/admin/*` routes strictly blocked for non-admin accounts.

---

## 6. Current Implementation Progress
- [x] PRD & Database Design Analysis Completed
- [x] ARCHITECTURE.md Specified
- [x] Database Schema Initialization & Seed Data (Clothing Catalog)
- [x] Authentication Service (Entities, Repositories, JWT Filter, Auth Controller)
- [x] Product Catalog Service & Categories
- [x] Cart Management Service (Stock Validation, Order Summary, Badge)
- [x] Razorpay Payment Integration & Order Service (HMAC Signature Verification, Historical Price Snapshot)
- [x] Admin Back-Office & Business Reports (Reusable Modal, Daily/Monthly/Yearly/Overall SQL Aggregates)
- [x] Frontend Web Application (Customer UI + Admin Dashboard + Single Page App)
- [x] Amazon/Flipkart Multi-Angle View: 5 camera angles & detail crops of the SAME garment per product with thumbnail angle captions, prev/next navigation, active angle indicator badge, and roll-over fabric zoom.
