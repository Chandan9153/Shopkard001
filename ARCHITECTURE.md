# ARCHITECTURE.md - ShopKart E-Commerce Platform

> Full-stack clothing and apparel e-commerce platform built with **Java 17, Spring Boot 3, Spring Security, Spring Data JPA, React 18 (Vite), and PostgreSQL (Aiven)**.

---

## 1. Project Overview
- **Brand / Store Name:** ShopKart
- **Store Domain:** Men, Women, Kids, Ethnic Wear, Hoodies & Tees, and Winter Wear apparel.
- **Core Capabilities:** Stateful JWT authentication, BCrypt password security, 120 seeded apparel products with multi-angle galleries and size-wise inventory (`product_sizes`), shopping cart & wishlist, 6-digit PIN code auto-fill with caching, order-time Email OTP verification, Razorpay Test Mode & Cash on Delivery (COD) checkout, downloadable PDF payment slips, rule-based/Gemini support chatbot, customer-to-admin help ticketing, and an Admin Analytics & Operations Dashboard.

---

## 2. Tech Stack

| Layer | Technology | Details |
|---|---|---|
| **Backend** | Java 17 + Spring Boot 3 | REST APIs, Spring Security, BCrypt, Spring Data JPA / Hibernate, JavaMail, Maven |
| **Database** | PostgreSQL on Aiven (`defaultdb`, Flyway migrations) + HikariCP | 23 normalized relational tables with primary keys, foreign keys, and indexes |
| **Security** | JWT + HTTP-only Cookies | Stateful session tracking in `jwt_tokens` with logout revocation and role guards (`ADMIN` / `CUSTOMER`) |
| **Payments** | Razorpay Test Mode & COD | Server-side Razorpay order creation, HMAC SHA-256 verification, atomic DB transactions |
| **Frontend** | React 18 + Vite | Component-based storefront (`frontend/src/`) with Vite `/api` and `/admin` proxy on port `3000` |

---

## 3. Database Schema (23 Tables)

### Core Auth & User Account Tables
1. **`users`** (`User`): `user_id` (PK), `username` (UNIQUE), `email` (UNIQUE), `password` (BCrypt hashed), `role` (`ADMIN` / `CUSTOMER`), `must_change_password`, timestamps.
2. **`jwt_tokens`** (`JwtToken`): `token_id` (PK), `user_id` (FK -> `users`), `token`, `created_at`, `expires_at`.
3. **`saved_addresses`** (`SavedAddress`): `id` (PK), `user_id` (FK -> `users`), `label`, `full_name`, `phone`, `pin_code`, `area`, `district`, `state`, `country`, `full_address`, `is_default`, timestamps.
4. **`otp_verifications`** (`CheckoutOtp`): `id` (PK), `user_id`, `email`, `otp_hash` (hashed OTP only), `expires_at`, `last_sent_at`, `attempts`, `verified`, `used`, `created_at`.

### Catalog, Size-Wise Stock & Reviews
5. **`categories`** (`Category`): `category_id` (PK), `category_name` (UNIQUE) — `Men`, `Women`, `Kids`, `Ethnic Wear`, `Hoodies & Tees`, `Winter Wear`.
6. **`products`** (`Product`): `product_id` (PK), `name`, `description`, `price`, `stock`, `size_stock_json`, `category_id` (FK -> `categories`), timestamps.
7. **`product_sizes`** (`ProductSize`): `id` (PK), `product_id` (FK -> `products`), `size_label`, `stock`, `UNIQUE(product_id, size_label)`, timestamps.
8. **`product_images`** (`ProductImage`): `image_id` (PK), `product_id` (FK -> `products`), `image_url`.
9. **`reviews`** (`ProductReview`): `id` (PK), `product_id` (FK -> `products`), `user_id` (FK -> `users`, nullable for seeded reviews), `reviewer_name`, `rating`, `title`, `comment`, `verified_purchase`, `helpful_count`, `hidden_by_admin`, `created_at`.

### Cart, Wishlist, Orders, Payments & Coupons
10. **`cart_items`** (`CartItem`): `id` (PK), `user_id` (FK -> `users`), `product_id` (FK -> `products`), `quantity`, `size`.
11. **`wishlist`** (`WishlistItem`): `id` (PK), `user_id` (FK -> `users`), `product_id` (FK -> `products`), `UNIQUE(user_id, product_id)`, `created_at`.
12. **`coupons`** (`Coupon`): `id` (PK), `code` (UNIQUE), `discount_type` (`PERCENT`/`FLAT`), `discount_value`, `min_order_amount`, `max_discount_amount`, `active`, `first_order_only`, `description`.
13. **`orders`** (`Order`): `order_id` (PK), `user_id` (FK -> `users`), `subtotal_amount`, `shipping_amount`, `discount_amount`, `total_amount`, `coupon_code`, `status` (`PENDING`/`SUCCESS`/`FAILED`), `fulfillment_status`, `return_status`, `return_reason`, `refund_amount`, `payment_method`, `payment_status`, `razorpay_order_id`, `customer_email`, `estimated_delivery_date`, `slip_email_status`, `slip_email_error`, shipping address snapshot fields, timestamps.
14. **`order_items`** (`OrderItem`): `id` (PK), `order_id` (FK -> `orders`), `product_id` (FK -> `products`), `quantity`, `size`, `price_per_unit`, `total_price`.
15. **`payments`** (`Payment`): `id` (PK), `order_id` (FK -> `orders`), `user_id` (FK -> `users`), `payment_method`, `razorpay_order_id`, `razorpay_payment_id`, `amount`, `currency`, `status`, `failure_reason`, timestamps.

### Support, Chatbot & Admin Operations
16. **`faqs`** (`Faq`): `id` (PK), `question`, `answer`, `keywords`, `category`, `active`, timestamps.
17. **`chat_sessions`** (`ChatSession`): `id` (PK), `session_token` (UNIQUE), `user_id` (nullable FK -> `users`), timestamps.
18. **`chat_messages`** (`ChatMessage`): `id` (PK), `session_id` (FK -> `chat_sessions`), `user_message`, `bot_reply`, `detected_intent`, `matched_faq_id`, `unanswered`, `resolved_by_admin`, `created_at`.
19. **`help_queries`** (`CustomerQuery`): `id` (PK), `user_id` (FK -> `users`), `category`, `subject`, `question`, `order_id`, `status`, `admin_reply`, `replied_by`, `replied_at`, `created_at`.
20. **`store_settings`** (`StoreSettings`): `id` (PK), support phone/email/hours, Razorpay test key ID (no live/secret keys), timestamps.
21. **`admin_notifications`** (`AdminNotification`): `id` (PK), `order_id`, `customer_username`, `customer_email`, `customer_phone`, `total_amount`, `payment_method`, `item_count`, `title`, `message`, `read_by_admin`, `created_at`.
22. **`admin_audit_logs`** (`AdminAuditLog`): `id` (PK), `admin_username`, `action_type`, `target_type`, `target_id`, `details`, `created_at`.
23. **`admin_report_logs`** (`AdminReportLog`): `id` (PK), `report_type`, `report_scope`, `generated_by`, `record_count`, `total_sales_snapshot`, `created_at`.

---

## 4. Backend Architecture (Controllers & Services)

### Controllers (`backend/src/main/java/com/urbanthreads/ecommerce/controller/`)
- `AuthController` (`/api/users/register`, `/api/auth/login`, `/api/auth/logout`, `/api/auth/me`, `/api/auth/change-password`, `/api/auth/forgot-password/send-otp`, `/api/auth/forgot-password/reset`)
- `ProductController` (`/api/categories`, `/api/products`, `/api/products/{productId}`, `/api/products/{productId}/similar`, `/api/products/{productId}/reviews`, `/api/products/reviews/{reviewId}/helpful`)
- `CartController` (`/api/cart`, `/api/cart/count`, `/api/cart/add`, `/api/cart/update`, `/api/cart/remove`)
- `WishlistController` (`/api/wishlist`, `/api/wishlist/ids`, `/api/wishlist/toggle`, `/api/wishlist/remove`)
- `AddressController` (`/api/addresses`, `/api/addresses/{id}`, `/api/addresses/{id}/default`)
- `PincodeController` (`/api/pincode/{pinCode}`)
- `CouponController` (`/api/coupons`, `/api/coupons/apply`)
- `OtpController` (`/api/otp/status`, `/api/otp/send`, `/api/otp/verify`)
- `PaymentController` (`/api/payment/create`, `/api/payment/cod`, `/api/payment/verify`)
- `OrderController` (`/api/orders`, `/api/orders/{orderId}/slip`, `/api/orders/{orderId}/resend-slip`, `/api/orders/{orderId}/cancel`)
- `ChatController` (`/api/chat`, `/api/chat/history`)
- `SupportQueryController` (`/api/support/info`, `/api/support/queries`, `/admin/queries`, `/admin/queries/{id}/reply`)
- `AdminController` (`/admin/products/**`, `/admin/user/**`, `/admin/customers/**`, `/admin/overview`, `/admin/notifications/**`, `/admin/search`, `/admin/categories`, `/admin/orders/**`, `/admin/reviews/**`, `/admin/coupons/**`, `/admin/settings/**`, `/admin/reports/**`, `/admin/audit-logs`, `/admin/business/**`)
- `AdminChatController` (`/admin/chat/overview`, `/admin/chat/unanswered/{id}/resolve`, `/admin/chat/faqs/**`)
- `HealthController` (`/api/health/db`)
- `GlobalExceptionHandler` (validation and database connection error responses without leaking secrets)

### Services (`backend/src/main/java/com/urbanthreads/ecommerce/service/`)
- `AuthService`, `ProductService`, `ProductSizeService`, `CartService`, `WishlistService`, `AddressService`, `PincodeService` (+ `PincodeLookupClient`, `DefaultPincodeLookupClient`), `CouponService`, `OtpService`, `EmailService` (+ `EmailTransport`, `DefaultEmailTransport`), `PaymentService`, `PaymentSlipPdfService`, `OrderService`, `ReviewService`, `ChatService`, `GeminiChatService`, `SupportQueryService`, `AdminService`.

---

## 5. Security & Transactional Rules
1. **Password Security:** All passwords hashed with `BCryptPasswordEncoder`; plain passwords never stored or returned in API responses or logs.
2. **Role Guard & Route Protection:** Registration enforces `Role.CUSTOMER`. Unauthenticated calls to protected `/api/**` routes return `401 Unauthorized`; non-admin calls to `/admin/**` return `403 Forbidden`.
3. **Stateful JWT Sessions:** Tokens are stored in `jwt_tokens` and deleted on logout; expired or revoked tokens are rejected by `JwtAuthenticationFilter`.
4. **Transactional Order Integrity:** Server re-reads product price and size-wise stock from DB inside `@Transactional`, inserts `orders`, `order_items`, and `payments`, and deducts `products.stock` + `product_sizes.stock` atomically (rolling back on failure).
5. **Startup & Runtime Failure Safety:** `DatabaseFailureAnalyzer` and `GlobalExceptionHandler` report `Database connection failed. Check PostgreSQL is running and .env values are correct.` without exposing credentials.
