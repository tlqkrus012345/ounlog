package ounlog.order.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import ounlog.order.entity.Order;

public interface OrderRepository extends JpaRepository<Order, Long> {
    Optional<Order> findByMemberIdAndOrderCode(Long memberId, String orderCode);
}
