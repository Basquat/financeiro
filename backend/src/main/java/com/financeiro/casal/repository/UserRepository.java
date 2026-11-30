package com.financeiro.casal.repository;

import com.financeiro.casal.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    /** Runs on every authenticated request: user + both collections in one query instead of three. */
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"roles", "categoryBudgets"})
    Optional<User> findByEmail(String email);

    Optional<User> findByTelegramChatId(Long chatId);
}