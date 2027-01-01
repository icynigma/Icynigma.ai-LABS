import React, { useEffect, useState } from "react";
import {
  ArrowLeft,
  ArrowRight,
  Fingerprint,
  ShieldCheck,
  Sparkles,
  UserRound
} from "lucide-react";

export function normalizeLocalProfileHandle(value: string): string | null {
  const handle = value.trim().toLowerCase();
  return handle.length > 0 && handle.length <= 48 ? handle : null;
}

export const LoginView: React.FC<{
  currentHandle: string;
  onActivateProfile: (handle: string) => void;
  onContinue: () => void;
}> = ({ currentHandle, onActivateProfile, onContinue }) => {
  const [handleInput, setHandleInput] = useState(currentHandle);
  const [error, setError] = useState("");

  useEffect(() => {
    setHandleInput(currentHandle);
  }, [currentHandle]);

  const activateProfile = (handle: string) => {
    const normalized = normalizeLocalProfileHandle(handle);
    if (!normalized) {
      setError("Enter a profile name with 1-48 characters.");
      return;
    }
    setError("");
    onActivateProfile(normalized);
  };

  return (
    <div className="h-full overflow-y-auto p-4 sm:p-6 safe-top safe-bottom">
      <main className="mx-auto flex min-h-full w-full max-w-5xl flex-col justify-center gap-5 py-4">
        <button
          type="button"
          onClick={onContinue}
          className="flex min-h-[44px] w-fit items-center gap-2 rounded-xl px-3 text-sm font-semibold transition-colors hover:bg-[var(--surface-elevated)]"
          style={{ color: "var(--text-secondary)" }}
          data-testid="login-back"
        >
          <ArrowLeft className="h-4 w-4" />
          Back to workspace
        </button>

        <div className="grid items-stretch gap-5 lg:grid-cols-[1.05fr_0.95fr]">
          <section
            className="obsidian-glass-panel relative flex min-h-[360px] flex-col justify-between overflow-hidden rounded-[28px] p-6 sm:p-9"
            aria-label="Icynigma local profile sign-in"
          >
            <div
              aria-hidden="true"
              className="pointer-events-none absolute -right-24 -top-24 h-80 w-80 rounded-full opacity-50 blur-3xl"
              style={{ background: "radial-gradient(circle, var(--primary), transparent 68%)" }}
            />
            <div className="relative">
              <div
                className="flex h-12 w-12 items-center justify-center rounded-2xl text-sm font-black tracking-widest"
                style={{
                  background: "var(--primary)",
                  color: "var(--primary-fg)",
                  boxShadow: "0 0 34px color-mix(in srgb, var(--primary) 35%, transparent)"
                }}
              >
                IA
              </div>
              <p
                className="mt-7 text-xs font-bold uppercase tracking-[0.24em]"
                style={{ color: "var(--primary)" }}
              >
                Icynigma / Local identity
              </p>
              <h1
                className="mt-3 max-w-lg text-4xl font-black leading-[1.02] tracking-tight sm:text-5xl"
                style={{ color: "var(--text-primary)" }}
              >
                Your space.
                <br />
                Your signal.
              </h1>
              <p className="mt-4 max-w-md text-sm leading-6 sm:text-base" style={{ color: "var(--text-secondary)" }}>
                Step back into a familiar workspace, or start a fresh local profile. Your browser keeps each profile’s
                conversations and memory separate.
              </p>
            </div>

            <div className="relative mt-10 grid grid-cols-2 gap-3">
              <div
                className="rounded-2xl border p-3.5"
                style={{ background: "var(--surface-overlay)", borderColor: "var(--border)" }}
              >
                <Fingerprint className="h-5 w-5" style={{ color: "var(--primary)" }} />
                <p className="mt-2 text-xs font-bold" style={{ color: "var(--text-primary)" }}>On-device identity</p>
                <p className="mt-1 text-[11px]" style={{ color: "var(--text-muted)" }}>No password or server required</p>
              </div>
              <div
                className="rounded-2xl border p-3.5"
                style={{ background: "var(--surface-overlay)", borderColor: "var(--border)" }}
              >
                <ShieldCheck className="h-5 w-5" style={{ color: "var(--positive)" }} />
                <p className="mt-2 text-xs font-bold" style={{ color: "var(--text-primary)" }}>Browser-local data</p>
                <p className="mt-1 text-[11px]" style={{ color: "var(--text-muted)" }}>Profiles are not cloud accounts</p>
              </div>
            </div>
          </section>

          <section className="obsidian-glass-panel flex flex-col justify-center rounded-[28px] p-5 sm:p-8">
            <div
              className="flex h-11 w-11 items-center justify-center rounded-2xl"
              style={{ background: "var(--surface-elevated)", color: "var(--primary)" }}
            >
              <UserRound className="h-5 w-5" />
            </div>
            <h2 className="mt-5 text-2xl font-bold" style={{ color: "var(--text-primary)" }}>
              Choose your profile
            </h2>
            <p className="mt-2 text-sm leading-5" style={{ color: "var(--text-secondary)" }}>
              Enter the local profile name you use in this browser. New names start with a clean workspace.
            </p>

            <form
              className="mt-6 space-y-3"
              onSubmit={(event) => {
                event.preventDefault();
                activateProfile(handleInput);
              }}
            >
              <label htmlFor="local-profile-handle" className="block text-xs font-semibold" style={{ color: "var(--text-secondary)" }}>
                Local profile name
              </label>
              <div
                className="flex min-h-[52px] items-center gap-2 rounded-2xl border px-3.5 focus-within:border-[var(--primary)]"
                style={{ borderColor: "var(--border-bright)", background: "var(--surface-elevated)" }}
              >
                <span className="select-none text-sm font-bold" style={{ color: "var(--primary)" }}>@</span>
                <input
                  id="local-profile-handle"
                  type="text"
                  value={handleInput}
                  maxLength={64}
                  autoComplete="username"
                  placeholder="your-name"
                  onChange={(event) => {
                    setHandleInput(event.target.value);
                    if (error) setError("");
                  }}
                  className="min-w-0 flex-1 bg-transparent text-base outline-none"
                  style={{ color: "var(--text-primary)" }}
                  aria-invalid={Boolean(error)}
                  aria-describedby={error ? "profile-handle-error" : "profile-handle-help"}
                  data-testid="login-profile-input"
                />
              </div>
              {error ? (
                <p id="profile-handle-error" role="alert" className="text-xs" style={{ color: "var(--danger)" }}>
                  {error}
                </p>
              ) : (
                <p id="profile-handle-help" className="text-[11px]" style={{ color: "var(--text-muted)" }}>
                  Up to 48 characters. Names are saved only in this browser.
                </p>
              )}
              <button
                type="submit"
                className="flex min-h-[50px] w-full items-center justify-center gap-2 rounded-2xl px-4 text-sm font-bold transition-transform hover:-translate-y-0.5"
                style={{ background: "var(--primary)", color: "var(--primary-fg)" }}
                data-testid="login-activate-profile"
              >
                <Sparkles className="h-4 w-4" />
                Enter profile
                <ArrowRight className="h-4 w-4" />
              </button>
            </form>

            <div className="my-5 flex items-center gap-3">
              <div className="h-px flex-1" style={{ background: "var(--border)" }} />
              <span className="text-[10px] font-bold uppercase tracking-widest" style={{ color: "var(--text-muted)" }}>
                or
              </span>
              <div className="h-px flex-1" style={{ background: "var(--border)" }} />
            </div>

            <button
              type="button"
              onClick={() => activateProfile("guest")}
              className="min-h-[48px] w-full rounded-2xl border px-4 text-sm font-semibold transition-colors hover:bg-[var(--surface-elevated)]"
              style={{ borderColor: "var(--border-bright)", color: "var(--text-primary)" }}
              data-testid="login-continue-guest"
            >
              Continue as guest
            </button>

            <p className="mt-5 rounded-xl border p-3 text-[11px] leading-5"
              style={{ borderColor: "var(--border)", background: "var(--surface-overlay)", color: "var(--text-muted)" }}
            >
              Web profiles are local browser identities, not secure accounts. Google/Firebase cloud sign-in is not
              configured in the web edition.
            </p>

            <p className="mt-4 text-center text-[11px]" style={{ color: "var(--text-muted)" }}>
              Current profile: <span style={{ color: "var(--primary)" }}>@{currentHandle}</span>
            </p>
          </section>
        </div>
      </main>
    </div>
  );
};
