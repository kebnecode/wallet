package com.wallet.controllers;

import com.wallet.models.User;
import com.wallet.models.Wallet;
import com.wallet.services.InterswitchPaymentService;
import com.wallet.services.UserService;
import com.wallet.services.WalletService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.security.Principal;

@Controller
@RequestMapping("/payment")
public class PaymentController {

    @Autowired
    private InterswitchPaymentService interswitchPaymentService;

    @Autowired
    private UserService userService;

    @Autowired
    private WalletService walletService;

    @GetMapping("/interswitch")
    public String showPaymentForm(Model model, Principal principal) {
        User user = userService.findByUsername(principal.getName()).orElse(null);
        if (user == null) {
            return "redirect:/login";
        }

        Wallet wallet = walletService.findByUserId(user.getId()).orElse(null);
        if (wallet == null) {
            wallet = walletService.createWalletForUser(user);
        }

        model.addAttribute("user", user);
        model.addAttribute("wallet", wallet);
        model.addAttribute("amount", new BigDecimal("0.00"));

        return "payment/interswitch";
    }

    @PostMapping("/interswitch/initiate")
    @ResponseBody
    public String initiatePayment(@RequestParam BigDecimal amount, Principal principal) {
        try {
            User user = userService.findByUsername(principal.getName()).orElse(null);
            if (user == null) {
                return "User not authenticated";
            }

            Wallet wallet = walletService.findByUserId(user.getId()).orElse(null);
            if (wallet == null) {
                return "Wallet not found";
            }

            // Generate a unique reference for this transaction
            String reference = "PAY" + System.currentTimeMillis();

            // Initiate payment with Interswitch
            String paymentUrl = interswitchPaymentService.initiatePayment(
                amount,
                "NGN", // Nigerian Naira
                user.getEmail(),
                "http://localhost:8080/payment/interswitch/callback",
                reference
            );

            // Return the payment URL
            return paymentUrl;
        } catch (Exception e) {
            return "Error initiating payment: " + e.getMessage();
        }
    }

    @GetMapping("/interswitch/callback")
    public String paymentCallback(@RequestParam String reference, @RequestParam String status, Principal principal, Model model) {
        // Process the payment result
        User user = userService.findByUsername(principal.getName()).orElse(null);
        if (user != null) {
            Wallet wallet = walletService.findByUserId(user.getId()).orElse(null);
            if (wallet != null) {
                String result = interswitchPaymentService.processPayment(reference, wallet.getId());
                model.addAttribute("result", result);
            }
        }

        return "payment/result";
    }

    @PostMapping("/topup")
    @ResponseBody
    public String topUpWallet(@RequestParam BigDecimal amount, Principal principal) {
        try {
            User user = userService.findByUsername(principal.getName()).orElse(null);
            if (user == null) {
                return "User not authenticated";
            }

            Wallet wallet = walletService.findByUserId(user.getId()).orElse(null);
            if (wallet == null) {
                return "Wallet not found";
            }

            // Generate a unique reference for this transaction
            String reference = "TOPUP" + System.currentTimeMillis();

            // Initiate payment with Interswitch
            String paymentUrl = interswitchPaymentService.initiatePayment(
                amount,
                "NGN", // Nigerian Naira
                user.getEmail(),
                "http://localhost:8080/payment/topup/callback?walletId=" + wallet.getId(),
                reference
            );

            // Return the payment URL
            return paymentUrl;
        } catch (Exception e) {
            return "Error initiating top-up: " + e.getMessage();
        }
    }

    @GetMapping("/topup/callback")
    public String topUpCallback(@RequestParam String reference, @RequestParam String status, @RequestParam Long walletId, Model model) {
        // Process the top-up payment result
        String result = interswitchPaymentService.processPayment(reference, walletId);
        model.addAttribute("result", result);
        return "payment/result";
    }
}