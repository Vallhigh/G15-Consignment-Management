CREATE DATABASE IF NOT EXISTS G15_consign_v2;
USE G15_consign_v2;

SET SESSION sql_mode = 'STRICT_TRANS_TABLES,NO_ZERO_DATE,NO_ZERO_IN_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION';

CREATE TEMPORARY TABLE IF NOT EXISTS preflight_guard (
    check_name VARCHAR(80) NOT NULL,
    PRIMARY KEY (check_name)
) ENGINE = InnoDB;

INSERT INTO preflight_guard (check_name)
SELECT v.check_name
FROM (
    SELECT 'delivery_metadata_conflict' AS check_name
    UNION ALL SELECT 'receipt_metadata_conflict'
    UNION ALL SELECT 'mixed_store_receipt'
    UNION ALL SELECT 'allocation_to_non_sale_movement'
) AS v
WHERE NOT EXISTS (
    SELECT 1 FROM preflight_guard g WHERE g.check_name = v.check_name
);

SELECT 'delivery_metadata_conflict' AS check_name,
       d.delivref AS object_ref,
       d.store_variants,
       d.placedt_variants
FROM (
    SELECT p.delivref,
           COUNT(DISTINCT p.store_no) AS store_variants,
           COUNT(DISTINCT p.placedt) AS placedt_variants
    FROM G15_consign.placements p
    GROUP BY p.delivref
    HAVING COUNT(DISTINCT p.store_no) > 1 OR COUNT(DISTINCT p.placedt) > 1
) AS d;

INSERT INTO preflight_guard (check_name)
SELECT 'delivery_metadata_conflict'
FROM (
    SELECT 1 AS bad
    FROM G15_consign.placements p
    GROUP BY p.delivref
    HAVING COUNT(DISTINCT p.store_no) > 1 OR COUNT(DISTINCT p.placedt) > 1
) AS bad
LIMIT 1;

SELECT 'receipt_metadata_conflict' AS check_name,
       r.rcpt_no AS object_ref,
       r.allocation_rows,
       r.recvdate_variants,
       r.paymode_variants,
       r.null_payrefs,
       r.nonnull_payref_variants,
       r.required_payref_missing
FROM (
    SELECT x.rcpt_no,
           COUNT(*) AS allocation_rows,
           COUNT(DISTINCT x.recvdate) AS recvdate_variants,
           COUNT(DISTINCT x.paymode) AS paymode_variants,
           SUM(x.payref IS NULL) AS null_payrefs,
           COUNT(DISTINCT x.payref) AS nonnull_payref_variants,
           SUM(x.paymode IN ('BankTransfer', 'Check') AND (x.payref IS NULL OR CHAR_LENGTH(TRIM(x.payref)) = 0)) AS required_payref_missing
    FROM G15_consign.remittances x
    GROUP BY x.rcpt_no
) AS r
WHERE r.recvdate_variants > 1
   OR r.paymode_variants > 1
   OR (r.null_payrefs > 0 AND r.null_payrefs < r.allocation_rows)
   OR r.nonnull_payref_variants > 1
   OR r.required_payref_missing > 0;

INSERT INTO preflight_guard (check_name)
SELECT 'receipt_metadata_conflict'
FROM (
    SELECT x.rcpt_no,
           COUNT(*) AS allocation_rows,
           COUNT(DISTINCT x.recvdate) AS recvdate_variants,
           COUNT(DISTINCT x.paymode) AS paymode_variants,
           SUM(x.payref IS NULL) AS null_payrefs,
           COUNT(DISTINCT x.payref) AS nonnull_payref_variants,
           SUM(x.paymode IN ('BankTransfer', 'Check') AND (x.payref IS NULL OR CHAR_LENGTH(TRIM(x.payref)) = 0)) AS required_payref_missing
    FROM G15_consign.remittances x
    GROUP BY x.rcpt_no
    HAVING COUNT(DISTINCT x.recvdate) > 1
        OR COUNT(DISTINCT x.paymode) > 1
        OR (SUM(x.payref IS NULL) > 0 AND SUM(x.payref IS NULL) < COUNT(*))
        OR COUNT(DISTINCT x.payref) > 1
        OR SUM(x.paymode IN ('BankTransfer', 'Check') AND (x.payref IS NULL OR CHAR_LENGTH(TRIM(x.payref)) = 0)) > 0
) AS bad
LIMIT 1;

SELECT 'mixed_store_receipt' AS check_name,
       m.rcpt_no AS object_ref,
       m.store_variants
FROM (
    SELECT r.rcpt_no, COUNT(DISTINCT p.store_no) AS store_variants
    FROM G15_consign.remittances r
    JOIN G15_consign.movements mv ON mv.move_no = r.move_no
    JOIN G15_consign.placements p ON p.place_no = mv.place_no
    GROUP BY r.rcpt_no
) AS m
WHERE m.store_variants > 1;

INSERT INTO preflight_guard (check_name)
SELECT 'mixed_store_receipt'
FROM (
    SELECT r.rcpt_no
    FROM G15_consign.remittances r
    JOIN G15_consign.movements mv ON mv.move_no = r.move_no
    JOIN G15_consign.placements p ON p.place_no = mv.place_no
    GROUP BY r.rcpt_no
    HAVING COUNT(DISTINCT p.store_no) > 1
) AS bad
LIMIT 1;

SELECT 'allocation_to_non_sale_movement' AS check_name,
       r.rcpt_no AS object_ref,
       r.alloc_no,
       r.move_no,
       m.movetype
FROM G15_consign.remittances r
JOIN G15_consign.movements m ON m.move_no = r.move_no
WHERE m.movetype <> 'Sale';

INSERT INTO preflight_guard (check_name)
SELECT 'allocation_to_non_sale_movement'
FROM G15_consign.remittances r
JOIN G15_consign.movements m ON m.move_no = r.move_no
WHERE m.movetype <> 'Sale'
LIMIT 1;

START TRANSACTION;

INSERT INTO city (citycode, cityname)
SELECT s.citycode, MIN(s.cityname)
FROM G15_consign.stores s
WHERE NOT EXISTS (
    SELECT 1 FROM city c WHERE c.citycode = s.citycode
)
GROUP BY s.citycode;

INSERT INTO store_status (status_code, status_label, description, active)
SELECT v.status_code, v.status_label, v.description, v.active
FROM (
    SELECT 'ACTIVE' AS status_code, 'Active' AS status_label, 'Store is active for current operations' AS description, 1 AS active
    UNION ALL SELECT 'ONHOLD', 'OnHold', 'Store is temporarily held from new operations', 1
    UNION ALL SELECT 'CLOSED', 'Closed', 'Store is closed but retains historical records', 1
) AS v
WHERE NOT EXISTS (
    SELECT 1 FROM store_status s WHERE s.status_code = v.status_code
);

INSERT INTO product_category (category_code, category_label, description, active)
SELECT v.category_code, v.category_label, v.description, v.active
FROM (
    SELECT 'STATIONERY' AS category_code, 'Stationery' AS category_label, 'Paper, writing and desk stationery items' AS description, 1 AS active
    UNION ALL SELECT 'HOMEWARE', 'Homeware', 'Household and home organization items', 1
    UNION ALL SELECT 'ACCESSORIES', 'Accessories', 'Personal and carry accessories', 1
    UNION ALL SELECT 'GIFTWARE', 'Giftware', 'Gift and keepsake items', 1
) AS v
WHERE NOT EXISTS (
    SELECT 1 FROM product_category c WHERE c.category_code = v.category_code
);

INSERT INTO count_unit (unit_code, unit_label, description, active)
SELECT v.unit_code, v.unit_label, v.description, v.active
FROM (
    SELECT 'PIECE' AS unit_code, 'Piece' AS unit_label, 'Single counted item' AS description, 1 AS active
    UNION ALL SELECT 'PACK', 'Pack', 'Set counted as one packaged unit', 1
) AS v
WHERE NOT EXISTS (
    SELECT 1 FROM count_unit u WHERE u.unit_code = v.unit_code
);

INSERT INTO product_status (status_code, status_label, description, active)
SELECT v.status_code, v.status_label, v.description, v.active
FROM (
    SELECT 'ACTIVE' AS status_code, 'Active' AS status_label, 'Product is active for current placements' AS description, 1 AS active
    UNION ALL SELECT 'DISCONTINUED', 'Discontinued', 'Product is retired from new placements but retained in history', 1
) AS v
WHERE NOT EXISTS (
    SELECT 1 FROM product_status s WHERE s.status_code = v.status_code
);

INSERT INTO movement_type (movetype_code, movetype_label, description, active)
SELECT v.movetype_code, v.movetype_label, v.description, v.active
FROM (
    SELECT 'SALE' AS movetype_code, 'Sale' AS movetype_label, 'Sale movement that establishes supplier dues' AS description, 1 AS active
    UNION ALL SELECT 'RETURN', 'Return', 'Return movement that reduces store stock without supplier dues', 1
) AS v
WHERE NOT EXISTS (
    SELECT 1 FROM movement_type m WHERE m.movetype_code = v.movetype_code
);

INSERT INTO return_reason (reason_code, reason_label, description, requires_remarks, active)
SELECT v.reason_code, v.reason_label, v.description, v.requires_remarks, v.active
FROM (
    SELECT 'UNSOLD' AS reason_code, 'Unsold' AS reason_label, 'Stock returned unsold', 0 AS requires_remarks, 1 AS active
    UNION ALL SELECT 'DAMAGED', 'Damaged', 'Stock returned in damaged condition', 0, 1
    UNION ALL SELECT 'STORE_CLOSURE', 'StoreClosure', 'Stock returned because the store closed', 0, 1
    UNION ALL SELECT 'OTHER', 'Other', 'Other return reason requiring an explanation', 1, 1
) AS v
WHERE NOT EXISTS (
    SELECT 1 FROM return_reason r WHERE r.reason_code = v.reason_code
);

INSERT INTO item_condition (cond_code, cond_label, description, active)
SELECT v.cond_code, v.cond_label, v.description, v.active
FROM (
    SELECT 'SALEABLE' AS cond_code, 'Saleable' AS cond_label, 'Returned stock remains saleable' AS description, 1 AS active
    UNION ALL SELECT 'DAMAGED', 'Damaged', 'Returned stock is damaged', 1
    UNION ALL SELECT 'FOR_REVIEW', 'ForReview', 'Returned stock requires review', 1
) AS v
WHERE NOT EXISTS (
    SELECT 1 FROM item_condition c WHERE c.cond_code = v.cond_code
);

INSERT INTO pay_method (paymode_code, paymode_label, description, requires_payref, active)
SELECT v.paymode_code, v.paymode_label, v.description, v.requires_payref, v.active
FROM (
    SELECT 'CASH' AS paymode_code, 'Cash' AS paymode_label, 'Cash receipt without payment reference', 0 AS requires_payref, 1 AS active
    UNION ALL SELECT 'BANK_TRANSFER', 'BankTransfer', 'Bank transfer receipt requiring payment reference', 1, 1
    UNION ALL SELECT 'CHECK', 'Check', 'Check receipt requiring payment reference', 1, 1
) AS v
WHERE NOT EXISTS (
    SELECT 1 FROM pay_method p WHERE p.paymode_code = v.paymode_code
);

INSERT INTO stores (
    store_no, storname, address, citycode, contact, phone, regdate, store_status_code
)
SELECT s.store_no,
       s.storname,
       s.address,
       s.citycode,
       s.contact,
       s.phone,
       s.regdate,
       CASE s.storest
           WHEN 'Active' THEN 'ACTIVE'
           WHEN 'OnHold' THEN 'ONHOLD'
           WHEN 'Closed' THEN 'CLOSED'
       END
FROM G15_consign.stores s
WHERE NOT EXISTS (
    SELECT 1 FROM stores t WHERE t.store_no = s.store_no
);

INSERT INTO products (
    prodcode, prodname, category_code, unit_code, listprc, prod_status_code, regdate
)
SELECT p.prodcode,
       p.prodname,
       CASE p.category
           WHEN 'Stationery' THEN 'STATIONERY'
           WHEN 'Homeware' THEN 'HOMEWARE'
           WHEN 'Accessories' THEN 'ACCESSORIES'
           WHEN 'Giftware' THEN 'GIFTWARE'
       END,
       CASE p.unit
           WHEN 'Piece' THEN 'PIECE'
           WHEN 'Pack' THEN 'PACK'
       END,
       p.listprc,
       CASE p.prodst
           WHEN 'Active' THEN 'ACTIVE'
           WHEN 'Discontinued' THEN 'DISCONTINUED'
       END,
       p.regdate
FROM G15_consign.products p
WHERE NOT EXISTS (
    SELECT 1 FROM products t WHERE t.prodcode = p.prodcode
);

INSERT INTO deliveries (delivref, store_no, placedt)
SELECT d.delivref, d.store_no, d.placedt
FROM (
    SELECT p.delivref,
           MIN(p.store_no) AS store_no,
           MIN(p.placedt) AS placedt
    FROM G15_consign.placements p
    GROUP BY p.delivref
) AS d
WHERE NOT EXISTS (
    SELECT 1 FROM deliveries t WHERE t.delivref = d.delivref
);

INSERT INTO placements (
    place_no, delivref, prodcode, qty, refprice, commrate, due_days, remarks
)
SELECT p.place_no,
       p.delivref,
       p.prodcode,
       p.qty,
       p.refprice,
       p.commrate,
       p.due_days,
       p.remarks
FROM G15_consign.placements p
WHERE NOT EXISTS (
    SELECT 1 FROM placements t WHERE t.place_no = p.place_no
);

INSERT INTO movements (
    move_no, place_no, movetype_code, eventdt, recorddt, qty, storeref, remarks
)
SELECT m.move_no,
       m.place_no,
       CASE m.movetype
           WHEN 'Sale' THEN 'SALE'
           WHEN 'Return' THEN 'RETURN'
       END,
       m.eventdt,
       m.recorddt,
       m.qty,
       m.storeref,
       m.remarks
FROM G15_consign.movements m
WHERE NOT EXISTS (
    SELECT 1 FROM movements t WHERE t.move_no = m.move_no
);

INSERT INTO sales (move_no, movetype_code, saleprc, saleref)
SELECT m.move_no,
       'SALE',
       m.saleprc,
       m.saleref
FROM G15_consign.movements m
WHERE m.movetype = 'Sale'
  AND NOT EXISTS (
      SELECT 1 FROM sales t WHERE t.move_no = m.move_no
  );

INSERT INTO stock_returns (move_no, movetype_code, reason_code, cond_code)
SELECT m.move_no,
       'RETURN',
       CASE m.retwhy
           WHEN 'Unsold' THEN 'UNSOLD'
           WHEN 'Damaged' THEN 'DAMAGED'
           WHEN 'StoreClosure' THEN 'STORE_CLOSURE'
           WHEN 'Other' THEN 'OTHER'
       END,
       CASE m.itemcond
           WHEN 'Saleable' THEN 'SALEABLE'
           WHEN 'Damaged' THEN 'DAMAGED'
           WHEN 'ForReview' THEN 'FOR_REVIEW'
       END
FROM G15_consign.movements m
WHERE m.movetype = 'Return'
  AND NOT EXISTS (
      SELECT 1 FROM stock_returns t WHERE t.move_no = m.move_no
  );

INSERT INTO receipts (rcpt_no, store_no, recvdate, paymode_code, payref)
SELECT a.rcpt_no,
       a.store_no,
       a.recvdate,
       CASE a.paymode
           WHEN 'Cash' THEN 'CASH'
           WHEN 'BankTransfer' THEN 'BANK_TRANSFER'
           WHEN 'Check' THEN 'CHECK'
       END,
       a.payref
FROM (
    SELECT r.rcpt_no,
           MIN(p.store_no) AS store_no,
           MIN(r.recvdate) AS recvdate,
           MIN(r.paymode) AS paymode,
           MIN(r.payref) AS payref
    FROM G15_consign.remittances r
    JOIN G15_consign.movements m ON m.move_no = r.move_no
    JOIN G15_consign.placements p ON p.place_no = m.place_no
    GROUP BY r.rcpt_no
) AS a
WHERE NOT EXISTS (
    SELECT 1 FROM receipts t WHERE t.rcpt_no = a.rcpt_no
);

INSERT INTO receipt_allocs (rcpt_no, alloc_no, move_no, amount, remarks)
SELECT r.rcpt_no,
       r.alloc_no,
       r.move_no,
       r.amount,
       r.remarks
FROM G15_consign.remittances r
WHERE NOT EXISTS (
    SELECT 1 FROM receipt_allocs t
    WHERE t.rcpt_no = r.rcpt_no AND t.alloc_no = r.alloc_no
);

COMMIT;

SELECT 'stores' AS table_name, 20 AS expected_count, (SELECT COUNT(*) FROM stores) AS actual_count, IF((SELECT COUNT(*) FROM stores) = 20, 'OK', 'FAIL') AS check_status
UNION ALL SELECT 'products', 44, (SELECT COUNT(*) FROM products), IF((SELECT COUNT(*) FROM products) = 44, 'OK', 'FAIL')
UNION ALL SELECT 'deliveries', 244, (SELECT COUNT(*) FROM deliveries), IF((SELECT COUNT(*) FROM deliveries) = 244, 'OK', 'FAIL')
UNION ALL SELECT 'placements', 498, (SELECT COUNT(*) FROM placements), IF((SELECT COUNT(*) FROM placements) = 498, 'OK', 'FAIL')
UNION ALL SELECT 'movements', 1841, (SELECT COUNT(*) FROM movements), IF((SELECT COUNT(*) FROM movements) = 1841, 'OK', 'FAIL')
UNION ALL SELECT 'sales', 1536, (SELECT COUNT(*) FROM sales), IF((SELECT COUNT(*) FROM sales) = 1536, 'OK', 'FAIL')
UNION ALL SELECT 'stock_returns', 305, (SELECT COUNT(*) FROM stock_returns), IF((SELECT COUNT(*) FROM stock_returns) = 305, 'OK', 'FAIL')
UNION ALL SELECT 'receipts', 453, (SELECT COUNT(*) FROM receipts), IF((SELECT COUNT(*) FROM receipts) = 453, 'OK', 'FAIL')
UNION ALL SELECT 'receipt_allocs', 1388, (SELECT COUNT(*) FROM receipt_allocs), IF((SELECT COUNT(*) FROM receipt_allocs) = 1388, 'OK', 'FAIL');
