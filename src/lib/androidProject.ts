import JSZip from 'jszip';

export interface ProjectFile {
  path: string;       // e.g. "app/src/main/java/com/rgassistant/app/MainActivity.kt"
  name: string;       // e.g. "MainActivity.kt"
  category: FileCategory;
  content: string;
  lines: number;
  bytes: number;
}

export type FileCategory =
  | 'Core & Calling'
  | 'Voice & Wake Word'
  | 'UI (Compose)'
  | 'Tests'
  | 'Gradle & Manifest'
  | 'Resources & Docs';

// Loads the real Kotlin, Gradle, XML, and test files directly from /android/ at build time.
const rawModules = import.meta.glob('../../android/**/*', {
  query: '?raw',
  import: 'default',
  eager: true,
}) as Record<string, string>;

function classifyFile(relativePath: string): FileCategory {
  if (relativePath.includes('/src/test/')) return 'Tests';
  if (
    relativePath.includes('/contacts/') ||
    relativePath.includes('/calling/') ||
    relativePath.includes('/permissions/') ||
    relativePath.includes('/controller/') ||
    relativePath.includes('/data/')
  ) {
    return 'Core & Calling';
  }
  if (relativePath.includes('/voice/') || relativePath.includes('/service/')) {
    return 'Voice & Wake Word';
  }
  if (relativePath.includes('/ui/') || relativePath.endsWith('MainActivity.kt') || relativePath.endsWith('RGAssistantApp.kt')) {
    return 'UI (Compose)';
  }
  if (
    relativePath.endsWith('.gradle.kts') ||
    relativePath.endsWith('.properties') ||
    relativePath.endsWith('.toml') ||
    relativePath.endsWith('.pro') ||
    relativePath.endsWith('AndroidManifest.xml')
  ) {
    return 'Gradle & Manifest';
  }
  return 'Resources & Docs';
}

export function getAndroidProjectFiles(): ProjectFile[] {
  const encoder = new TextEncoder();
  return Object.entries(rawModules)
    .map(([key, content]) => {
      const normalized = key.replace(/^(\.\.\/)+android\//, '').replace(/^\/android\//, '');
      const segments = normalized.split('/');
      const name = segments[segments.length - 1];
      const text = typeof content === 'string' ? content : '';
      return {
        path: normalized,
        name,
        category: classifyFile(normalized),
        content: text,
        lines: text.split('\n').length,
        bytes: encoder.encode(text).length,
      };
    })
    .sort((a, b) => a.path.localeCompare(b.path));
}

export async function downloadAndroidProjectZip(files: ProjectFile[]): Promise<void> {
  const zip = new JSZip();
  const root = zip.folder('RG-Assistant-Android');
  if (!root) return;

  for (const file of files) {
    root.file(file.path, file.content);
  }

  const blob = await zip.generateAsync({ type: 'blob' });
  const url = URL.createObjectURL(blob);
  const anchor = document.createElement('a');
  anchor.href = url;
  anchor.download = 'RG-Assistant-Android.zip';
  document.body.appendChild(anchor);
  anchor.click();
  document.body.removeChild(anchor);
  window.setTimeout(() => URL.revokeObjectURL(url), 1000);
}

export function formatBytes(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  return `${(bytes / 1024).toFixed(1)} KB`;
}
