package ounlog.product.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import ounlog.product.entity.Product;

public interface ProductRepository extends JpaRepository<Product, Long> {

    Optional<Product> findByProductCode(String productCode);
}
