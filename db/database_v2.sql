-- Revised schema for the Nova Mobile Solutions sales and repair system.
-- This is a replacement design for review; it does not modify db/database.
-- Target: MySQL 8.0.16+ (enforced CHECK constraints).

CREATE DATABASE IF NOT EXISTS nova_mobile_solutions;
USE nova_mobile_solutions;

CREATE TABLE role (
    role_id       INT AUTO_INCREMENT PRIMARY KEY,
    role_name     VARCHAR(50) NOT NULL UNIQUE,
    description   VARCHAR(255)
);

CREATE TABLE employee (
    employee_id   INT AUTO_INCREMENT PRIMARY KEY,
    name          VARCHAR(100) NOT NULL,
    nic           VARCHAR(12) NOT NULL UNIQUE,
    contact_number VARCHAR(20),
    address       VARCHAR(255),
    job_title     VARCHAR(60) NOT NULL,
    status        ENUM('ACTIVE','INACTIVE') NOT NULL DEFAULT 'ACTIVE',
    created_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE user_account (
    user_id       INT AUTO_INCREMENT PRIMARY KEY,
    employee_id   INT NOT NULL UNIQUE,
    role_id       INT NOT NULL,
    username      VARCHAR(80) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    is_active     BOOLEAN NOT NULL DEFAULT TRUE,
    last_login_at DATETIME,
    created_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_employee FOREIGN KEY (employee_id) REFERENCES employee(employee_id),
    CONSTRAINT fk_user_role FOREIGN KEY (role_id) REFERENCES role(role_id)
);

CREATE TABLE customer (
    customer_id    INT AUTO_INCREMENT PRIMARY KEY,
    name           VARCHAR(100) NOT NULL,
    nic            VARCHAR(12) UNIQUE,
    contact_number VARCHAR(20) NOT NULL,
    email          VARCHAR(150),
    address        VARCHAR(255),
    created_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE supplier (
    supplier_id    INT AUTO_INCREMENT PRIMARY KEY,
    name           VARCHAR(100) NOT NULL,
    email          VARCHAR(150),
    contact_number VARCHAR(20),
    address        VARCHAR(255),
    status         ENUM('ACTIVE','INACTIVE') NOT NULL DEFAULT 'ACTIVE',
    created_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE category (
    category_id   INT AUTO_INCREMENT PRIMARY KEY,
    category_name VARCHAR(100) NOT NULL UNIQUE,
    created_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE product (
    product_id            INT AUTO_INCREMENT PRIMARY KEY,
    product_code          VARCHAR(30) NOT NULL UNIQUE,
    product_name          VARCHAR(150) NOT NULL,
    category_id           INT NOT NULL,
    selling_price         DECIMAL(10,2) NOT NULL,
    stock_quantity        INT NOT NULL DEFAULT 0,
    low_stock_threshold   INT NOT NULL DEFAULT 5,
    is_active             BOOLEAN NOT NULL DEFAULT TRUE,
    created_at            TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at            TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT chk_product_price CHECK (selling_price >= 0),
    CONSTRAINT chk_product_stock CHECK (stock_quantity >= 0),
    CONSTRAINT chk_product_low_stock CHECK (low_stock_threshold >= 0),
    CONSTRAINT fk_product_category FOREIGN KEY (category_id) REFERENCES category(category_id)
);

-- Supplier purchase: one header, many product lines.
CREATE TABLE supplier_purchase (
    purchase_id    INT AUTO_INCREMENT PRIMARY KEY,
    supplier_id    INT NOT NULL,
    received_by    INT NOT NULL,
    purchase_date  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    status         ENUM('DRAFT','RECEIVED','CANCELLED') NOT NULL DEFAULT 'RECEIVED',
    notes          VARCHAR(500),
    created_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_purchase_supplier FOREIGN KEY (supplier_id) REFERENCES supplier(supplier_id),
    CONSTRAINT fk_purchase_employee FOREIGN KEY (received_by) REFERENCES employee(employee_id)
);

CREATE TABLE supplier_purchase_item (
    purchase_item_id INT AUTO_INCREMENT PRIMARY KEY,
    purchase_id      INT NOT NULL,
    product_id       INT NOT NULL,
    quantity         INT NOT NULL,
    unit_cost        DECIMAL(10,2) NOT NULL,
    CONSTRAINT uq_purchase_product UNIQUE (purchase_id, product_id),
    CONSTRAINT chk_purchase_item_quantity CHECK (quantity > 0),
    CONSTRAINT chk_purchase_item_cost CHECK (unit_cost >= 0),
    CONSTRAINT fk_purchase_item_header FOREIGN KEY (purchase_id) REFERENCES supplier_purchase(purchase_id) ON DELETE CASCADE,
    CONSTRAINT fk_purchase_item_product FOREIGN KEY (product_id) REFERENCES product(product_id)
);

-- Customer sale: one header, many product lines. Prices are snapshots at sale time.
CREATE TABLE sale (
    sale_id       INT AUTO_INCREMENT PRIMARY KEY,
    customer_id   INT,
    sold_by       INT NOT NULL,
    sale_date     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    status        ENUM('COMPLETED','VOIDED') NOT NULL DEFAULT 'COMPLETED',
    notes         VARCHAR(500),
    created_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_sale_customer FOREIGN KEY (customer_id) REFERENCES customer(customer_id) ON DELETE SET NULL,
    CONSTRAINT fk_sale_employee FOREIGN KEY (sold_by) REFERENCES employee(employee_id)
);

CREATE TABLE sale_item (
    sale_item_id INT AUTO_INCREMENT PRIMARY KEY,
    sale_id      INT NOT NULL,
    product_id   INT NOT NULL,
    quantity     INT NOT NULL,
    unit_price   DECIMAL(10,2) NOT NULL,
    CONSTRAINT uq_sale_product UNIQUE (sale_id, product_id),
    CONSTRAINT chk_sale_item_quantity CHECK (quantity > 0),
    CONSTRAINT chk_sale_item_price CHECK (unit_price >= 0),
    CONSTRAINT fk_sale_item_header FOREIGN KEY (sale_id) REFERENCES sale(sale_id) ON DELETE CASCADE,
    CONSTRAINT fk_sale_item_product FOREIGN KEY (product_id) REFERENCES product(product_id)
);

CREATE TABLE invoice (
    invoice_id     INT AUTO_INCREMENT PRIMARY KEY,
    invoice_number VARCHAR(30) NOT NULL UNIQUE,
    sale_id        INT NOT NULL UNIQUE,
    invoice_date   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    status         ENUM('ISSUED','VOIDED') NOT NULL DEFAULT 'ISSUED',
    created_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_invoice_sale FOREIGN KEY (sale_id) REFERENCES sale(sale_id)
);

CREATE TABLE repair (
    repair_id        INT AUTO_INCREMENT PRIMARY KEY,
    repair_number    VARCHAR(30) NOT NULL UNIQUE,
    customer_id      INT NOT NULL,
    technician_id    INT NOT NULL,
    received_by      INT NOT NULL,
    device_type      VARCHAR(60) NOT NULL DEFAULT 'Mobile phone',
    device_model     VARCHAR(100) NOT NULL,
    imei_or_serial   VARCHAR(50),
    device_condition VARCHAR(500),
    reported_problem VARCHAR(500) NOT NULL,
    diagnosis        VARCHAR(1000),
    estimated_cost   DECIMAL(10,2) NOT NULL DEFAULT 0,
    final_cost       DECIMAL(10,2) NOT NULL DEFAULT 0,
    status           ENUM('RECEIVED','DIAGNOSING','WAITING_FOR_PARTS','IN_PROGRESS','COMPLETED','HANDED_OVER','CANCELLED') NOT NULL DEFAULT 'RECEIVED',
    received_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at     DATETIME,
    handed_over_at   DATETIME,
    created_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT chk_repair_estimate CHECK (estimated_cost >= 0),
    CONSTRAINT chk_repair_final_cost CHECK (final_cost >= 0),
    CONSTRAINT fk_repair_customer FOREIGN KEY (customer_id) REFERENCES customer(customer_id),
    CONSTRAINT fk_repair_technician FOREIGN KEY (technician_id) REFERENCES employee(employee_id),
    CONSTRAINT fk_repair_received_by FOREIGN KEY (received_by) REFERENCES employee(employee_id)
);

CREATE TABLE repair_status_history (
    repair_status_id INT AUTO_INCREMENT PRIMARY KEY,
    repair_id        INT NOT NULL,
    status           ENUM('RECEIVED','DIAGNOSING','WAITING_FOR_PARTS','IN_PROGRESS','COMPLETED','HANDED_OVER','CANCELLED') NOT NULL,
    changed_by       INT NOT NULL,
    note             VARCHAR(500),
    changed_at       DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_repair_history_repair FOREIGN KEY (repair_id) REFERENCES repair(repair_id) ON DELETE CASCADE,
    CONSTRAINT fk_repair_history_employee FOREIGN KEY (changed_by) REFERENCES employee(employee_id)
);

-- Each payment belongs to exactly one sale or one repair. Multiple payments per
-- transaction are supported. The application should validate the paid total.
CREATE TABLE payment (
    payment_id   INT AUTO_INCREMENT PRIMARY KEY,
    sale_id      INT,
    repair_id    INT,
    payment_ref  VARCHAR(50),
    payment_date DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    amount       DECIMAL(10,2) NOT NULL,
    method       ENUM('CASH','CARD','BANK_TRANSFER','ONLINE') NOT NULL,
    status       ENUM('PENDING','COMPLETED','FAILED','REFUNDED') NOT NULL DEFAULT 'PENDING',
    received_by  INT,
    created_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_payment_one_transaction CHECK ((sale_id IS NOT NULL AND repair_id IS NULL) OR (sale_id IS NULL AND repair_id IS NOT NULL)),
    CONSTRAINT chk_payment_amount CHECK (amount > 0),
    CONSTRAINT fk_payment_sale FOREIGN KEY (sale_id) REFERENCES sale(sale_id),
    CONSTRAINT fk_payment_repair FOREIGN KEY (repair_id) REFERENCES repair(repair_id),
    CONSTRAINT fk_payment_employee FOREIGN KEY (received_by) REFERENCES employee(employee_id),
    INDEX idx_payment_sale (sale_id),
    INDEX idx_payment_repair (repair_id)
);

-- Auditable stock movements. Keep product.stock_quantity in sync in the same
-- database transaction whenever a purchase, sale, or adjustment is posted.
CREATE TABLE inventory_movement (
    movement_id      INT AUTO_INCREMENT PRIMARY KEY,
    product_id       INT NOT NULL,
    movement_type    ENUM('PURCHASE','SALE','ADJUSTMENT','RETURN') NOT NULL,
    quantity_change  INT NOT NULL,
    purchase_item_id INT,
    sale_item_id     INT,
    changed_by       INT NOT NULL,
    note             VARCHAR(500),
    moved_at         DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_movement_quantity CHECK (quantity_change <> 0),
    CONSTRAINT fk_movement_product FOREIGN KEY (product_id) REFERENCES product(product_id),
    CONSTRAINT fk_movement_purchase_item FOREIGN KEY (purchase_item_id) REFERENCES supplier_purchase_item(purchase_item_id),
    CONSTRAINT fk_movement_sale_item FOREIGN KEY (sale_item_id) REFERENCES sale_item(sale_item_id),
    CONSTRAINT fk_movement_employee FOREIGN KEY (changed_by) REFERENCES employee(employee_id),
    INDEX idx_movement_product_date (product_id, moved_at)
);

CREATE TABLE email_notification (
    notification_id INT AUTO_INCREMENT PRIMARY KEY,
    customer_id     INT NOT NULL,
    repair_id       INT,
    payment_id      INT,
    notification_type ENUM('REPAIR_STATUS','PAYMENT_STATUS') NOT NULL,
    recipient_email VARCHAR(150) NOT NULL,
    subject         VARCHAR(200) NOT NULL,
    body            TEXT NOT NULL,
    status          ENUM('QUEUED','SENT','FAILED') NOT NULL DEFAULT 'QUEUED',
    sent_at         DATETIME,
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notification_customer FOREIGN KEY (customer_id) REFERENCES customer(customer_id),
    CONSTRAINT fk_notification_repair FOREIGN KEY (repair_id) REFERENCES repair(repair_id) ON DELETE SET NULL,
    CONSTRAINT fk_notification_payment FOREIGN KEY (payment_id) REFERENCES payment(payment_id) ON DELETE SET NULL
);
