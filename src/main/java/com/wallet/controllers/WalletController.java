package com.wallet.controllers;

import com.wallet.models.Transaction;
import com.wallet.models.TransactionType;
import com.wallet.models.User;
import com.wallet.models.Wallet;
import com.wallet.services.TransactionService;
import com.wallet.services.UserService;
import com.wallet.services.WalletService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.security.Principal;
import java.util.List;

@Controller
@RequestMapping("/wallet")
public class WalletController {

    @Autowired
    private WalletService walletService;

    @Autowired
    private UserService userService;

    @Autowired
    private TransactionService transactionService;

    @GetMapping("/dashboard")
    public String dashboard(Model model, Principal principal) {
        // Get current user
        User user = userService.findByUsername(principal.getName()).orElse(null);
        if (user == null) {
            return "redirect:/login";
        }

        // Get user's wallet
        Wallet wallet = walletService.findByUserId(user.getId()).orElse(null);
        if (wallet == null) {
            // Create wallet if it doesn't exist
            wallet = walletService.createWalletForUser(user);
        }

        // Get recent transactions
        List<Transaction> transactions = transactionService.findByWalletUserIdOrderByCreatedAtDesc(user.getId());

        model.addAttribute("user", user);
        model.addAttribute("wallet", wallet);
        model.addAttribute("transactions", transactions.subList(0, Math.min(transactions.size(), 5))); // Show last 5 transactions

        return "wallet/dashboard";
    }

    @GetMapping("/balance")
    @ResponseBody
    public BigDecimal getBalance(Principal principal) {
        User user = userService.findByUsername(principal.getName()).orElse(null);
        if (user != null) {
            Wallet wallet = walletService.findByUserId(user.getId()).orElse(null);
            if (wallet != null) {
                return wallet.getBalance();
            }
        }
        return new BigDecimal("0.00");
    }

    @PostMapping("/deposit")
    @ResponseBody
    public String deposit(@RequestParam BigDecimal amount, @RequestParam String description, Principal principal) {
        User user = userService.findByUsername(principal.getName()).orElse(null);
        if (user != null) {
            Wallet wallet = walletService.findByUserId(user.getId()).orElse(null);
            if (wallet != null) {
                // Update wallet balance
                Wallet updatedWallet = walletService.creditWallet(wallet.getId(), amount);
                
                // Create transaction record
                Transaction transaction = new Transaction(TransactionType.DEPOSIT, amount, description, updatedWallet);
                transaction.setStatus("COMPLETED");
                transactionService.save(transaction);
                
                return "Deposit successful. New balance: " + updatedWallet.getBalance();
            }
        }
        return "Deposit failed";
    }

    @PostMapping("/withdraw")
    @ResponseBody
    public String withdraw(@RequestParam BigDecimal amount, @RequestParam String description, Principal principal) {
        User user = userService.findByUsername(principal.getName()).orElse(null);
        if (user != null) {
            Wallet wallet = walletService.findByUserId(user.getId()).orElse(null);
            if (wallet != null && wallet.getBalance().compareTo(amount) >= 0) {
                // Update wallet balance
                Wallet updatedWallet = walletService.debitWallet(wallet.getId(), amount);
                
                // Create transaction record
                Transaction transaction = new Transaction(TransactionType.WITHDRAWAL, amount, description, updatedWallet);
                transaction.setStatus("COMPLETED");
                transactionService.save(transaction);
                
                return "Withdrawal successful. New balance: " + updatedWallet.getBalance();
            }
        }
        return "Insufficient funds or withdrawal failed";
    }

    @GetMapping("/transactions")
    public String transactions(Model model, Principal principal) {
        User user = userService.findByUsername(principal.getName()).orElse(null);
        if (user == null) {
            return "redirect:/login";
        }

        Wallet wallet = walletService.findByUserId(user.getId()).orElse(null);
        if (wallet == null) {
            wallet = walletService.createWalletForUser(user);
        }

        List<Transaction> transactions = transactionService.findByWalletUserIdOrderByCreatedAtDesc(user.getId());

        model.addAttribute("user", user);
        model.addAttribute("wallet", wallet);
        model.addAttribute("transactions", transactions);

        return "wallet/transactions";
    }
}