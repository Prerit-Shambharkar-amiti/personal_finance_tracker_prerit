import { FormEvent, useEffect, useState } from "react";
import SectionCard from "../components/SectionCard";
import { financeApi, RuleInput } from "../services/financeApi";
import { toErrorMessage } from "../services/apiClient";
import { RuleDefinition } from "../types/finance";

const defaultRule: RuleInput = {
  condition: {
    field: "merchant",
    operator: "contains",
    value: "",
  },
  action: {
    type: "add_tag",
    value: "",
  },
  active: true,
  priority: 100,
};

export default function RulesPage() {
  const [rules, setRules] = useState<RuleDefinition[]>([]);
  const [ruleForm, setRuleForm] = useState<RuleInput>(defaultRule);
  const [isLoading, setIsLoading] = useState(true);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const loadRules = async () => {
    setIsLoading(true);
    try {
      const response = await financeApi.listRules();
      setRules(response);
      setError(null);
    } catch (cause) {
      setError(toErrorMessage(cause));
    } finally {
      setIsLoading(false);
    }
  };

  useEffect(() => {
    void loadRules();
  }, []);

  const handleCreateRule = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!ruleForm.condition.value.trim() || !ruleForm.action.value.trim()) {
      setError("Condition value and action value are required.");
      return;
    }

    setIsSubmitting(true);
    try {
      const created = await financeApi.createRule({
        ...ruleForm,
        condition: {
          ...ruleForm.condition,
          value: ruleForm.condition.value.trim(),
        },
        action: {
          ...ruleForm.action,
          value: ruleForm.action.value.trim(),
        },
      });
      setRules((current) => [...current, created].sort((a, b) => a.priority - b.priority));
      setRuleForm(defaultRule);
      setError(null);
    } catch (cause) {
      setError(toErrorMessage(cause));
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleToggleRule = async (rule: RuleDefinition) => {
    try {
      const updated = await financeApi.updateRule(rule.id, {
        condition: rule.condition,
        action: rule.action,
        active: !rule.active,
        priority: rule.priority,
      });
      setRules((current) => current.map((item) => (item.id === updated.id ? updated : item)));
      setError(null);
    } catch (cause) {
      setError(toErrorMessage(cause));
    }
  };

  const handleDeleteRule = async (ruleId: string) => {
    try {
      await financeApi.deleteRule(ruleId);
      setRules((current) => current.filter((item) => item.id !== ruleId));
      setError(null);
    } catch (cause) {
      setError(toErrorMessage(cause));
    }
  };

  return (
    <div className="page-grid">
      <SectionCard title="Rules engine" subtitle="Automate categorization, tags, and alerts on new transactions">
        <form className="stack-form" onSubmit={handleCreateRule}>
          <div className="filters-grid">
            <label>
              Condition field
              <select
                value={ruleForm.condition.field}
                onChange={(event) =>
                  setRuleForm((current) => ({
                    ...current,
                    condition: { ...current.condition, field: event.target.value },
                  }))
                }
              >
                <option value="merchant">Merchant</option>
                <option value="amount">Amount</option>
                <option value="type">Type</option>
                <option value="category_id">Category ID</option>
              </select>
            </label>
            <label>
              Operator
              <select
                value={ruleForm.condition.operator}
                onChange={(event) =>
                  setRuleForm((current) => ({
                    ...current,
                    condition: { ...current.condition, operator: event.target.value },
                  }))
                }
              >
                <option value="equals">Equals</option>
                <option value="contains">Contains</option>
                <option value="greater_than">Greater than</option>
                <option value="less_than">Less than</option>
              </select>
            </label>
            <label>
              Condition value
              <input
                value={ruleForm.condition.value}
                onChange={(event) =>
                  setRuleForm((current) => ({
                    ...current,
                    condition: { ...current.condition, value: event.target.value },
                  }))
                }
              />
            </label>
            <label>
              Priority
              <input
                min={1}
                max={1000}
                type="number"
                value={ruleForm.priority}
                onChange={(event) =>
                  setRuleForm((current) => ({
                    ...current,
                    priority: Number(event.target.value) || 100,
                  }))
                }
              />
            </label>
          </div>

          <div className="filters-grid">
            <label>
              Action
              <select
                value={ruleForm.action.type}
                onChange={(event) =>
                  setRuleForm((current) => ({
                    ...current,
                    action: { ...current.action, type: event.target.value },
                  }))
                }
              >
                <option value="add_tag">Add tag</option>
                <option value="set_category">Set category</option>
                <option value="trigger_alert">Trigger alert</option>
              </select>
            </label>
            <label>
              Action value
              <input
                value={ruleForm.action.value}
                onChange={(event) =>
                  setRuleForm((current) => ({
                    ...current,
                    action: { ...current.action, value: event.target.value },
                  }))
                }
              />
            </label>
            <label className="checkbox-row">
              <input
                checked={ruleForm.active}
                type="checkbox"
                onChange={(event) =>
                  setRuleForm((current) => ({
                    ...current,
                    active: event.target.checked,
                  }))
                }
              />
              Active on create/import
            </label>
            <div className="inline-actions align-end">
              <button className="primary-button" type="submit" disabled={isSubmitting}>
                {isSubmitting ? "Saving rule..." : "Save rule"}
              </button>
            </div>
          </div>
        </form>

        {error ? <p className="form-error">{error}</p> : null}
      </SectionCard>

      <SectionCard title="Saved rules" subtitle="Rules are executed by priority (lowest number first)">
        {isLoading ? <p>Loading rules...</p> : null}
        {!isLoading && rules.length === 0 ? <p className="helper-copy">No rules yet. Create your first automation rule above.</p> : null}

        <div className="list-stack">
          {rules.map((rule) => (
            <article key={rule.id} className="notification-card">
              <div>
                <strong>
                  If {rule.condition.field} {rule.condition.operator} "{rule.condition.value}"
                </strong>
                <p>
                  Then {rule.action.type} "{rule.action.value}" (priority {rule.priority})
                </p>
              </div>
              <div className="inline-actions">
                <button className="ghost-button" type="button" onClick={() => void handleToggleRule(rule)}>
                  {rule.active ? "Disable" : "Enable"}
                </button>
                <button className="danger-button" type="button" onClick={() => void handleDeleteRule(rule.id)}>
                  Delete
                </button>
              </div>
            </article>
          ))}
        </div>
      </SectionCard>
    </div>
  );
}
