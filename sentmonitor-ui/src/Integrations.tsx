import React, { useState } from "react";
import {
  Plus,
  Save,
  Trash2,
  Download,
  Upload,
  Radio,
  RefreshCw,
} from "lucide-react";
import { parse, stringify } from "yaml";
import "./integrations.css";

export type Route = {
  sensor: string;
  protocol: string;
  host: string;
  port: number | null;
  topic: string;
};
type Profile = {
  service: string;
  environment: string;
  heartbeatSeconds: number;
  dataSeconds: number;
  brokers: string;
  group: string;
  sharedTopic: string;
  routes: Route[];
};
export type Config = { revision: number; profiles: Profile[] };
type Service = {
  mappings: Route[];
  service: string;
  environment: string;
  flows: { sensorId: string }[];
};
type Row = {
  topic: string;
  partitions: number;
  endOffset: number;
  lag: number | null;
};
const route = (sensor = ""): Route => ({
  sensor,
  protocol: "TCP",
  host: "",
  port: null,
  topic: "",
});
const blank = (): Profile => ({
  service: "",
  environment: "demo",
  heartbeatSeconds: 20,
  dataSeconds: 20,
  brokers: "",
  group: "",
  sharedTopic: "",
  routes: [],
});
const sample = (): Profile => ({
  ...blank(),
  service: "stream-adapter",
  brokers: "127.0.0.1:29092",
  group: "demo-reader",
  sharedTopic: "demo.shared",
  routes: [
    { ...route("S-01"), host: "192.0.2.10", port: 4001 },
    {
      ...route("S-02"),
      protocol: "UDP",
      host: "192.0.2.11",
      port: 4002,
      topic: "demo.sensor.02",
    },
  ],
});
function fromYaml(text: string): Profile {
  if (text.length > 100000) throw Error();
  const p = parse(text, { maxAliasCount: 0, uniqueKeys: true });
  const valid = (o: Record<string, unknown>, base: Record<string, unknown>) =>
    o &&
    Object.keys(o).every((k) => Object.hasOwn(base, k)) &&
    Object.keys(base).every((k) =>
      k === "port"
        ? o[k] === null || Number.isInteger(o[k])
        : typeof base[k] === typeof o[k],
    );
  if (
    !valid(p, blank()) ||
    !Array.isArray(p.routes) ||
    p.routes.length > 128 ||
    !p.routes.every((r: Route) => valid(r, route()))
  )
    throw Error();
  return p;
}
export function Integrations({
  config,
  services,
  allowed,
  refresh,
}: {
  config: Config;
  services: Service[];
  allowed: string;
  refresh: () => Promise<void>;
}) {
  const [base, reset] = useState(config),
    [index, choose] = useState(config.profiles.length ? 0 : -1),
    [p, set] = useState(config.profiles[0] || blank()),
    [busy, lock] = useState(false),
    [msg, say] = useState(""),
    [rows, report] = useState<Row[]>([]),
    [dirty, mark] = useState(false);
  const loaded = services.filter(
    (s) => s.environment === p.environment && s.service === p.service,
  );
  const seen = new Set(loaded.flatMap((s) => s.flows.map((f) => f.sensorId)));
  const count = new Set(
    (p.routes.length
      ? p.routes.map((r) => r.topic || p.sharedTopic)
      : [p.sharedTopic]
    ).filter(Boolean),
  ).size;
  function update(partial: Partial<Profile>) {
    set({ ...p, ...partial });
    mark(true);
    say("");
    report([]);
  }
  function replace(i: number, part: Partial<Route>) {
    update({
      routes: p.routes.map((r, j) => (j === i ? { ...r, ...part } : r)),
    });
  }
  function load(i: number, profile: Profile) {
    if (dirty && !confirm("Discard unsaved changes?")) return;
    choose(i);
    set(profile);
    mark(false);
    report([]);
    say("");
  }
  function field(
    key: "service" | "environment" | "brokers" | "group" | "sharedTopic",
    title: string,
    example: string,
  ) {
    return (
      <label>
        {title}
        <input
          placeholder={example}
          value={p[key]}
          onChange={(e) => update({ [key]: e.target.value.trim() })}
        />
      </label>
    );
  }
  async function send(mode: "save" | "delete" | "read") {
    if (
      mode === "delete" &&
      !confirm(
        "Remove this monitoring profile? The adapter and its issue history will stay unchanged.",
      )
    )
      return;
    lock(true);
    say("");
    report([]);
    try {
      const profiles = base.profiles.slice();
      const id = index < 0 ? profiles.length : index;
      if (mode === "delete") profiles.splice(index, 1);
      else profiles[id] = p;
      const read = mode === "read";
      const res = await fetch(read ? "/api/kafka/report" : "/api/profiles", {
        method: read ? "POST" : "PUT",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(read ? p : { revision: base.revision, profiles }),
      });
      if (!res.ok) {
        const reason = await res.text();
        say(
          reason.startsWith("{")
            ? "Review the input fields and retry."
            : reason,
        );
        return;
      }
      if (read) {
        report(await res.json());
        say("Kafka snapshot · " + new Date().toLocaleTimeString());
        return;
      }
      const next: Config = await res.json();
      reset(next);
      mark(false);
      const target = mode === "delete" ? (next.profiles.length ? 0 : -1) : id;
      choose(target);
      set(next.profiles[target] || blank());
      say(
        mode === "delete"
          ? "Profile removed"
          : "Saved · monitoring rules applied",
      );
      await refresh();
    } catch {
      say("Request failed. Check the collector.");
    } finally {
      lock(false);
    }
  }
  function exportYaml() {
    const a = document.createElement("a");
    a.download = "sentmonitor-profile.yml";
    a.href = URL.createObjectURL(new Blob([stringify(p)]));
    a.click();
    setTimeout(() => URL.revokeObjectURL(a.href), 5000);
  }
  return (
    <div className="integrations">
      <div className="heading">
        <h1>Integrations</h1>
        <button className="right" onClick={() => load(-1, blank())}>
          <Plus />
          New profile
        </button>
      </div>
      <p>
        Map sensors and topics to an SDK service. Changes apply to monitoring
        only.
      </p>
      <fieldset disabled={busy}>
        <div className="line wrap toolbar">
          <select
            aria-label="Saved profile"
            value={index}
            onChange={(e) => {
              const n = Number(e.target.value);
              load(n, base.profiles[n] || blank());
            }}
          >
            <option value={-1}>Unsaved profile</option>
            {base.profiles.map((s, i) => (
              <option key={i} value={i}>
                {s.environment} / {s.service}
              </option>
            ))}
          </select>
          <button onClick={() => load(-1, sample())}>Load Kafka demo</button>
          <label className="file">
            <Upload size={15} />
            Import YAML
            <input
              type="file"
              accept=".yml,.yaml"
              onChange={async (e) => {
                const file = e.target.files?.[0];
                e.target.value = "";
                if (!file) return;
                try {
                  const incoming = fromYaml(await file.text());
                  load(-1, incoming);
                } catch {
                  say(
                    "Use the SentMonitor profile format. Export the Kafka demo for a template.",
                  );
                }
              }}
            />
          </label>
          <button onClick={exportYaml}>
            <Download />
            Export YAML
          </button>
        </div>
        <small>
          Import only SentMonitor profiles. Keep application secrets out of this
          file.
        </small>
        <section>
          <div className="heading">
            <h2>Service</h2>
            <span className={loaded.length ? "live" : ""}>
              {loaded.length} registered instances
            </span>
          </div>
          <div className="fields">
            {field("environment", "Environment", "demo")}
            {field("service", "Service ID", "stream-adapter")}
            {(["heartbeatSeconds", "dataSeconds"] as const).map((k, i) => (
              <label key={k}>
                {i ? "Data timeout (s)" : "Heartbeat timeout (s)"}
                <input
                  type="number"
                  min={i ? 1 : 10}
                  max={i ? 86400 : 3600}
                  value={p[k] || ""}
                  onChange={(e) => update({ [k]: Number(e.target.value) })}
                />
              </label>
            ))}
          </div>
          {!!services.length && (
            <div className="line wrap">
              <small>Load SDK settings</small>
              {services.map((s, i) => (
                <button
                  key={i}
                  onClick={() => {
                    const match = base.profiles.findIndex(
                      (x) =>
                        x.service === s.service &&
                        x.environment === s.environment,
                    );
                    const current = base.profiles[match] || {
                      ...blank(),
                      service: s.service,
                      environment: s.environment,
                    };
                    const extra = s.flows
                      .filter(
                        (f) =>
                          !current.routes.some((r) => r.sensor === f.sensorId),
                      )
                      .map(
                        (f) =>
                          s.mappings?.find((r) => r.sensor === f.sensorId) ||
                          route(f.sensorId),
                      );
                    load(match, {
                      ...current,
                      routes: [...current.routes, ...extra].slice(0, 128),
                    });
                  }}
                >
                  {s.environment} / {s.service}
                </button>
              ))}
            </div>
          )}
        </section>
        <section>
          <div className="heading">
            <h2>Kafka</h2>
            <small>{count} distinct topics</small>
          </div>
          <div className="fields kafka">
            {field("brokers", "Bootstrap servers", "Optional · host:port")}
            {field("group", "Consumer group", "Optional")}
            {field("sharedTopic", "Default topic", "Optional · demo.shared")}
          </div>
          <small>
            Live reads use the collector’s allowed PLAINTEXT brokers (
            {allowed || "disabled"}). Leave blank to map topics without a
            connection.
          </small>
        </section>
        <section>
          <div className="heading">
            <h2>Sensor mappings</h2>
            <button
              className="right"
              disabled={!seen.size}
              onClick={() =>
                update({
                  routes: [
                    ...p.routes,
                    ...[...seen]
                      .filter((id) => !p.routes.some((r) => r.sensor === id))
                      .map(
                        (id) =>
                          loaded
                            .flatMap((s) => s.mappings || [])
                            .find((r) => r.sensor === id) || route(id),
                      ),
                  ].slice(0, 128),
                })
              }
            >
              Add SDK sensors
            </button>
            <button
              onClick={() => update({ routes: [...p.routes, route()] })}
              disabled={p.routes.length >= 128}
            >
              <Plus />
              Add row
            </button>
          </div>
          <p>
            Leave a topic empty to inherit the default. Addresses are labels for
            SDK observations. No direct device connections.
          </p>
          {!p.routes.length && (
            <button
              onClick={() =>
                update({
                  routes: Array.from({ length: 15 }, (_, i) =>
                    route("S-" + String(i + 1).padStart(2, "0")),
                  ),
                })
              }
            >
              Create 15 sensor rows
            </button>
          )}
          {p.routes.length > 0 && (
            <div className="mappings">
              {p.routes.map((r, i) => (
                <div key={i} className="mapping">
                  <label>
                    Sensor ID
                    <input
                      value={r.sensor}
                      placeholder="S-01"
                      onChange={(e) =>
                        replace(i, { sensor: e.target.value.trim() })
                      }
                    />
                  </label>
                  <label>
                    Protocol
                    <select
                      value={r.protocol}
                      onChange={(e) => replace(i, { protocol: e.target.value })}
                    >
                      <option>TCP</option>
                      <option>UDP</option>
                    </select>
                  </label>
                  <label>
                    Host / IP
                    <input
                      value={r.host}
                      placeholder="Optional"
                      onChange={(e) =>
                        replace(i, { host: e.target.value.trim() })
                      }
                    />
                  </label>
                  <label>
                    Port
                    <input
                      type="number"
                      min={1}
                      max={65535}
                      value={r.port ?? ""}
                      onChange={(e) =>
                        replace(i, {
                          port: e.target.value ? Number(e.target.value) : null,
                        })
                      }
                    />
                  </label>
                  <label>
                    Topic override
                    <input
                      value={r.topic}
                      placeholder={p.sharedTopic || "No default"}
                      onChange={(e) =>
                        replace(i, { topic: e.target.value.trim() })
                      }
                    />
                  </label>
                  <button
                    aria-label={"Remove row " + (i + 1)}
                    onClick={() =>
                      update({ routes: p.routes.filter((_, j) => j !== i) })
                    }
                  >
                    <Trash2 />
                  </button>
                </div>
              ))}
            </div>
          )}
        </section>
        {rows.length > 0 && (
          <section className="table">
            <table>
              <thead>
                <tr>
                  <th>Topic</th>
                  <th>Partitions</th>
                  <th>End offset sum</th>
                  <th>Group lag</th>
                </tr>
              </thead>
              <tbody>
                {rows.map((r) => (
                  <tr key={r.topic}>
                    <td>{r.topic}</td>
                    <td>{r.partitions}</td>
                    <td>{r.endOffset}</td>
                    <td>{r.lag ?? "Unknown"}</td>
                  </tr>
                ))}
              </tbody>
            </table>
            <small>
              Unknown means no complete set of committed offsets. Lag does not
              confirm processing.
            </small>
          </section>
        )}
        <div className="actions line wrap">
          {index >= 0 && (
            <button onClick={() => send("delete")}>
              <Trash2 />
              Delete
            </button>
          )}
          <span role="status">
            {busy ? "Working…" : msg || (dirty ? "Unsaved changes" : "")}
          </span>
          {base.revision !== config.revision && (
            <button
              onClick={() => {
                if (confirm("Reload and discard edits?")) {
                  reset(config);
                  choose(-1);
                  set(blank());
                  mark(false);
                  report([]);
                  say("");
                }
              }}
            >
              <RefreshCw />
              Reload
            </button>
          )}
          <button
            className="right"
            disabled={!count || !allowed || p.brokers !== allowed}
            onClick={() => send("read")}
          >
            <Radio />
            Read Kafka
          </button>
          <button className="primary" onClick={() => send("save")}>
            <Save />
            Save profile
          </button>
        </div>
      </fieldset>
    </div>
  );
}
