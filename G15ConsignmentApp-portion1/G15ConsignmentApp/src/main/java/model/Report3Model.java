package model;

import util.DBConnector;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class Report3Model {
    public static final String[] CATEGORIES = {"Stationery", "Homeware", "Accessories", "Giftware"};

    public List<ReportRow> generateReport(LocalDate startDate, LocalDate endDate, String storeNo,
                                          String productCode, String category,
                                          BigDecimal minimumGrossSales) throws SQLException {
        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("Both dates are required.");
        }
        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("Start date cannot be after end date.");
        }
        BigDecimal minimum = minimumGrossSales == null ? BigDecimal.ZERO : minimumGrossSales;
        if (minimum.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Minimum gross sales cannot be negative.");
        }

        StringBuilder sql = new StringBuilder("""
                SELECT
                    s.store_no,
                    s.storname,
                    p.prodcode,
                    pr.prodname,
                    u.unit_label AS unit,
                    COUNT(*) AS sale_count,
                    SUM(m.qty) AS quantity_sold,
                    SUM(m.qty * sa.saleprc) AS gross_sales
                FROM movements m
                JOIN movement_type mt ON mt.movetype_code = m.movetype_code
                JOIN sales sa ON sa.move_no = m.move_no
                JOIN placements p ON p.place_no = m.place_no
                JOIN deliveries d ON d.delivref = p.delivref
                JOIN stores s ON s.store_no = d.store_no
                JOIN products pr ON pr.prodcode = p.prodcode
                JOIN count_unit u ON u.unit_code = pr.unit_code
                JOIN product_category pc ON pc.category_code = pr.category_code
                WHERE 1=1
                  AND mt.movetype_label = ?
                  AND m.eventdt BETWEEN ? AND ?
                """);

        List<Object> parameters = new ArrayList<>();
        parameters.add("Sale");
        parameters.add(Date.valueOf(startDate));
        parameters.add(Date.valueOf(endDate));

        if (hasText(storeNo)) {
            sql.append(" AND s.store_no = ?");
            parameters.add(storeNo.trim());
        }
        if (hasText(productCode)) {
            sql.append(" AND p.prodcode = ?");
            parameters.add(productCode.trim());
        }
        if (hasText(category)) {
            sql.append(" AND pc.category_label = ?");
            parameters.add(category.trim());
        }

        sql.append("""
                GROUP BY s.store_no, s.storname, p.prodcode, pr.prodname, u.unit_label
                HAVING SUM(m.qty * sa.saleprc) >= ?
                ORDER BY gross_sales DESC, s.store_no ASC, p.prodcode ASC
                """);
        parameters.add(minimum);

        List<ReportRow> results = new ArrayList<>();
        try (Connection connection = DBConnector.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            for (int i = 0; i < parameters.size(); i++) {
                statement.setObject(i + 1, parameters.get(i));
            }
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    results.add(new ReportRow(
                            resultSet.getString("store_no"),
                            resultSet.getString("storname"),
                            resultSet.getString("prodcode"),
                            resultSet.getString("prodname"),
                            resultSet.getString("unit"),
                            resultSet.getInt("sale_count"),
                            resultSet.getInt("quantity_sold"),
                            resultSet.getBigDecimal("gross_sales")));
                }
            }
        }
        return results;
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    public static class ReportRow {
        public final String storeNo;
        public final String storeName;
        public final String productCode;
        public final String productName;
        public final String unit;
        public final int saleCount;
        public final int quantitySold;
        public final BigDecimal grossSales;

        public ReportRow(String storeNo, String storeName, String productCode, String productName,
                         String unit, int saleCount, int quantitySold, BigDecimal grossSales) {
            this.storeNo = storeNo;
            this.storeName = storeName;
            this.productCode = productCode;
            this.productName = productName;
            this.unit = unit;
            this.saleCount = saleCount;
            this.quantitySold = quantitySold;
            this.grossSales = grossSales;
        }
    }
}
