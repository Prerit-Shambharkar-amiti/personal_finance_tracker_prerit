import { FormEvent, useEffect, useState } from "react";
import SectionCard from "../components/SectionCard";
import { useFinance } from "../context/FinanceContext";
import { financeApi, InviteMemberInput } from "../services/financeApi";
import { toErrorMessage } from "../services/apiClient";
import { AccountMember } from "../types/finance";

const defaultInvite: InviteMemberInput = {
  email: "",
  role: "VIEWER",
};

export default function SharedAccountsPage() {
  const { accounts } = useFinance();
  const [selectedAccountId, setSelectedAccountId] = useState<string>("");
  const [members, setMembers] = useState<AccountMember[]>([]);
  const [invite, setInvite] = useState<InviteMemberInput>(defaultInvite);
  const [isLoadingMembers, setIsLoadingMembers] = useState(false);
  const [isSubmittingInvite, setIsSubmittingInvite] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!selectedAccountId && accounts[0]?.id) {
      setSelectedAccountId(accounts[0].id);
    }
  }, [accounts, selectedAccountId]);

  useEffect(() => {
    if (!selectedAccountId) {
      return;
    }

    let cancelled = false;
    const loadMembers = async () => {
      setIsLoadingMembers(true);
      try {
        const response = await financeApi.listAccountMembers(selectedAccountId);
        if (!cancelled) {
          setMembers(response);
          setError(null);
        }
      } catch (cause) {
        if (!cancelled) {
          setError(toErrorMessage(cause));
        }
      } finally {
        if (!cancelled) {
          setIsLoadingMembers(false);
        }
      }
    };

    void loadMembers();
    return () => {
      cancelled = true;
    };
  }, [selectedAccountId]);

  const handleInvite = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!selectedAccountId || !invite.email.trim()) {
      setError("Account and invite email are required.");
      return;
    }

    setIsSubmittingInvite(true);
    try {
      const response = await financeApi.inviteAccountMember(selectedAccountId, {
        email: invite.email.trim(),
        role: invite.role,
      });
      setMembers((current) => {
        const existing = current.find((member) => member.userId === response.userId);
        if (existing) {
          return current.map((member) => (member.userId === response.userId ? response : member));
        }
        return [...current, response];
      });
      setInvite(defaultInvite);
      setError(null);
    } catch (cause) {
      setError(toErrorMessage(cause));
    } finally {
      setIsSubmittingInvite(false);
    }
  };

  const handleRoleChange = async (member: AccountMember, role: "EDITOR" | "VIEWER") => {
    if (!selectedAccountId) {
      return;
    }
    try {
      const updated = await financeApi.updateAccountMemberRole(selectedAccountId, member.userId, role);
      setMembers((current) => current.map((entry) => (entry.userId === updated.userId ? updated : entry)));
      setError(null);
    } catch (cause) {
      setError(toErrorMessage(cause));
    }
  };

  return (
    <div className="page-grid">
      <SectionCard title="Shared account management" subtitle="Invite members and manage account-level roles">
        <div className="filters-grid">
          <label>
            Account
            <select value={selectedAccountId} onChange={(event) => setSelectedAccountId(event.target.value)}>
              {accounts.map((account) => (
                <option key={account.id} value={account.id}>
                  {account.name}
                </option>
              ))}
            </select>
          </label>
        </div>

        <form className="filters-grid" onSubmit={handleInvite}>
          <label>
            Member email
            <input
              type="email"
              value={invite.email}
              placeholder="teammate@example.com"
              onChange={(event) =>
                setInvite((current) => ({
                  ...current,
                  email: event.target.value,
                }))
              }
            />
          </label>
          <label>
            Role
            <select
              value={invite.role}
              onChange={(event) =>
                setInvite((current) => ({
                  ...current,
                  role: event.target.value as "EDITOR" | "VIEWER",
                }))
              }
            >
              <option value="VIEWER">Viewer</option>
              <option value="EDITOR">Editor</option>
            </select>
          </label>
          <div className="inline-actions align-end">
            <button className="primary-button" type="submit" disabled={isSubmittingInvite}>
              {isSubmittingInvite ? "Inviting..." : "Invite member"}
            </button>
          </div>
        </form>

        {error ? <p className="form-error">{error}</p> : null}
      </SectionCard>

      <SectionCard title="Members" subtitle="Owner has full control, editors can modify transactions, viewers are read-only">
        {isLoadingMembers ? <p>Loading members...</p> : null}
        {!isLoadingMembers && members.length === 0 ? <p className="helper-copy">No members found for this account.</p> : null}

        <div className="list-stack">
          {members.map((member) => (
            <div key={member.userId} className="metric-row">
              <div>
                <strong>{member.displayName}</strong>
                <span>{member.email}</span>
              </div>

              {member.owner ? (
                <span className="status-pill status-info">Owner</span>
              ) : (
                <select
                  value={member.role}
                  onChange={(event) => void handleRoleChange(member, event.target.value as "EDITOR" | "VIEWER")}
                >
                  <option value="EDITOR">Editor</option>
                  <option value="VIEWER">Viewer</option>
                </select>
              )}
            </div>
          ))}
        </div>
      </SectionCard>
    </div>
  );
}
