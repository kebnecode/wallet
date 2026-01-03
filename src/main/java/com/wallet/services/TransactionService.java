package com.wallet.services;

import com.wallet.models.Transaction;
import com.wallet.models.Wallet;
import com.wallet.repositories.TransactionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class TransactionService {
    
    @Autowired
    private TransactionRepository transactionRepository;
    
    public List<Transaction> findByWalletIdOrderByCreatedAtDesc(Long walletId) {
        return transactionRepository.findByWalletIdOrderByCreatedAtDesc(walletId);
    }
    
    public List<Transaction> findByWalletUserIdOrderByCreatedAtDesc(Long userId) {
        return transactionRepository.findByWalletUserIdOrderByCreatedAtDesc(userId);
    }
    
    public Transaction save(Transaction transaction) {
        return transactionRepository.save(transaction);
    }
    
    public Transaction findById(Long id) {
        return transactionRepository.findById(id).orElse(null);
    }
    
    public List<Transaction> findAll() {
        return transactionRepository.findAll();
    }
}