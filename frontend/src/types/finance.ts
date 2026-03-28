export type TransactionType = "income" | "expense" | "transfer";
export type CategoryType = "income" | "expense";
export type AccountType = "bank" | "credit-card" | "cash" | "savings";
export type RecurringFrequency = "daily" | "weekly" | "monthly" | "yearly";

export interface Category {
  id: string;
  name: string;
  type: CategoryType;
  color: string;
  icon?: string;
  archived?: boolean;
  system?: boolean;
}

export interface Account {
  id: string;
  name: string;
  type: AccountType;
  openingBalance: number;
  currentBalance: number;
  institutionName: string;
}

export interface Transaction {
  id: string;
  accountId: string;
  transferAccountId?: string;
  type: TransactionType;
  amount: number;
  date: string;
  categoryId?: string;
  note?: string;
  merchant: string;
  paymentMethod: string;
  tags: string[];
}

export interface Budget {
  id: string;
  categoryId: string;
  month: number;
  year: number;
  amount: number;
  alertThresholdPercent: number;
  actualSpent?: number;
  percentageUsed?: number;
  alertState?: "HEALTHY" | "WARNING" | "EXCEEDED" | "CRITICAL";
}

export interface Goal {
  id: string;
  name: string;
  targetAmount: number;
  currentAmount: number;
  targetDate: string;
  linkedAccountId?: string;
  color: string;
  status: "active" | "completed";
}

export interface RecurringTransaction {
  id: string;
  title: string;
  type: TransactionType;
  amount: number;
  categoryId?: string;
  accountId: string;
  frequency: RecurringFrequency;
  nextRunDate: string;
  autoCreateTransaction: boolean;
  status: "active" | "paused";
}

export interface NotificationItem {
  id: string;
  kind: "warning" | "success" | "info";
  title: string;
  detail: string;
}

export interface ForecastExpense {
  recurringId: string;
  title: string;
  dueDate: string;
  amount: number;
}

export interface ForecastMonth {
  currentBalance: number;
  forecastedEndBalance: number;
  safeToSpend: number;
  riskWarnings: string[];
  upcomingExpenses: ForecastExpense[];
}

export interface ForecastPoint {
  date: string;
  projectedBalance: number;
}

export interface HealthFactorScore {
  key: string;
  score: number;
  detail: string;
}

export interface HealthScore {
  score: number;
  factors: HealthFactorScore[];
  suggestions: string[];
}

export interface InsightHighlight {
  title: string;
  message: string;
  tone: "positive" | "warning" | "info";
  value: number;
}

export interface InsightsPayload {
  healthScore: HealthScore;
  highlights: InsightHighlight[];
}

export interface RuleCondition {
  field: string;
  operator: string;
  value: string;
}

export interface RuleAction {
  type: string;
  value: string;
}

export interface RuleDefinition {
  id: string;
  condition: RuleCondition;
  action: RuleAction;
  active: boolean;
  priority: number;
}

export type AccountMemberRole = "OWNER" | "EDITOR" | "VIEWER";

export interface AccountMember {
  userId: string;
  email: string;
  displayName: string;
  role: AccountMemberRole;
  owner: boolean;
}

export interface SavingsTrendPoint {
  period: string;
  income: number;
  expense: number;
  savingsRate: number;
}

export interface NetWorthPoint {
  period: string;
  netWorth: number;
}
