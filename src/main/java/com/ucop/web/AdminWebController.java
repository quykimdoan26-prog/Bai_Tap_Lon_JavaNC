package com.ucop.web;

import com.ucop.desktop.domain.*;
import com.ucop.desktop.repo.*;
import com.ucop.desktop.service.CatalogService;
import com.ucop.desktop.service.AccountService;
import com.ucop.desktop.service.OrderService;
import com.ucop.desktop.service.PromotionService;
import com.ucop.desktop.service.ReportService;
import javax.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@Controller
@RequestMapping("/admin")
public class AdminWebController {
    private final ItemRepository items;
    private final BrandRepository brands;
    private final CategoryRepository categories;
    private final AccountRepository accounts;
    private final OrderRepository orders;
    private final StockItemRepository stocks;
    private final WarehouseRepository warehouses;
    private final PromotionRepository promotions;
    private final RoleRepository roles;
    private final CatalogService catalog;
    private final AccountService accountService;
    private final PromotionService promotionService;
    private final OrderService orderService;
    private final ReportService reports;

    public AdminWebController(ItemRepository items, BrandRepository brands, CategoryRepository categories, AccountRepository accounts,
                              OrderRepository orders, StockItemRepository stocks, WarehouseRepository warehouses,
                              PromotionRepository promotions, RoleRepository roles, CatalogService catalog,
                              AccountService accountService, PromotionService promotionService,
                              OrderService orderService, ReportService reports) {
        this.items = items; this.brands = brands; this.categories = categories; this.accounts = accounts; this.orders = orders;
        this.stocks = stocks; this.warehouses = warehouses; this.promotions = promotions; this.roles = roles;
        this.catalog = catalog; this.accountService = accountService; this.promotionService = promotionService;
        this.orderService = orderService; this.reports = reports;
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model, HttpSession session) {
        if (!staff(session)) return "redirect:/login";
        model.addAttribute("revenue", reports.revenueToday());
        Map<Integer, BigDecimal> monthlyRevenue = new LinkedHashMap<>();
        Map<Integer, BigDecimal> reportedRevenue = reports.revenueByMonth(LocalDate.now().getYear());
        for (int month = 1; month <= 12; month++) {
            monthlyRevenue.put(month, reportedRevenue.getOrDefault(month, BigDecimal.ZERO));
        }
        BigDecimal maxRevenue = monthlyRevenue.values().stream()
                .max(BigDecimal::compareTo)
                .orElse(BigDecimal.ONE);
        Map<Integer, Integer> monthlyHeights = new LinkedHashMap<>();
        for (int month = 1; month <= 12; month++) {
            BigDecimal value = monthlyRevenue.getOrDefault(month, BigDecimal.ZERO);
            int height = maxRevenue.signum() > 0
                    ? value.multiply(BigDecimal.valueOf(190))
                        .divide(maxRevenue, 0, java.math.RoundingMode.HALF_UP).intValue()
                    : 0;
            monthlyHeights.put(month, Math.max(5, height));
        }
        model.addAttribute("monthlyRevenue", monthlyRevenue);
        model.addAttribute("maxRevenue", maxRevenue.signum() > 0 ? maxRevenue : BigDecimal.ONE);
        model.addAttribute("monthlyHeights", monthlyHeights);
        List<MonthRevenueStat> monthlyStats = new ArrayList<>();
        for (int month = 1; month <= 12; month++) {
            BigDecimal val = monthlyRevenue.getOrDefault(month, BigDecimal.ZERO);
            int height = (maxRevenue.signum() > 0 && val.signum() > 0)
                    ? val.multiply(BigDecimal.valueOf(180)).divide(maxRevenue, 0, java.math.RoundingMode.HALF_UP).intValue()
                    : 6;
            monthlyStats.add(new MonthRevenueStat(month, val, Math.max(6, height)));
        }
        model.addAttribute("monthlyStats", monthlyStats);
        model.addAttribute("customers", accounts.countByRole_RoleName("CUSTOMER"));
        model.addAttribute("products", items.count());
        model.addAttribute("placed", countOrdersByStatus("PLACED"));
        model.addAttribute("pending", countOrdersByStatus("PENDING_PAYMENT"));
        model.addAttribute("packed", countOrdersByStatus("PACKED"));
        model.addAttribute("shipped", countOrdersByStatus("SHIPPED"));
        model.addAttribute("delivered", countOrdersByStatus("DELIVERED"));
        model.addAttribute("canceled", countOrdersByStatus("CANCELED"));
        model.addAttribute("lowStock", stocks.findAll().stream()
                .filter(stock -> stock.getQuantityOnHand() - stock.getQuantityReserved() <= 5).toList());
        model.addAttribute("topSellers", reports.topSellingItems(10));
        return "admin/dashboard";
    }

    private long countOrdersByStatus(String expectedStatus) {
        return orders.findAll().stream()
                .filter(order -> order.getStatus() != null
                        && expectedStatus.equalsIgnoreCase(order.getStatus().trim()))
                .count();
    }

    @GetMapping("/items")
    public String items(Model model, HttpSession session) {
        if (!admin(session)) return "redirect:/login";
        model.addAttribute("items", items.findAll());
        return "admin/items";
    }

    @GetMapping("/items/new")
    public String newItem(Model model, HttpSession session) {
        if (!admin(session)) return "redirect:/login";
        model.addAttribute("form", new Item());
        model.addAttribute("categories", categories.findAll());
        model.addAttribute("brands", brands.findAllByOrderByBrandNameAsc());
        return "admin/item-form";
    }

    @GetMapping({"/items/{id}/edit", "/items/edit/{id}"})
    public String editItem(@PathVariable int id, Model model, HttpSession session) {
        if (!admin(session)) return "redirect:/login";
        Item item = items.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Sản phẩm không tồn tại."));
        model.addAttribute("form", item);
        model.addAttribute("categories", categories.findAll());
        model.addAttribute("brands", brands.findAllByOrderByBrandNameAsc());
        return "admin/item-form";
    }

    @PostMapping("/items/save")
    public String saveItem(@ModelAttribute Item item, @RequestParam int categoryId,
                           @RequestParam(required = false) Integer brandId,
                           @RequestParam(required = false) Integer itemId,
                           HttpSession session, Model model) {
        if (!admin(session)) return "redirect:/login";
        try {
            Category category = categories.findById(categoryId)
                    .orElseThrow(() -> new IllegalArgumentException("Danh mục không tồn tại."));
            Brand brand = brandId == null ? null : brands.findById(brandId)
                    .orElseThrow(() -> new IllegalArgumentException("Thương hiệu không tồn tại."));
            Item toSave = item;
            if (itemId != null) {
                toSave = items.findById(itemId)
                        .orElseThrow(() -> new IllegalArgumentException("Sản phẩm không tồn tại."));
                toSave.setSku(item.getSku());
                toSave.setName(item.getName());
                toSave.setBrand(brand);
                toSave.setBasePrice(item.getBasePrice());
                toSave.setWeight(item.getWeight());
                toSave.setStatus(item.getStatus());
                toSave.setImageUrl(item.getImageUrl());
            }
            if (itemId == null) {
                toSave.setBrand(brand);
            }
            toSave.setCategory(category);
            catalog.saveItem(toSave);
            WebSupport.notice(session, "success", "Đã lưu sản phẩm.");
            return "redirect:/admin/items";
        } catch (RuntimeException ex) {
            model.addAttribute("error", ex.getMessage());
            return items(model, session);
        }
    }
    // thêm hàng xử lý cho việt cập nhât status
    @PostMapping("/items/{id}/status")
    public String updateItemStatus(@PathVariable int id, @RequestParam String status, HttpSession session) {
        if (admin(session)) {
            try {
                Item item = items.findById(id)
                        .orElseThrow(() -> new IllegalArgumentException("Sản phẩm không tồn tại."));
                item.setStatus(status);
                catalog.saveItem(item);
                WebSupport.notice(session, "success", "Đã cập nhật trạng thái sản phẩm.");
            } catch (RuntimeException ex) {
                WebSupport.notice(session, "error", ex.getMessage());
            }
        }
        return "redirect:/admin/items";
    }
    @PostMapping("/items/{id}/inactive")
    public String inactive(@PathVariable int id, HttpSession session) {
        if (admin(session)) catalog.deleteItem(id);
        return "redirect:/admin/items";
    }

    @GetMapping("/categories")
    public String categories(Model model, HttpSession session) {
        if (!admin(session)) return "redirect:/login";
        model.addAttribute("categories", categories.findAll());
        model.addAttribute("form", new Category());
        return "admin/categories";
    }

    @PostMapping("/categories/save")
    public String saveCategory(@ModelAttribute Category category, @RequestParam(required = false) Integer parentId,
                               HttpSession session) {
        if (admin(session)) {
            if (parentId != null) category.setParent(categories.findById(parentId).orElse(null));
            catalog.saveCategory(category);
            WebSupport.notice(session, "success", "Đã lưu danh mục.");
        }
        return "redirect:/admin/categories";
    }

    @GetMapping("/orders")  
    public String orders(Model model, HttpSession session) {
        if (!staff(session)) return "redirect:/login";
        List<CustomerOrder> orderList = orders.findAllByOrderByCreatedAtDesc();
        model.addAttribute("orders", orderList);
        Map<Integer, Set<String>> allowedStatuses = new HashMap<>();
        for (CustomerOrder order : orderList) {
            allowedStatuses.put(order.getOrderId(), orderService.allowedNextStatuses(order.getStatus()));
        }
        model.addAttribute("allowedStatuses", allowedStatuses);
        return "admin/orders";
    }

    @PostMapping("/orders/{id}/status")
    public String status(@PathVariable int id, @RequestParam String nextStatus, HttpSession session, Model model) {
        if (staff(session)) {
            try {
                orderService.transition(WebSupport.user(session), id, nextStatus);
                WebSupport.notice(session, "success", "Đã cập nhật trạng thái đơn hàng #" + id + ".");
            } catch (RuntimeException ex) {
                WebSupport.notice(session, "error", ex.getMessage());
            }
        }
        return "redirect:/admin/orders";
    }

    @GetMapping("/inventory")
    public String inventory(Model model, HttpSession session) {
        if (!staff(session)) return "redirect:/login";
        model.addAttribute("stocks", stocks.findAll());
        model.addAttribute("warehouses", warehouses.findAll());
        model.addAttribute("items", items.findAll());
        model.addAttribute("warehouseForm", new Warehouse());
        return "admin/inventory";
    }

    @PostMapping("/warehouses/save")
    public String saveWarehouse(@ModelAttribute("warehouseForm") Warehouse warehouse,
                                HttpSession session, Model model) {
        if (!admin(session)) return "redirect:/login";
        try {
            if (warehouse.getCode() == null || warehouse.getCode().trim().isEmpty()
                    || warehouse.getName() == null || warehouse.getName().trim().isEmpty()) {
                throw new IllegalArgumentException("Vui lòng nhập đầy đủ mã và tên kho.");
            }
            String code = warehouse.getCode().trim();
            if (warehouses.findByCodeIgnoreCase(code).isPresent()) {
                throw new IllegalArgumentException("Mã kho đã tồn tại: " + code);
            }
            warehouse.setCode(code);
            warehouse.setName(warehouse.getName().trim());
            warehouses.save(warehouse);
            WebSupport.notice(session, "success", "Đã thêm kho mới.");
            return "redirect:/admin/inventory";
        } catch (RuntimeException ex) {
            model.addAttribute("error", ex.getMessage());
            return inventory(model, session);
        }
    }

    @GetMapping("/accounts")
    public String accounts(Model model, HttpSession session) {
        if (!admin(session)) return "redirect:/login";
        model.addAttribute("accounts", accounts.findAllByOrderByUsernameAsc());
        model.addAttribute("roles", roles.findAll());
        return "admin/accounts";
    }

    @PostMapping("/accounts/save")
    public String saveAccount(@RequestParam String username, @RequestParam String password,
                              @RequestParam String roleName, HttpSession session, Model model) {
        if (admin(session)) {
            try {
        accountService.save(WebSupport.user(session), username, password, roleName);
        WebSupport.notice(session, "success", "Đã lưu tài khoản.");
            }
            catch (RuntimeException ex) { WebSupport.notice(session, "error", ex.getMessage()); }
        }
        return "redirect:/admin/accounts";
    }

    @PostMapping("/accounts/{id}/toggle")
    public String toggleAccount(@PathVariable int id, HttpSession session) {
        if (admin(session)) {
            try {
                accountService.toggleStatus(WebSupport.user(session), id);
                WebSupport.notice(session, "success", "Đã cập nhật trạng thái tài khoản.");
            } catch (RuntimeException ex) {
                WebSupport.notice(session, "error", ex.getMessage());
            }
        }
        return "redirect:/admin/accounts";
    }

    @GetMapping("/promotions")
    public String promotions(Model model, HttpSession session) {
        if (!admin(session)) return "redirect:/login";
        model.addAttribute("promotions", promotions.findAll());
        return "admin/promotions";
    }

    @GetMapping("/promotions/new")
    public String newPromotion(Model model, HttpSession session) {
        if (!admin(session)) return "redirect:/login";
        model.addAttribute("form", new Promotion());
        return "admin/promotion-form";
    }

    @GetMapping("/promotions/{id}/edit")
    public String editPromotion(@PathVariable int id, Model model, HttpSession session) {
        if (!admin(session)) return "redirect:/login";
        Promotion promotion = promotions.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Mã khuyến mãi không tồn tại."));
        model.addAttribute("form", promotion);
        return "admin/promotion-form";
    }

    @PostMapping("/promotions/save")
    public String savePromotion(@ModelAttribute Promotion promotion,
                                @RequestParam(required = false) Integer promotionId,
                                HttpSession session, Model model) {
        if (admin(session)) {
            try {
                Promotion toSave = promotion;
                if (promotionId != null) {
                    toSave = promotions.findById(promotionId)
                            .orElseThrow(() -> new IllegalArgumentException("Mã khuyến mãi không tồn tại."));
                    toSave.setCode(promotion.getCode());
                    toSave.setDiscountType(promotion.getDiscountType());
                    toSave.setValue(promotion.getValue());
                    toSave.setExpiryDate(promotion.getExpiryDate());
                }
                promotionService.save(WebSupport.user(session), toSave);
                WebSupport.notice(session, "success", "Đã lưu mã khuyến mãi.");
                return "redirect:/admin/promotions";
            } catch (RuntimeException ex) {
                model.addAttribute("error", ex.getMessage());
                model.addAttribute("form", promotion);
                return "admin/promotion-form";
            }
        }
        return "redirect:/admin/promotions";
    }

    @PostMapping("/promotions/{id}/delete")
    public String deletePromotion(@PathVariable int id, HttpSession session) {
        if (admin(session)) {
            try {
                if (!promotions.existsById(id)) {
                    throw new IllegalArgumentException("Mã khuyến mãi không tồn tại.");
                }
                promotions.deleteById(id);
                WebSupport.notice(session, "success", "Đã xóa mã khuyến mãi.");
            } catch (RuntimeException ex) {
                WebSupport.notice(session, "error",
                        "Không thể xóa mã khuyến mãi này vì có thể đã được sử dụng trong đơn hàng.");
            }
        }
        return "redirect:/admin/promotions";
    }

    @PostMapping("/inventory/save")
    public String saveStock(@RequestParam(required = false) Integer stockItemId, @RequestParam int warehouseId,
                            @RequestParam int itemId, @RequestParam int onHand, @RequestParam int reserved,
                            HttpSession session, Model model) {
        if (staff(session)) {
            try {
                if (onHand < 0 || reserved < 0 || reserved > onHand) {
                    throw new IllegalArgumentException("Reserved phải từ 0 và không được lớn hơn On hand.");
                }
                StockItem stock;
                if (stockItemId != null) {
                    stock = stocks.findById(stockItemId).orElseThrow(
                            () -> new IllegalArgumentException("Bản ghi tồn kho không tồn tại."));
                } else {
                    stock = stocks.findByItemAndWarehouse(itemId, warehouseId).orElseGet(StockItem::new);
                }
                stock.setWarehouse(warehouses.findById(warehouseId).orElseThrow(
                        () -> new IllegalArgumentException("Kho không tồn tại.")));
                stock.setItem(items.findById(itemId).orElseThrow(
                        () -> new IllegalArgumentException("Sản phẩm không tồn tại.")));
                stock.setQuantityOnHand(onHand);
                stock.setQuantityReserved(reserved);
                stocks.save(stock);
                WebSupport.notice(session, "success", "Đã cập nhật tồn kho.");
            } catch (RuntimeException ex) {
                model.addAttribute("error", ex.getMessage());
                return inventory(model, session);
            }
        }
        return "redirect:/admin/inventory";
    }

    private boolean staff(HttpSession session) {
        return WebSupport.hasRole(WebSupport.user(session), "ADMIN", "STAFF");
    }

    private boolean admin(HttpSession session) {
        return WebSupport.hasRole(WebSupport.user(session), "ADMIN");
    }

    public static class MonthRevenueStat {
        private final int month;
        private final BigDecimal revenue;
        private final int height;
        public MonthRevenueStat(int month, BigDecimal revenue, int height) {
            this.month = month;
            this.revenue = revenue;
            this.height = height;
        }
        public int getMonth() { return month; }
        public BigDecimal getRevenue() { return revenue; }
        public int getHeight() { return height; }
    }
}