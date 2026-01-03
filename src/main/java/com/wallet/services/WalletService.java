package com.wallet.services;

import com.wallet.models.User;
import com.wallet.models.Wallet;
import com.wallet.repositories.WalletRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Service
public class WalletService {
    
    @Autowired
    private WalletRepository walletRepository;
    
    public Optional<Wallet> findByAccountNumber(String accountNumber) {
        return walletRepository.findByAccountNumber(accountNumber);
    }
    
    public Optional<Wallet> findByUserId(Long userId) {
        return walletRepository.findByUserId(userId);
    }
    
    public List<Wallet> findByUserIdOrderByCreatedAtDesc(Long userId) {
        return walletRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }
    
    public Wallet createWalletForUser(User user) {
        Wallet wallet = new Wallet(user);
        wallet.setWalletName(user.getFirstName() + "'s Wallet");
        return walletRepository.save(wallet);
    }
    
    public Wallet save(Wallet wallet) {
        return walletRepository.save(wallet);
    }
    
    public Wallet findById(Long id) {
        return walletRepository.findById(id).orElse(null);
    }
    
    public Wallet updateBalance(Long walletId, BigDecimal newBalance) {
        Wallet wallet = findById(walletId);
        if (wallet != null) {
            wallet.setBalance(newBalance);
            return walletRepository.save(wallet);
        }
        return null;
    }
    
    public Wallet debitWallet(Long walletId, BigDecimal amount) {
        Wallet wallet = findById(walletId);
        if (wallet != null && wallet.getBalance().compareTo(amount) >= 0) {
            wallet.setBalance(wallet.getBalance().subtract(amount));
            return walletRepository.save(wallet);
        }
        return null;
    }
    
    public Wallet creditWallet(Long walletId, BigDecimal amount) {
        Wallet wallet = findById(walletId);
        if (wallet != null) {
            wallet.setBalance(wallet.getBalance().add(amount));
            return walletRepository.save(wallet);
        }
        return null;
    }
}