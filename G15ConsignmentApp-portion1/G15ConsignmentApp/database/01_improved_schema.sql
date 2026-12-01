CREATE DATABASE IF NOT EXISTS G15_consign_v2;
USE G15_consign_v2;

CREATE TABLE IF NOT EXISTS city (
    citycode VARCHAR(12) NOT NULL,
    cityname VARCHAR(100) NOT NULL,
    PRIMARY KEY (citycode),
    UNIQUE KEY uq_city_name (cityname)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS store_status (
    status_code VARCHAR(16) NOT NULL,
    status_label VARCHAR(60) NOT NULL,
    description VARCHAR(180) NOT NULL,
    active TINYINT UNSIGNED NOT NULL DEFAULT 1,
    PRIMARY KEY (status_code),
    UNIQUE KEY uq_store_status_label (status_label),
    CONSTRAINT ck_store_status_active CHECK (active IN (0, 1))
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS product_category (
    category_code VARCHAR(20) NOT NULL,
    category_label VARCHAR(60) NOT NULL,
    description VARCHAR(180) NOT NULL,
    active TINYINT UNSIGNED NOT NULL DEFAULT 1,
    PRIMARY KEY (category_code),
    UNIQUE KEY uq_product_category_label (category_label),
    CONSTRAINT ck_product_category_active CHECK (active IN (0, 1))
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS count_unit (
    unit_code VARCHAR(16) NOT NULL,
    unit_label VARCHAR(60) NOT NULL,
    description VARCHAR(180) NOT NULL,
    active TINYINT UNSIGNED NOT NULL DEFAULT 1,
    PRIMARY KEY (unit_code),
    UNIQUE KEY uq_count_unit_label (unit_label),
    CONSTRAINT ck_count_unit_active CHECK (active IN (0, 1))
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS product_status (
    status_code VARCHAR(16) NOT NULL,
    status_label VARCHAR(60) NOT NULL,
    description VARCHAR(180) NOT NULL,
    active TINYINT UNSIGNED NOT NULL DEFAULT 1,
    PRIMARY KEY (status_code),
    UNIQUE KEY uq_product_status_label (status_label),
    CONSTRAINT ck_product_status_active CHECK (active IN (0, 1))
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS movement_type (
    movetype_code VARCHAR(12) NOT NULL,
    movetype_label VARCHAR(60) NOT NULL,
    description VARCHAR(180) NOT NULL,
    active TINYINT UNSIGNED NOT NULL DEFAULT 1,
    PRIMARY KEY (movetype_code),
    UNIQUE KEY uq_movement_type_label (movetype_label),
    CONSTRAINT ck_movement_type_active CHECK (active IN (0, 1))
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS return_reason (
    reason_code VARCHAR(20) NOT NULL,
    reason_label VARCHAR(60) NOT NULL,
    description VARCHAR(180) NOT NULL,
    requires_remarks TINYINT UNSIGNED NOT NULL DEFAULT 0,
    active TINYINT UNSIGNED NOT NULL DEFAULT 1,
    PRIMARY KEY (reason_code),
    UNIQUE KEY uq_return_reason_label (reason_label),
    CONSTRAINT ck_return_reason_requires_remarks CHECK (requires_remarks IN (0, 1)),
    CONSTRAINT ck_return_reason_active CHECK (active IN (0, 1))
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS item_condition (
    cond_code VARCHAR(16) NOT NULL,
    cond_label VARCHAR(60) NOT NULL,
    description VARCHAR(180) NOT NULL,
    active TINYINT UNSIGNED NOT NULL DEFAULT 1,
    PRIMARY KEY (cond_code),
    UNIQUE KEY uq_item_condition_label (cond_label),
    CONSTRAINT ck_item_condition_active CHECK (active IN (0, 1))
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS pay_method (
    paymode_code VARCHAR(20) NOT NULL,
    paymode_label VARCHAR(60) NOT NULL,
    description VARCHAR(180) NOT NULL,
    requires_payref TINYINT UNSIGNED NOT NULL DEFAULT 0,
    active TINYINT UNSIGNED NOT NULL DEFAULT 1,
    PRIMARY KEY (paymode_code),
    UNIQUE KEY uq_pay_method_label (paymode_label),
    CONSTRAINT ck_pay_method_requires_payref CHECK (requires_payref IN (0, 1)),
    CONSTRAINT ck_pay_method_active CHECK (active IN (0, 1))
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS stores (
    store_no VARCHAR(16) NOT NULL,
    storname VARCHAR(120) NOT NULL,
    address VARCHAR(200) NOT NULL,
    citycode VARCHAR(12) NOT NULL,
    contact VARCHAR(120) NOT NULL,
    phone VARCHAR(30) NULL,
    regdate DATE NOT NULL,
    store_status_code VARCHAR(16) NOT NULL,
    PRIMARY KEY (store_no),
    CONSTRAINT fk_store_city FOREIGN KEY (citycode)
        REFERENCES city (citycode) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_store_status FOREIGN KEY (store_status_code)
        REFERENCES store_status (status_code) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS products (
    prodcode VARCHAR(20) NOT NULL,
    prodname VARCHAR(120) NOT NULL,
    category_code VARCHAR(20) NOT NULL,
    unit_code VARCHAR(16) NOT NULL,
    listprc DECIMAL(10,2) NOT NULL,
    prod_status_code VARCHAR(16) NOT NULL,
    regdate DATE NOT NULL,
    PRIMARY KEY (prodcode),
    CONSTRAINT ck_products_listprc CHECK (listprc > 0),
    CONSTRAINT fk_product_category FOREIGN KEY (category_code)
        REFERENCES product_category (category_code) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_product_count_unit FOREIGN KEY (unit_code)
        REFERENCES count_unit (unit_code) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_product_status FOREIGN KEY (prod_status_code)
        REFERENCES product_status (status_code) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS deliveries (
    delivref VARCHAR(24) NOT NULL,
    store_no VARCHAR(16) NOT NULL,
    placedt DATE NOT NULL,
    PRIMARY KEY (delivref),
    CONSTRAINT fk_delivery_store FOREIGN KEY (store_no)
        REFERENCES stores (store_no) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS placements (
    place_no VARCHAR(24) NOT NULL,
    delivref VARCHAR(24) NOT NULL,
    prodcode VARCHAR(20) NOT NULL,
    qty INT UNSIGNED NOT NULL,
    refprice DECIMAL(10,2) NOT NULL,
    commrate DECIMAL(5,2) NOT NULL,
    due_days SMALLINT UNSIGNED NOT NULL,
    remarks VARCHAR(500) NULL,
    PRIMARY KEY (place_no),
    CONSTRAINT ck_placements_qty CHECK (qty > 0),
    CONSTRAINT ck_placements_refprice CHECK (refprice > 0),
    CONSTRAINT ck_placements_commrate CHECK (commrate >= 0 AND commrate < 100),
    CONSTRAINT ck_placements_due_days CHECK (due_days > 0),
    CONSTRAINT fk_placement_delivery FOREIGN KEY (delivref)
        REFERENCES deliveries (delivref) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_placement_product FOREIGN KEY (prodcode)
        REFERENCES products (prodcode) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS movements (
    move_no VARCHAR(24) NOT NULL,
    place_no VARCHAR(24) NOT NULL,
    movetype_code VARCHAR(12) NOT NULL,
    eventdt DATE NOT NULL,
    recorddt DATE NOT NULL,
    qty INT UNSIGNED NOT NULL,
    storeref VARCHAR(60) NOT NULL,
    remarks VARCHAR(500) NULL,
    PRIMARY KEY (move_no),
    UNIQUE KEY uq_movement_no_type (move_no, movetype_code),
    CONSTRAINT ck_movements_qty CHECK (qty > 0),
    CONSTRAINT ck_movements_recorddt CHECK (recorddt >= eventdt),
    CONSTRAINT fk_movement_placement FOREIGN KEY (place_no)
        REFERENCES placements (place_no) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_movement_type FOREIGN KEY (movetype_code)
        REFERENCES movement_type (movetype_code) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS sales (
    move_no VARCHAR(24) NOT NULL,
    movetype_code VARCHAR(12) NOT NULL DEFAULT 'SALE',
    saleprc DECIMAL(10,2) NOT NULL,
    saleref VARCHAR(60) NOT NULL,
    PRIMARY KEY (move_no),
    CONSTRAINT ck_sales_movetype CHECK (movetype_code = 'SALE'),
    CONSTRAINT ck_sales_saleprc CHECK (saleprc > 0),
    CONSTRAINT fk_sales_movement FOREIGN KEY (move_no, movetype_code)
        REFERENCES movements (move_no, movetype_code) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS stock_returns (
    move_no VARCHAR(24) NOT NULL,
    movetype_code VARCHAR(12) NOT NULL DEFAULT 'RETURN',
    reason_code VARCHAR(20) NOT NULL,
    cond_code VARCHAR(16) NOT NULL,
    PRIMARY KEY (move_no),
    CONSTRAINT ck_stock_returns_movetype CHECK (movetype_code = 'RETURN'),
    CONSTRAINT fk_stock_returns_movement FOREIGN KEY (move_no, movetype_code)
        REFERENCES movements (move_no, movetype_code) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_stock_returns_reason FOREIGN KEY (reason_code)
        REFERENCES return_reason (reason_code) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_stock_returns_condition FOREIGN KEY (cond_code)
        REFERENCES item_condition (cond_code) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS receipts (
    rcpt_no VARCHAR(24) NOT NULL,
    store_no VARCHAR(16) NOT NULL,
    recvdate DATE NOT NULL,
    paymode_code VARCHAR(20) NOT NULL,
    payref VARCHAR(60) NULL,
    PRIMARY KEY (rcpt_no),
    CONSTRAINT ck_receipts_payref CHECK (
        paymode_code NOT IN ('BANK_TRANSFER', 'CHECK')
        OR (payref IS NOT NULL AND CHAR_LENGTH(TRIM(payref)) > 0)
    ),
    CONSTRAINT fk_receipts_store FOREIGN KEY (store_no)
        REFERENCES stores (store_no) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_receipts_pay_method FOREIGN KEY (paymode_code)
        REFERENCES pay_method (paymode_code) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS receipt_allocs (
    rcpt_no VARCHAR(24) NOT NULL,
    alloc_no SMALLINT UNSIGNED NOT NULL,
    move_no VARCHAR(24) NOT NULL,
    amount DECIMAL(12,2) NOT NULL,
    remarks VARCHAR(500) NULL,
    PRIMARY KEY (rcpt_no, alloc_no),
    CONSTRAINT ck_receipt_allocs_amount CHECK (amount > 0),
    CONSTRAINT fk_receipt_allocs_receipt FOREIGN KEY (rcpt_no)
        REFERENCES receipts (rcpt_no) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_receipt_allocs_sale FOREIGN KEY (move_no)
        REFERENCES sales (move_no) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB;
