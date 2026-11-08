package com.ucop.web;

import com.ucop.desktop.domain.*;
import com.ucop.desktop.repo.*;
import com.ucop.desktop.service.OrderService;
import javax.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@Controller
public class StoreWebController {
    private final ItemRepository items;
    private final CategoryRepository categories;
    private final OrderRepository orders;
    private final OrderService orderService;

    public StoreWebController(ItemRepository items, CategoryRepository categories,
                              OrderRepository orders, OrderService orderService) {
        this.items = items; this.categories = categories; this.orders = orders; this.orderService = orderService;
    }

    @GetMapping("/shop")
    public String shop(@RequestParam(required = false) Integer categoryId,
                       @RequestParam(required = false) String q, Model model, HttpSession session) {
        Account user = WebSupport.user(session);
        if (user == null) return "redirect:/login";
        List<Item> result = items.findByStatusOrderByNameAsc("ACTIVE");
        if (categoryId != null) result = result.stream()
                .filter(item -> item.getCategory().getCategoryId().equals(categoryId)).toList();
        if (q != null && !q.isBlank()) {
            String keyword = q.trim().toLowerCase();
            result = result.stream().filter(item -> item.getName().toLowerCase().contains(keyword)
                    || item.getSku().toLowerCase().contains(keyword)).toList();
        }
        model.addAttribute("items", result);
        model.addAttribute("categories", categories.findAll());
        model.addAttribute("user", user);
        return "shop";
    }

    @GetMapping("/products/{id}")
    public String productDetail(@PathVariable int id, Model model, HttpSession session) {
        Account user = WebSupport.user(session);
        if (user == null) return "redirect:/login";
        Item item = items.findById(id)
                .filter(product -> "ACTIVE".equalsIgnoreCase(product.getStatus()))
                .orElseThrow();
        model.addAttribute("item", item);
        model.addAttribute("user", user);
        model.addAttribute("relatedItems", items.findByStatusOrderByNameAsc("ACTIVE").stream()
                .filter(product -> !product.getItemId().equals(item.getItemId()))
                .filter(product -> product.getCategory().getCategoryId().equals(item.getCategory().getCategoryId()))
                .limit(4)
                .toList());
        return "product-detail";
    }

    @PostMapping("/cart/add")
    public String addToCart(@RequestParam int itemId, @RequestParam(defaultValue = "1") int quantity,
                            HttpSession session) {
        if (WebSupport.user(session) == null) return "redirect:/login";
        if (quantity < 1) quantity = 1;
        Map<Integer, Integer> cart = cart(session);
        cart.put(itemId, cart.getOrDefault(itemId, 0) + quantity);
        WebSupport.notice(session, "success", "Đã thêm sản phẩm vào giỏ hàng.");
        return "redirect:/shop";
    }

    @GetMapping("/cart")
    public String cart(Model model, HttpSession session) {
        Account user = WebSupport.user(session);
        if (user == null) return "redirect:/login";
        Map<Integer, Integer> cart = cart(session);
        List<CartRow> rows = cart.entrySet().stream().map(entry -> items.findById(entry.getKey())
                .map(item -> new CartRow(item, entry.getValue())).orElse(null))
                .filter(Objects::nonNull).toList();
        model.addAttribute("rows", rows);
        model.addAttribute("total", rows.stream().map(CartRow::total).reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add));
        return "cart";
    }

    @PostMapping("/cart/remove")
    public String remove(@RequestParam int itemId, HttpSession session) {
        cart(session).remove(itemId);
        WebSupport.notice(session, "success", "Đã xóa sản phẩm khỏi giỏ hàng.");
        return "redirect:/cart";
    }

    @PostMapping("/cart/update")
    public String update(@RequestParam int itemId, @RequestParam int quantity, HttpSession session) {
        if (quantity <= 0) cart(session).remove(itemId);
        else cart(session).put(itemId, quantity);
        WebSupport.notice(session, "success", quantity <= 0
                ? "Đã xóa sản phẩm khỏi giỏ hàng."
                : "Đã cập nhật số lượng sản phẩm.");
        return "redirect:/cart";
    }

    @GetMapping("/checkout")
    public String checkoutPage(Model model, HttpSession session) {
        Account user = WebSupport.user(session);
        if (user == null) return "redirect:/login";
        Map<Integer, Integer> cart = cart(session);
        List<CartRow> rows = cart.entrySet().stream().map(entry -> items.findById(entry.getKey())
                        .map(item -> new CartRow(item, entry.getValue())).orElse(null))
                .filter(Objects::nonNull).toList();
        if (rows.isEmpty()) return "redirect:/cart";
        model.addAttribute("rows", rows);
        model.addAttribute("total", rows.stream().map(CartRow::total)
                .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add));
        model.addAttribute("user", user);
        return "checkout";
    }

    @PostMapping("/checkout")
    public String checkout(@RequestParam String paymentMethod, @RequestParam(required = false) String promotionCode,
                           HttpSession session, Model model) {
        Account user = WebSupport.user(session);
        if (user == null) return "redirect:/login";
        try {
            List<OrderService.CartLine> lines = cart(session).entrySet().stream()
                    .map(e -> new OrderService.CartLine(e.getKey(), e.getValue())).toList();
            int warehouse = orderService.warehouseFor(lines);
            CustomerOrder order = orderService.placeOrder(user, lines, warehouse, promotionCode, paymentMethod);
            session.removeAttribute("cart");
            WebSupport.notice(session, "success", "Đặt hàng thành công.");
            return "redirect:/orders/" + order.getOrderId();
        } catch (IllegalArgumentException | SecurityException ex) {
            model.addAttribute("error", ex.getMessage());
            return cart(model, session);
        }
    }

    @GetMapping("/orders")
    public String orders(Model model, HttpSession session) {
        Account user = WebSupport.user(session);
        if (user == null) return "redirect:/login";
        model.addAttribute("orders", orderService.ordersFor(user));
        return "orders";
    }

    @GetMapping("/orders/{id}")
    public String order(@PathVariable int id, Model model, HttpSession session) {
        Account user = WebSupport.user(session);
        if (user == null) return "redirect:/login";
        CustomerOrder order = orders.findById(id).orElseThrow();
        if (WebSupport.hasRole(user, "CUSTOMER") && !order.getAccount().getAccountId().equals(user.getAccountId())) {
            return "redirect:/orders";
        }
        model.addAttribute("order", order);
        return "order-detail";
    }

    @SuppressWarnings("unchecked")
    private Map<Integer, Integer> cart(HttpSession session) {
        Map<Integer, Integer> cart = (Map<Integer, Integer>) session.getAttribute("cart");
        if (cart == null) { cart = new LinkedHashMap<>(); session.setAttribute("cart", cart); }
        return cart;
    }

    public record CartRow(Item item, int quantity) {
        public java.math.BigDecimal total() {
            return item.getBasePrice().multiply(java.math.BigDecimal.valueOf(quantity));
        }
    }
}
