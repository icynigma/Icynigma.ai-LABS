import React, { useState } from "react";
import { Bookmark, Pin, Plus, Trash2, Sparkles } from "lucide-react";
import type { MemoryFact, PromptTemplate, TemplateCategory } from "../core/types";

export const MemoryTemplatesView: React.FC<{
  memories: MemoryFact[];
  templates: PromptTemplate[];
  onAddMemory: (input: { title: string; content: string; category: string; isPinned: boolean }) => void;
  onTogglePinMemory: (id: string) => void;
  onDeleteMemory: (id: string) => void;
  onAddTemplate: (input: { title: string; category: TemplateCategory; content: string }) => void;
  onDeleteTemplate: (id: string) => void;
  onUseTemplate: (content: string) => void;
}> = ({
  memories,
  templates,
  onAddMemory,
  onTogglePinMemory,
  onDeleteMemory,
  onAddTemplate,
  onDeleteTemplate,
  onUseTemplate
}) => {
  const [memTitle, setMemTitle] = useState("");
  const [memContent, setMemContent] = useState("");
  const [memCat, setMemCat] = useState("Preference");
  const [tplTitle, setTplTitle] = useState("");
  const [tplCat, setTplCat] = useState<TemplateCategory>("Coding");
  const [tplContent, setTplContent] = useState("");

  return (
    <div className="h-full overflow-y-auto p-3 sm:p-5 max-w-6xl mx-auto w-full">
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4 items-start">
        {/* Vault Memory Column */}
        <section className="glass-panel rounded-2xl p-4 space-y-3">
          <div className="flex items-center justify-between">
            <h2 className="text-sm font-bold flex items-center gap-2" style={{ color: "var(--primary)" }}>
              <Pin className="w-4 h-4" /> Vault Memories ({memories.length})
            </h2>
          </div>
          <form
            onSubmit={(e) => {
              e.preventDefault();
              if (!memTitle.trim() || !memContent.trim()) return;
              onAddMemory({ title: memTitle.trim(), content: memContent.trim(), category: memCat, isPinned: true });
              setMemTitle("");
              setMemContent("");
            }}
            className="space-y-2"
          >
            <div className="flex gap-2">
              <input
                value={memTitle}
                onChange={(e) => setMemTitle(e.target.value)}
                placeholder="Memory title"
                className="flex-1 rounded-xl border bg-transparent px-3 py-2 text-sm min-h-[44px]"
                style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
              />
              <select
                value={memCat}
                onChange={(e) => setMemCat(e.target.value)}
                className="rounded-xl border px-2 text-xs min-h-[44px]"
                style={{ background: "var(--surface-elevated)", borderColor: "var(--border)", color: "var(--text-primary)" }}
              >
                {["Preference", "Profile", "Knowledge", "Vault"].map((c) => (
                  <option key={c} value={c}>{c}</option>
                ))}
              </select>
            </div>
            <textarea
              value={memContent}
              onChange={(e) => setMemContent(e.target.value)}
              placeholder="Fact the Mistral & Firebase agents should recall..."
              rows={2}
              className="w-full rounded-xl border bg-transparent px-3 py-2 text-sm"
              style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
            />
            <button
              type="submit"
              className="px-4 py-2 rounded-xl text-xs font-semibold flex items-center gap-1.5 min-h-[44px]"
              style={{ background: "var(--primary)", color: "var(--primary-fg)" }}
            >
              <Plus className="w-4 h-4" /> Remember Fact
            </button>
          </form>

          {memories.length === 0 ? (
            <p className="text-xs py-4 text-center" style={{ color: "var(--text-secondary)" }}>
              No saved memories yet. Agents can also call <code>memory_remember</code> autonomously during chat.
            </p>
          ) : (
            <div className="space-y-2">
              {memories.map((m) => (
                <div
                  key={m.id}
                  className="rounded-xl border p-3 flex items-start justify-between gap-2"
                  style={{ background: "var(--surface-elevated)", borderColor: m.isPinned ? "var(--primary)" : "var(--border)" }}
                >
                  <div className="min-w-0">
                    <div className="text-xs font-semibold flex items-center gap-1.5">
                      <span className="uppercase text-[10px]" style={{ color: "var(--tertiary)" }}>{m.category}</span>
                      <span>{m.title}</span>
                    </div>
                    <p className="text-xs mt-1 whitespace-pre-wrap" style={{ color: "var(--text-secondary)" }}>{m.content}</p>
                  </div>
                  <div className="flex items-center shrink-0">
                    <button
                      type="button"
                      onClick={() => onTogglePinMemory(m.id)}
                      aria-label="Toggle pin memory"
                      className="p-2 rounded-lg min-w-[44px] min-h-[44px] flex items-center justify-center"
                      style={{ color: m.isPinned ? "var(--primary)" : "var(--text-secondary)" }}
                    >
                      <Pin className="w-4 h-4" />
                    </button>
                    <button
                      type="button"
                      onClick={() => onDeleteMemory(m.id)}
                      aria-label="Delete memory"
                      className="p-2 rounded-lg min-w-[44px] min-h-[44px] flex items-center justify-center"
                      style={{ color: "var(--danger)" }}
                    >
                      <Trash2 className="w-4 h-4" />
                    </button>
                  </div>
                </div>
              ))}
            </div>
          )}
        </section>

        {/* Prompt Templates Column */}
        <section className="glass-panel rounded-2xl p-4 space-y-3">
          <h2 className="text-sm font-bold flex items-center gap-2" style={{ color: "var(--primary)" }}>
            <Bookmark className="w-4 h-4" /> Prompt Templates ({templates.length})
          </h2>
          <form
            onSubmit={(e) => {
              e.preventDefault();
              if (!tplTitle.trim() || !tplContent.trim()) return;
              onAddTemplate({ title: tplTitle.trim(), category: tplCat, content: tplContent.trim() });
              setTplTitle("");
              setTplContent("");
            }}
            className="space-y-2"
          >
            <div className="flex gap-2">
              <input
                value={tplTitle}
                onChange={(e) => setTplTitle(e.target.value)}
                placeholder="Template title"
                className="flex-1 rounded-xl border bg-transparent px-3 py-2 text-sm min-h-[44px]"
                style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
              />
              <select
                value={tplCat}
                onChange={(e) => setTplCat(e.target.value as TemplateCategory)}
                className="rounded-xl border px-2 text-xs min-h-[44px]"
                style={{ background: "var(--surface-elevated)", borderColor: "var(--border)", color: "var(--text-primary)" }}
              >
                {(["Coding", "Writing", "Strategy", "Creative", "Custom"] as TemplateCategory[]).map((c) => (
                  <option key={c} value={c}>{c}</option>
                ))}
              </select>
            </div>
            <textarea
              value={tplContent}
              onChange={(e) => setTplContent(e.target.value)}
              placeholder="Reusable prompt with [placeholders]..."
              rows={2}
              className="w-full rounded-xl border bg-transparent px-3 py-2 text-sm"
              style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
            />
            <button
              type="submit"
              className="px-4 py-2 rounded-xl text-xs font-semibold flex items-center gap-1.5 min-h-[44px]"
              style={{ background: "var(--primary)", color: "var(--primary-fg)" }}
            >
              <Plus className="w-4 h-4" /> Save Template
            </button>
          </form>

          <div className="space-y-2">
            {templates.map((t) => (
              <div
                key={t.id}
                className="rounded-xl border p-3 space-y-2"
                style={{ background: "var(--surface-elevated)", borderColor: "var(--border)" }}
              >
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <span className="text-[10px] uppercase font-bold" style={{ color: "var(--tertiary)" }}>{t.category}</span>
                    <div className="text-xs font-semibold">{t.title}</div>
                  </div>
                  <div className="flex items-center">
                    <button
                      type="button"
                      onClick={() => onUseTemplate(t.content)}
                      className="px-3 py-1.5 rounded-lg text-xs font-semibold flex items-center gap-1 min-h-[44px]"
                      style={{ color: "var(--primary)" }}
                    >
                      <Sparkles className="w-3.5 h-3.5" /> Use
                    </button>
                    <button
                      type="button"
                      onClick={() => onDeleteTemplate(t.id)}
                      aria-label="Delete template"
                      className="p-2 rounded-lg min-w-[44px] min-h-[44px] flex items-center justify-center"
                      style={{ color: "var(--danger)" }}
                    >
                      <Trash2 className="w-4 h-4" />
                    </button>
                  </div>
                </div>
                <p className="text-xs whitespace-pre-wrap" style={{ color: "var(--text-secondary)" }}>{t.content}</p>
              </div>
            ))}
          </div>
        </section>
      </div>
    </div>
  );
};
