package model;

import util.DBConnector;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class ProductModel {

    private static final String PRODUCT_SELECT = """
            SELECT
                p.prodcode,
                p.prodname,
                pc.category_label AS category,
                u.unit_label AS unit,
                p.listprc,
                ps.status_label AS prod_state,
                p.regdate
            FROM products p
            JOIN product_category pc ON pc.category_code = p.category_code
            JOIN count_unit u ON u.unit_code = p.unit_code
            JOIN product_status ps ON ps.status_code = p.prod_status_code
            """;

    public List<Product> getAllProducts() throws SQLException {
        List<Product> products = new ArrayList<>();
        String sql = PRODUCT_SELECT + " ORDER BY pc.category_label, p.prodname, p.prodcode";

        try (Connection conn = DBConnector.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {

            while (rs.next()) {
                products.add(mapProduct(rs));
            }
        }

        return products;
    }

    public List<Product> searchProducts(String keyword) throws SQLException {
        List<Product> products = new ArrayList<>();

        String sql = PRODUCT_SELECT + """
                WHERE 1=1
                  AND (
                      p.prodcode LIKE ?
                      OR p.prodname LIKE ?
                      OR pc.category_label LIKE ?
                      OR u.unit_label LIKE ?
                      OR ps.status_label LIKE ?
                  )
                ORDER BY pc.category_label, p.prodname, p.prodcode
                """;

        try (Connection conn = DBConnector.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            String search = "%" + keyword.trim() + "%";

            for (int i = 1; i <= 5; i++) {
                pstmt.setString(i, search);
            }

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    products.add(mapProduct(rs));
                }
            }
        }

        return products;
    }

    public Product getProduct(String prodCode) throws SQLException {
        String sql = PRODUCT_SELECT + " WHERE p.prodcode = ?";

        try (Connection conn = DBConnector.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, prodCode);

            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return mapProduct(rs);
                }
            }
        }

        return null;
    }

    public void addProduct(Product product) throws SQLException {
        validateProduct(product);

        try (Connection conn = DBConnector.getConnection()) {
            String categoryCode = lookupCode(conn, "product_category",
                    "category_code", "category_label", product.category);
            String unitCode = lookupCode(conn, "count_unit",
                    "unit_code", "unit_label", product.unit);
            String statusCode = lookupCode(conn, "product_status",
                    "status_code", "status_label", product.prodState);

            String sql = """
                    INSERT INTO products
                    (prodcode, prodname, category_code, unit_code,
                     listprc, prod_status_code, regdate)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """;

            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                setProductParameters(pstmt, product,
                        categoryCode, unitCode, statusCode);
                pstmt.executeUpdate();
            }
        }
    }

    public void updateProduct(Product product) throws SQLException {
        validateProduct(product);

        try (Connection conn = DBConnector.getConnection()) {
            String categoryCode = lookupCode(conn, "product_category",
                    "category_code", "category_label", product.category);
            String unitCode = lookupCode(conn, "count_unit",
                    "unit_code", "unit_label", product.unit);
            String statusCode = lookupCode(conn, "product_status",
                    "status_code", "status_label", product.prodState);

            String sql = """
                    UPDATE products SET
                        prodname = ?,
                        category_code = ?,
                        unit_code = ?,
                        listprc = ?,
                        prod_status_code = ?,
                        regdate = ?
                    WHERE prodcode = ?
                    """;

            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, product.prodName);
                pstmt.setString(2, categoryCode);
                pstmt.setString(3, unitCode);
                pstmt.setBigDecimal(4, product.listPrice);
                pstmt.setString(5, statusCode);
                pstmt.setDate(6, Date.valueOf(product.regDate));
                pstmt.setString(7, product.prodCode);

                if (pstmt.executeUpdate() == 0) {
                    throw new SQLException("Product not found.");
                }
            }
        }
    }

    public void deleteProduct(String prodCode) throws SQLException {
        String checkSql = "SELECT COUNT(*) FROM placements WHERE prodcode = ?";

        try (Connection conn = DBConnector.getConnection();
             PreparedStatement check = conn.prepareStatement(checkSql)) {

            check.setString(1, prodCode);

            try (ResultSet rs = check.executeQuery()) {
                if (rs.next() && rs.getInt(1) > 0) {
                    throw new SQLException(
                            "Cannot delete this product because it has placement history. Discontinue it instead.");
                }
            }
        }

        String sql = "DELETE FROM products WHERE prodcode = ?";

        try (Connection conn = DBConnector.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, prodCode);

            if (pstmt.executeUpdate() == 0) {
                throw new SQLException("Product not found.");
            }
        }
    }

    public void discontinueProduct(String prodCode) throws SQLException {
        try (Connection conn = DBConnector.getConnection()) {
            String statusCode = lookupCode(conn, "product_status",
                    "status_code", "status_label", "Discontinued");
            String sql = "UPDATE products SET prod_status_code = ? WHERE prodcode = ?";

            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, statusCode);
                pstmt.setString(2, prodCode);

                if (pstmt.executeUpdate() == 0) {
                    throw new SQLException("Product not found.");
                }
            }
        }
    }

    public boolean hasPlacements(String prodCode) throws SQLException {
        String sql = "SELECT COUNT(*) FROM placements WHERE prodcode = ?";

        try (Connection conn = DBConnector.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, prodCode);

            try (ResultSet rs = pstmt.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    private void validateProduct(Product product) {
        if (product.prodCode == null || product.prodCode.isBlank()
                || product.prodName == null || product.prodName.isBlank()
                || product.category == null || product.category.isBlank()
                || product.unit == null || product.unit.isBlank()
                || product.listPrice == null
                || product.regDate == null
                || product.prodState == null || product.prodState.isBlank()) {

            throw new IllegalArgumentException(
                    "Please complete all required product fields.");
        }

        if (product.listPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Product price must be greater than zero.");
        }
    }

    private Product mapProduct(ResultSet rs) throws SQLException {
        Date regDate = rs.getDate("regdate");

        return new Product(
                rs.getString("prodcode"),
                rs.getString("prodname"),
                rs.getString("category"),
                rs.getString("unit"),
                rs.getBigDecimal("listprc"),
                rs.getString("prod_state"),
                regDate == null ? null : regDate.toLocalDate()
        );
    }

    private void setProductParameters(PreparedStatement pstmt, Product product,
                                      String categoryCode, String unitCode,
                                      String statusCode) throws SQLException {

        pstmt.setString(1, product.prodCode);
        pstmt.setString(2, product.prodName);
        pstmt.setString(3, categoryCode);
        pstmt.setString(4, unitCode);
        pstmt.setBigDecimal(5, product.listPrice);
        pstmt.setString(6, statusCode);
        pstmt.setDate(7, Date.valueOf(product.regDate));
    }

    private static String lookupCode(Connection conn, String table,
                                     String codeColumn, String labelColumn,
                                     String label) throws SQLException {

        if (label == null || label.isBlank()) {
            throw new SQLException("Lookup value is required.");
        }

        String sql = "SELECT " + codeColumn + " FROM " + table
                + " WHERE " + labelColumn + " = ?";

        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, label.trim());

            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getString(1);
                }
            }
        }

        throw new SQLException("Invalid " + labelColumn + ".");
    }

    public static class Product {

        public String prodCode;
        public String prodName;
        public String category;
        public String unit;
        public java.math.BigDecimal listPrice;
        public String prodState;
        public java.time.LocalDate regDate;

        public Product(String prodCode, String prodName,
                       String category, String unit,
                       BigDecimal listPrice,
                       String prodState,
                       java.time.LocalDate regDate) {

            this.prodCode = prodCode;
            this.prodName = prodName;
            this.category = category;
            this.unit = unit;
            this.listPrice = listPrice;
            this.prodState = prodState;
            this.regDate = regDate;
        }
    }
}
