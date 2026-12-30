import { useMemo, useState } from 'react';
import { Check, Copy, Download, FileCode } from 'lucide-react';
import { KOTLIN_PROJECT_FILES } from '../data/kotlinProject';
import { triggerJsonDownload, triggerTextDownload } from '../utils/storage';

interface KotlinExplorerProps {
  accentColor: string;
  onAccent: string;
  onNotify: (msg: string) => void;
}

const GROUPS = [
  'Manifest & Gradle',
  'OS Services',
  'Widgets & Icons',
  'Theme & Palette',
  'Data & Security',
  'ViewModel',
  'UI Screens',
] as const;

export function KotlinExplorer({ accentColor, onAccent, onNotify }: KotlinExplorerProps) {
  const [selectedId, setSelectedId] = useState(KOTLIN_PROJECT_FILES[0].id);
  const [copied, setCopied] = useState(false);

  const selectedFile = useMemo(
    () => KOTLIN_PROJECT_FILES.find((f) => f.id === selectedId) ?? KOTLIN_PROJECT_FILES[0],
    [selectedId]
  );

  const lines = useMemo(() => selectedFile.code.split('\n'), [selectedFile.code]);

  const handleCopy = () => {
    navigator.clipboard?.writeText(selectedFile.code);
    setCopied(true);
    onNotify(`Copied ${selectedFile.name}`);
    window.setTimeout(() => setCopied(false), 1400);
  };

  const handleDownloadBundle = () => {
    const bundle = {
      project: 'GridLaunch Phase 1',
      vendor: 'Teelee Interactives',
      architecture: 'Kotlin + MVVM + Jetpack Compose + Material 3',
      exportedAt: new Date().toISOString(),
      files: KOTLIN_PROJECT_FILES.map((f) => ({ path: f.path, content: f.code })),
    };
    triggerJsonDownload('gridlaunch-phase1-kotlin-blueprint.json', bundle);
    onNotify('Downloaded full Kotlin blueprint bundle');
  };

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h2 className="font-display text-2xl font-semibold tracking-tight text-zinc-900 dark:text-zinc-100">
            Kotlin + MVVM Android skeleton
          </h2>
          <p className="mt-1 max-w-2xl text-sm text-zinc-600 dark:text-zinc-400">
            Original, fast-compiling starter project by Teelee Interactives. Uses{' '}
            <span className="font-mono text-xs">SavedStateHandle</span>, Material 3 dynamic color hooks,{' '}
            <span className="font-mono text-xs">AndroidKeyStore</span>, and{' '}
            <span className="font-mono text-xs">BiometricPrompt</span> with zero forbidden services.
          </p>
        </div>
        <button
          type="button"
          onClick={handleDownloadBundle}
          className="flex h-10 shrink-0 items-center gap-2 rounded-xl px-4 text-xs font-medium whitespace-nowrap transition-opacity hover:opacity-90"
          style={{ backgroundColor: accentColor, color: onAccent }}
        >
          <Download className="h-4 w-4" aria-hidden="true" />
          <span>Download blueprint JSON</span>
        </button>
      </div>

      <div className="grid gap-5 lg:grid-cols-[270px_minmax(0,1fr)]">
        {/* File Tree */}
        <aside className="thin-scroll max-h-[680px] overflow-y-auto rounded-2xl border border-zinc-200 bg-white p-3 dark:border-zinc-800 dark:bg-zinc-950/70">
          {GROUPS.map((group) => {
            const files = KOTLIN_PROJECT_FILES.filter((f) => f.group === group);
            return (
              <div key={group} className="mb-4 last:mb-0">
                <div className="px-2.5 pb-1.5 text-[11px] font-medium text-zinc-500 dark:text-zinc-400">
                  {group}
                </div>
                <div className="space-y-0.5">
                  {files.map((file) => {
                    const active = file.id === selectedFile.id;
                    return (
                      <button
                        key={file.id}
                        type="button"
                        onClick={() => setSelectedId(file.id)}
                        className={`flex w-full items-center gap-2 rounded-lg px-2.5 py-2 text-left text-xs transition-colors ${
                          active
                            ? 'bg-zinc-900 font-medium text-zinc-50 dark:bg-zinc-100 dark:text-zinc-900'
                            : 'text-zinc-700 hover:bg-zinc-100 dark:text-zinc-300 dark:hover:bg-zinc-900'
                        }`}
                      >
                        <FileCode className="h-3.5 w-3.5 shrink-0 opacity-70" aria-hidden="true" />
                        <span className="truncate">{file.name}</span>
                      </button>
                    );
                  })}
                </div>
              </div>
            );
          })}
        </aside>

        {/* Code Viewer */}
        <section className="flex min-w-0 flex-col overflow-hidden rounded-2xl border border-zinc-200 bg-white dark:border-zinc-800 dark:bg-[#0d0e11]">
          <div className="flex flex-wrap items-center justify-between gap-3 border-b border-zinc-200 px-4 py-3 dark:border-zinc-800">
            <div className="min-w-0">
              <div className="truncate font-mono text-xs font-medium text-zinc-900 dark:text-zinc-100">
                {selectedFile.path}
              </div>
              <p className="mt-0.5 text-[11px] text-zinc-500 dark:text-zinc-400">
                {selectedFile.description}
              </p>
            </div>
            <div className="flex shrink-0 items-center gap-2">
              <button
                type="button"
                onClick={handleCopy}
                className="flex h-8 items-center gap-1.5 rounded-lg border border-zinc-300 px-3 text-[11px] font-medium text-zinc-700 hover:bg-zinc-100 dark:border-zinc-700 dark:text-zinc-300 dark:hover:bg-zinc-800"
              >
                {copied ? <Check className="h-3.5 w-3.5" /> : <Copy className="h-3.5 w-3.5" />}
                <span>{copied ? 'Copied' : 'Copy'}</span>
              </button>
              <button
                type="button"
                onClick={() => {
                  triggerTextDownload(selectedFile.name, selectedFile.code);
                  onNotify(`Downloaded ${selectedFile.name}`);
                }}
                className="flex h-8 items-center gap-1.5 rounded-lg border border-zinc-300 px-3 text-[11px] font-medium text-zinc-700 hover:bg-zinc-100 dark:border-zinc-700 dark:text-zinc-300 dark:hover:bg-zinc-800"
              >
                <Download className="h-3.5 w-3.5" aria-hidden="true" />
                <span>Save file</span>
              </button>
            </div>
          </div>

          <div className="thin-scroll max-h-[600px] overflow-auto bg-[#fafafa] p-4 dark:bg-[#0d0e11]">
            <pre className="font-mono text-[12px] leading-6 text-zinc-800 dark:text-zinc-200">
              <code>
                {lines.map((line, i) => (
                  <div key={i} className="table-row">
                    <span className="table-cell select-none pr-4 text-right text-zinc-400 tabular-nums dark:text-zinc-600">
                      {i + 1}
                    </span>
                    <span className="table-cell whitespace-pre">{line || ' '}</span>
                  </div>
                ))}
              </code>
            </pre>
          </div>
        </section>
      </div>
    </div>
  );
}
