import React, { useState } from "react";
import { Check, Copy, Plus, X } from "lucide-react";
import "./connect.css";

const dependency = `<dependency>
    <groupId>io.github.bugraisin</groupId>
    <artifactId>sentmonitor-spring-boot-starter</artifactId>
    <version>1.0.0-local</version>
</dependency>`;

function Snippet({ label, value }: { label: string; value: string }) {
  const [message, show] = useState("Copy");
  return (
    <div className="snippet">
      <div className="line">
        <b>{label}</b>
        <button
          className="right"
          onClick={async () => {
            try {
              await navigator.clipboard.writeText(value);
              show("Copied");
            } catch {
              show("Select text below");
            }
            setTimeout(() => show("Copy"), 1800);
          }}
        >
          <Copy />
          {message}
        </button>
      </div>
      <pre>{value}</pre>
    </div>
  );
}

type Instance = {
  service: string;
  instance: string;
  environment: string;
  seen: number;
  heartbeatSeconds: number;
};
const id = (s: Instance) =>
  JSON.stringify([s.environment, s.service, s.instance]);
export function Connect({
  services,
  now,
}: {
  services: Instance[];
  now: number;
}) {
  const [initial, set] = useState<Set<string> | null>(() =>
    services.length ? null : new Set<string>(),
  );
  const [name, change] = useState("");
  const [source, pick] = useState("");
  const [url, address] = useState(window.location.origin);
  const [shared, topic] = useState("");
  const active = services.filter(
    (s) => now - s.seen <= s.heartbeatSeconds * 1000,
  );
  const detected = active.filter((s) =>
    name ? s.service === name : !initial?.has(id(s)),
  );
  const valid =
    /^https?:\/\/[a-zA-Z0-9.-]+(:[0-9]{1,5})?$/.test(url) &&
    (!name || /^[\w.-]{1,128}$/.test(name)) &&
    (!source || /^[\w-]+(\.[\w-]+)*$/.test(source)) &&
    (!source || /^[\w.-]{0,249}$/.test(shared));
  const yaml = [
    "sentmonitor:",
    "  enabled: true",
    ...(url !== "http://127.0.0.1:8787" ? ['  server-url: "' + url + '"'] : []),
    ...(name ? ['  service-name: "' + name + '"'] : []),
    ...(source
      ? [
          "  sensors:",
          '    source: "' + source + '"',
          ...(shared ? ['    shared-topic: "' + shared + '"'] : []),
        ]
      : []),
  ].join("\n");
  return (
    <>
      <div className="heading">
        <h1>Services</h1>
        <button
          className="primary right"
          aria-expanded={!!initial}
          onClick={() => set(initial ? null : new Set(active.map(id)))}
        >
          {initial ? (
            <>
              <X />
              Close setup
            </>
          ) : (
            <>
              <Plus />
              Connect service
            </>
          )}
        </button>
      </div>
      {initial && (
        <section className="connect">
          <h2>Connect a Spring Boot service</h2>
          <p>
            Java 21 · Spring Boot 3.4 · Log4j2 Core. Connect a trusted local
            application. No monitoring profile is required.
          </p>
          <h3>1. Add the starter</h3>
          <Snippet label="pom.xml" value={dependency} />
          <small>
            The starter must be available in your Maven repository. For a local
            build, run <code>./mvnw install</code> in the SentMonitor project
            first.
          </small>
          <h3>2. Enable monitoring</h3>
          <div className="connect-fields">
            <label>
              Collector address
              <input
                value={url}
                onChange={(e) => address(e.target.value.trim())}
              />
            </label>
            <label>
              Service name override · optional
              <input
                placeholder="Uses spring.application.name"
                value={name}
                onChange={(e) => change(e.target.value.trim())}
              />
            </label>
          </div>
          <small>
            For a different host or container, use a reachable collector
            address. The local distribution listens on loopback only.
          </small>
          <details>
            <summary>Optional · reuse an existing sensor list</summary>
            <p>
              Read only the id, ip, port, protocol and topic fields from a
              selected list at startup. A missing protocol defaults to TCP.
              Per-sensor topics override the shared topic.
            </p>
            <div className="connect-fields">
              <label>
                List path
                <input
                  value={source}
                  onChange={(e) => pick(e.target.value.trim())}
                  placeholder="adapter.inputs"
                />
              </label>
              <label>
                Shared topic
                <input
                  disabled={!source}
                  value={shared}
                  onChange={(e) => topic(e.target.value.trim())}
                  placeholder="Optional"
                />
              </label>
            </div>
          </details>
          {valid ? (
            <Snippet label="application.yml" value={yaml} />
          ) : (
            <p role="alert">
              Check the URL, name and field paths. Use a base URL without a path
              or credentials.
            </p>
          )}
          <h3>3. Restart your application</h3>
          <div role="status">
            {detected.length ? (
              detected.map((s) => (
                <div className="line" key={id(s)}>
                  <Check size={16} />
                  Heartbeat received · {s.service} / {s.instance}
                </div>
              ))
            ) : (
              <p>
                Waiting for {name || "a new instance"} · Checking every 5
                seconds
              </p>
            )}
          </div>
          <small>
            Already running? Check the instance list below. Heartbeats confirm
            telemetry delivery. A WARN or ERROR verifies log capture.
          </small>
        </section>
      )}
    </>
  );
}
