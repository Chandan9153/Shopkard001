-- ====================================================================
-- ShopKart E-Commerce Platform - Complete MySQL 8 Database Schema (23 Tables)
-- Matches JPA entities and Flyway V1__init_schema.sql
-- ====================================================================

CREATE DATABASE IF NOT EXISTS ecommerce_db;
USE ecommerce_db;

CREATE TABLE IF NOT EXISTS users (
    user_id BIGINT NOT NULL AUTO_INCREMENT,
    created_at DATETIME(6) DEFAULT NULL,
    email VARCHAR(255) NOT NULL,
    must_change_password BIT(1) DEFAULT b'0',
    password VARCHAR(255) NOT NULL,
    role ENUM('ADMIN', 'CUSTOMER') NOT NULL,
    updated_at DATETIME(6) DEFAULT NULL,
    username VARCHAR(255) NOT NULL,
    PRIMARY KEY (user_id),
    UNIQUE KEY uk_users_email (email),
    UNIQUE KEY uk_users_username (username),
    KEY idx_users_role (role)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS categories (
    category_id BIGINT NOT NULL AUTO_INCREMENT,
    category_name VARCHAR(255) NOT NULL,
    PRIMARY KEY (category_id),
    UNIQUE KEY uk_categories_name (category_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS coupons (
    id BIGINT NOT NULL AUTO_INCREMENT,
    active BIT(1) NOT NULL,
    code VARCHAR(40) NOT NULL,
    description VARCHAR(200) DEFAULT NULL,
    discount_type VARCHAR(20) NOT NULL,
    discount_value DECIMAL(10, 2) NOT NULL,
    first_order_only TINYINT(1) DEFAULT 0,
    max_discount_amount DECIMAL(10, 2) DEFAULT NULL,
    min_order_amount DECIMAL(10, 2) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_coupons_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS faqs (
    id BIGINT NOT NULL AUTO_INCREMENT,
    active BIT(1) NOT NULL,
    answer VARCHAR(1500) NOT NULL,
    category VARCHAR(60) DEFAULT NULL,
    created_at DATETIME(6) DEFAULT NULL,
    keywords VARCHAR(500) NOT NULL,
    question VARCHAR(300) NOT NULL,
    updated_at DATETIME(6) DEFAULT NULL,
    PRIMARY KEY (id),
    KEY idx_faqs_active_category (active, category)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS store_settings (
    id BIGINT NOT NULL,
    razorpay_test_key_id VARCHAR(120) DEFAULT NULL,
    store_name VARCHAR(120) NOT NULL,
    support_email VARCHAR(140) DEFAULT NULL,
    support_hours VARCHAR(140) DEFAULT NULL,
    support_phone VARCHAR(40) DEFAULT NULL,
    updated_at DATETIME(6) DEFAULT NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS admin_audit_logs (
    id BIGINT NOT NULL AUTO_INCREMENT,
    action_type VARCHAR(50) NOT NULL,
    admin_username VARCHAR(80) NOT NULL,
    created_at DATETIME(6) DEFAULT NULL,
    details VARCHAR(600) NOT NULL,
    target_entity VARCHAR(50) NOT NULL,
    target_id VARCHAR(120) DEFAULT NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS admin_notifications (
    id BIGINT NOT NULL AUTO_INCREMENT,
    created_at DATETIME(6) DEFAULT NULL,
    customer_email VARCHAR(150) DEFAULT NULL,
    customer_phone VARCHAR(30) DEFAULT NULL,
    customer_username VARCHAR(100) DEFAULT NULL,
    item_count INT DEFAULT NULL,
    message VARCHAR(500) NOT NULL,
    order_id VARCHAR(64) NOT NULL,
    payment_method VARCHAR(30) DEFAULT NULL,
    read_by_admin BIT(1) NOT NULL,
    title VARCHAR(160) NOT NULL,
    total_amount DECIMAL(10, 2) DEFAULT NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS admin_report_logs (
    id BIGINT NOT NULL AUTO_INCREMENT,
    created_at DATETIME(6) DEFAULT NULL,
    generated_by VARCHAR(80) NOT NULL,
    report_scope VARCHAR(120) NOT NULL,
    report_type VARCHAR(20) NOT NULL,
    summary_text VARCHAR(500) DEFAULT NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS otp_verifications (
    id BIGINT NOT NULL AUTO_INCREMENT,
    attempts INT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    email VARCHAR(160) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    last_sent_at DATETIME(6) NOT NULL,
    otp_hash VARCHAR(255) NOT NULL,
    used BIT(1) NOT NULL,
    user_id BIGINT NOT NULL,
    verified BIT(1) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_otp_user_email (user_id, email),
    KEY idx_otp_expires_at (expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS jwt_tokens (
    token_id BIGINT NOT NULL AUTO_INCREMENT,
    created_at DATETIME(6) DEFAULT NULL,
    expires_at DATETIME(6) NOT NULL,
    token VARCHAR(1000) NOT NULL,
    user_id BIGINT NOT NULL,
    PRIMARY KEY (token_id),
    KEY idx_jwt_tokens_user (user_id),
    CONSTRAINT fk_jwt_tokens_user FOREIGN KEY (user_id) REFERENCES users (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS saved_addresses (
    id BIGINT NOT NULL AUTO_INCREMENT,
    area VARCHAR(150) DEFAULT NULL,
    country VARCHAR(80) NOT NULL,
    created_at DATETIME(6) DEFAULT NULL,
    district VARCHAR(120) NOT NULL,
    full_address VARCHAR(500) NOT NULL,
    full_name VARCHAR(120) NOT NULL,
    is_default BIT(1) NOT NULL,
    label VARCHAR(40) DEFAULT NULL,
    phone VARCHAR(20) DEFAULT NULL,
    pin_code VARCHAR(6) NOT NULL,
    state VARCHAR(120) NOT NULL,
    updated_at DATETIME(6) DEFAULT NULL,
    user_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    KEY idx_saved_addresses_user (user_id),
    CONSTRAINT fk_saved_addresses_user FOREIGN KEY (user_id) REFERENCES users (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS products (
    product_id BIGINT NOT NULL AUTO_INCREMENT,
    created_at DATETIME(6) DEFAULT NULL,
    description TEXT,
    name VARCHAR(255) NOT NULL,
    price DECIMAL(10, 2) NOT NULL,
    size_stock_json TEXT,
    stock INT NOT NULL,
    updated_at DATETIME(6) DEFAULT NULL,
    category_id BIGINT DEFAULT NULL,
    PRIMARY KEY (product_id),
    KEY idx_products_category (category_id),
    KEY idx_products_name (name),
    CONSTRAINT fk_products_category FOREIGN KEY (category_id) REFERENCES categories (category_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS chat_sessions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    channel VARCHAR(30) DEFAULT NULL,
    created_at DATETIME(6) DEFAULT NULL,
    session_key VARCHAR(80) NOT NULL,
    updated_at DATETIME(6) DEFAULT NULL,
    user_id BIGINT DEFAULT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_chat_sessions_key (session_key),
    KEY idx_chat_sessions_user (user_id),
    CONSTRAINT fk_chat_sessions_user FOREIGN KEY (user_id) REFERENCES users (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS help_queries (
    id BIGINT NOT NULL AUTO_INCREMENT,
    admin_reply VARCHAR(2000) DEFAULT NULL,
    category VARCHAR(80) NOT NULL,
    created_at DATETIME(6) DEFAULT NULL,
    order_id VARCHAR(64) DEFAULT NULL,
    question VARCHAR(2000) NOT NULL,
    replied_at DATETIME(6) DEFAULT NULL,
    replied_by VARCHAR(100) DEFAULT NULL,
    status VARCHAR(30) NOT NULL,
    subject VARCHAR(200) NOT NULL,
    user_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    KEY idx_help_queries_user (user_id),
    KEY idx_help_queries_status (status),
    CONSTRAINT fk_help_queries_user FOREIGN KEY (user_id) REFERENCES users (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS orders (
    order_id VARCHAR(255) NOT NULL,
    coupon_code VARCHAR(40) DEFAULT NULL,
    created_at DATETIME(6) DEFAULT NULL,
    customer_email VARCHAR(160) DEFAULT NULL,
    discount_amount DECIMAL(10, 2) DEFAULT NULL,
    estimated_delivery_date DATE DEFAULT NULL,
    fulfillment_status VARCHAR(30) DEFAULT NULL,
    payment_method VARCHAR(30) DEFAULT NULL,
    payment_status VARCHAR(50) DEFAULT NULL,
    razorpay_order_id VARCHAR(255) DEFAULT NULL,
    refund_amount DECIMAL(10, 2) DEFAULT NULL,
    return_reason VARCHAR(500) DEFAULT NULL,
    return_status VARCHAR(30) DEFAULT NULL,
    shipping_amount DECIMAL(10, 2) DEFAULT NULL,
    shipping_area VARCHAR(150) DEFAULT NULL,
    shipping_country VARCHAR(80) DEFAULT NULL,
    shipping_district VARCHAR(120) DEFAULT NULL,
    shipping_full_address VARCHAR(500) DEFAULT NULL,
    shipping_name VARCHAR(120) DEFAULT NULL,
    shipping_phone VARCHAR(20) DEFAULT NULL,
    shipping_pin_code VARCHAR(6) DEFAULT NULL,
    shipping_state VARCHAR(120) DEFAULT NULL,
    slip_email_error VARCHAR(500) DEFAULT NULL,
    slip_email_status VARCHAR(20) DEFAULT NULL,
    status ENUM('PENDING', 'SUCCESS', 'FAILED') NOT NULL,
    subtotal_amount DECIMAL(10, 2) DEFAULT NULL,
    total_amount DECIMAL(10, 2) NOT NULL,
    updated_at DATETIME(6) DEFAULT NULL,
    user_id BIGINT NOT NULL,
    PRIMARY KEY (order_id),
    KEY idx_orders_user_status (user_id, status),
    KEY idx_orders_created_at (created_at),
    KEY idx_orders_razorpay_id (razorpay_order_id),
    CONSTRAINT fk_orders_user FOREIGN KEY (user_id) REFERENCES users (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS product_images (
    image_id BIGINT NOT NULL AUTO_INCREMENT,
    image_url TEXT NOT NULL,
    product_id BIGINT NOT NULL,
    PRIMARY KEY (image_id),
    KEY idx_product_images_product (product_id),
    CONSTRAINT fk_product_images_product FOREIGN KEY (product_id) REFERENCES products (product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS product_sizes (
    id BIGINT NOT NULL AUTO_INCREMENT,
    created_at DATETIME(6) DEFAULT NULL,
    size_label VARCHAR(20) NOT NULL,
    stock INT NOT NULL,
    updated_at DATETIME(6) DEFAULT NULL,
    product_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_product_sizes_product_size (product_id, size_label),
    KEY idx_product_sizes_product (product_id),
    KEY idx_product_sizes_size (size_label),
    CONSTRAINT fk_product_sizes_product FOREIGN KEY (product_id) REFERENCES products (product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS cart_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    quantity INT NOT NULL,
    size VARCHAR(20) DEFAULT NULL,
    product_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    KEY idx_cart_items_user (user_id),
    KEY idx_cart_items_product (product_id),
    CONSTRAINT fk_cart_items_product FOREIGN KEY (product_id) REFERENCES products (product_id),
    CONSTRAINT fk_cart_items_user FOREIGN KEY (user_id) REFERENCES users (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS wishlist (
    id BIGINT NOT NULL AUTO_INCREMENT,
    created_at DATETIME(6) DEFAULT NULL,
    product_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_wishlist_user_product (user_id, product_id),
    KEY idx_wishlist_user (user_id),
    KEY idx_wishlist_product (product_id),
    CONSTRAINT fk_wishlist_product FOREIGN KEY (product_id) REFERENCES products (product_id),
    CONSTRAINT fk_wishlist_user FOREIGN KEY (user_id) REFERENCES users (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS reviews (
    id BIGINT NOT NULL AUTO_INCREMENT,
    comment TEXT NOT NULL,
    created_at DATETIME(6) DEFAULT NULL,
    helpful_count INT NOT NULL,
    hidden_by_admin TINYINT(1) DEFAULT 0,
    rating INT NOT NULL,
    reviewer_name VARCHAR(255) NOT NULL,
    title VARCHAR(160) DEFAULT NULL,
    verified_purchase BIT(1) NOT NULL,
    product_id BIGINT NOT NULL,
    user_id BIGINT DEFAULT NULL,
    PRIMARY KEY (id),
    KEY idx_reviews_product (product_id),
    KEY idx_reviews_user (user_id),
    CONSTRAINT fk_reviews_user FOREIGN KEY (user_id) REFERENCES users (user_id),
    CONSTRAINT fk_reviews_product FOREIGN KEY (product_id) REFERENCES products (product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS order_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    price_per_unit DECIMAL(10, 2) NOT NULL,
    quantity INT NOT NULL,
    size VARCHAR(20) DEFAULT NULL,
    total_price DECIMAL(10, 2) NOT NULL,
    order_id VARCHAR(255) NOT NULL,
    product_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    KEY idx_order_items_order (order_id),
    KEY idx_order_items_product (product_id),
    CONSTRAINT fk_order_items_order FOREIGN KEY (order_id) REFERENCES orders (order_id),
    CONSTRAINT fk_order_items_product FOREIGN KEY (product_id) REFERENCES products (product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS payments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    amount DECIMAL(10, 2) NOT NULL,
    created_at DATETIME(6) DEFAULT NULL,
    currency VARCHAR(10) NOT NULL,
    failure_reason VARCHAR(500) DEFAULT NULL,
    payment_method VARCHAR(30) NOT NULL,
    razorpay_order_id VARCHAR(120) DEFAULT NULL,
    razorpay_payment_id VARCHAR(120) DEFAULT NULL,
    status VARCHAR(40) NOT NULL,
    updated_at DATETIME(6) DEFAULT NULL,
    order_id VARCHAR(255) NOT NULL,
    user_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    KEY idx_payments_order (order_id),
    KEY idx_payments_user (user_id),
    KEY idx_payments_razorpay_order (razorpay_order_id),
    KEY idx_payments_status (status),
    CONSTRAINT fk_payments_order FOREIGN KEY (order_id) REFERENCES orders (order_id),
    CONSTRAINT fk_payments_user FOREIGN KEY (user_id) REFERENCES users (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS chat_messages (
    id BIGINT NOT NULL AUTO_INCREMENT,
    bot_reply VARCHAR(2000) NOT NULL,
    created_at DATETIME(6) DEFAULT NULL,
    detected_intent VARCHAR(50) NOT NULL,
    matched_faq_id BIGINT DEFAULT NULL,
    resolved_by_admin BIT(1) NOT NULL,
    unanswered BIT(1) NOT NULL,
    user_message VARCHAR(1000) NOT NULL,
    session_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    KEY idx_chat_messages_session (session_id),
    KEY idx_chat_messages_unanswered (unanswered),
    CONSTRAINT fk_chat_messages_session FOREIGN KEY (session_id) REFERENCES chat_sessions (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Note: Categories, 120 sample products, product_sizes, reviews, coupons, and FAQs
-- are seeded automatically on startup by DataInitializer and FaqSeeder only when empty.
