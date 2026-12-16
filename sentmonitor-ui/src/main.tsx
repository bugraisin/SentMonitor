import React, { useState, useEffect, useRef } from "react";
import { createRoot } from "react-dom/client";
import {
  Activity,
  Layers,
  Radio,
  ChartNoAxesCombined,
  FlaskConical,
  Database,
  ChevronRight,
  ChevronDown,
  Search,
  Clock3,
  RefreshCw,
  CircleAlert,
  TriangleAlert,
  Check,
  Pause,
  Play,
  Zap,
  X,
  CheckCheck,
  RotateCcw,
  Menu,
  Server,
  Copy,
} from "lucide-react";
import "@fontsource-variable/inter";
import "./style.css";

type Status = "OPEN" | "ACKNOWLEDGED" | "RESOLVED";
type Entry = {
  id: number;
  status: Status;
  minutes: Record<number, number>;
  issue: {
    key: { sensorId: string | null; service: string; environment: string };
    severity: "WARN" | "ERROR";
    occurrences: number;
    firstSeen: number;
    lastSeen: number;
    samples: {
      message: string;
      exception: string;
      frames: string[];
      timestamp: number;
    }[];
  };
};
type Metric = {
  at: number;
  cpu: number;
  heap: number;
  maxHeap: number;
  threads: number;
  blocked: number;
  gc: number;
};
type Data = {
  entries: Entry[];
  now: number;
  demo: boolean;
  running: boolean;
  storage: string;
  metrics: Metric[];
};
const pages = ["Issues", "Sensors", "Runtime", "Simulator"] as const;
type Page = (typeof pages)[number];
const icons = [Layers, Radio, ChartNoAxesCombined, FlaskConical];
const num = (n: number) => n.toLocaleString("en-US");
const time = (n: number) =>
  new Date(n).toLocaleTimeString("en-GB", {
    hour: "2-digit",
    minute: "2-digit",
  });
const date = (n: number) => new Date(n).toLocaleString("en-GB");
const ago = (n: number) =>
  n < 60000
    ? "Just now"
    : n < 3600000
      ? Math.floor(n / 60000) + "m ago"
      : n < 86400000
        ? Math.floor(n / 3600000) + "h ago"
        : Math.floor(n / 86400000) + "d ago";
const statusText = {
  OPEN: "Open",
  ACKNOWLEDGED: "Acknowledged",
  RESOLVED: "Resolved",
};
const title = (e: Entry) => e.issue.samples[0].message;
function Select({
  value,
  options,
  change,
  label,
}: {
  value: string;
  options: string[];
  change: (s: string) => void;
  label: string;
}) {
  return (
    <label className="select">
      {label === "Period" && <Clock3 size={15} />}
      <select
        aria-label={label}
        value={value}
        onChange={(e) => change(e.target.value)}
      >
        {options.map((o) => (
          <option key={o}>{o}</option>
        ))}
      </select>
      <ChevronDown size={14} />
    </label>
  );
}
function Trend({
  entries,
  now,
  span,
}: {
  entries: Entry[];
  now: number;
  span: number;
}) {
  const end = Math.floor(now / 60000);
  const bars = Array.from({ length: span }, (_, i) => {
    const m = end - span + i + 1;
    let error = 0,
      warn = 0;
    for (const e of entries) {
      const n = e.minutes[m] || 0;
      if (e.issue.severity === "ERROR") error += n;
      else warn += n;
    }
    return { t: time(m * 60000), error, warn };
  });
  const max = Math.max(
    4,
    Math.ceil(Math.max(...bars.map((b) => b.error + b.warn)) / 4) * 4,
  );
  const sum = bars.reduce((a, b) => a + b.error + b.warn, 0);
  return (
    <section className="trend">
      <div className="summary">
        <label>Event volume</label>
        <strong>{num(sum)}</strong>
        <small>Last {span} minutes</small>
        <div className="legend">
          <span>Errors</span>
          <span>Warnings</span>
        </div>
      </div>
      <div className="chart">
        {[0, 1, 2, 3, 4].map((i) => (
          <div className="grid" key={i} style={{ bottom: i * 25 + "%" }}>
            <small>{num((max * i) / 4)}</small>
          </div>
        ))}
        {bars.map(({ error, warn, t }, i) => (
          <div
            key={i}
            className="bar"
            tabIndex={0}
            aria-label={t + " " + error + " errors " + warn + " warnings"}
          >
            <i style={{ height: (warn / max) * 100 + "%" }} />
            <b style={{ height: (error / max) * 100 + "%" }} />
            <em>
              {t} · {error} errors · {warn} warnings
            </em>
            {i % (span / 5) === 0 && <small>{t}</small>}
          </div>
        ))}
        <small className="now">Now</small>
      </div>
    </section>
  );
}

function Badge({ status }: { status: Status }) {
  return <span className={"badge " + status}>{statusText[status]}</span>;
}
function Details({
  e,
  close,
  action,
}: {
  e: Entry;
  close: () => void;
  action: (s: string) => Promise<void>;
}) {
  const [copied, set] = useState(false);
  const issue = e.issue;
  const [index, pick] = useState(0);
  const s = issue.samples[index] || issue.samples[0];
  const change = (status: Status) =>
    action("/issues/" + e.id + "?status=" + status);
  const report = [
    "SM-" + e.id,
    title(e),
    issue.key.service,
    issue.key.sensorId || "Service level",
    s.exception,
    ...s.frames,
  ].join("\n");
  return (
    <div className="overlay" onClick={close}>
      <aside
        role="dialog"
        aria-modal="true"
        aria-label="Issue details"
        onClick={(ev) => ev.stopPropagation()}
      >
        <div className="line">
          <code>SM-{e.id}</code>
          <Badge status={e.status} />
          <button
            className="icon right"
            onClick={close}
            autoFocus
            aria-label="Close details"
          >
            <X />
          </button>
        </div>
        <h2>{title(e)}</h2>
        <div className="line">
          {e.status !== "RESOLVED" ? (
            <button className="primary" onClick={() => change("RESOLVED")}>
              <CheckCheck />
              Resolve
            </button>
          ) : (
            <button className="primary" onClick={() => change("OPEN")}>
              <RotateCcw />
              Reopen
            </button>
          )}
          {e.status === "OPEN" && (
            <button onClick={() => change("ACKNOWLEDGED")}>
              <Check />
              Acknowledge
            </button>
          )}
          <button
            onClick={async () => {
              await navigator.clipboard.writeText(report);
              set(true);
            }}
          >
            <Copy />
            {copied ? "Copied" : "Copy details"}
          </button>
        </div>
        <dl>
          {Object.entries({
            Service: issue.key.service,
            Sensor: issue.key.sensorId || "Service level",
            Environment: issue.key.environment,
            Occurrences: num(issue.occurrences),
            "First seen": date(issue.firstSeen),
            "Last seen": date(issue.lastSeen),
          }).map(([k, v]) => (
            <React.Fragment key={k}>
              <dt>{k}</dt>
              <dd>{v}</dd>
            </React.Fragment>
          ))}
        </dl>
        <h3>Latest batch samples</h3>
        <div className="line">
          {issue.samples.map((_, i) => (
            <button
              key={i}
              className={index === i ? "selected" : ""}
              onClick={() => pick(i)}
            >
              Sample {i + 1}
            </button>
          ))}
        </div>
        <pre>
          {[
            date(s.timestamp),
            s.message,
            s.exception,
            ...s.frames.map((f) => "  at " + f),
          ]
            .filter(Boolean)
            .join("\n")}
        </pre>
      </aside>
    </div>
  );
}

function Issues({
  data,
  open,
  initial,
}: {
  data: Data;
  open: (n: number) => void;
  initial: string;
}) {
  const [q, search] = useState(initial),
    [service, byService] = useState("All services"),
    [level, byLevel] = useState("All levels"),
    [tab, choose] = useState("Active"),
    [period, range] = useState("Last 60 minutes"),
    [sort, order] = useState("Last seen");
  const matches = data.entries.filter(
    (e) =>
      (service === "All services" || e.issue.key.service === service) &&
      (level === "All levels" || e.issue.severity === level) &&
      [
        title(e),
        e.issue.key.sensorId || "Service level",
        e.issue.key.service,
        "SM-" + e.id,
        e.issue.samples[0].exception,
      ]
        .join(" ")
        .toLowerCase()
        .includes(q.trim().toLowerCase()),
  );
  const lists: Record<string, Entry[]> = {
    Active: matches.filter((e) => e.status !== "RESOLVED"),
    Acknowledged: matches.filter((e) => e.status === "ACKNOWLEDGED"),
    Resolved: matches.filter((e) => e.status === "RESOLVED"),
    All: matches,
  };
  const rows = lists[tab].sort((a, b) =>
    sort === "Last seen"
      ? b.issue.lastSeen - a.issue.lastSeen
      : b.issue.occurrences - a.issue.occurrences,
  );
  return (
    <>
      <div className="heading">
        <h1>Issues</h1>
        <div className="right">
          <Select
            label="Period"
            value={period}
            options={["Last 60 minutes", "Last 30 minutes", "Last 15 minutes"]}
            change={range}
          />
        </div>
      </div>
      <Trend
        entries={rows}
        now={data.now}
        span={Number(period.split(" ")[1])}
      />
      <div className="tabs">
        {Object.entries(lists).map(([k, v]) => (
          <button
            key={k}
            onClick={() => choose(k)}
            className={k === tab ? "on" : ""}
          >
            {k} <b>{v.length}</b>
          </button>
        ))}
      </div>
      <div className="filters">
        <div className="search">
          <Search size={17} />
          <input
            type="search"
            aria-label="Search issues"
            placeholder="Search issues, IDs or sensors…"
            value={q}
            onChange={(e) => search(e.target.value)}
          />
        </div>
        <Select
          label="Service"
          value={service}
          options={[
            "All services",
            ...new Set(data.entries.map((e) => e.issue.key.service)),
          ]}
          change={byService}
        />
        <Select
          label="Level"
          value={level}
          options={["All levels", "ERROR", "WARN"]}
          change={byLevel}
        />
      </div>
      <section className="table">
        <table>
          <thead>
            <tr>
              <th>Issue</th>
              <th>Service</th>
              <th>Sensor</th>
              <th>Status</th>
              {["Events", "Last seen"].map((k) => (
                <th key={k}>
                  <button onClick={() => order(k)}>
                    {k} {sort === k ? "↓" : ""}
                  </button>
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {rows.map((e) => (
              <tr key={e.id} onClick={() => open(e.id)}>
                <td>
                  <div className="line">
                    <span className={e.issue.severity} title={e.issue.severity}>
                      {e.issue.severity === "ERROR" ? (
                        <CircleAlert size={18} />
                      ) : (
                        <TriangleAlert size={18} />
                      )}
                    </span>
                    <div>
                      <button className="issue" onClick={() => open(e.id)}>
                        {title(e)}
                      </button>
                      <small>
                        SM-{e.id} <span>·</span>{" "}
                        {e.issue.severity === "ERROR" ? "Error" : "Warning"}
                      </small>
                    </div>
                  </div>
                </td>
                <td>{e.issue.key.service}</td>
                <td>
                  <code>{e.issue.key.sensorId || "—"}</code>
                </td>
                <td>
                  <Badge status={e.status} />
                </td>
                <td>{num(e.issue.occurrences)}</td>
                <td title={date(e.issue.lastSeen)}>
                  {ago(data.now - e.issue.lastSeen)}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
        {!rows.length && <p>No matching issues</p>}
      </section>
    </>
  );
}
function Runtime({ metrics }: { metrics: Metric[] }) {
  const last = metrics[metrics.length - 1];
  const fields: [keyof Metric, string, (v: number) => string][] = [
    [
      "cpu",
      "Process CPU",
      (v) => (v < 0 ? "Unavailable" : (v * 100).toFixed(1) + "%"),
    ],
    ["heap", "Heap used", (v) => Math.round(v / 1048576) + " MB"],
    ["threads", "Live threads", num],
    ["blocked", "Blocked threads", num],
    ["gc", "GC collections", num],
    ["maxHeap", "Heap limit", (v) => Math.round(v / 1048576) + " MB"],
  ];
  return (
    <>
      <h1>Runtime</h1>
      <p>
        Collector JVM · Measured every 5 seconds · Up to 10 minutes of history
      </p>
      <div className="cards">
        {fields.map(([k, label, format]) => {
          const max = Math.max(0.001, ...metrics.map((m) => m[k]));
          return (
            <section key={k}>
              <label>{label}</label>
              <strong>{format(last[k])}</strong>
              <svg viewBox="0 0 300 70" width="100%">
                <polyline
                  points={metrics
                    .map(
                      (m, i) =>
                        (i * 300) / Math.max(1, metrics.length - 1) +
                        "," +
                        (68 - (64 * Math.max(0, m[k])) / max),
                    )
                    .join(" ")}
                  fill="none"
                  stroke="#4263e8"
                  strokeWidth="2"
                />
              </svg>
            </section>
          );
        })}
      </div>
    </>
  );
}
function App() {
  const [data, set] = useState<Data>(),
    [page, go] = useState<Page>("Issues"),
    [id, view] = useState(0),
    [error, fail] = useState(""),
    [menu, toggle] = useState(false),
    [query, find] = useState(""),
    [busy, lock] = useState(false);
  const seq = useRef(0);
  async function refresh() {
    const n = ++seq.current;
    try {
      const res = await fetch("/api/dashboard", { cache: "no-store" });
      if (!res.ok) throw Error();
      const d = await res.json();
      if (n === seq.current) {
        set(d);
        fail("");
      }
    } catch {
      if (n === seq.current) fail("Collector unavailable. Retrying…");
    }
  }
  useEffect(() => {
    refresh();
    const timer = setInterval(refresh, 5000);
    const escape = (e: KeyboardEvent) => {
      if (e.key === "Escape") {
        view(0);
        toggle(false);
      }
    };
    window.addEventListener("keydown", escape);
    return () => {
      clearInterval(timer);
      window.removeEventListener("keydown", escape);
    };
  }, []);
  async function action(path: string) {
    lock(true);
    try {
      const r = await fetch("/api" + path, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: "{}",
      });
      if (!r.ok) throw Error();
      await refresh();
    } catch {
      fail("Action failed. Please try again.");
    } finally {
      lock(false);
    }
  }
  if (!data) return <p>{error || "Connecting to SentMonitor…"}</p>;
  const entry = data.entries.find((e) => e.id === id);
  const active = data.entries.filter((e) => e.status !== "RESOLVED");
  const sensors = new Set(
    data.demo
      ? Array.from(
          { length: 15 },
          (_, i) => "S-" + String(i + 1).padStart(2, "0"),
        )
      : [],
  );
  for (const e of data.entries)
    if (e.issue.key.sensorId) sensors.add(e.issue.key.sensorId);
  function navigate(p: Page, q = "") {
    find(q);
    go(p);
    toggle(false);
    view(0);
  }
  return (
    <>
      <nav className={menu ? "visible" : ""}>
        <div className="brand">
          <span>
            <Activity size={23} strokeWidth={2.6} />
          </span>
          SentMonitor
        </div>
        <h4>Workspace</h4>
        {pages.map((p, i) => {
          const Icon = icons[i];
          return p === "Simulator" && !data.demo ? null : (
            <React.Fragment key={p}>
              {i === 3 && <h4>Development</h4>}
              <button
                className={p === page ? "active" : ""}
                onClick={() => navigate(p)}
              >
                <Icon size={18} />
                {p}
                {!i && <b className="right">{active.length}</b>}
              </button>
            </React.Fragment>
          );
        })}
        <div className="foot">
          <Database size={18} />
          <div>
            {data.storage}
            <small>Local workspace</small>
          </div>
        </div>
      </nav>
      {menu && <div className="shade" onClick={() => toggle(false)} />}
      <main>
        <header>
          <button
            className="hamburger icon"
            aria-label="Menu"
            onClick={() => toggle(!menu)}
          >
            <Menu />
          </button>
          <Server size={16} />
          Local <ChevronRight size={14} /> <b>{page}</b>
          <div className="right line">
            {data.demo && <span className="demo">Demo data</span>}
            <span className={error ? "offline" : "live"}>
              {error ? "Offline" : "Live"}
            </span>
            <button onClick={refresh} className="icon" aria-label="Refresh">
              <RefreshCw size={16} />
            </button>
          </div>
        </header>
        <article>
          {error && <p role="alert">{error}</p>}
          {page === "Issues" && (
            <Issues key={query} initial={query} data={data} open={view} />
          )}
          {page === "Runtime" && <Runtime metrics={data.metrics} />}
          {page === "Sensors" && (
            <>
              <h1>Sensors</h1>
              <p>Active issues by sensor. Connection health is not measured.</p>
              <div className="cards">
                {[...sensors].sort().map((s) => {
                  const issues = active.filter(
                    (e) => e.issue.key.sensorId === s,
                  );
                  return (
                    <button
                      className="sensor"
                      key={s}
                      onClick={() => navigate("Issues", s)}
                    >
                      <Radio size={19} />
                      <b>{s}</b>
                      <span className="right">{issues.length} active</span>
                      <ChevronRight size={16} />
                    </button>
                  );
                })}
              </div>
            </>
          )}
          {page === "Simulator" && (
            <>
              <h1>Simulator</h1>
              <section className="sim">
                <h2>Local event stream</h2>
                <p>
                  {data.running
                    ? "Running · A synthetic failure batch every 15 seconds."
                    : "Paused · No automatic events."}
                </p>
                <button
                  disabled={busy}
                  onClick={() =>
                    action(
                      "/simulation?action=" +
                        (data.running ? "pause" : "resume"),
                    )
                  }
                >
                  {data.running ? <Pause /> : <Play />}
                  {data.running ? "Pause" : "Resume"}
                </button>
              </section>
              <section className="sim">
                <h2>Parser burst</h2>
                <p>
                  Send 10,000 synthetic parse errors from S-07 as one grouped
                  issue.
                </p>
                <button
                  className="primary"
                  disabled={busy}
                  onClick={() => action("/simulation?action=burst")}
                >
                  <Zap />
                  Generate 10,000 errors
                </button>
                <p>
                  Recorded for S-07 ·{" "}
                  {num(
                    data.entries.find((e) => e.id === 1001)?.issue
                      .occurrences || 0,
                  )}{" "}
                  events
                </p>
              </section>
            </>
          )}
        </article>
      </main>
      {entry && (
        <Details
          key={entry.id}
          e={entry}
          close={() => view(0)}
          action={action}
        />
      )}
    </>
  );
}
createRoot(document.getElementById("root")!).render(<App />);
