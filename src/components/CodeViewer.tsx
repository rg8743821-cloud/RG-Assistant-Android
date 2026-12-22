import { useState } from 'react';
import { Check, Copy } from 'lucide-react';
import { formatBytes, type ProjectFile } from '../lib/androidProject';

interface CodeViewerProps {
  file: ProjectFile;
}

export function CodeViewer({ file }: CodeViewerProps) {
  const [copied, setCopied] = useState(false);

  const handleCopy = async () => {
    try {
      await navigator.clipboard.writeText(file.content);
      setCopied(true);
      window.setTimeout(() => setCopied(false), 1800);
    } catch {
      setCopied(false);
    }
  };

  const lines = file.content.split('\n');

  return (
    <div className="flex h-full min-h-0 flex-col bg-[#0A0E14]">
      <div className="flex items-center justify-between gap-4 border-b border-[#1E2736] bg-[#10161F] px-5 py-3">
        <div className="min-w-0">
          <div className="truncate font-mono text-sm font-medium text-[#E6EDF3]">
            android/{file.path}
          </div>
          <div className="mt-0.5 flex items-center gap-2 text-xs text-[#8B98AB] tabular-nums">
            <span>{file.category}</span>
            <span aria-hidden="true">·</span>
            <span>{file.lines} lines</span>
            <span aria-hidden="true">·</span>
            <span>{formatBytes(file.bytes)}</span>
          </div>
        </div>
        <button
          type="button"
          onClick={handleCopy}
          className="flex shrink-0 items-center gap-1.5 rounded-lg border border-[#263244] bg-[#141C27] px-3 py-1.5 text-xs font-medium text-[#E6EDF3] transition-colors hover:bg-[#1B2534] whitespace-nowrap cursor-pointer"
        >
          {copied ? (
            <>
              <Check className="h-3.5 w-3.5 text-[#22C55E]" />
              <span>Copied</span>
            </>
          ) : (
            <>
              <Copy className="h-3.5 w-3.5 text-[#8B98AB]" />
              <span>Copy file</span>
            </>
          )}
        </button>
      </div>

      <div className="min-h-0 flex-1 overflow-auto">
        <table className="w-full border-collapse font-mono text-[13px] leading-6">
          <tbody>
            {lines.map((line, index) => (
              <tr key={index} className="hover:bg-[#121923]">
                <td className="w-12 select-none border-r border-[#171F2B] px-3 text-right align-top text-xs text-[#556377] tabular-nums">
                  {index + 1}
                </td>
                <td className="whitespace-pre px-4 align-top text-[#D7E0EB]">
                  {line || ' '}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}
