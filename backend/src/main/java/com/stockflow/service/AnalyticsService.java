package com.stockflow.service;

import com.stockflow.dto.AnalyticsDtos.*;
import com.stockflow.entity.OrderStatus;
import com.stockflow.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private final SalesOrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final ProductRepository productRepository;
    private final WarehouseRepository warehouseRepository;
    private final InventoryRepository inventoryRepository;

    @Transactional(readOnly = true)
    public DashboardResponse dashboard() {
        BigDecimal revenue = nullToZero(paymentRepository.totalCompletedRevenue());
        long totalOrders = orderRepository.count();
        long pendingOrders = orderRepository.countByStatus(OrderStatus.PENDING);
        long totalProducts = productRepository.countByActiveTrue();
        long totalWarehouses = warehouseRepository.countByActiveTrue();
        List<LowStockItem> lowStock = lowStockItems();

        List<StatCard> stats = List.of(
                new StatCard("Total Revenue", revenue, "currency", null),
                new StatCard("Total Orders", BigDecimal.valueOf(totalOrders), "orders", null),
                new StatCard("Pending Orders", BigDecimal.valueOf(pendingOrders), "clock", null),
                new StatCard("Active Products", BigDecimal.valueOf(totalProducts), "box", null),
                new StatCard("Warehouses", BigDecimal.valueOf(totalWarehouses), "warehouse", null),
                new StatCard("Low Stock Alerts", BigDecimal.valueOf(lowStock.size()), "alert", null));

        return new DashboardResponse(revenue, totalOrders, pendingOrders, totalProducts,
                totalWarehouses, lowStock.size(), stats,
                monthlyRevenue(), topProducts(), warehouseStock(), lowStock, recentOrders());
    }

    private List<RevenuePoint> monthlyRevenue() {
        return paymentRepository.monthlyRevenue().stream()
                .map(r -> new RevenuePoint((String) r[0],
                        new BigDecimal(r[1].toString()), ((Number) r[2]).longValue()))
                .toList();
    }

    private List<TopProduct> topProducts() {
        return paymentRepository.topSellingProducts().stream()
                .map(r -> new TopProduct((String) r[0], (String) r[1],
                        ((Number) r[2]).longValue(), new BigDecimal(r[3].toString())))
                .toList();
    }

    private List<WarehouseStock> warehouseStock() {
        return inventoryRepository.warehouseStockDistribution().stream()
                .map(r -> new WarehouseStock((String) r[0], ((Number) r[1]).longValue(),
                        ((Number) r[2]).longValue()))
                .toList();
    }

    private List<LowStockItem> lowStockItems() {
        return inventoryRepository.lowStockDetails().stream()
                .map(r -> new LowStockItem((String) r[0], (String) r[1], (String) r[2],
                        ((Number) r[3]).intValue(), ((Number) r[4]).intValue(),
                        ((Number) r[5]).intValue(), ((Number) r[6]).intValue()))
                .toList();
    }

    private List<RecentOrder> recentOrders() {
        return orderRepository.search(null, null, null,
                        PageRequest.of(0, 8, org.springframework.data.domain.Sort.by("orderDate").descending()))
                .getContent().stream()
                .map(o -> new RecentOrder(o.getOrderNumber(), o.getCustomer().getName(),
                        o.getStatus().name(), o.getTotal(), o.getOrderDate()))
                .toList();
    }

    private BigDecimal nullToZero(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }
}
