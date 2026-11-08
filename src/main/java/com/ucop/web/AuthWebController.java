package com.ucop.web;

import com.ucop.desktop.domain.Account;
import com.ucop.desktop.service.AuthService;
import com.ucop.desktop.service.RegistrationService;
import javax.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
public class AuthWebController {
    private final AuthService auth;
    private final RegistrationService registration;
    public AuthWebController(AuthService auth, RegistrationService registration) {
        this.auth = auth;
        this.registration = registration;
    }

    @GetMapping({"/", "/login"})
    public String login(HttpSession session) {
        return WebSupport.user(session) == null ? "login" : "redirect:/shop";
    }

    @PostMapping("/login")
    public String login(@RequestParam String username, @RequestParam String password,
                        HttpSession session, Model model) {
        try {
            Account account = auth.authenticate(username, password);
            session.setAttribute(WebSupport.USER, account);
            return WebSupport.hasRole(account, "ADMIN", "STAFF")
                    ? "redirect:/admin/dashboard" : "redirect:/shop";
        } catch (IllegalArgumentException ex) {
            model.addAttribute("error", ex.getMessage());
            return "login";
        }

    }

    @GetMapping("/register")
    public String registerPage(HttpSession session) {
        return WebSupport.user(session) == null ? "register" : "redirect:/shop";
    }

    @PostMapping("/register")
    public String register(@RequestParam String username, @RequestParam String password,
                           @RequestParam String confirmPassword, @RequestParam String fullName,
                           @RequestParam(required = false) String email,
                           @RequestParam(required = false) String phone, Model model) {
        if (!password.equals(confirmPassword)) {
            model.addAttribute("error", "Mật khẩu xác nhận không khớp.");
            return "register";
        }
        try {
            registration.registerCustomer(username, password, fullName, email, phone);
            model.addAttribute("success", "Đăng ký thành công. Bạn có thể đăng nhập ngay.");
            return "login";
        } catch (RuntimeException ex) {
            model.addAttribute("error", ex.getMessage());
            return "register";
        }
    }

    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/login?logout";
    }

    @GetMapping("/profile")
    public String profile(HttpSession session, Model model) {
        Account account = WebSupport.user(session);
        if (account == null) return "redirect:/login";
        model.addAttribute("user", account);
        return "profile";
    }

    @PostMapping("/profile")
    public String updateProfile(@RequestParam String fullName,
                                @RequestParam(required = false) String email,
                                @RequestParam(required = false) String phone,
                                @RequestParam(required = false) String avatarUrl,
                                HttpSession session, Model model) {
        Account account = WebSupport.user(session);
        if (account == null) return "redirect:/login";
        try {
            Account updated = auth.updateProfile(account, fullName, email, phone, avatarUrl);
            session.setAttribute(WebSupport.USER, updated);
            WebSupport.notice(session, "success", "Đã cập nhật thông tin cá nhân.");
            model.addAttribute("success", "Đã cập nhật thông tin cá nhân.");
            model.addAttribute("user", updated);
        } catch (RuntimeException ex) {
            model.addAttribute("error", ex.getMessage());
            model.addAttribute("user", account);
        }
        return "profile";
    }

    @PostMapping("/profile/password")
    public String updatePassword(@RequestParam String oldPassword,
                                 @RequestParam String newPassword,
                                 @RequestParam String confirmPassword,
                                 HttpSession session, Model model) {
        Account account = WebSupport.user(session);
        if (account == null) return "redirect:/login";
        model.addAttribute("user", account);
        try {
            if (!newPassword.equals(confirmPassword)) {
                throw new IllegalArgumentException("Mật khẩu xác nhận không khớp.");
            }
            auth.changePassword(account, oldPassword, newPassword);
            WebSupport.notice(session, "success", "Đã đổi mật khẩu thành công.");
            model.addAttribute("success", "Đã đổi mật khẩu thành công.");
        } catch (RuntimeException ex) {
            model.addAttribute("error", ex.getMessage());
        }
        return "profile";
    }
}
