import { useRef, useState, type KeyboardEvent } from "react";
import { adminApi } from "../api/admin";
import { useFetch } from "../api/useFetch";
import { ErrorState, LoadingState } from "../components/RequestState";
import { NotificationSettingsEditor, type SettingsTab } from "./NotificationSettingsEditor";
import { NotificationTemplatesEditor } from "./NotificationTemplatesEditor";

const tabs: { id: SettingsTab; label: string }[] = [
  { id: "server", label: "Email server" },
  { id: "recipients", label: "Recipients" },
  { id: "templates", label: "Templates" },
  { id: "delivery", label: "Delivery" },
];

export function AdminSettingsPage() {
  const { data: settings, error, loading } = useFetch(() => adminApi.getNotificationSettings(), []);
  const [tab, setTab] = useState<SettingsTab>("server");
  const tabRefs = useRef<Record<string, HTMLButtonElement | null>>({});

  function handleKeyDown(event: KeyboardEvent, index: number) {
    const step = event.key === "ArrowRight" ? 1 : event.key === "ArrowLeft" ? -1 : 0;
    if (step === 0) return;
    event.preventDefault();
    const next = tabs[(index + step + tabs.length) % tabs.length];
    setTab(next.id);
    tabRefs.current[next.id]?.focus();
  }

  return (
    <section>
      <h1>Settings</h1>
      <p className="form-hint">Email and notification settings. Saved values replace the server defaults.</p>

      {loading && <LoadingState label="Loading settings…" />}
      {error && <ErrorState message={error} />}

      {settings && (
        <>
          <div role="tablist" aria-label="Settings sections" className="settings-tabs">
            {tabs.map((item, index) => (
              <button key={item.id} type="button" role="tab" id={`settings-tab-${item.id}`}
                ref={(element) => { tabRefs.current[item.id] = element; }}
                aria-selected={tab === item.id} aria-controls={`settings-panel-${item.id}`}
                tabIndex={tab === item.id ? 0 : -1} onClick={() => setTab(item.id)}
                onKeyDown={(event) => handleKeyDown(event, index)}>
                {item.label}
              </button>
            ))}
          </div>

          <NotificationSettingsEditor initial={settings} tab={tab} />
          <div role="tabpanel" id="settings-panel-templates" aria-labelledby="settings-tab-templates"
            hidden={tab !== "templates"} className="settings-panel">
            {tab === "templates" && <NotificationTemplatesEditor />}
          </div>
        </>
      )}
    </section>
  );
}
