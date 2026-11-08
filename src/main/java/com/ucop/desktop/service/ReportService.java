package com.ucop.desktop.service;

import com.ucop.desktop.domain.Item;
import com.ucop.desktop.repo.OrderItemRepository;
import com.ucop.desktop.repo.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ReportService {
    private static final List<String> SUCCESSFUL_STATUSES = List.of("DELIVERED", "CLOSED");
    private final OrderRepository orders;
    private final OrderItemRepository orderItems;

    public ReportService(OrderRepository orders, OrderItemRepository orderItems) {
        this.orders = orders;
        this.orderItems = orderItems;
    }

    // DTO: một dòng trong bảng Best Seller
    public static class BestSellerRow {
        private final Item item;
        private final int totalQty;
        private final BigDecimal totalRevenue;
        private final int rank;

        public BestSellerRow(Item item, int totalQty, BigDecimal totalRevenue, int rank) {
            this.item = item;
            this.totalQty = totalQty;
            this.totalRevenue = totalRevenue;
            this.rank = rank;
        }

        public Item getItem()               { return item; }
        public int getTotalQty()            { return totalQty; }
        public BigDecimal getTotalRevenue() { return totalRevenue; }
        public int getRank()                { return rank; }
    }

    @Transactional(readOnly = true)
    public Map<Integer, BigDecimal> revenueByMonth(int year) {
        return orders.findByCreatedAtBetweenAndStatusIn(
                        LocalDateTime.of(year, 1, 1, 0, 0),
                        LocalDateTime.of(year + 1, 1, 1, 0, 0),
                        SUCCESSFUL_STATUSES)
                .stream()
                .collect(Collectors.groupingBy(
                        order -> order.getCreatedAt().getMonthValue(),
                        Collectors.mapping(order -> order.getGrandTotal(),
                                Collectors.reducing(BigDecimal.ZERO, BigDecimal::add))));
    }

    @Transactional(readOnly = true)
    public BigDecimal revenueToday() {
        LocalDate today = LocalDate.now();
        return orders.findByCreatedAtBetweenAndStatusIn(
                        today.atStartOfDay(), today.plusDays(1).atStartOfDay(), SUCCESSFUL_STATUSES)
                .stream()
                .map(order -> order.getGrandTotal())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * Trả về top N sản phẩm bán chạy nhất (từ đơn DELIVERED/CLOSED),
     * gộp theo ItemID, sắp xếp theo tổng số lượng giảm dần.
     */
    @Transactional(readOnly = true)
    public List<BestSellerRow> topSellingItems(int limit) {
        Map<Integer, int[]>     qtyMap  = new LinkedHashMap<>();
        Map<Integer, BigDecimal> revMap = new LinkedHashMap<>();
        Map<Integer, Item>      itemMap = new LinkedHashMap<>();

        orderItems.findByOrderStatusIn(SUCCESSFUL_STATUSES).forEach(oi -> {
            int id = oi.getItem().getItemId();
            itemMap.putIfAbsent(id, oi.getItem());
            qtyMap.merge(id,
                    new int[]{oi.getQuantity()},
                    (a, b) -> new int[]{a[0] + b[0]});
            revMap.merge(id,
                    oi.getUnitPrice().multiply(BigDecimal.valueOf(oi.getQuantity())),
                    BigDecimal::add);
        });

        List<BestSellerRow> result = new ArrayList<>();
        int[] rank = {1};
        qtyMap.entrySet().stream()
                .sorted((a, b) -> b.getValue()[0] - a.getValue()[0])
                .limit(limit)
                .forEach(e -> {
                    int id = e.getKey();
                    result.add(new BestSellerRow(
                            itemMap.get(id),
                            e.getValue()[0],
                            revMap.getOrDefault(id, BigDecimal.ZERO),
                            rank[0]++));
                });
        return result;
    }
}
