CREATE DATABASE IF NOT EXISTS supermart
    CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS supermart.invoices (
    invoice_no VARCHAR(100) PRIMARY KEY,
    snapshot LONGTEXT NOT NULL
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS supermart.invoice_migration (
    id INT PRIMARY KEY
) ENGINE=InnoDB;
