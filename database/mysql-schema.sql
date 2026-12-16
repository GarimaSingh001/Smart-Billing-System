CREATE DATABASE IF NOT EXISTS supermart
    CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS supermart.invoices (
    invoice_no VARCHAR(100) PRIMARY KEY,
    snapshot LONGTEXT NOT NULL
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS supermart.users (
    user_id VARCHAR(191) PRIMARY KEY,
    username VARCHAR(191) NOT NULL UNIQUE,
    password_hash CHAR(64) NOT NULL,
    role VARCHAR(16) NOT NULL
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS supermart.products (
    product_id VARCHAR(191) PRIMARY KEY,
    name TEXT NOT NULL,
    category VARCHAR(32) NOT NULL,
    price DECIMAL(65,2) NOT NULL,
    quantity INT NOT NULL,
    reorder_level INT NOT NULL,
    expiry_date DATE NULL
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS supermart.customers (
    customer_id VARCHAR(191) PRIMARY KEY,
    name TEXT NOT NULL,
    phone TEXT NOT NULL,
    invoice_ids LONGTEXT NOT NULL
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS supermart.inventory_movements (
    movement_id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    product_id VARCHAR(191) NOT NULL,
    movement_type VARCHAR(20) NOT NULL,
    quantity_change INT NOT NULL,
    quantity_after INT NOT NULL,
    reference_id VARCHAR(100) NULL,
    occurred_at DATETIME(6) NOT NULL
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS supermart.catalog_setup (
    id INT PRIMARY KEY
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS supermart.login_history (
    event_id CHAR(36) PRIMARY KEY,
    username VARCHAR(191) NOT NULL,
    event_type VARCHAR(40) NOT NULL,
    description VARCHAR(500) NOT NULL,
    occurred_at DATETIME(6) NOT NULL,
    INDEX idx_login_history_recent (occurred_at),
    INDEX idx_login_history_username (username, occurred_at)
) ENGINE=InnoDB;
