-- ====================================================================
-- E-COMMERCE DATABASE SCHEMA & SEED DATA (Urban Threads Clothing Co.)
-- Strictly following PRD & Database Design specification (Pages 42-43)
-- ====================================================================

CREATE DATABASE IF NOT EXISTS ecommerce_db;
USE ecommerce_db;

-- --------------------------------------------------------------------
-- 1. AUTHENTICATION SERVICE TABLES
-- --------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS users (
    user_id INT PRIMARY KEY AUTO_INCREMENT,
    username VARCHAR(255) NOT NULL UNIQUE,
    email VARCHAR(255) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    role ENUM('ADMIN', 'CUSTOMER') NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS jwt_tokens (
    token_id INT PRIMARY KEY AUTO_INCREMENT,
    user_id INT NOT NULL,
    token VARCHAR(255) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP NOT NULL,
    FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
);

-- --------------------------------------------------------------------
-- 2. PRODUCT MANAGEMENT SERVICE TABLES
-- --------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS categories (
    category_id INT PRIMARY KEY AUTO_INCREMENT,
    category_name VARCHAR(255) NOT NULL UNIQUE
);

CREATE TABLE IF NOT EXISTS products (
    product_id INT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    price DECIMAL(10,2) NOT NULL,
    stock INT NOT NULL,
    category_id INT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (category_id) REFERENCES categories(category_id) ON DELETE SET NULL
);

CREATE TABLE IF NOT EXISTS product_images (
    image_id INT PRIMARY KEY AUTO_INCREMENT,
    product_id INT,
    image_url TEXT NOT NULL,
    FOREIGN KEY (product_id) REFERENCES products(product_id) ON DELETE CASCADE
);

-- --------------------------------------------------------------------
-- 3. CART MANAGEMENT SERVICE TABLES
-- --------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS cart_items (
    id INT PRIMARY KEY AUTO_INCREMENT,
    user_id INT NOT NULL,
    product_id INT NOT NULL,
    quantity INT NOT NULL,
    FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE,
    FOREIGN KEY (product_id) REFERENCES products(product_id) ON DELETE CASCADE
);

-- --------------------------------------------------------------------
-- 4. ORDER MANAGEMENT & PAYMENT SERVICE TABLES
-- --------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS orders (
    order_id VARCHAR(255) PRIMARY KEY,
    user_id INT NOT NULL,
    total_amount DECIMAL(10,2) NOT NULL,
    status ENUM('PENDING', 'SUCCESS', 'FAILED') NOT NULL DEFAULT 'PENDING',
    razorpay_order_id VARCHAR(255),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(user_id)
);

CREATE TABLE IF NOT EXISTS order_items (
    id INT PRIMARY KEY AUTO_INCREMENT,
    order_id VARCHAR(255) NOT NULL,
    product_id INT NOT NULL,
    quantity INT NOT NULL,
    price_per_unit DECIMAL(10,2) NOT NULL,
    total_price DECIMAL(10,2) NOT NULL,
    FOREIGN KEY (order_id) REFERENCES orders(order_id) ON DELETE CASCADE,
    FOREIGN KEY (product_id) REFERENCES products(product_id)
);

-- ====================================================================
-- SEED DATA: CLOTHING STORE (Urban Threads)
-- ====================================================================

-- Default Admin & Customer users (BCrypt hashed password for 'password123')
INSERT INTO users (username, email, password, role) VALUES
('admin_vogue', 'admin@urbanthreads.com', '$2a$10$w09J5qN8hXmHh0GvJ74eVOYV52oJz154O773h46jQxL.r7pMskbvy', 'ADMIN'),
('alice_fashion', 'alice@example.com', '$2a$10$w09J5qN8hXmHh0GvJ74eVOYV52oJz154O773h46jQxL.r7pMskbvy', 'CUSTOMER'),
('bob_trend', 'bob@example.com', '$2a$10$w09J5qN8hXmHh0GvJ74eVOYV52oJz154O773h46jQxL.r7pMskbvy', 'CUSTOMER');

-- Clothing Categories
INSERT INTO categories (category_name) VALUES
('Men\'s Wear'),
('Women\'s Collection'),
('Streetwear & Hoodies'),
('Ethnic & Festive'),
('Winter & Jackets');

-- Products for each category
INSERT INTO products (name, description, price, stock, category_id) VALUES
-- Men's Wear
('Classic Oxford Cotton Shirt', 'Premium 100% breathable cotton slim-fit button-down shirt in crisp light blue.', 1499.00, 45, 1),
('Tailored Chino Trousers', 'Stretch cotton chinos designed for effortless smart casual style in beige.', 1899.00, 60, 1),
('Vintage Denim Jacket', 'Classic mid-wash rugged denim jacket with brass hardware and side pockets.', 2999.00, 30, 1),

-- Women's Collection
('Floral Wrap Maxi Dress', 'Elegant bohemian floral wrap dress with flutter sleeves and waist tie in emerald green.', 2499.00, 35, 2),
('High-Rise Wide Leg Trousers', 'Flattering high-waist pleated trousers crafted in flowing fabric in off-white.', 2199.00, 50, 2),
('Silk Touch Satin Blouse', 'Luxurious champagne satin blouse with neck bow accent for evening wear.', 1799.00, 40, 2),

-- Streetwear & Hoodies
('Heavyweight Oversized Hoodie', '450 GSM organic French Terry oversized streetwear hoodie with dropped shoulders in charcoal.', 2299.00, 75, 3),
('Acid-Wash Graphic Tee', 'Relaxed boxy fit cotton tee with distressed vintage typography graphics.', 999.00, 120, 3),
('Utility Cargo Joggers', 'Multi-pocket tactical streetwear cargo pants with elasticated cuffed ankles in military olive.', 2499.00, 40, 3),

-- Ethnic & Festive
('Embroidered Chanderi Kurta Set', 'Handcrafted festive Kurta pajama set with delicate thread work in royal navy blue.', 3999.00, 25, 4),
('Anarkali Silk Suit with Dupatta', 'Pure Banarasi zari border Anarkali ensemble with organza dupatta in ruby red.', 5499.00, 20, 4),

-- Winter & Jackets
('Puffer Bomber Jacket', 'Insulated water-resistant winter quilted puffer jacket in matte black.', 4299.00, 30, 5),
('Cashmere Blend Trench Coat', 'Double-breasted long woolen trench coat with storm flaps and belt in camel tan.', 6999.00, 15, 5);

-- Images for products
INSERT INTO product_images (product_id, image_url) VALUES
(1, 'https://images.unsplash.com/photo-1596755094514-f87e34085b2c?auto=format&fit=crop&w=800&q=80'),
(2, 'https://images.unsplash.com/photo-1473966968600-fa801b869a1a?auto=format&fit=crop&w=800&q=80'),
(3, 'https://images.unsplash.com/photo-1551028719-00167b16eac5?auto=format&fit=crop&w=800&q=80'),
(4, 'https://images.unsplash.com/photo-1572804013309-59a88b7e92f1?auto=format&fit=crop&w=800&q=80'),
(5, 'https://images.unsplash.com/photo-1509551388413-e18d0ac5d495?auto=format&fit=crop&w=800&q=80'),
(6, 'https://images.unsplash.com/photo-1604176354204-9268737828e4?auto=format&fit=crop&w=800&q=80'),
(7, 'https://images.unsplash.com/photo-1556905055-8f358a7a47b2?auto=format&fit=crop&w=800&q=80'),
(8, 'https://images.unsplash.com/photo-1521572267360-ee0c2909d518?auto=format&fit=crop&w=800&q=80'),
(9, 'https://images.unsplash.com/photo-1624378439575-d8705ad7ae80?auto=format&fit=crop&w=800&q=80'),
(10, 'https://images.unsplash.com/photo-1583391733956-3750e0ff4e8b?auto=format&fit=crop&w=800&q=80'),
(11, 'https://images.unsplash.com/photo-1610030469983-98e550d6193c?auto=format&fit=crop&w=800&q=80'),
(12, 'https://images.unsplash.com/photo-1544441893-675973e31985?auto=format&fit=crop&w=800&q=80'),
(13, 'https://images.unsplash.com/photo-1539533018447-63fcce667823?auto=format&fit=crop&w=800&q=80');
