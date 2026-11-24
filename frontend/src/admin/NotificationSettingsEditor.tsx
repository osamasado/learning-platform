import { useState, type FormEvent, type ReactNode } from "react";
import { adminApi } from "../api/admin";
import { ApiError } from "../api/client";
import type { NotificationSettings, TestEmailResult } from "../api/types";
import { ErrorState } from "../components/RequestState";

export type SettingsTab = "server" | "recipients" | "templates" | "delivery";

interface Props {
  initial: NotificationSettings;
  tab: SettingsTab;
}

function Panel({ id, tab, label, children }: { id: SettingsTab; tab: SettingsTab; label: string; children: ReactNode }) {
  return (
    <div role="tabpanel" id={`settings-panel-${id}`} aria-labelledby={`settings-tab-${id}`} aria-label={label}
      hidden={tab !== id} className="settings-panel">
      {children}
    </div>
  );
}

/**
 * The three settings tabs that are saved together (email server, recipients, delivery). All panels stay
 * mounted, so what is typed in one tab is not lost when switching to another before saving.
 */
export function NotificationSettingsEditor({ initial, tab }: Props) {
  const [saved, setSaved] = useState(initial);
  const [sender, setSender] = useState(initial.sender);
  const [workerEnabled, setWorkerEnabled] = useState(initial.workerEnabled);
  const [maxAttempts, setMaxAttempts] = useState(String(initial.maxAttempts));
  const [staffAddress, setStaffAddress] = useState(initial.staffAddress);
  const [fromAddress, setFromAddress] = useState(initial.fromAddress);
  const [fromName, setFromName] = useState(initial.fromName);
  const [host, setHost] = useState(initial.smtp.host);
  const [port, setPort] = useState(String(initial.smtp.port));
  const [username, setUsername] = useState(initial.smtp.username);
  const [auth, setAuth] = useState(initial.smtp.auth);
  const [startTls, setStartTls] = useState(initial.smtp.startTls);
  const [password, setPassword] = useState("");
  const [clearPassword, setClearPassword] = useState(false);
  const [typeEnabled, setTypeEnabled] = useState<Record<string, boolean>>(
    Object.fromEntries(initial.types.map((type) => [type.type, type.enabled])),
  );

  const [saving, setSaving] = useState(false);
  const [notice, setNotice] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const [testAddress, setTestAddress] = useState("");
  const [testing, setTesting] = useState(false);
  const [testResult, setTestResult] = useState<TestEmailResult | null>(null);
  const [testError, setTestError] = useState<string | null>(null);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setNotice(null);
    setError(null);
    setSaving(true);
    try {
      const result = await adminApi.saveNotificationSettings({
        sender,
        workerEnabled,
        maxAttempts: Number(maxAttempts),
        staffAddress,
        fromAddress,
        fromName,
        smtp: {
          host,
          port: Number(port),
          username,
          password: password === "" ? null : password,
          clearPassword,
          auth,
          startTls,
        },
        typeEnabled,
      });
      setSaved(result);
      setPassword("");
      setClearPassword(false);
      setNotice("Settings saved. They apply to the next notification run.");
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Something went wrong. Please try again.");
    } finally {
      setSaving(false);
    }
  }

  async function handleTestEmail() {
    setTestResult(null);
    setTestError(null);
    setTesting(true);
    try {
      setTestResult(await adminApi.sendTestEmail(testAddress.trim()));
    } catch (err) {
      setTestError(err instanceof ApiError ? err.message : "Something went wrong. Please try again.");
    } finally {
      setTesting(false);
    }
  }

  return (
    <form className="admin-form settings-form" onSubmit={handleSubmit} aria-label="Notification settings"
      hidden={tab === "templates"}>
      {saved.deliveryBlockedReason && (
        <p role="alert" className="error-state">
          Delivery is waiting for configuration: {saved.deliveryBlockedReason} Notifications stay pending until it is
          fixed.
        </p>
      )}

      <Panel id="server" tab={tab} label="Email server">
        <h2>Email server</h2>
        <div className="form-field">
          <label htmlFor="smtp-host">SMTP server host</label>
          <input id="smtp-host" value={host} onChange={(e) => setHost(e.target.value)} maxLength={255}
            autoComplete="off" />
        </div>
        <div className="form-field">
          <label htmlFor="smtp-port">Port</label>
          <input id="smtp-port" type="number" min={1} max={65535} value={port}
            onChange={(e) => setPort(e.target.value)} required />
        </div>
        <label className="settings-check">
          <input type="checkbox" checked={startTls} onChange={(e) => setStartTls(e.target.checked)} />
          Use STARTTLS (encrypt the connection)
        </label>
        <label className="settings-check">
          <input type="checkbox" checked={auth} onChange={(e) => setAuth(e.target.checked)} />
          The server requires a username and password
        </label>
        <div className="form-field">
          <label htmlFor="smtp-username">Username</label>
          <input id="smtp-username" value={username} onChange={(e) => setUsername(e.target.value)} maxLength={255}
            autoComplete="off" disabled={!auth} />
        </div>
        <div className="form-field">
          <label htmlFor="smtp-password">Password</label>
          <input id="smtp-password" type="password" value={password} onChange={(e) => setPassword(e.target.value)}
            autoComplete="new-password" disabled={!auth || !saved.encryptionConfigured || clearPassword}
            aria-describedby="smtp-password-hint" />
          <p id="smtp-password-hint" className="form-hint">
            {!saved.encryptionConfigured
              ? "The password cannot be saved here: the server has no encryption key (APP_SETTINGS_ENCRYPTION_KEY)."
              : saved.smtp.passwordSet
                ? "A password is saved. Leave this empty to keep it. It is never shown again."
                : "The password is stored encrypted and is never shown again."}
          </p>
        </div>
        {saved.smtp.passwordSet && (
          <label className="settings-check">
            <input type="checkbox" checked={clearPassword}
              onChange={(e) => { setClearPassword(e.target.checked); if (e.target.checked) setPassword(""); }} />
            Remove the saved password
          </label>
        )}
        <div className="form-field">
          <label htmlFor="from-address">Sender (from) address</label>
          <input id="from-address" type="email" value={fromAddress} onChange={(e) => setFromAddress(e.target.value)}
            maxLength={320} />
        </div>
        <div className="form-field">
          <label htmlFor="from-name">Sender name</label>
          <input id="from-name" value={fromName} onChange={(e) => setFromName(e.target.value)} maxLength={100} />
        </div>

        <fieldset className="settings-test">
          <legend>Send a test email</legend>
          <p className="form-hint">Uses the saved settings, so save your changes first.</p>
          <div className="form-field">
            <label htmlFor="test-address">Send the test to</label>
            <input id="test-address" type="email" value={testAddress} onChange={(e) => setTestAddress(e.target.value)} />
          </div>
          <div className="form-actions">
            <button type="button" className="button button--secondary" disabled={testing || !testAddress.trim()}
              onClick={() => void handleTestEmail()}>
              {testing ? "Sending…" : "Send test email"}
            </button>
          </div>
          {testResult && (
            testResult.ok
              ? <p role="status" className="success-state">{testResult.message}</p>
              : <ErrorState message={`The mail server rejected it: ${testResult.message}`} />
          )}
          {testError && <ErrorState message={testError} />}
        </fieldset>
      </Panel>

      <Panel id="recipients" tab={tab} label="Recipients">
        <h2>Recipients</h2>
        <div className="form-field">
          <label htmlFor="staff-address">Staff notification address(es)</label>
          <input id="staff-address" value={staffAddress} onChange={(e) => setStaffAddress(e.target.value)}
            maxLength={1000} aria-describedby="staff-address-hint" />
          <p id="staff-address-hint" className="form-hint">
            Separate several addresses with commas. This is where the notifications for staff go.
          </p>
        </div>
        <h3>Who receives what</h3>
        <ul className="settings-list">
          {saved.types.map((type) => (
            <li key={type.type}>
              <strong>{type.label}</strong>: {type.audience === "Staff" ? "the staff address above" : type.audience}
            </li>
          ))}
        </ul>
      </Panel>

      <Panel id="delivery" tab={tab} label="Delivery">
        <h2>Delivery</h2>
        <div className="form-field">
          <label htmlFor="sender">How notifications are delivered</label>
          <select id="sender" value={sender} onChange={(e) => setSender(e.target.value)}>
            <option value="log">Log only (nothing is emailed)</option>
            <option value="smtp">Send email through the SMTP server</option>
          </select>
        </div>
        <label className="settings-check">
          <input type="checkbox" checked={workerEnabled} onChange={(e) => setWorkerEnabled(e.target.checked)} />
          Delivery is switched on
        </label>
        <div className="form-field">
          <label htmlFor="max-attempts">Give up after this many failed attempts</label>
          <input id="max-attempts" type="number" min={1} max={20} value={maxAttempts}
            onChange={(e) => setMaxAttempts(e.target.value)} required />
        </div>
        <fieldset>
          <legend>Notification types</legend>
          {saved.types.map((type) => (
            <label key={type.type} className="settings-check">
              <input type="checkbox" checked={typeEnabled[type.type] ?? true}
                onChange={(e) => setTypeEnabled((prev) => ({ ...prev, [type.type]: e.target.checked }))} />
              Send “{type.label}” ({type.audience})
            </label>
          ))}
        </fieldset>
      </Panel>

      {notice && <p role="status" className="success-state">{notice}</p>}
      {error && <ErrorState message={error} />}
      <div className="form-actions">
        <button type="submit" className="button button--primary" disabled={saving}>
          {saving ? "Saving…" : "Save settings"}
        </button>
      </div>
    </form>
  );
}
