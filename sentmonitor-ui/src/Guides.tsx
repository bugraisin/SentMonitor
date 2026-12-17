import React, { useState } from "react";
import Markdown from "react-markdown";
import {
  Bot,
  BookOpen,
  FileCode2,
  Network,
  Copy,
  Download,
  Check,
} from "lucide-react";
import agent from "../../docs/LLM_INTEGRATION.md?raw";
import starter from "../../docs/SDK_INTEGRATION.md?raw";
import logs from "../../docs/AI_MIGRATION_GUIDE.md?raw";
import profiles from "../../docs/INTEGRATIONS.md?raw";
import "./guides.css";

const guides = [
  {
    name: "LLM integration",
    file: "LLM_INTEGRATION.md",
    body: agent,
    icon: Bot,
    help: "Give this single file to the coding assistant inside your application repository. It includes setup, sensor mapping, verification and rollback instructions.",
  },
  {
    name: "Spring Boot SDK",
    file: "SDK_INTEGRATION.md",
    body: starter,
    icon: BookOpen,
    help: "Add the starter, enable telemetry and check your first service heartbeat.",
  },
  {
    name: "Logging migration",
    file: "AI_MIGRATION_GUIDE.md",
    body: logs,
    icon: FileCode2,
    help: "Use this focused prompt to standardize existing Log4j2 statements without changing business logic.",
  },
  {
    name: "Profiles & Kafka",
    file: "INTEGRATIONS.md",
    body: profiles,
    icon: Network,
    help: "Configure monitoring profiles and reproduce the local Kafka test.",
  },
];

export function Guides() {
  const [selected, choose] = useState(0);
  const [status, notice] = useState("");
  const [raw, source] = useState(false);
  const guide = guides[selected];
  function show(i: number) {
    choose(i);
    notice("");
    source(false);
  }
  async function copy() {
    try {
      await navigator.clipboard.writeText(guide.body);
      notice("Markdown copied");
    } catch {
      source(true);
      notice(
        "Clipboard unavailable. Select the source below or download the file.",
      );
    }
  }
  function download() {
    const link = document.createElement("a");
    link.href = URL.createObjectURL(
      new Blob([guide.body], { type: "text/markdown;charset=utf-8" }),
    );
    link.download = guide.file;
    link.click();
    setTimeout(() => URL.revokeObjectURL(link.href), 5000);
  }
  return (
    <div className="guides">
      <h1>Guides</h1>
      <p>
        Local documentation and instructions for your coding assistant. No
        application data is included.
      </p>
      <div className="guide-list">
        {guides.map(({ name, icon: Icon }, i) => (
          <button
            key={name}
            aria-pressed={selected === i}
            onClick={() => show(i)}
          >
            <Icon />
            {name}
          </button>
        ))}
      </div>
      <section>
        <div className="guide-tools line wrap">
          <code>{guide.file}</code>
          <button className="right" onClick={() => source(!raw)}>
            {raw ? "Preview" : "Source"}
          </button>
          <button onClick={download}>
            <Download />
            Download .md
          </button>
          <button className="primary" onClick={copy}>
            {status === "Markdown copied" ? <Check /> : <Copy />}Copy Markdown
          </button>
        </div>
        <div className="guide-note">
          {guide.help}
          {status && <small role="status">{status}</small>}
        </div>
        {raw ? (
          <textarea
            aria-label="Markdown source"
            readOnly
            value={guide.body}
            onFocus={(e) => e.target.select()}
          />
        ) : (
          <div className="prose" key={guide.file}>
            <Markdown
              components={{
                a: ({ href, children }) => {
                  const id = guides.findIndex((g) => g.file === href);
                  return id < 0 ? (
                    <span>{children}</span>
                  ) : (
                    <button
                      onClick={() => {
                        show(id);
                        window.scrollTo(0, 0);
                      }}
                    >
                      {children}
                    </button>
                  );
                },
              }}
            >
              {guide.body}
            </Markdown>
          </div>
        )}
      </section>
    </div>
  );
}
