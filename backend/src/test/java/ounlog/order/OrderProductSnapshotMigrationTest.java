package ounlog.order;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

@Testcontainers
class OrderProductSnapshotMigrationTest {

    @Container
    static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.4.10").withDatabaseName("migration_test");

    @DisplayName("기존 주문을 TEST로 분류하고 상품 수정과 삭제 후에도 주문 정보를 유지한다")
    @Test
    void migratesExistingOrdersAndAllowsProductDeletion() throws Exception {
        Flyway.configure()
                .dataSource(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword())
                .target("9")
                .load()
                .migrate();

        try (Connection connection =
                        DriverManager.getConnection(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
                Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                    INSERT INTO member
                        (member_id, email, password_hash, status, created_at, updated_at)
                    VALUES (1, 'snapshot@example.com', 'test-hash', 'ACTIVE', CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6))
                    """);
            statement.executeUpdate("""
                    INSERT INTO product (product_id, product_code, product_name, product_price)
                    VALUES (10, 'TEST_PASS', '이용권', 7000)
                    """);
            statement.executeUpdate("""
                    INSERT INTO orders (member_id, product_id, order_code, amount, status, created_at)
                    VALUES (1, 10, 'ORD_SNAPSHOT_TEST', 5000, 'PAYMENT_PENDING', CURRENT_TIMESTAMP(6))
                    """);

            Flyway.configure()
                    .dataSource(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword())
                    .load()
                    .migrate();

            statement.executeUpdate("""
                    UPDATE product SET product_name = '변경된 이용권', product_price = 9000 WHERE product_id = 10
                    """);
            assertThat(statement.executeUpdate("DELETE FROM product WHERE product_id = 10"))
                    .isEqualTo(1);

            try (ResultSet rows = statement.executeQuery("""
                    SELECT product_id, product_name, product_price, amount, payment_mode
                    FROM orders WHERE order_code = 'ORD_SNAPSHOT_TEST'
                    """)) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getLong("product_id")).isEqualTo(10L);
                assertThat(rows.getString("product_name")).isEqualTo("이용권");
                assertThat(rows.getInt("product_price")).isEqualTo(5000);
                assertThat(rows.getInt("amount")).isEqualTo(5000);
                assertThat(rows.getString("payment_mode")).isEqualTo("TEST");
            }
        }
    }
}
