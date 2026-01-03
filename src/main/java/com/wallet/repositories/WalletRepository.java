package com.wallet.repositories;

import com.wallet.models.Wallet;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface WalletRepository extends JpaRepository<Wallet, Long> {
    Optional<Wallet> findByAccountNumber(String accountNumber);
    Optional<Wallet> findByUserId(Long userId);
    List<Wallet> findByUserIdOrderByCreatedAtDesc(Long userId);
}