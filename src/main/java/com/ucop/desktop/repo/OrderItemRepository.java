package com.ucop.desktop.repo;

import com.ucop.desktop.domain.OrderItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface OrderItemRepository extends JpaRepository<OrderItem, Integer> {

    /**
     * Lấy top N sản phẩm bán chạy nhất (tính theo tổng số lượng) từ
     * các đơn hàng đã DELIVERED hoặc CLOSED.
     */
    @Query("""
            SELECT oi FROM OrderItem oi
            JOIN FETCH oi.item i
            WHERE oi.order.status IN :statuses
            ORDER BY oi.quantity DESC
            """)
    List<OrderItem> findByOrderStatusIn(@Param("statuses") List<String> statuses);
}
