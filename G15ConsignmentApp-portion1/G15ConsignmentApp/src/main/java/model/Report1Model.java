package model;

import util.DBConnector;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class Report1Model {

    public List<ReportRow> generateReport(
            LocalDate startDate,
            LocalDate endDate,
            String storeNo,
            String city,
            String status,
            int minimumLines) throws SQLException {

        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("Both dates are required.");
        }

        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException(
                    "Start date cannot be after end date.");
        }

        if (minimumLines < 0) {
            throw new IllegalArgumentException(
                    "Minimum lines cannot be negative.");
        }

        StringBuilder sql = new StringBuilder("""
                SELECT
                    s.store_no,
                    s.storname,
                    c.cityname,
                    st.status_label AS store_status,
                    COUNT(p.place_no) AS placement_lines,
                    COUNT(DISTINCT p.delivref) AS delivery_count,
                    COUNT(DISTINCT p.prodcode) AS product_count
                FROM stores s
                JOIN city c ON c.citycode = s.citycode
                JOIN store_status st ON st.status_code = s.store_status_code
                LEFT JOIN deliveries d
                    ON d.store_no = s.store_no
                    AND d.placedt BETWEEN ? AND ?
                LEFT JOIN placements p ON p.delivref = d.delivref
                WHERE 1=1
                  AND s.regdate <= ?
                """);

        if (hasText(storeNo)) {
            sql.append(" AND s.store_no = ?");
        }

        if (hasText(city)) {
            sql.append(" AND c.cityname = ?");
        }

        if (hasText(status)) {
            sql.append(" AND st.status_label = ?");
        }

        sql.append("""
                GROUP BY
                    s.store_no,
                    s.storname,
                    c.cityname,
                    st.status_label
                HAVING COUNT(p.place_no) >= ?
                ORDER BY placement_lines DESC, s.store_no ASC
                """);

        List<ReportRow> results = new ArrayList<>();

        try (Connection conn = DBConnector.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            int index = 1;

            ps.setDate(index++, Date.valueOf(startDate));
            ps.setDate(index++, Date.valueOf(endDate));
            ps.setDate(index++, Date.valueOf(endDate));

            if (hasText(storeNo)) {
                ps.setString(index++, storeNo.trim());
            }

            if (hasText(city)) {
                ps.setString(index++, city.trim());
            }

            if (hasText(status)) {
                ps.setString(index++, status.trim());
            }

            ps.setInt(index, minimumLines);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    results.add(new ReportRow(
                            rs.getString("store_no"),
                            rs.getString("storname"),
                            rs.getString("cityname"),
                            rs.getString("store_status"),
                            rs.getInt("placement_lines"),
                            rs.getInt("delivery_count"),
                            rs.getInt("product_count")
                    ));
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
        public final String cityName;
        public final String status;
        public final int placementLines;
        public final int deliveryCount;
        public final int productCount;

        public ReportRow(
                String storeNo,
                String storeName,
                String cityName,
                String status,
                int placementLines,
                int deliveryCount,
                int productCount) {

            this.storeNo = storeNo;
            this.storeName = storeName;
            this.cityName = cityName;
            this.status = status;
            this.placementLines = placementLines;
            this.deliveryCount = deliveryCount;
            this.productCount = productCount;
        }
    }
}
