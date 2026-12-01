
package model;

import util.DBConnector;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class PlacementModel {

    public static class StoreOption {
        public String storeNo;
        public String storeName;
        public String status;

        public StoreOption(String storeNo, String storeName, String status) {
            this.storeNo = storeNo;
            this.storeName = storeName;
            this.status = status;
        }

        @Override
        public String toString() {
            return storeNo + " - " + storeName + " (" + status + ")";
        }
    }

    public static class ProductOption {
        public String productCode;
        public String productName;
        public String unit;
        public String status;

        public ProductOption(String productCode, String productName,
                             String unit, String status) {
            this.productCode = productCode;
            this.productName = productName;
            this.unit = unit;
            this.status = status;
        }

        @Override
        public String toString() {
            return productCode + " - " + productName
                    + " (" + unit + ", " + status + ")";
        }
    }

    public List<StoreOption> getStores() throws SQLException {
        List<StoreOption> stores = new ArrayList<>();

        String sql = """
                SELECT store_no, storname, storest
                FROM stores
                ORDER BY storname, store_no
                """;

        try (Connection conn = DBConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                stores.add(new StoreOption(
                        rs.getString("store_no"),
                        rs.getString("storname"),
                        rs.getString("storest")
                ));
            }
        }

        return stores;
    }

    public List<ProductOption> getProducts() throws SQLException {
        List<ProductOption> products = new ArrayList<>();

        String sql = """
                SELECT prodcode, prodname, unit, prodst
                FROM products
                ORDER BY category, prodname, prodcode
                """;

        try (Connection conn = DBConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                products.add(new ProductOption(
                        rs.getString("prodcode"),
                        rs.getString("prodname"),
                        rs.getString("unit"),
                        rs.getString("prodst")
                ));
            }
        }

        return products;
    }

    public static class PlacementRow {
        public String placeNo;
        public String deliveryRef;
        public String storeName;
        public String productName;
        public String date;
        public int quantity;
        public String remarks;
        public String unit;
        public double referencePrice;
        public double commission;
        public int dueDays;
        public int remainingQuantity;

        public PlacementRow(String placeNo, String deliveryRef,
                            String storeName, String productName,
                            String date, int quantity, int remainingQuantity,
                            String unit, double referencePrice, double commission,
                            int dueDays, String remarks)  {

            this.placeNo = placeNo;
            this.deliveryRef = deliveryRef;
            this.storeName = storeName;
            this.productName = productName;
            this.date = date;
            this.quantity = quantity;
            this.remainingQuantity = remainingQuantity;
            this.unit = unit;
            this.referencePrice = referencePrice;
            this.commission = commission;
            this.dueDays = dueDays;
            this.remarks = remarks;
        }

    }


        public List<PlacementRow> getAllPlacements() throws SQLException {
            List<PlacementRow> placements = new ArrayList<>();

            String sql = """
                
                SELECT p.place_no, p.delivref,
                       s.storname, pr.prodname,
                       p.placedt,
                       p.qty,
                       p.qty - COALESCE(m.total_moved, 0) AS remaining_qty,
                       pr.unit,
                       p.refprice, p.commrate, p.due_days,
                       p.remarks
                FROM placements p
                JOIN stores s ON p.store_no = s.store_no
                JOIN products pr ON p.prodcode = pr.prodcode
                LEFT JOIN (
                    SELECT place_no, SUM(qty) AS total_moved
                    FROM movements
                    GROUP BY place_no
                    ) m ON p.place_no = m.place_no
                ORDER BY p.placedt DESC, p.place_no ASC
                """;

            try (Connection conn = DBConnector.getConnection();
                 PreparedStatement stmt = conn.prepareStatement(sql);
                 ResultSet rs = stmt.executeQuery()) {

                while (rs.next()) {
                    placements.add(new PlacementRow(
                            rs.getString("place_no"),
                            rs.getString("delivref"),
                            rs.getString("storname"),
                            rs.getString("prodname"),
                            rs.getString("placedt"),
                            rs.getInt("qty"),
                            rs.getInt("remaining_qty"),
                            rs.getString("unit"),
                            rs.getDouble("refprice"),
                            rs.getDouble("commrate"),
                            rs.getInt("due_days"),
                            rs.getString("remarks")
                    ));
                }
            }

            return placements;
        }

    public List<PlacementRow> searchPlacements(
            String keyword, String startDate, String endDate
    ) throws SQLException {

        List<PlacementRow> placements = new ArrayList<>();

        java.sql.Date start = null;
        java.sql.Date end = null;

        try {
            if (startDate != null && !startDate.isBlank()) {
                start = java.sql.Date.valueOf(startDate.trim());
            }

            if (endDate != null && !endDate.isBlank()) {
                end = java.sql.Date.valueOf(endDate.trim());
            }
        } catch (IllegalArgumentException e) {
            throw new SQLException("Dates must use YYYY-MM-DD format.");
        }

        if (start != null && end != null && start.after(end)) {
            throw new SQLException("The start date cannot be later than the end date.");
        }

        String sql = """
        SELECT p.place_no, p.delivref,
               s.storname, pr.prodname,
               p.placedt, p.qty, pr.unit,
               p.refprice, p.commrate, p.due_days,
               p.remarks
        FROM placements p
        JOIN stores s ON p.store_no = s.store_no
        JOIN products pr ON p.prodcode = pr.prodcode
        WHERE (
            ? = ''
            OR p.place_no LIKE ?
            OR p.delivref LIKE ?
            OR s.storname LIKE ?
            OR s.store_no LIKE ?
            OR pr.prodname LIKE ?
            OR pr.prodcode LIKE ?
        )
        AND (? IS NULL OR p.placedt >= ?)
        AND (? IS NULL OR p.placedt <= ?)
        ORDER BY p.placedt DESC, p.place_no ASC
        """;

        String search = keyword == null ? "" : keyword.trim();
        String pattern = "%" + search + "%";

        try (Connection conn = DBConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, search);

            for (int i = 2; i <= 7; i++) {
                stmt.setString(i, pattern);
            }

            stmt.setDate(8, start);
            stmt.setDate(9, start);
            stmt.setDate(10, end);
            stmt.setDate(11, end);

            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    placements.add(new PlacementRow(
                            rs.getString("place_no"),
                            rs.getString("delivref"),
                            rs.getString("storname"),
                            rs.getString("prodname"),
                            rs.getString("placedt"),
                            rs.getInt("qty"),
                            rs.getInt("remaining_qty"),
                            rs.getString("unit"),
                            rs.getDouble("refprice"),
                            rs.getDouble("commrate"),
                            rs.getInt("due_days"),
                            rs.getString("remarks")
                    ));
                }
            }
        }

        return placements;
    }

        public void addPlacement(
                String placeNo,
                String deliveryRef,
                String storeNo,
                String productCode,
                String placementDate,
                String quantity,
                String referencePrice,
                String commission,
                String dueDays,
                String remarks
        ) throws SQLException {

            if (placeNo.isBlank() || deliveryRef.isBlank()) {
                throw new SQLException("Placement and delivery references are required.");
            }

            int qty;
            int days;
            java.math.BigDecimal price;
            java.math.BigDecimal rate;
            java.sql.Date date;

            try {
                qty = Integer.parseInt(quantity.trim());
                days = Integer.parseInt(dueDays.trim());
                price = new java.math.BigDecimal(referencePrice.trim());
                rate = new java.math.BigDecimal(commission.trim());
                date = java.sql.Date.valueOf(placementDate.trim());
            } catch (Exception e) {
                throw new SQLException("Please enter valid numbers and a date in YYYY-MM-DD format.");
            }

            if (qty <= 0 || days <= 0 || price.compareTo(java.math.BigDecimal.ZERO) <= 0
                    || rate.compareTo(java.math.BigDecimal.ZERO) < 0
                    || rate.compareTo(new java.math.BigDecimal("100")) >= 0) {
                throw new SQLException("Quantity, price, and due days must be positive. Commission must be from 0 up to but not including 100.");
            }

            try (Connection conn = DBConnector.getConnection()) {

                String checkSql = """
                SELECT store_no, placedt
                FROM placements
                WHERE delivref = ?
                LIMIT 1
                """;

                try (PreparedStatement check = conn.prepareStatement(checkSql)) {
                    check.setString(1, deliveryRef.trim());

                    try (ResultSet rs = check.executeQuery()) {
                        if (rs.next()) {
                            if (!rs.getString("store_no").equals(storeNo)
                                    || !rs.getDate("placedt").equals(date)) {
                                throw new SQLException(
                                        "Lines sharing a delivery reference must have the same store and placement date."
                                );
                            }
                        }
                    }
                }

                String sql = """
                INSERT INTO placements
                (place_no, delivref, store_no, prodcode, placedt, qty,
                 refprice, commrate, due_days, remarks)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;

                try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setString(1, placeNo.trim());
                    stmt.setString(2, deliveryRef.trim());
                    stmt.setString(3, storeNo);
                    stmt.setString(4, productCode);
                    stmt.setDate(5, date);
                    stmt.setInt(6, qty);
                    stmt.setBigDecimal(7, price);
                    stmt.setBigDecimal(8, rate);
                    stmt.setInt(9, days);
                    stmt.setString(10, remarks);

                    stmt.executeUpdate();
                }
            }
        }

    public void updatePlacement(
                String originalPlaceNo,
                String deliveryRef,
                String storeNo,
                String productCode,
                String placementDate,
                String quantity,
                String referencePrice,
                String commission,
                String dueDays,
                String remarks
        ) throws SQLException {

            int qty;
            int days;
            java.math.BigDecimal price;
            java.math.BigDecimal rate;
            java.sql.Date date;

            try {
                qty = Integer.parseInt(quantity.trim());
                days = Integer.parseInt(dueDays.trim());
                price = new java.math.BigDecimal(referencePrice.trim());
                rate = new java.math.BigDecimal(commission.trim());
                date = java.sql.Date.valueOf(placementDate.trim());
            } catch (Exception e) {
                throw new SQLException("Enter valid numbers and a date in YYYY-MM-DD format.");
            }

            if (qty <= 0 || days <= 0
                    || price.compareTo(java.math.BigDecimal.ZERO) <= 0
                    || rate.compareTo(java.math.BigDecimal.ZERO) < 0
                    || rate.compareTo(new java.math.BigDecimal("100")) >= 0) {
                throw new SQLException("Invalid quantity, price, commission, or due days.");
            }

            try (Connection conn = DBConnector.getConnection()) {

                conn.setAutoCommit(false);

                try {
                    String dependencySql = """
                    SELECT COUNT(*)
                    FROM movements
                    WHERE place_no = ?
                    """;

                    try (PreparedStatement stmt = conn.prepareStatement(dependencySql)) {
                        stmt.setString(1, originalPlaceNo);

                        try (ResultSet rs = stmt.executeQuery()) {
                            rs.next();

                            if (rs.getInt(1) > 0) {
                                throw new SQLException(
                                        "This placement has movement history. Updates are restricted to protect existing records."
                                );
                            }
                        }
                    }

                    String deliverySql = """
                    SELECT store_no, placedt
                    FROM placements
                    WHERE delivref = ? AND place_no <> ?
                    LIMIT 1
                    """;

                    try (PreparedStatement stmt = conn.prepareStatement(deliverySql)) {
                        stmt.setString(1, deliveryRef.trim());
                        stmt.setString(2, originalPlaceNo);

                        try (ResultSet rs = stmt.executeQuery()) {
                            if (rs.next() &&
                                    (!rs.getString("store_no").equals(storeNo)
                                            || !rs.getDate("placedt").equals(date))) {
                                throw new SQLException(
                                        "Lines sharing a delivery reference must have the same store and placement date."
                                );
                            }
                        }
                    }

                    String updateSql = """
                    UPDATE placements
                    SET delivref = ?, store_no = ?, prodcode = ?,
                        placedt = ?, qty = ?, refprice = ?,
                        commrate = ?, due_days = ?, remarks = ?
                    WHERE place_no = ?
                    """;

                    try (PreparedStatement stmt = conn.prepareStatement(updateSql)) {
                        stmt.setString(1, deliveryRef.trim());
                        stmt.setString(2, storeNo);
                        stmt.setString(3, productCode);
                        stmt.setDate(4, date);
                        stmt.setInt(5, qty);
                        stmt.setBigDecimal(6, price);
                        stmt.setBigDecimal(7, rate);
                        stmt.setInt(8, days);
                        stmt.setString(9, remarks);
                        stmt.setString(10, originalPlaceNo);

                        stmt.executeUpdate();
                    }

                    conn.commit();

                } catch (Exception e) {
                    conn.rollback();
                    throw e;
                } finally {
                    conn.setAutoCommit(true);
                }
            }
        }

    public void deletePlacement(String placeNo) throws SQLException {

            try (Connection conn = DBConnector.getConnection()) {

                String checkSql = """
                SELECT COUNT(*)
                FROM movements
                WHERE place_no = ?
                """;

                try (PreparedStatement stmt = conn.prepareStatement(checkSql)) {
                    stmt.setString(1, placeNo);

                    try (ResultSet rs = stmt.executeQuery()) {
                        rs.next();

                        if (rs.getInt(1) > 0) {
                            throw new SQLException(
                                    "Cannot delete this placement because it has movement history."
                            );
                        }
                    }
                }

                String deleteSql = """
                DELETE FROM placements
                WHERE place_no = ?
                """;

                try (PreparedStatement stmt = conn.prepareStatement(deleteSql)) {
                    stmt.setString(1, placeNo);

                    int deleted = stmt.executeUpdate();

                    if (deleted == 0) {
                        throw new SQLException("Placement not found.");
                    }
                }
            }
        }


    public List<Object[]> getMovementHistory(String placeNo)
            throws SQLException {

        List<Object[]> history = new ArrayList<>();

        String sql = """
            SELECT move_no,
                   movetype,
                   eventdt,
                   recorddt,
                   qty,
                   storeref,
                   saleprc,
                   saleref,
                   retwhy,
                   itemcond,
                   remarks
            FROM movements
            WHERE place_no = ?
            ORDER BY eventdt DESC, move_no ASC
            """;

        try (Connection conn = DBConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, placeNo);

            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    history.add(new Object[]{
                            rs.getString("move_no"),
                            rs.getString("movetype"),
                            rs.getDate("eventdt"),
                            rs.getDate("recorddt"),
                            rs.getInt("qty"),
                            rs.getString("storeref"),
                            rs.getBigDecimal("saleprc"),
                            rs.getString("saleref"),
                            rs.getString("retwhy"),
                            rs.getString("itemcond"),
                            rs.getString("remarks")
                    });
                }
            }
        }

        return history;
    }
}



