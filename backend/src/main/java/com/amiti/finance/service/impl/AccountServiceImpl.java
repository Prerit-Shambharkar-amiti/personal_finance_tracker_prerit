package com.amiti.finance.service.impl;

import com.amiti.finance.common.exception.BadRequestException;
import com.amiti.finance.common.exception.NotFoundException;
import com.amiti.finance.controller.AccountController.AccountMemberResponse;
import com.amiti.finance.controller.AccountController.AccountRequest;
import com.amiti.finance.controller.AccountController.AccountResponse;
import com.amiti.finance.controller.AccountController.InviteMemberRequest;
import com.amiti.finance.controller.AccountController.TransferRequest;
import com.amiti.finance.controller.AccountController.UpdateMemberRoleRequest;
import com.amiti.finance.dao.AccountMemberRepository;
import com.amiti.finance.dao.AccountRepository;
import com.amiti.finance.dao.UserRepository;
import com.amiti.finance.entity.Account;
import com.amiti.finance.entity.AccountMember;
import com.amiti.finance.entity.AppUser;
import com.amiti.finance.entity.enums.AccountMemberRole;
import com.amiti.finance.security.CurrentUserService;
import com.amiti.finance.service.AccountService;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional
public class AccountServiceImpl implements AccountService {
    private final AccountRepository accountRepository;
    private final AccountMemberRepository accountMemberRepository;
    private final UserRepository userRepository;
    private final CurrentUserService currentUserService;

    public AccountServiceImpl(
            AccountRepository accountRepository,
            AccountMemberRepository accountMemberRepository,
            UserRepository userRepository,
            CurrentUserService currentUserService
    ) {
        this.accountRepository = accountRepository;
        this.accountMemberRepository = accountMemberRepository;
        this.userRepository = userRepository;
        this.currentUserService = currentUserService;
    }

    public List<AccountResponse> list() {
        UUID userId = currentUserService.requireUserId();
        Set<UUID> ids = accessibleAccountIds(userId);
        if (ids.isEmpty()) {
            return List.of();
        }
        return accountRepository.findAllByIdInOrderByName(ids)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public AccountResponse create(AccountRequest request) {
        Account account = new Account();
        account.setUserId(currentUserService.requireUserId());
        account.setName(request.name().trim());
        account.setType(request.type());
        account.setOpeningBalance(request.openingBalance());
        account.setCurrentBalance(request.openingBalance());
        account.setInstitutionName(blankToNull(request.institutionName()));
        account.setLastUpdatedAt(Instant.now());
        accountRepository.save(account);
        return toResponse(account);
    }

    public AccountResponse update(UUID id, AccountRequest request) {
        Account account = ownedAccount(id);
        BigDecimal delta = request.openingBalance().subtract(account.getOpeningBalance());
        account.setName(request.name().trim());
        account.setType(request.type());
        account.setInstitutionName(blankToNull(request.institutionName()));
        account.setOpeningBalance(request.openingBalance());
        account.setCurrentBalance(account.getCurrentBalance().add(delta));
        account.setLastUpdatedAt(Instant.now());
        return toResponse(account);
    }

    public AccountResponse transfer(TransferRequest request) {
        UUID userId = currentUserService.requireUserId();
        if (request.fromAccountId().equals(request.toAccountId())) {
            throw new BadRequestException("Transfer accounts must be different");
        }
        Account from = requireWritableAccount(userId, request.fromAccountId());
        Account to = requireWritableAccount(userId, request.toAccountId());
        if (from.getCurrentBalance().compareTo(request.amount()) < 0) {
            throw new BadRequestException("Insufficient balance for transfer");
        }
        from.setCurrentBalance(from.getCurrentBalance().subtract(request.amount()));
        to.setCurrentBalance(to.getCurrentBalance().add(request.amount()));
        from.setLastUpdatedAt(Instant.now());
        to.setLastUpdatedAt(Instant.now());
        return toResponse(from);
    }

    public List<AccountMemberResponse> listMembers(UUID accountId) {
        UUID requesterId = currentUserService.requireUserId();
        Account account = requireReadableAccount(requesterId, accountId);

        List<AccountMember> members = accountMemberRepository.findAllByAccountId(accountId);
        Set<UUID> userIds = new LinkedHashSet<>();
        userIds.add(account.getUserId());
        members.stream().map(AccountMember::getUserId).forEach(userIds::add);

        Map<UUID, AppUser> usersById = userRepository.findAllById(userIds)
                .stream()
                .collect(Collectors.toMap(AppUser::getId, Function.identity()));

        List<AccountMemberResponse> responses = new ArrayList<>();
        AppUser owner = usersById.get(account.getUserId());
        if (owner != null) {
            responses.add(new AccountMemberResponse(owner.getId(), owner.getEmail(), owner.getDisplayName(), AccountMemberRole.OWNER, true));
        }

        members.stream()
                .filter(member -> !member.getUserId().equals(account.getUserId()))
                .forEach(member -> {
                    AppUser user = usersById.get(member.getUserId());
                    if (user != null) {
                        responses.add(new AccountMemberResponse(
                                user.getId(),
                                user.getEmail(),
                                user.getDisplayName(),
                                member.getRole(),
                                false
                        ));
                    }
                });

        return responses;
    }

    public AccountMemberResponse inviteMember(UUID accountId, InviteMemberRequest request) {
        UUID inviterId = currentUserService.requireUserId();
        Account account = requireOwnedAccount(inviterId, accountId);

        AccountMemberRole role = request.role() == null ? AccountMemberRole.VIEWER : request.role();
        if (role == AccountMemberRole.OWNER) {
            throw new BadRequestException("Owner role cannot be assigned via invite");
        }

        AppUser invited = userRepository.findByEmailIgnoreCase(request.email())
                .orElseThrow(() -> new NotFoundException("User with this email does not exist"));

        if (invited.getId().equals(account.getUserId())) {
            return new AccountMemberResponse(invited.getId(), invited.getEmail(), invited.getDisplayName(), AccountMemberRole.OWNER, true);
        }

        AccountMember member = accountMemberRepository.findByAccountIdAndUserId(accountId, invited.getId())
                .orElseGet(AccountMember::new);
        member.setAccountId(accountId);
        member.setUserId(invited.getId());
        member.setRole(role);
        member.setInvitedBy(inviterId);
        accountMemberRepository.save(member);

        return new AccountMemberResponse(invited.getId(), invited.getEmail(), invited.getDisplayName(), member.getRole(), false);
    }

    public AccountMemberResponse updateMemberRole(UUID accountId, UUID memberUserId, UpdateMemberRoleRequest request) {
        UUID requesterId = currentUserService.requireUserId();
        Account account = requireOwnedAccount(requesterId, accountId);

        if (memberUserId.equals(account.getUserId())) {
            throw new BadRequestException("Owner role cannot be changed");
        }

        if (request.role() == AccountMemberRole.OWNER) {
            throw new BadRequestException("Owner role cannot be assigned via this endpoint");
        }

        AccountMember member = accountMemberRepository.findByAccountIdAndUserId(accountId, memberUserId)
                .orElseThrow(() -> new NotFoundException("Member not found"));
        member.setRole(request.role());
        accountMemberRepository.save(member);

        AppUser user = userRepository.findById(memberUserId)
                .orElseThrow(() -> new NotFoundException("User not found"));

        return new AccountMemberResponse(user.getId(), user.getEmail(), user.getDisplayName(), member.getRole(), false);
    }

    public Account requireOwnedAccount(UUID userId, UUID id) {
        Account account = accountRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Account not found"));
        if (!account.getUserId().equals(userId)) {
            throw new NotFoundException("Account not found");
        }
        return account;
    }

    public Account requireReadableAccount(UUID userId, UUID id) {
        Account account = accountRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Account not found"));
        if (account.getUserId().equals(userId)) {
            return account;
        }
        accountMemberRepository.findByAccountIdAndUserId(id, userId)
                .orElseThrow(() -> new NotFoundException("Account not found"));
        return account;
    }

    public Account requireWritableAccount(UUID userId, UUID id) {
        Account account = accountRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Account not found"));
        if (account.getUserId().equals(userId)) {
            return account;
        }
        AccountMember member = accountMemberRepository.findByAccountIdAndUserId(id, userId)
                .orElseThrow(() -> new NotFoundException("Account not found"));
        if (member.getRole() == AccountMemberRole.VIEWER) {
            throw new BadRequestException("You have read-only access to this account");
        }
        return account;
    }

    public Set<UUID> accessibleAccountIds(UUID userId) {
        Set<UUID> ids = accountRepository.findAllByUserIdOrderByName(userId)
                .stream()
                .map(Account::getId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        accountMemberRepository.findAllByUserId(userId)
                .stream()
                .map(AccountMember::getAccountId)
                .forEach(ids::add);
        return ids;
    }

    private Account ownedAccount(UUID id) {
        return requireOwnedAccount(currentUserService.requireUserId(), id);
    }

    private AccountResponse toResponse(Account account) {
        return new AccountResponse(
                account.getId(),
                account.getName(),
                account.getType(),
                account.getOpeningBalance(),
                account.getCurrentBalance(),
                account.getInstitutionName()
        );
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
