
package model;

import util.DBConnector;

import java.sql.*;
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
                s.cityname,
                s.storest,
                COUNT(p.place_no) AS placement_lines,
                COUNT(DISTINCT p.delivref) AS delivery_count,
                COUNT(DISTINCT p.prodcode) AS product_count
            FROM stores s
            LEFT JOIN placements p
                ON s.store_no = p.store_no
                AND p.placedt BETWEEN ? AND ?
            WHERE s.regdate <= ?
            """);

        if (storeNo != null && !storeNo.isBlank()) {
            sql.append(" AND s.store_no = ?");
        }

        if (city != null && !city.isBlank()) {
            sql.append(" AND s.cityname = ?");
        }

        if (status != null && !status.isBlank()) {
            sql.append(" AND s.storest = ?");
        }

        sql.append("""
            GROUP BY
                s.store_no,
                s.storname,
                s.cityname,
                s.storest
            HAVING COUNT(p.place_no) >= ?
            ORDER BY placement_lines DESC, s.store_no ASC
            """);

        List<ReportRow> results = new ArrayList<>();

        try (Connection conn = DBConnector.getConnection();
             PreparedStatement ps =
                     conn.prepareStatement(sql.toString())) {

            int index = 1;

            ps.setDate(index++, Date.valueOf(startDate));
            ps.setDate(index++, Date.valueOf(endDate));
            ps.setDate(index++, Date.valueOf(endDate));

            if (storeNo != null && !storeNo.isBlank()) {
                ps.setString(index++, storeNo);
            }

            if (city != null && !city.isBlank()) {
                ps.setString(index++, city);
            }

            if (status != null && !status.isBlank()) {
                ps.setString(index++, status);
            }

            ps.setInt(index, minimumLines);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    results.add(new ReportRow(
                            rs.getString("store_no"),
                            rs.getString("storname"),
                            rs.getString("cityname"),
                            rs.getString("storest"),
                            rs.getInt("placement_lines"),
                            rs.getInt("delivery_count"),
                            rs.getInt("product_count")
                    ));
                }
            }
        }

        return results;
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
