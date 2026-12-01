package model;

import util.DBConnector;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class StoreModel {

    private static final String STORE_SELECT = """
            SELECT
                s.store_no,
                s.storname,
                s.address,
                s.citycode,
                c.cityname,
                s.contact,
                s.phone,
                s.regdate,
                st.status_label AS store_state
            FROM stores s
            JOIN city c ON c.citycode = s.citycode
            JOIN store_status st ON st.status_code = s.store_status_code
            """;

    public List<Store> getAllStores() throws SQLException {
        List<Store> stores = new ArrayList<>();
        String sql = STORE_SELECT + " ORDER BY s.storname, s.store_no";

        try (Connection conn = DBConnector.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {

            while (rs.next()) {
                stores.add(mapStore(rs));
            }
        }

        return stores;
    }

    public List<Store> searchStores(String keyword) throws SQLException {
        List<Store> stores = new ArrayList<>();

        String sql = STORE_SELECT + """
                WHERE 1=1
                  AND (
                      s.store_no LIKE ?
                      OR s.storname LIKE ?
                      OR s.address LIKE ?
                      OR s.citycode LIKE ?
                      OR c.cityname LIKE ?
                      OR s.contact LIKE ?
                      OR s.phone LIKE ?
                      OR st.status_label LIKE ?
                  )
                ORDER BY s.storname, s.store_no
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

    public Store getStore(String storeNo) throws SQLException {
        String sql = STORE_SELECT + " WHERE s.store_no = ?";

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

    public void addStore(Store store) throws SQLException {
        try (Connection conn = DBConnector.getConnection()) {
            if (!isCityPairValid(conn, store.cityCode, store.cityName)) {
                throw new SQLException(
                        "City code and city name do not match existing records.");
            }

            String statusCode = resolveStatusCode(conn, store.storeState);
            String sql = """
                    INSERT INTO stores
                    (store_no, storname, address, citycode,
                     contact, phone, regdate, store_status_code)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """;

            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                setStoreParameters(pstmt, store, statusCode);
                pstmt.executeUpdate();
            }
        }
    }

    public void updateStore(Store store) throws SQLException {
        try (Connection conn = DBConnector.getConnection()) {
            if (!isCityPairValid(conn, store.cityCode, store.cityName)) {
                throw new SQLException(
                        "City code and city name do not match existing records.");
            }

            String statusCode = resolveStatusCode(conn, store.storeState);
            String sql = """
                    UPDATE stores SET
                        storname = ?,
                        address = ?,
                        citycode = ?,
                        contact = ?,
                        phone = ?,
                        regdate = ?,
                        store_status_code = ?
                    WHERE store_no = ?
                    """;

            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, store.storeName);
                pstmt.setString(2, store.address);
                pstmt.setString(3, store.cityCode);
                pstmt.setString(4, store.contact);

                if (store.phone == null || store.phone.isBlank()) {
                    pstmt.setNull(5, Types.VARCHAR);
                } else {
                    pstmt.setString(5, store.phone);
                }

                pstmt.setDate(6, Date.valueOf(store.regDate));
                pstmt.setString(7, statusCode);
                pstmt.setString(8, store.storeNo);

                if (pstmt.executeUpdate() == 0) {
                    throw new SQLException("Store not found.");
                }
            }
        }
    }

    public void deleteStore(String storeNo) throws SQLException {
        String sql = "DELETE FROM stores WHERE store_no = ?";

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
                        "Cannot delete this store because it has related history.");
            }
            throw e;
        }
    }

    private boolean isCityPairValid(Connection conn, String cityCode,
                                    String cityName) throws SQLException {

        if (!hasText(cityCode) || !hasText(cityName)) {
            return false;
        }

        String sql = "SELECT COUNT(*) FROM city WHERE citycode = ? AND cityname = ?";

        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, cityCode.trim());
            pstmt.setString(2, cityName.trim());

            try (ResultSet rs = pstmt.executeQuery()) {
                return rs.next() && rs.getInt(1) == 1;
            }
        }
    }

    private String resolveStatusCode(Connection conn, String statusLabel)
            throws SQLException {

        if (!hasText(statusLabel)) {
            throw new SQLException("Store status is required.");
        }

        String sql = "SELECT status_code FROM store_status WHERE status_label = ?";

        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, statusLabel.trim());

            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getString(1);
                }
            }
        }

        throw new SQLException("Invalid store status.");
    }

    private Store mapStore(ResultSet rs) throws SQLException {
        Date regDate = rs.getDate("regdate");

        return new Store(
                rs.getString("store_no"),
                rs.getString("storname"),
                rs.getString("address"),
                rs.getString("citycode"),
                rs.getString("cityname"),
                rs.getString("contact"),
                rs.getString("phone"),
                regDate == null ? null : regDate.toLocalDate(),
                rs.getString("store_state")
        );
    }

    private void setStoreParameters(PreparedStatement pstmt, Store store,
                                    String statusCode) throws SQLException {

        pstmt.setString(1, store.storeNo);
        pstmt.setString(2, store.storeName);
        pstmt.setString(3, store.address);
        pstmt.setString(4, store.cityCode);
        pstmt.setString(5, store.contact);

        if (store.phone == null || store.phone.isBlank()) {
            pstmt.setNull(6, Types.VARCHAR);
        } else {
            pstmt.setString(6, store.phone);
        }

        pstmt.setDate(7, Date.valueOf(store.regDate));
        pstmt.setString(8, statusCode);
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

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
                     String phone, LocalDate regDate,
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
}
