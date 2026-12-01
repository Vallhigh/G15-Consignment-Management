USE G15_consign_v2;

SET @report_start_date = '2024-11-01';
SET @report_end_date = '2026-10-31';
SET @report_store_no = NULL;
SET @report_city = NULL;
SET @report_status = NULL;
SET @report_min_lines = 0;

SELECT
    s.store_no,
    s.storname,
    c.cityname,
    ss.status_label AS store_status,
    COUNT(p.place_no) AS placement_lines,
    COUNT(DISTINCT p.delivref) AS delivery_count,
    COUNT(DISTINCT p.prodcode) AS product_count
FROM stores s
JOIN city c ON c.citycode = s.citycode
JOIN store_status ss ON ss.status_code = s.store_status_code
LEFT JOIN (
    SELECT d.store_no AS store_no, pl.place_no, pl.delivref, pl.prodcode
    FROM placements pl
    JOIN deliveries d ON d.delivref = pl.delivref
    WHERE d.placedt BETWEEN @report_start_date AND @report_end_date
) AS p ON p.store_no = s.store_no
WHERE s.regdate <= @report_end_date
  AND (@report_store_no IS NULL OR s.store_no = @report_store_no)
  AND (@report_city IS NULL OR c.cityname = @report_city)
  AND (@report_status IS NULL OR ss.status_code = @report_status)
GROUP BY s.store_no, s.storname, c.cityname, ss.status_label
HAVING COUNT(p.place_no) >= @report_min_lines
ORDER BY placement_lines DESC, s.store_no ASC;

SET @report_product_code = NULL;
SET @report_category = NULL;

SELECT
    pr.prodcode,
    pr.prodname,
    pc.category_label,
    cu.unit_label,
    ps.status_label AS product_status,
    COUNT(p.place_no) AS placement_lines,
    COUNT(DISTINCT p.store_no) AS store_count,
    COALESCE(SUM(p.qty), 0) AS total_qty_placed
FROM products pr
JOIN product_category pc ON pc.category_code = pr.category_code
JOIN count_unit cu ON cu.unit_code = pr.unit_code
JOIN product_status ps ON ps.status_code = pr.prod_status_code
LEFT JOIN (
    SELECT d.store_no AS store_no, pl.place_no, pl.delivref, pl.prodcode, pl.qty
    FROM placements pl
    JOIN deliveries d ON d.delivref = pl.delivref
    JOIN stores s ON s.store_no = d.store_no
    JOIN city c ON c.citycode = s.citycode
    WHERE d.placedt BETWEEN @report_start_date AND @report_end_date
      AND (@report_store_no IS NULL OR d.store_no = @report_store_no)
      AND (@report_city IS NULL OR c.cityname = @report_city)
) AS p ON p.prodcode = pr.prodcode
WHERE pr.regdate <= @report_end_date
  AND (@report_product_code IS NULL OR pr.prodcode = @report_product_code)
  AND (@report_category IS NULL OR pc.category_code = @report_category)
GROUP BY pr.prodcode, pr.prodname, pc.category_label, cu.unit_label, ps.status_label
HAVING COUNT(p.place_no) >= @report_min_lines
ORDER BY placement_lines DESC, pr.prodcode ASC;

SET @report_method = NULL;
SET @report_min_gross = 0;

SELECT
    s.store_no,
    s.storname,
    pr.prodcode,
    pr.prodname,
    cu.unit_label,
    COUNT(*) AS sale_count,
    SUM(m.qty) AS quantity_sold,
    SUM(m.qty * sl.saleprc) AS gross_sales
FROM sales sl
JOIN movements m ON m.move_no = sl.move_no AND m.movetype_code = 'SALE'
JOIN placements pl ON pl.place_no = m.place_no
JOIN deliveries d ON d.delivref = pl.delivref
JOIN stores s ON s.store_no = d.store_no
JOIN products pr ON pr.prodcode = pl.prodcode
JOIN product_category pc ON pc.category_code = pr.category_code
JOIN count_unit cu ON cu.unit_code = pr.unit_code
WHERE m.eventdt BETWEEN @report_start_date AND @report_end_date
  AND (@report_store_no IS NULL OR s.store_no = @report_store_no)
  AND (@report_product_code IS NULL OR pr.prodcode = @report_product_code)
  AND (@report_category IS NULL OR pc.category_code = @report_category)
GROUP BY s.store_no, s.storname, pr.prodcode, pr.prodname, cu.unit_label
HAVING SUM(m.qty * sl.saleprc) >= @report_min_gross
ORDER BY gross_sales DESC, s.store_no ASC, pr.prodcode ASC;

SET @report_min_amount = 0;

SELECT
    s.store_no,
    s.storname,
    c.cityname,
    pm.paymode_label,
    COUNT(*) AS allocation_row_count,
    COUNT(DISTINCT r.rcpt_no) AS receipt_count,
    COUNT(DISTINCT ra.move_no) AS sale_count,
    SUM(ra.amount) AS total_allocated
FROM receipts r
JOIN stores s ON s.store_no = r.store_no
JOIN city c ON c.citycode = s.citycode
JOIN pay_method pm ON pm.paymode_code = r.paymode_code
JOIN receipt_allocs ra ON ra.rcpt_no = r.rcpt_no
JOIN sales sl ON sl.move_no = ra.move_no
WHERE r.recvdate BETWEEN @report_start_date AND @report_end_date
  AND (@report_store_no IS NULL OR s.store_no = @report_store_no)
  AND (@report_city IS NULL OR c.cityname = @report_city)
  AND (@report_method IS NULL OR pm.paymode_code = @report_method)
GROUP BY s.store_no, s.storname, c.cityname, pm.paymode_code, pm.paymode_label
HAVING SUM(ra.amount) >= @report_min_amount
ORDER BY total_allocated DESC, s.store_no ASC, pm.paymode_code ASC;
