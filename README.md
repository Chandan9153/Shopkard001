# Urban Threads E-Commerce Platform

> A full-stack clothing and apparel e-commerce web application built strictly according to the **Apps Building With Vibe Coding** Course PRD & Database Design specification.

---

## 🌟 Features Overview

- **Authentication Service:**
  - Secure registration (role is strictly enforced as `CUSTOMER` by the backend).
  - Login via username or email with BCrypt password hashing.
  - Stateful JWT token management stored in `jwt_tokens` database table.
  - Secure logout that deletes the token record from the database and clears the browser cookie.
  - Role-based route guarding (`401 Unauthorized` for missing token, `403 Forbidden` for non-admin accounts).

- **Product & Catalog Service:**
  - 5 Curated apparel categories: *Men's Wear, Women's Collection, Streetwear & Hoodies, Ethnic & Festive, Winter & Outerwear*.
  - Category navigation tabs with responsive filtering.
  - Apparel cards displaying high-res garment imagery, descriptions, stock count, and price in Indian Rupees (`₹`).

- **Cart Management Service:**
  - Real-time cart count badge in the navigation header (sum of product quantities).
  - Stock limits strictly validated on the backend.
  - Increment/decrement quantity controls (`0` automatically removes the item).
  - Dynamic Order Summary with backend price calculations and threshold-based shipping (`₹99` or **FREE** for orders above `₹1,999`).

- **Razorpay Payment Integration:**
  - Server-side Razorpay order generation in **paise** (`₹ × 100`).
  - Seamless Razorpay Checkout UI with test credentials prefilled.
  - Cryptographic HMAC SHA-256 signature verification before order completion.
  - Automatic order status transition: `PENDING` ➔ `SUCCESS` (or `FAILED` if payment is declined).

- **Order Management & Historical Snapshot:**
  - Immutable purchase snapshot: `order_items` permanently saves `price_per_unit` at purchase time, ensuring past invoices remain unchanged even if product prices are later updated by an admin.
  - Customer order history page displaying all `SUCCESS` orders, newest first.

- **Admin Back-Office & Business Reports:**
  - Separate Admin Portal at `/admin/login`.
  - Reusable modal dialog powering all 8 admin operations:
    1. **Add Product:** Create new garments with photos, category, and inventory.
    2. **Delete Product:** Safely remove products from store and active carts.
    3. **View User Details:** Inspect accounts without exposing passwords.
    4. **Modify User:** Update username, email, or role permissions.
    5. **Daily Business:** Category sales and revenue for a selected date.
    6. **Monthly Business:** Aggregated sales metrics for month/year.
    7. **Yearly Business:** Annual revenue breakdown.
    8. **Overall Business:** Lifetime store revenue analytics.

---

## 🚀 Quick Start Guide (Two Separate Projects)

This repository is organized into two completely separate, decoupled projects:

### 1. Start the Java Backend (`backend/`)
```bash
cd backend
mvn spring-boot:run
```
- **Backend Port:** `http://localhost:8080`
- REST APIs under `/api/*` and `/admin/*`
- Embedded database initialization with clothing seed data and demo admin/customer accounts.

### 2. Start the React Frontend (`frontend/`)
In a separate terminal:
```bash
cd frontend
npm run dev
```
- **Frontend Port:** `http://localhost:3000`
- Built with **React 18 + Vite**
- Automatic proxy configured in `vite.config.js` pointing to backend port 8080 (eliminating CORS friction in local development).
- Open **`http://localhost:3000`** in your browser.

### 3. Pre-configured Demo Accounts

| Role | Username | Password | Access |
|---|---|---|---|
| **Admin** | `admin` | `admin123` | Full access to storefront + Admin Back-Office (`/admin/dashboard`) |
| **Customer** | `customer` | `customer123` | Storefront, shopping bag, checkout, and order history |
| **New Customer** | Self-register | Any password (min 6 chars) | Automatically assigned `CUSTOMER` role |

---

## 🗄️ Database Schema (8 Relational Tables)

The database schema is fully defined in [`schema.sql`](file:///c:/Users/Administrator/Downloads/Project-03/schema.sql) and runs automatically in embedded MySQL mode (or on MySQL 8.0 server):

1. **`users`**: User identity, roles (`ADMIN`, `CUSTOMER`), and BCrypt hashed passwords.
2. **`jwt_tokens`**: Active session tokens with expiry timestamps for stateful logout invalidation.
3. **`categories`**: Apparel categories (`Men's Wear`, `Women's Collection`, etc.).
4. **`products`**: Clothing items, prices, inventory stock, and category references.
5. **`product_images`**: High-resolution image URLs with `ON DELETE CASCADE`.
6. **`cart_items`**: User shopping carts linked to products and quantities.
7. **`orders`**: Order records with custom readable IDs (`ORD...`), total amounts, and statuses.
8. **`order_items`**: Line items preserving the historical unit price snapshot at purchase time.

---

## 📁 Project Directory Structure

```
Project-03/
├── ARCHITECTURE.md                  # PRD architecture blueprint & progress tracker
├── schema.sql                       # 8-table MySQL schema with apparel seed data
├── README.md                        # Documentation and user guide
└── backend/                         # Spring Boot 3 Java Application
    ├── pom.xml                      # Maven project configuration
    └── src/
        └── main/
            ├── java/com/urbanthreads/ecommerce/
            │   ├── EcommerceApplication.java
            │   ├── config/          # Startup data initializer (Admin & Products seed)
            │   ├── controller/      # Auth, Product, Cart, Payment, Order, Admin controllers
            │   ├── dto/             # Request & Response payload models
            │   ├── entity/          # JPA database entities (User, Product, Order, etc.)
            │   ├── repository/      # Spring Data JPA repositories with custom queries
            │   ├── security/        # JWT utility, security filter, and CORS config
            │   └── service/         # Business logic layer
            └── resources/
                ├── application.properties
                └── static/          # Full-Featured Responsive Frontend
                    ├── index.html   # Main layout with modals & header
                    ├── css/
                    │   └── styles.css # Luxury apparel aesthetic stylesheet
                    └── js/
                        └── app.js   # Single Page App routing, Cart & Razorpay flows
```
