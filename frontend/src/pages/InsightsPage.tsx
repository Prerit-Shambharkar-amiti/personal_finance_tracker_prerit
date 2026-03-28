import { useEffect, useMemo, useState } from "react";
import SectionCard from "../components/SectionCard";
import SimpleSingleTrendChart from "../components/SimpleSingleTrendChart";
import SimpleTrendChart from "../components/SimpleTrendChart";
import SummaryCard from "../components/SummaryCard";
import { financeApi, ReportFilters } from "../services/financeApi";
import { toErrorMessage } from "../services/apiClient";
import { HealthScore, InsightsPayload, NetWorthPoint, SavingsTrendPoint } from "../types/finance";
import { formatCurrency } from "../utils/formatters";

function formatMonthLabel(period: string) {
  const [year, month] = period.split("-");
  const date = new Date(Number(year), Number(month) - 1, 1);
  return new Intl.DateTimeFormat("en-IN", { month: "short" }).format(date);
}

function previousMonthsStart(monthCount: number) {
  const date = new Date();
  date.setMonth(date.getMonth() - monthCount);
  date.setDate(1);
  return date.toISOString().slice(0, 10);
}

const initialHealth: HealthScore = {
  score: 0,
  factors: [],
  suggestions: [],
};

export default function InsightsPage() {
  const [insights, setInsights] = useState<InsightsPayload | null>(null);
  const [healthScore, setHealthScore] = useState<HealthScore>(initialHealth);
  const [savingsTrend, setSavingsTrend] = useState<SavingsTrendPoint[]>([]);
  const [netWorthTrend, setNetWorthTrend] = useState<NetWorthPoint[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    const filters: ReportFilters = {
      dateFrom: previousMonthsStart(5),
    };

    const load = async () => {
      setIsLoading(true);
      try {
        const [insightsPayload, standaloneHealth, savings, netWorth] = await Promise.all([
          financeApi.getInsights(),
          financeApi.getHealthScore(),
          financeApi.getSavingsTrends(filters),
          financeApi.getNetWorthTrend(filters),
        ]);
        if (cancelled) {
          return;
        }
        setInsights(insightsPayload);
        setHealthScore(standaloneHealth);
        setSavingsTrend(savings);
        setNetWorthTrend(netWorth);
        setError(null);
      } catch (cause) {
        if (!cancelled) {
          setError(toErrorMessage(cause));
        }
      } finally {
        if (!cancelled) {
          setIsLoading(false);
        }
      }
    };

    void load();

    return () => {
      cancelled = true;
    };
  }, []);

  const savingsTrendChart = useMemo(
    () =>
      savingsTrend.map((item) => ({
        label: formatMonthLabel(item.period),
        income: item.income,
        expense: item.expense,
      })),
    [savingsTrend],
  );

  const netWorthChart = useMemo(
    () =>
      netWorthTrend.map((item) => ({
        label: formatMonthLabel(item.period),
        value: item.netWorth,
      })),
    [netWorthTrend],
  );

  if (isLoading) {
    return (
      <div className="page-grid">
        <SectionCard title="Insights" subtitle="Computing financial health and trend analytics">
          <p>Loading insights...</p>
        </SectionCard>
      </div>
    );
  }

  return (
    <div className="page-grid">
      <div className="summary-grid">
        <SummaryCard title="Health score" value={`${healthScore.score}/100`} tone={healthScore.score >= 70 ? "positive" : "warning"} />
        <SummaryCard title="Factors" value={String(healthScore.factors.length)} tone="default" />
        <SummaryCard title="Highlights" value={String(insights?.highlights.length ?? 0)} tone="default" />
        <SummaryCard title="Suggestions" value={String(healthScore.suggestions.length)} tone="default" />
      </div>

      {error ? <p className="form-error">{error}</p> : null}

      <div className="dashboard-grid dashboard-grid-wide">
        <SectionCard title="Health score breakdown" subtitle="Savings, stability, budgets, and cash buffer factors">
          <div className="list-stack">
            {healthScore.factors.map((factor) => (
              <div key={factor.key} className="metric-row">
                <div>
                  <strong>{factor.key.split("_").join(" ")}</strong>
                  <span>{factor.detail}</span>
                </div>
                <span className="status-pill status-info">{factor.score}/100</span>
              </div>
            ))}
          </div>
        </SectionCard>

        <SectionCard title="Suggestions" subtitle="Recommended next actions">
          <div className="list-stack">
            {healthScore.suggestions.map((suggestion, index) => (
              <div key={`${index}-${suggestion}`} className="notification-card">
                <div className="notification-dot notification-info" />
                <div>
                  <strong>Suggestion {index + 1}</strong>
                  <p>{suggestion}</p>
                </div>
              </div>
            ))}
          </div>
        </SectionCard>

        <SectionCard title="Insights highlights" subtitle="AI-ready summary style from backend insights API">
          <div className="list-stack">
            {(insights?.highlights ?? []).map((item) => (
              <article key={item.title} className="notification-card">
                <div className={`notification-dot notification-${item.tone === "positive" ? "success" : item.tone === "warning" ? "warning" : "info"}`} />
                <div>
                  <strong>{item.title}</strong>
                  <p>{item.message}</p>
                  <span>{formatCurrency(item.value)}</span>
                </div>
              </article>
            ))}
          </div>
        </SectionCard>

        <SectionCard title="Savings trend" subtitle="Income vs expense trend over recent months">
          <SimpleTrendChart data={savingsTrendChart} />
        </SectionCard>

        <SectionCard title="Net worth trend" subtitle="Month-over-month net worth progression">
          <SimpleSingleTrendChart data={netWorthChart} lineClassName="trend-line-networth" ariaLabel="Net worth trend chart" />
        </SectionCard>
      </div>
    </div>
  );
}
