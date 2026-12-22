import { useMemo, useState } from 'react';
import { Download, FileCode2, Search } from 'lucide-react';
import {
  getAndroidProjectFiles,
  type FileCategory,
} from './lib/androidProject';
import { CodeViewer } from './components/CodeViewer';
import { ArchitectureView, DeviceSetupView } from './components/OverviewPanels';

type ActiveTab = 'files' | 'architecture' | 'setup';

const CATEGORY_ORDER: FileCategory[] = [
  'Core & Calling',
  'Voice & Wake Word',
  'UI (Compose)',
  'Tests',
  'Gradle & Manifest',
  'Resources & Docs',
];

export default function App() {
  const files = useMemo(() => getAndroidProjectFiles(), []);
  const [activeTab, setActiveTab] = useState<ActiveTab>('files');
  const [query, setQuery] = useState('');
  const [selectedPath, setSelectedPath] = useState<string>(() => {
    const preferred = files.find((f) => f.path.endsWith('ContactsRepository.kt'));
    return preferred?.path ?? files[0]?.path ?? '';
  });

  const filteredFiles = useMemo(() => {
    const trimmed = query.trim().toLowerCase();
    if (!trimmed) return files;
    return files.filter(
      (f) =>
        f.path.toLowerCase().includes(trimmed) ||
        f.name.toLowerCase().includes(trimmed) ||
        f.category.toLowerCase().includes(trimmed)
    );
  }, [files, query]);

  const groupedFiles = useMemo(() => {
    return CATEGORY_ORDER.map((category) => ({
      category,
      items: filteredFiles.filter((f) => f.category === category),
    })).filter((group) => group.items.length > 0);
  }, [filteredFiles]);

  const activeFile = useMemo(
    () => files.find((f) => f.path === selectedPath) ?? files[0] ?? null,
    [files, selectedPath]
  );

  const totalLines = useMemo(
    () => files.reduce((sum, file) => sum + file.lines, 0),
    [files]
  );

  const handleOpenFileFromOverview = (path: string) => {
    setSelectedPath(path);
    setActiveTab('files');
  };

  return (
    <div className="flex h-screen flex-col bg-[#0A0E14] text-[#E6EDF3]">
      {/* Strict 3-zone top bar */}
      <header className="flex shrink-0 items-center justify-between gap-8 border-b border-[#1E2736] bg-[#0E131B] px-6 py-3.5">
        <span className="text-base font-semibold tracking-tight text-[#E6EDF3] whitespace-nowrap shrink-0">
          RG Assistant
        </span>

        <nav className="flex items-center gap-6 text-sm font-medium">
          <button
            type="button"
            onClick={() => setActiveTab('files')}
            className={`cursor-pointer whitespace-nowrap shrink-0 border-b-2 pb-0.5 transition-colors ${
              activeTab === 'files'
                ? 'border-[#3B82F6] text-[#E6EDF3]'
                : 'border-transparent text-[#8B98AB] hover:text-[#E6EDF3]'
            }`}
          >
            Source Files
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('architecture')}
            className={`cursor-pointer whitespace-nowrap shrink-0 border-b-2 pb-0.5 transition-colors ${
              activeTab === 'architecture'
                ? 'border-[#3B82F6] text-[#E6EDF3]'
                : 'border-transparent text-[#8B98AB] hover:text-[#E6EDF3]'
            }`}
          >
            Architecture
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('setup')}
            className={`cursor-pointer whitespace-nowrap shrink-0 border-b-2 pb-0.5 transition-colors ${
              activeTab === 'setup'
                ? 'border-[#3B82F6] text-[#E6EDF3]'
                : 'border-transparent text-[#8B98AB] hover:text-[#E6EDF3]'
            }`}
          >
            Device Setup
          </button>
        </nav>

        <a
          href="/downloads/RG-Assistant-Android.zip"
          download="RG-Assistant-Android.zip"
          className="flex shrink-0 items-center gap-2 rounded-lg bg-[#3B82F6] px-4 py-2 text-xs font-semibold text-white transition-colors hover:bg-[#2563EB] whitespace-nowrap"
        >
          <Download className="h-3.5 w-3.5" />
          <span>Download Android ZIP</span>
        </a>
      </header>

      {/* Honest runtime notice */}
      <div className="shrink-0 border-b border-[#1E2736] bg-[#10161F] px-6 py-2.5 text-xs text-[#93A1B5]">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <span>
            This workspace cannot compile or execute Android APKs directly. The full native Kotlin Android Studio project has been written to <span className="font-mono text-[#E6EDF3]">/android</span> for export and real-device compilation.
          </span>
          <span className="flex items-center gap-2 font-mono text-[#8B98AB] tabular-nums whitespace-nowrap">
            <span>{files.length} files</span>
            <span aria-hidden="true">·</span>
            <span>{totalLines.toLocaleString()} lines</span>
            <span aria-hidden="true">·</span>
            <span>API 26–35</span>
          </span>
        </div>
      </div>

      {/* Main viewport */}
      <main className="min-h-0 flex-1 overflow-hidden">
        {activeTab === 'files' && (
          <div className="flex h-full min-h-0 flex-col md:flex-row">
            {/* Sidebar file tree */}
            <aside className="flex max-h-60 shrink-0 flex-col border-b border-[#1E2736] bg-[#0D1219] md:max-h-none md:w-72 md:border-r md:border-b-0">
              <div className="border-b border-[#1E2736] p-3">
                <div className="relative">
                  <Search className="pointer-events-none absolute top-1/2 left-2.5 h-3.5 w-3.5 -translate-y-1/2 text-[#64748B]" />
                  <input
                    type="text"
                    value={query}
                    onChange={(e) => setQuery(e.target.value)}
                    placeholder="Filter project files..."
                    aria-label="Filter Android project files"
                    className="w-full rounded-md border border-[#1E2736] bg-[#0A0E14] py-1.5 pr-3 pl-8 text-xs text-[#E6EDF3] placeholder-[#5B687A] focus:border-[#3B82F6] focus:outline-none"
                  />
                </div>
              </div>

              <div className="min-h-0 flex-1 overflow-y-auto px-2 py-2">
                {groupedFiles.length === 0 ? (
                  <p className="px-2 py-4 text-xs text-[#64748B]">
                    No files match &ldquo;{query}&rdquo;.
                  </p>
                ) : (
                  groupedFiles.map((group) => (
                    <div key={group.category} className="mb-4">
                      <div className="px-2 pb-1.5 text-[11px] font-medium text-[#6B7A90]">
                        {group.category}
                      </div>
                      <ul className="space-y-0.5">
                        {group.items.map((item) => {
                          const isSelected = activeFile?.path === item.path;
                          return (
                            <li key={item.path}>
                              <button
                                type="button"
                                onClick={() => setSelectedPath(item.path)}
                                title={item.path}
                                className={`flex w-full cursor-pointer items-center gap-2 rounded-md px-2 py-1.5 text-left text-xs transition-colors ${
                                  isSelected
                                    ? 'bg-[#172233] font-medium text-[#E6EDF3]'
                                    : 'text-[#93A1B5] hover:bg-[#131B26] hover:text-[#E6EDF3]'
                                }`}
                              >
                                <FileCode2 className="h-3.5 w-3.5 shrink-0 text-[#60A5FA]" />
                                <span className="truncate">{item.name}</span>
                              </button>
                            </li>
                          );
                        })}
                      </ul>
                    </div>
                  ))
                )}
              </div>
            </aside>

            {/* Code content pane */}
            <section className="min-h-0 min-w-0 flex-1">
              {activeFile ? (
                <CodeViewer file={activeFile} />
              ) : (
                <div className="flex h-full items-center justify-center p-6 text-sm text-[#8B98AB]">
                  No Android project files found.
                </div>
              )}
            </section>
          </div>
        )}

        {activeTab === 'architecture' && (
          <div className="h-full overflow-y-auto">
            <ArchitectureView files={files} onOpenFile={handleOpenFileFromOverview} />
          </div>
        )}

        {activeTab === 'setup' && (
          <div className="h-full overflow-y-auto">
            <DeviceSetupView />
          </div>
        )}
      </main>
    </div>
  );
}
