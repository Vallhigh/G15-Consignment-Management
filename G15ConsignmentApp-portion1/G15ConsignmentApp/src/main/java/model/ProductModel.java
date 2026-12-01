
package model;

import util.DBConnector;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class ProductModel {

    // Retrieve all products
    public List<Product> getAllProducts() throws SQLException {

        List<Product> products = new ArrayList<>();

        String sql = """
            SELECT * FROM products
            ORDER BY category, prodname, prodcode
            """;

        try (Connection conn = DBConnector.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {

            while (rs.next()) {
                products.add(mapProduct(rs));
            }
        }

        return products;
    }

    // Search products by code, name, category, unit, or status
    public List<Product> searchProducts(String keyword)
            throws SQLException {

        List<Product> products = new ArrayList<>();

        String sql = """
            SELECT * FROM products
            WHERE prodcode LIKE ?
               OR prodname LIKE ?
               OR category LIKE ?
               OR unit LIKE ?
               OR prodst LIKE ?
            ORDER BY category, prodname, prodcode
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

    // Retrieve one product using its code
    public Product getProduct(String prodCode) throws SQLException {

        String sql = "SELECT * FROM products WHERE prodcode = ?";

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

    // Add a new product
    public void addProduct(Product product) throws SQLException {

        validateProduct(product);

        String sql = """
            INSERT INTO products
            (prodcode, prodname, category, unit,
             listprc, prodst, regdate)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """;

        try (Connection conn = DBConnector.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            setProductParameters(pstmt, product);
            pstmt.executeUpdate();
        }
    }

    // Update an existing product
    public void updateProduct(Product product) throws SQLException {

        validateProduct(product);

        String sql = """
            UPDATE products SET
                prodname = ?,
                category = ?,
                unit = ?,
                listprc = ?,
                prodst = ?,
                regdate = ?
            WHERE prodcode = ?
            """;

        try (Connection conn = DBConnector.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, product.prodName);
            pstmt.setString(2, product.category);
            pstmt.setString(3, product.unit);
            pstmt.setBigDecimal(4, product.listPrice);
            pstmt.setString(5, product.prodState);
            pstmt.setDate(6, Date.valueOf(product.regDate));
            pstmt.setString(7, product.prodCode);

            int rows = pstmt.executeUpdate();

            if (rows == 0) {
                throw new SQLException("Product not found.");
            }
        }
    }

    // Delete a product only if it has no placement history
    public void deleteProduct(String prodCode) throws SQLException {

        String checkSql =
                "SELECT COUNT(*) FROM placements WHERE prodcode = ?";

        try (Connection conn = DBConnector.getConnection();
             PreparedStatement check = conn.prepareStatement(checkSql)) {

            check.setString(1, prodCode);

            try (ResultSet rs = check.executeQuery()) {
                if (rs.next() && rs.getInt(1) > 0) {
                    throw new SQLException(
                        "Cannot delete this product because it has placement history. Discontinue it instead."
                    );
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

    // Discontinue a product instead of deleting it
    public void discontinueProduct(String prodCode) throws SQLException {

        String sql = """
            UPDATE products
            SET prodst = 'Discontinued'
            WHERE prodcode = ?
            """;

        try (Connection conn = DBConnector.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, prodCode);

            if (pstmt.executeUpdate() == 0) {
                throw new SQLException("Product not found.");
            }
        }
    }

    // Check if changing the unit is allowed
    public boolean hasPlacements(String prodCode) throws SQLException {

        String sql =
                "SELECT COUNT(*) FROM placements WHERE prodcode = ?";

        try (Connection conn = DBConnector.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, prodCode);

            try (ResultSet rs = pstmt.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    // Retrieve placement references for a selected product
    public List<Placement> getPlacementsByProduct(String prodCode)
            throws SQLException {

        List<Placement> placements = new ArrayList<>();

        String sql = """
            SELECT place_no, delivref, store_no, placedt, qty, refprice
            FROM placements
            WHERE prodcode = ?
            ORDER BY placedt DESC, place_no
            """;

        try (Connection conn = DBConnector.getConnection();
            PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, prodCode);

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    placements.add(new Placement(
                            rs.getString("place_no"),
                            rs.getString("delivref"),
                            rs.getString("store_no"),
                            rs.getDate("placedt").toLocalDate(),
                            rs.getInt("qty"),
                            rs.getBigDecimal("refprice")
                    ));
                }
            }
        }

    return placements;
}

    // Validate product information
    private void validateProduct(Product product) {

        if (product.prodCode == null || product.prodCode.isBlank()
                || product.prodName == null || product.prodName.isBlank()
                || product.category == null
                || product.unit == null
                || product.listPrice == null
                || product.regDate == null
                || product.prodState == null) {

            throw new IllegalArgumentException(
                    "Please complete all required product fields.");
        }

        if (product.listPrice.compareTo(java.math.BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Product price must be greater than zero.");
        }
    }

    // Convert database records into Product objects
    private Product mapProduct(ResultSet rs) throws SQLException {

        return new Product(
                rs.getString("prodcode"),
                rs.getString("prodname"),
                rs.getString("category"),
                rs.getString("unit"),
                rs.getBigDecimal("listprc"),
                rs.getString("prodst"),
                rs.getDate("regdate").toLocalDate()
        );
    }

    // Product data object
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
                       java.math.BigDecimal listPrice,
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

    public static class Placement {

        public String placeNo;
        public String deliveryRef;
        public String storeNo;
        public java.time.LocalDate placementDate;
        public int quantity;
        public java.math.BigDecimal referencePrice;

        public Placement(String placeNo, String deliveryRef,
                        String storeNo,
                        java.time.LocalDate placementDate,
                        int quantity,
                        java.math.BigDecimal referencePrice) {

            this.placeNo = placeNo;
            this.deliveryRef = deliveryRef;
            this.storeNo = storeNo;
            this.placementDate = placementDate;
            this.quantity = quantity;
            this.referencePrice = referencePrice;
        }
    }

    // Set parameters when inserting a product
    private void setProductParameters(
            PreparedStatement pstmt, Product product)
            throws SQLException {

        pstmt.setString(1, product.prodCode);
        pstmt.setString(2, product.prodName);
        pstmt.setString(3, product.category);
        pstmt.setString(4, product.unit);
        pstmt.setBigDecimal(5, product.listPrice);
        pstmt.setString(6, product.prodState);
        pstmt.setDate(7, Date.valueOf(product.regDate));
    }
}
