package com.amiti.finance.service;

import com.amiti.finance.controller.AccountController.AccountRequest;
import com.amiti.finance.controller.AccountController.AccountResponse;
import com.amiti.finance.controller.AccountController.AccountMemberResponse;
import com.amiti.finance.controller.AccountController.InviteMemberRequest;
import com.amiti.finance.controller.AccountController.TransferRequest;
import com.amiti.finance.controller.AccountController.UpdateMemberRoleRequest;
import com.amiti.finance.entity.Account;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface AccountService {
    List<AccountResponse> list();

    AccountResponse create(AccountRequest request);

    AccountResponse update(UUID id, AccountRequest request);

    AccountResponse transfer(TransferRequest request);

    List<AccountMemberResponse> listMembers(UUID accountId);

    AccountMemberResponse inviteMember(UUID accountId, InviteMemberRequest request);

    AccountMemberResponse updateMemberRole(UUID accountId, UUID memberUserId, UpdateMemberRoleRequest request);

    Account requireOwnedAccount(UUID userId, UUID id);

    Account requireReadableAccount(UUID userId, UUID id);

    Account requireWritableAccount(UUID userId, UUID id);

    Set<UUID> accessibleAccountIds(UUID userId);
}
