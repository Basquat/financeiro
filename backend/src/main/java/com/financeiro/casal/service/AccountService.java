package com.financeiro.casal.service;

import com.financeiro.casal.dto.AccountRequestDTO;
import com.financeiro.casal.model.Account;
import com.financeiro.casal.repository.RecurringTransactionRepository;
import com.financeiro.casal.model.User;
import com.financeiro.casal.repository.AccountRepository;
import com.financeiro.casal.repository.TransactionRepository;
import com.financeiro.casal.repository.UserRepository;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@AllArgsConstructor
public class AccountService {

    private final AccountRepository accountRepository;
    private final UserRepository userRepository;
    private final TransactionRepository transactionRepository;
    private final PartnerService partnerService;
    private final RecurringTransactionRepository recurringRepository;

    @Transactional
    public Account createAccount(Account account, Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("Usuário não encontrado"));
        if (account.getOwners() == null) {
            account.setOwners(new ArrayList<>());
        }
        account.getOwners().add(user);
        account.setCreator(user);

        // A joint account is automatically shared with the current partner, if any.
        if (Boolean.TRUE.equals(account.getIsJoint())) {
            partnerService.partnerOf(userId).ifPresent(account.getOwners()::add);
        }
        return accountRepository.save(account);
    }

    public double balanceOf(Long accountId) {
        return Math.round(transactionRepository.sumByAccountId(accountId) * 100.0) / 100.0;
    }

    /** Balances of many accounts in one query (accounts without entries → 0). */
    public java.util.Map<Long, Double> balancesOf(List<Account> accounts) {
        java.util.Map<Long, Double> out = new java.util.HashMap<>();
        accounts.forEach(a -> out.put(a.getId(), 0.0));
        if (out.isEmpty()) return out;
        for (Object[] row : transactionRepository.sumByAccountIds(out.keySet())) {
            out.put((Long) row[0], Math.round(((Number) row[1]).doubleValue() * 100.0) / 100.0);
        }
        return out;
    }

    public List<Account> getUserAccounts(Long userId) {
        return accountRepository.findByOwnersId(userId);
    }

    @Transactional
    public Account updateAccount(Long id, AccountRequestDTO changes, User actor) {
        Account account = get(id, actor);
        account.setName(changes.getName());
        if (changes.getIsJoint() != null) {
            account.setIsJoint(changes.getIsJoint());
        }
        if (changes.getCreditCard() != null) {
            account.setCreditCard(changes.getCreditCard());
        }
        account.setClosingDay(changes.getClosingDay());
        account.setDueDay(changes.getDueDay());
        return accountRepository.save(account);
    }

    @Transactional
    public void deleteAccount(Long id, User actor) {
        Account account = get(id, actor);
        if (!transactionRepository.findByAccountIdOrderByTransactionDateDesc(id).isEmpty()) {
            throw new RuntimeException("Esta conta tem lançamentos. Exclua os lançamentos primeiro.");
        }
        recurringRepository.deleteByAccountId(id);
        accountRepository.delete(account);
    }

    private Account get(Long id, User actor) {
        Account account = accountRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Conta não encontrada"));
        if (!account.isOwnedBy(actor.getId())) {
            throw new RuntimeException("Você não é dono desta conta");
        }
        return account;
    }
}
