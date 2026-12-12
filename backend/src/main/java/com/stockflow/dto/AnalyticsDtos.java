package com.stockflow.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class AnalyticsDtos {
    private AnalyticsDtos() {}

    public record StatCard(String label, BigDecimal value, String icon, String trend) {}

    public record RevenuePoint(String month, BigDecimal revenue, long orders) {}

    public record TopProduct(String sku, String name, long unitsSold, BigDecimal revenue) {}

    public record WarehouseStock(String warehouseCode, long units, long products) {}

    public record LowStockItem(String sku, String name, String warehouseCode,
                               int physicalQty, int reservedQty, int availableQty, int reorderLevel) {}

    public record RecentOrder(String orderNumber, String customerName, String status,
                              BigDecimal total, Instant orderDate) {}

    public record DashboardResponse(
            BigDecimal totalRevenue,
            long totalOrders,
            long pendingOrders,
            long totalProducts,
            long totalWarehouses,
            long lowStockCount,
            List<StatCard> stats,
            List<RevenuePoint> monthlyRevenue,
            List<TopProduct> topProducts,
            List<WarehouseStock> warehouseStock,
            List<LowStockItem> lowStockItems,
            List<RecentOrder> recentOrders) {}
}
