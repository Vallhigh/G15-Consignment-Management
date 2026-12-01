package model;

import util.DBConnector;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class StoreModel {

    // Retrieve all stores
    public List<Store> getAllStores() throws SQLException {
        List<Store> stores = new ArrayList<>();

        String sql = "SELECT * FROM v_stores " +
                "ORDER BY storname, store_no";

        try (Connection conn = DBConnector.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {

            while (rs.next()) {
                stores.add(mapStore(rs));
            }
        }

        return stores;
    }

    // Search stores using reference, name, city, contact,
    // address, phone, or current state
    public List<Store> searchStores(String keyword)
            throws SQLException {

        List<Store> stores = new ArrayList<>();

        String sql = """
            SELECT * FROM stores
            WHERE store_no LIKE ?
               OR storname LIKE ?
               OR address LIKE ?
               OR citycode LIKE ?
               OR cityname LIKE ?
               OR contact LIKE ?
               OR phone LIKE ?
               OR storest LIKE ?
            ORDER BY storname, store_no
            """;

        try (Connection conn = DBConnector.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            String search = "%" + keyword.trim() + "%";

            for (int i = 1; i <= 8; i++) {
                pstmt.setString(i, search);
            }

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    stores.add(mapStore(rs));
                }
            }
        }

        return stores;
    }

    // Retrieve one store using its reference
    public Store getStore(String storeNo) throws SQLException {

        String sql = "SELECT * FROM v_stores WHERE store_no = ?";

        try (Connection conn = DBConnector.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, storeNo);

            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return mapStore(rs);
                }
            }
        }

        return null;
    }

    // Check that city codes and city names remain consistent
    private boolean isCityPairValid(
            String cityCode,
            String cityName,
            String excludedStoreNo) throws SQLException {

        String sql = """
            SELECT COUNT(*) FROM v_stores
            WHERE (citycode = ? AND cityname <> ?)
               OR (cityname = ? AND citycode <> ?)
            """;

        if (excludedStoreNo != null) {
            sql += " AND store_no <> ?";
        }

        try (Connection conn = DBConnector.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, cityCode);
            pstmt.setString(2, cityName);
            pstmt.setString(3, cityName);
            pstmt.setString(4, cityCode);

            if (excludedStoreNo != null) {
                pstmt.setString(5, excludedStoreNo);
            }

            try (ResultSet rs = pstmt.executeQuery()) {
                return rs.next() && rs.getInt(1) == 0;
            }
        }
    }

    // Add a new store
    public void addStore(Store store) throws SQLException {

        if (!isCityPairValid(
                store.cityCode, store.cityName, null)) {
            throw new SQLException(
                    "City code and city name do not match existing records.");
        }

        String sql = """
            INSERT INTO stores
            (store_no, storname, address, citycode, cityname,
             contact, phone, regdate, storest)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

        try (Connection conn = DBConnector.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            setStoreParameters(pstmt, store, false);
            pstmt.executeUpdate();
        }
    }

    // Update an existing store without changing its identity
    public void updateStore(Store store) throws SQLException {

        if (!isCityPairValid(
                store.cityCode, store.cityName, store.storeNo)) {
            throw new SQLException(
                    "City code and city name do not match existing records.");
        }

        String sql = """
            UPDATE stores SET
                storname = ?,
                address = ?,
                citycode = ?,
                cityname = ?,
                contact = ?,
                phone = ?,
                regdate = ?,
                storest = ?
            WHERE store_no = ?
            """;

        try (Connection conn = DBConnector.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, store.storeName);
            pstmt.setString(2, store.address);
            pstmt.setString(3, store.cityCode);
            pstmt.setString(4, store.cityName);
            pstmt.setString(5, store.contact);

            if (store.phone == null || store.phone.isBlank()) {
                pstmt.setNull(6, Types.VARCHAR);
            } else {
                pstmt.setString(6, store.phone);
            }

            pstmt.setDate(7, java.sql.Date.valueOf(store.regDate));
            pstmt.setString(8, store.storeState);
            pstmt.setString(9, store.storeNo);

            int rows = pstmt.executeUpdate();

            if (rows == 0) {
                throw new SQLException("Store not found.");
            }
        }
    }

    // Delete a store only if it has no placement history
    public void deleteStore(String storeNo) throws SQLException {

        String sql = "DELETE FROM v_stores WHERE store_no = ?";

        try (Connection conn = DBConnector.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, storeNo);

            int rows = pstmt.executeUpdate();

            if (rows == 0) {
                throw new SQLException("Store not found.");
            }

        } catch (SQLException e) {
            if (e.getErrorCode() == 1451) {
                throw new SQLException(
                        "Cannot delete this store because it has placement history.");
            }
            throw e;
        }
    }

    // Convert database records into Store objects
    private Store mapStore(ResultSet rs) throws SQLException {

        return new Store(
                rs.getString("store_no"),
                rs.getString("storname"),
                rs.getString("address"),
                rs.getString("citycode"),
                rs.getString("cityname"),
                rs.getString("contact"),
                rs.getString("phone"),
                rs.getDate("regdate").toLocalDate(),
                rs.getString("storest")
        );
    }

    // Store data object
    public static class Store {

        public String storeNo;
        public String storeName;
        public String address;
        public String cityCode;
        public String cityName;
        public String contact;
        public String phone;
        public java.time.LocalDate regDate;
        public String storeState;

        public Store(String storeNo, String storeName,
                     String address, String cityCode,
                     String cityName, String contact,
                     String phone, java.time.LocalDate regDate,
                     String storeState) {

            this.storeNo = storeNo;
            this.storeName = storeName;
            this.address = address;
            this.cityCode = cityCode;
            this.cityName = cityName;
            this.contact = contact;
            this.phone = phone;
            this.regDate = regDate;
            this.storeState = storeState;
        }
    }

    // Set parameters when inserting a store
    private void setStoreParameters(
            PreparedStatement pstmt,
            Store store,
            boolean unused) throws SQLException {

        pstmt.setString(1, store.storeNo);
        pstmt.setString(2, store.storeName);
        pstmt.setString(3, store.address);
        pstmt.setString(4, store.cityCode);
        pstmt.setString(5, store.cityName);
        pstmt.setString(6, store.contact);

        if (store.phone == null || store.phone.isBlank()) {
            pstmt.setNull(7, Types.VARCHAR);
        } else {
            pstmt.setString(7, store.phone);
        }

        pstmt.setDate(8, java.sql.Date.valueOf(store.regDate));
        pstmt.setString(9, store.storeState);
    }
}